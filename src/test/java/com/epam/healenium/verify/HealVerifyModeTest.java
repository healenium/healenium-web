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
package com.epam.healenium.verify;

import com.typesafe.config.ConfigFactory;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Collections;

public class HealVerifyModeTest {

    @Test
    public void parsesKnownValuesIgnoringCase() {
        Assertions.assertEquals(HealVerifyMode.OFF, HealVerifyMode.from("off"));
        Assertions.assertEquals(HealVerifyMode.REPORT, HealVerifyMode.from("Report"));
        Assertions.assertEquals(HealVerifyMode.STRICT, HealVerifyMode.from(" STRICT "));
        Assertions.assertEquals(HealVerifyMode.OFF, HealVerifyMode.from("false"));
    }

    @Test
    public void unknownOrEmptyValueFallsBackToOff() {
        Assertions.assertEquals(HealVerifyMode.OFF, HealVerifyMode.from("sometimes"));
        Assertions.assertEquals(HealVerifyMode.OFF, HealVerifyMode.from(""));
        Assertions.assertEquals(HealVerifyMode.OFF, HealVerifyMode.from((String) null));
    }

    @Test
    public void missingPropertyIsOff() {
        Assertions.assertEquals(HealVerifyMode.OFF, HealVerifyMode.from(ConfigFactory.empty()));
        Assertions.assertEquals(HealVerifyMode.STRICT,
                HealVerifyMode.from(ConfigFactory.parseMap(Collections.singletonMap("heal-verify", "strict"))));
    }

    @Test
    public void defaultConfigShipsWithOff() {
        Assertions.assertEquals("off", ConfigFactory.load().getString("heal-verify"));
    }
    @Test
    public void nameChangeDefaultsToUncertain() {
        Assertions.assertFalse(HealVerifyMode.nameChangeIsMismatch(ConfigFactory.empty()));
        Assertions.assertFalse(HealVerifyMode.nameChangeIsMismatch(ConfigFactory.load()));
        Assertions.assertEquals("uncertain", ConfigFactory.load().getString("heal-verify-name-change"));
        Assertions.assertFalse(HealVerifyMode.nameChangeIsMismatch(
                ConfigFactory.parseMap(Collections.singletonMap("heal-verify-name-change", "sometimes"))));
        Assertions.assertTrue(HealVerifyMode.nameChangeIsMismatch(
                ConfigFactory.parseMap(Collections.singletonMap("heal-verify-name-change", "Mismatch"))));
    }
}
