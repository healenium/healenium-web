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

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

/**
 * Outcome of comparing a healed element with the element stored from the last successful run.
 */
@Data
@Accessors(chain = true)
public class IdentityCheck {

    public enum Verdict {
        /** Every identity signal that could be compared agrees. */
        MATCH,
        /** Nothing contradicts the heal, but some signal changed or could not be compared. */
        UNCERTAIN,
        /** At least one identity signal contradicts the heal: it is probably a different element. */
        MISMATCH
    }

    private Verdict verdict = Verdict.MATCH;
    private List<String> mismatches = new ArrayList<>();
    private List<String> uncertainties = new ArrayList<>();
    private int comparedSignals;

    public boolean isMismatch() {
        return verdict == Verdict.MISMATCH;
    }

    void mismatch(String reason) {
        mismatches.add(reason);
        verdict = Verdict.MISMATCH;
    }

    void uncertain(String reason) {
        uncertainties.add(reason);
        if (verdict == Verdict.MATCH) {
            verdict = Verdict.UNCERTAIN;
        }
    }

    void compared() {
        comparedSignals++;
    }

    /**
     * @return one-line, human readable reasons, mismatches first
     */
    public String describe() {
        List<String> all = new ArrayList<>(mismatches);
        all.addAll(uncertainties);
        return all.isEmpty() ? "all compared identity signals agree" : String.join("; ", all);
    }
}
