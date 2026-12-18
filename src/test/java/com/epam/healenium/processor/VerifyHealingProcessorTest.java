/**
 * Healenium-web Copyright (C) 2019 EPAM
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *        http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.epam.healenium.processor;

import com.epam.healenium.SelfHealingEngine;
import com.epam.healenium.model.Context;
import com.epam.healenium.model.HealedElement;
import com.epam.healenium.model.HealingResult;
import com.epam.healenium.service.NodeService;
import com.epam.healenium.treecomparing.Node;
import com.epam.healenium.treecomparing.NodeBuilder;
import com.epam.healenium.treecomparing.Scored;
import com.epam.healenium.verify.IdentityCheck;
import com.typesafe.config.ConfigFactory;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.remote.SessionId;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stored element: the "Confirm order" submit button. The driver stub returns the node path of the
 * element healing chose, the way itemsWithAttributes.js would.
 */
public class VerifyHealingProcessorTest {

    private static final String CANCEL_PATH = "{\"url\":\"http://app/checkout\",\"items\":["
            + "{\"tag\":\"html\",\"id\":\"\",\"index\":0,\"classes\":[],\"other\":{},\"innerText\":\"\"},"
            + "{\"tag\":\"body\",\"id\":\"\",\"index\":1,\"classes\":[],\"other\":{},\"innerText\":\"\"},"
            + "{\"tag\":\"form\",\"id\":\"checkout\",\"index\":0,\"classes\":[],\"other\":{},\"innerText\":\"\"},"
            + "{\"tag\":\"button\",\"id\":\"cancel-btn\",\"index\":0,\"classes\":[\"btn\"],"
            + "\"other\":{\"type\":\"button\"},\"innerText\":\"Cancel\"}]}";

    private static final String CONFIRM_PATH = CANCEL_PATH
            .replace("cancel-btn", "place-order-btn")
            .replace("\"type\":\"button\"", "\"type\":\"submit\"")
            .replace("\"innerText\":\"Cancel\"", "\"innerText\":\"Confirm order\"");

    @Test
    public void offDoesNothing() {
        Context context = run("off", CANCEL_PATH, "findElement");
        Assertions.assertEquals(1, context.getHealingResults().size());
        Assertions.assertNull(context.getHealingResults().get(0).getIdentityCheck());
    }

    @Test
    public void reportKeepsWrongHealButRecordsMismatch() {
        Context context = run("report", CANCEL_PATH, "findElement");
        Assertions.assertEquals(1, context.getHealingResults().size());
        IdentityCheck check = context.getHealingResults().get(0).getIdentityCheck();
        Assertions.assertEquals(IdentityCheck.Verdict.MISMATCH, check.getVerdict(), check.describe());
        Assertions.assertEquals("http://app/checkout-original", context.getCurrentUrl());
    }

    @Test
    public void strictRejectsWrongHealWithOriginalException() {
        NoSuchElementException thrown = Assertions.assertThrows(NoSuchElementException.class,
                () -> run("strict", CANCEL_PATH, "findElement"));
        Assertions.assertTrue(thrown.getMessage().contains("original"), thrown.getMessage());
    }

    @Test
    public void strictDropsWrongHealForFindElementsWithoutThrowing() {
        Context context = run("strict", CANCEL_PATH, "findElements");
        Assertions.assertTrue(context.getHealingResults().isEmpty());
    }

    @Test
    public void strictKeepsCorrectHeal() {
        Context context = run("strict", CONFIRM_PATH, "findElement");
        Assertions.assertEquals(1, context.getHealingResults().size());
        Assertions.assertEquals(IdentityCheck.Verdict.MATCH,
                context.getHealingResults().get(0).getIdentityCheck().getVerdict());
    }

    private Context run(String mode, String healedPathJson, String action) {
        RemoteWebDriver driver = new RemoteWebDriver() {
            @Override
            public SessionId getSessionId() {
                return new SessionId("verify-test-session");
            }

            @Override
            public Object executeScript(String script, Object... args) {
                return healedPathJson;
            }
        };
        SelfHealingEngine engine = new SelfHealingEngine(driver,
                ConfigFactory.parseMap(Collections.singletonMap("heal-verify", mode)));
        engine.setNodeService(new NodeService());

        RemoteWebElement healed = new RemoteWebElement();
        healed.setId("healed-1");
        HealingResult healingResult = new HealingResult()
                .setPaths(storedConfirmPath())
                .setHealedElements(new ArrayList<>(Collections.singletonList(new HealedElement()
                        .setElement(healed)
                        .setScored(new Scored<>(0.655, By.id("cancel-btn"))))));
        Context context = new Context()
                .setBy(By.id("confirm-btn"))
                .setAction(action)
                .setCurrentUrl("http://app/checkout-original")
                .setNoSuchElementException(new NoSuchElementException("original: no such element #confirm-btn"));
        context.getHealingResults().add(healingResult);

        VerifyHealingProcessor processor = new VerifyHealingProcessor(null);
        processor.setContext(context).setEngine(engine).setDriver(driver);
        processor.process();
        return context;
    }

    private static List<Node> storedConfirmPath() {
        Map<String, String> buttonAttributes = new HashMap<>();
        buttonAttributes.put("id", "confirm-btn");
        buttonAttributes.put("type", "submit");
        return Arrays.asList(
                node("html", new HashMap<>(), ""),
                node("body", new HashMap<>(), ""),
                node("form", Collections.singletonMap("id", "checkout"), ""),
                node("button", buttonAttributes, "Confirm order"));
    }

    private static Node node(String tag, Map<String, String> attributes, String text) {
        return new NodeBuilder().setAttributes(attributes).setTag(tag).setIndex(0).addContent(text).build();
    }
}
