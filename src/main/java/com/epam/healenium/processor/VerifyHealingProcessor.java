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

import com.epam.healenium.model.HealedElement;
import com.epam.healenium.model.HealingResult;
import com.epam.healenium.treecomparing.Node;
import com.epam.healenium.verify.HealVerifyMode;
import com.epam.healenium.verify.IdentityCheck;
import com.epam.healenium.verify.IdentityVerifier;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.NoSuchElementException;

import java.util.Iterator;
import java.util.List;

/**
 * Optional post-heal identity check, controlled by the {@code heal-verify} property.
 * <p>
 * Runs after a healed element has been chosen and before it is used or saved. It compares the
 * chosen element with the node stored from the last successful run (see {@link IdentityVerifier}).
 * With {@code heal-verify=off} (default) it does nothing.
 */
@Slf4j(topic = "healenium")
public class VerifyHealingProcessor extends BaseProcessor {

    public VerifyHealingProcessor(BaseProcessor nextProcessor) {
        super(nextProcessor);
    }

    @Override
    public void execute() {
        HealVerifyMode mode = HealVerifyMode.from(engine.getConfig());
        if (mode == HealVerifyMode.OFF || context.getHealingResults().isEmpty()) {
            return;
        }
        Iterator<HealingResult> iterator = context.getHealingResults().iterator();
        while (iterator.hasNext()) {
            HealingResult healingResult = iterator.next();
            IdentityCheck check = verify(healingResult);
            healingResult.setIdentityCheck(check);
            HealedElement mainCandidate = healingResult.getHealedElements().get(0);
            switch (check.getVerdict()) {
                case MISMATCH:
                    if (mode == HealVerifyMode.STRICT) {
                        log.warn("[Heal Verify] Rejected healed locator {} for {}: probably a different element ({}). " +
                                        "heal-verify=strict, so the heal is not used.",
                                mainCandidate.getScored(), context.getBy(), check.describe());
                        iterator.remove();
                    } else {
                        log.warn("[Heal Verify] Healed locator {} for {} is probably a different element ({}). " +
                                        "heal-verify=report, so the heal is still used.",
                                mainCandidate.getScored(), context.getBy(), check.describe());
                    }
                    break;
                case UNCERTAIN:
                    log.warn("[Heal Verify] Healed locator {} for {} could not be fully confirmed: {}",
                            mainCandidate.getScored(), context.getBy(), check.describe());
                    break;
                default:
                    log.info("[Heal Verify] Healed locator {} for {} matches the stored element identity.",
                            mainCandidate.getScored(), context.getBy());
            }
        }
        if (context.getHealingResults().isEmpty() && "findElement".equals(context.getAction())) {
            throw context.getNoSuchElementException() != null ? context.getNoSuchElementException()
                    : new NoSuchElementException("Failed to find element using " + context.getBy());
        }
    }

    private IdentityCheck verify(HealingResult healingResult) {
        List<Node> stored = healingResult.getPaths();
        String currentUrl = context.getCurrentUrl();
        try {
            List<Node> healed = engine.getNodeService()
                    .getNodePath(driver, healingResult.getHealedElements().get(0).getElement(), context);
            return IdentityVerifier.verify(stored, healed, HealVerifyMode.nameChangeIsMismatch(engine.getConfig()));
        } catch (Exception e) {
            log.warn("[Heal Verify] Could not capture the healed element: {}", e.getMessage());
            return IdentityVerifier.verify(stored, null, HealVerifyMode.nameChangeIsMismatch(engine.getConfig()));
        } finally {
            // NodeService.getNodePath overwrites the url; keep the one healing was started with
            context.setCurrentUrl(currentUrl);
        }
    }
}
