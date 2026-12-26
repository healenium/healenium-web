package com.epam.healenium;

import com.epam.healenium.model.SessionContext;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.SessionId;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * State handling of {@link SelfHealingDriverWait}. No browser and no backend needed:
 * the "wait is running" flag in {@link SessionContext} decides whether a failed lookup is healed.
 */
public class SelfHealingDriverWaitTest {

    private static final Duration SHORT = Duration.ofMillis(60);
    private static final Duration LONG = Duration.ofSeconds(5);
    private static final Duration POLL = Duration.ofMillis(10);

    private SelfHealingDriver driver;
    private SessionContext context;

    /** Every lookup fails, as on a page where the element is not there yet. */
    public static class EmptyPageDriver extends RemoteWebDriver {
        @Override
        public SessionId getSessionId() {
            return new SessionId("test-session");
        }

        @Override
        public WebElement findElement(By by) {
            throw new NoSuchElementException("not there: " + by);
        }
    }

    @BeforeEach
    public void createDriver() {
        SelfHealingEngine engine = new SelfHealingEngine(new EmptyPageDriver());
        SelfHealingDriver.setEngineFields(engine.getWebDriver(), engine);
        driver = new EngineOnlyDriver(engine);
        context = engine.getSessionContext();
    }

    private SelfHealingDriverWait waitFor(Duration timeout) {
        return new SelfHealingDriverWait(driver, timeout, POLL);
    }

    @Test
    public void flagIsSetWhilePollingAndClearedAfterSuccess() {
        Boolean waiting = waitFor(LONG).until(d -> context.isWaitCommand());
        Assertions.assertTrue(waiting);
        assertIdle();
    }

    @Test
    public void flagIsClearedAfterTimeoutWithoutLookup() {
        Assertions.assertThrows(TimeoutException.class, () -> waitFor(SHORT).until(d -> false));
        assertIdle();
    }

    @Test
    public void lookupInOneWaitDoesNotLeakIntoTheNextWait() {
        waitFor(LONG).until(d -> {
            context.setFindElementWaitCommand(true);
            return true;
        });
        List<Boolean> flags = new ArrayList<>();
        Assertions.assertThrows(TimeoutException.class, () -> waitFor(SHORT).until(d -> {
            flags.add(context.isWaitCommand());
            return false;
        }));
        Assertions.assertFalse(flags.contains(false), "no healing attempt expected for a wait that looked nothing up");
        assertIdle();
    }

    @Test
    public void outerWaitIsStillRunningAfterNestedWaitSucceeds() {
        AtomicInteger polls = new AtomicInteger();
        List<Boolean> afterNested = new ArrayList<>();
        waitFor(LONG).until(d -> {
            waitFor(LONG).until(inner -> true);
            afterNested.add(context.isWaitCommand());
            return polls.incrementAndGet() == 3;
        });
        Assertions.assertEquals(Arrays.asList(true, true, true), afterNested);
        assertIdle();
    }

    @Test
    public void nestedTimeoutHealsOnceAndKeepsOuterWaitRunning() {
        AtomicInteger outerPolls = new AtomicInteger();
        List<Boolean> flagsInNested = new ArrayList<>();
        waitFor(LONG).until(d -> {
            try {
                waitFor(SHORT).until(inner -> {
                    context.setFindElementWaitCommand(true);
                    flagsInNested.add(context.isWaitCommand());
                    return false;
                });
            } catch (TimeoutException expected) {
                // the outer condition decides what a nested timeout means
            }
            Assertions.assertTrue(context.isWaitCommand());
            return outerPolls.incrementAndGet() == 2;
        });
        long healingAttempts = flagsInNested.stream().filter(f -> !f).count();
        Assertions.assertEquals(2, healingAttempts, "one attempt per nested timeout");
        assertIdle();
    }

    @Test
    public void healingAttemptHappensOnceAfterTimeout() {
        List<Boolean> flags = new ArrayList<>();
        String result = waitFor(SHORT).until(d -> {
            context.setFindElementWaitCommand(true);
            flags.add(context.isWaitCommand());
            return context.isWaitCommand() ? null : "healed";
        });
        Assertions.assertEquals("healed", result);
        Assertions.assertEquals(1, flags.stream().filter(f -> !f).count());
        assertIdle();
    }

    @Test
    public void flagIsClearedWhenTheConditionThrows() {
        Assertions.assertThrows(IllegalStateException.class, () -> waitFor(LONG).until(d -> {
            throw new IllegalStateException("boom");
        }));
        assertIdle();
    }

    private void assertIdle() {
        Assertions.assertFalse(context.isWaitCommand(), "waitCommand leaked");
        Assertions.assertFalse(context.isFindElementWaitCommand(), "findElementWaitCommand leaked");
    }

    private static class EngineOnlyDriver extends EmptyPageDriver implements SelfHealingDriver {
        private final SelfHealingEngine engine;

        EngineOnlyDriver(SelfHealingEngine engine) {
            this.engine = engine;
        }

        @Override
        public SelfHealingEngine getCurrentEngine() {
            return engine;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends org.openqa.selenium.WebDriver> T getDelegate() {
            return (T) engine.getWebDriver();
        }
    }
}
