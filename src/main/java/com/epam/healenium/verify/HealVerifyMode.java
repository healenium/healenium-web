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

import com.typesafe.config.Config;
import lombok.extern.slf4j.Slf4j;

import java.util.Locale;

/**
 * Value of the {@code heal-verify} property.
 * <ul>
 * <li>{@code off} (default) - no post-heal identity check, behaviour is unchanged</li>
 * <li>{@code report} - the check runs, a mismatch is logged as WARN, the heal is still used</li>
 * <li>{@code strict} - the check runs, a heal whose identity mismatches is rejected and the
 * original NoSuchElementException is thrown</li>
 * </ul>
 */
@Slf4j(topic = "healenium")
public enum HealVerifyMode {

    OFF, REPORT, STRICT;

    public static final String PROPERTY = "heal-verify";

    public static HealVerifyMode from(String value) {
        if (value == null || value.trim().isEmpty()) {
            return OFF;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if ("FALSE".equals(normalized)) {
            return OFF;
        }
        for (HealVerifyMode mode : values()) {
            if (mode.name().equals(normalized)) {
                return mode;
            }
        }
        log.warn("Unknown {} value '{}'. Expected off, report or strict. Using off.", PROPERTY, value);
        return OFF;
    }

    public static final String NAME_CHANGE_PROPERTY = "heal-verify-name-change";

    /**
     * @return {@code true} if {@code heal-verify-name-change=mismatch}; default {@code uncertain} returns {@code false}
     */
    public static boolean nameChangeIsMismatch(Config config) {
        if (config == null || !config.hasPath(NAME_CHANGE_PROPERTY)) {
            return false;
        }
        String value = config.getString(NAME_CHANGE_PROPERTY).trim().toLowerCase(Locale.ROOT);
        if ("mismatch".equals(value)) {
            return true;
        }
        if (!"uncertain".equals(value)) {
            log.warn("Unknown {} value '{}'. Expected uncertain or mismatch. Using uncertain.", NAME_CHANGE_PROPERTY, value);
        }
        return false;
    }

    public static HealVerifyMode from(Config config) {
        if (config == null || !config.hasPath(PROPERTY)) {
            return OFF;
        }
        return from(config.getString(PROPERTY));
    }
}
