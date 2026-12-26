package com.epam.healenium;

import com.epam.healenium.model.SessionContext;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.Sleeper;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Clock;
import java.time.Duration;
import java.util.function.Function;

public class SelfHealingDriverWait extends WebDriverWait {

    private final WebDriver webDriver;

    public SelfHealingDriverWait(WebDriver driver, Duration timeout) {
        super(driver, timeout);
        this.webDriver = driver;
    }

    public SelfHealingDriverWait(WebDriver driver, Duration timeout, Duration sleep) {
        super(driver, timeout, sleep);
        this.webDriver = driver;
    }

    public SelfHealingDriverWait(WebDriver driver, Duration timeout, Duration sleep, Clock clock, Sleeper sleeper) {
        super(driver, timeout, sleep, clock, sleeper);
        this.webDriver = driver;
    }

    @Override
    public <V> V until(Function<? super WebDriver, V> isTrue) {
        if (webDriver instanceof SelfHealingDriver) {
            SessionContext context = ((SelfHealingDriver) webDriver).getCurrentEngine().getSessionContext();
            // a condition may start another wait, so remember what the enclosing wait had set
            boolean nested = context.isWaitCommand();
            boolean outerFindElement = context.isFindElementWaitCommand();
            context.setWaitCommand(true);
            context.setFindElementWaitCommand(false);
            try {
                return super.until(isTrue);
            } catch (TimeoutException timeoutException) {
                if (context.isFindElementWaitCommand()) {
                    context.setWaitCommand(false);
                    V value = isTrue.apply(webDriver);
                    if (value != null && (Boolean.class != value.getClass() || Boolean.TRUE.equals(value))) {
                        return value;
                    }
                }
                throw timeoutException;
            } finally {
                context.setWaitCommand(nested);
                context.setFindElementWaitCommand(nested && (outerFindElement || context.isFindElementWaitCommand()));
            }
        } else {
            return super.until(isTrue);
        }
    }
}



