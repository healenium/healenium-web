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

import com.epam.healenium.treecomparing.Node;
import com.epam.healenium.treecomparing.NodeBuilder;
import com.epam.healenium.verify.IdentityCheck.Verdict;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cases are modelled on before/after page pairs: one where healing picks the right element after a
 * refactoring, and one where it picks a similar but different element.
 */
public class IdentityVerifierTest {

    // ---- correct heals: must not be flagged as MISMATCH ----

    @Test
    public void renamedIdSameButtonMatches() {
        List<Node> before = path(form(), button("confirm-btn", "submit", "Confirm order"));
        List<Node> after = path(form(), button("place-order-btn", "submit", "Confirm order"));
        assertVerdict(Verdict.MATCH, before, after);
    }

    @Test
    public void copyEditIsUncertainNotMismatch() {
        List<Node> before = path(div(), button("save", "button", "Save draft"));
        List<Node> after = path(div(), button("save", "button", "Save as draft"));
        IdentityCheck check = assertVerdict(Verdict.UNCERTAIN, before, after);
        Assertions.assertTrue(check.describe().contains("copy edit"), check.describe());
    }

    @Test
    public void resortedRowSameRowTextMatches() {
        List<Node> before = path(row("Bob Ortiz\tbob@example.com\tEdit Remove"), td(), button("edit-2", "button", "Edit"));
        List<Node> after = path(row("Bob Ortiz\tbob@example.com\tEdit Remove"), td(), button("edit-user-u102", "button", "Edit"));
        assertVerdict(Verdict.MATCH, before, after);
    }

    @Test
    public void reorderedFieldSameNameMatches() {
        List<Node> before = path(form(), div(), input("email", "email", "email"));
        List<Node> after = path(form(), div(), input("f-contact-b", "email", "email"));
        assertVerdict(Verdict.MATCH, before, after);
    }

    @Test
    public void absoluteAndRelativeHrefAreEqual() {
        List<Node> before = path(div(), link("export-csv", "/export/csv", "Export CSV"));
        List<Node> after = path(div(), link("report-export-csv", "https://shop.example.com/export/csv/#top", "Export CSV"));
        assertVerdict(Verdict.MATCH, before, after);
    }

    // ---- wrong heals: must be flagged as MISMATCH ----

    @Test
    public void exportCsvHealedToExportPdfIsMismatch() {
        List<Node> before = path(div(), link("export-csv", "/export/csv", "Export CSV"));
        List<Node> after = path(div(), link("export-pdf", "/export/pdf", "Export PDF"));
        IdentityCheck check = assertVerdict(Verdict.MISMATCH, before, after);
        Assertions.assertTrue(check.describe().contains("link target"), check.describe());
        Assertions.assertTrue(check.describe().contains("accessible name"), check.describe());
    }

    @Test
    public void confirmHealedToCancelIsMismatch() {
        List<Node> before = path(form(), button("confirm-btn", "submit", "Confirm order"));
        List<Node> after = path(form(), button("cancel-btn", "button", "Cancel"));
        IdentityCheck check = assertVerdict(Verdict.MISMATCH, before, after);
        Assertions.assertTrue(check.describe().contains("type changed: submit -> button"), check.describe());
    }

    @Test
    public void deleteHealedToArchiveIsMismatch() {
        List<Node> before = path(div(), button("delete", "button", "Delete"));
        List<Node> after = path(div(), button("archive", "button", "Archive"));
        assertVerdict(Verdict.MISMATCH, before, after);
    }

    @Test
    public void sameButtonInDifferentRowIsMismatch() {
        List<Node> before = path(row("Bob Ortiz\tbob@example.com\tEdit Remove"), td(), button("edit-2", "button", "Edit"));
        List<Node> after = path(row("Alice Ng\talice@example.com\tEdit Remove"), td(), button("edit-1", "button", "Edit"));
        IdentityCheck check = assertVerdict(Verdict.MISMATCH, before, after);
        Assertions.assertTrue(check.describe().contains("enclosing row"), check.describe());
    }

    @Test
    public void differentFieldNameIsMismatch() {
        List<Node> before = path(form(), div(), input("phone", "phone", "tel"));
        List<Node> after = path(form(), div(), input("email", "email", "email"));
        IdentityCheck check = assertVerdict(Verdict.MISMATCH, before, after);
        Assertions.assertTrue(check.describe().contains("field name"), check.describe());
        Assertions.assertTrue(check.getUncertainties().stream().anyMatch(r -> r.contains("type changed: tel -> email")));
    }

    @Test
    public void differentCheckboxIsMismatch() {
        List<Node> before = path(form(), div(), input("newsletter", "newsletter", "checkbox"));
        List<Node> after = path(form(), div(), input("terms", "terms", "checkbox"));
        assertVerdict(Verdict.MISMATCH, before, after);
    }

    @Test
    public void radioWithSameNameButOtherValueIsMismatch() {
        Map<String, String> basic = attrs("type", "radio", "name", "plan", "value", "basic");
        Map<String, String> pro = attrs("type", "radio", "name", "plan", "value", "pro");
        assertVerdict(Verdict.MISMATCH, path(form(), node("input", basic, "")), path(form(), node("input", pro, "")));
    }

    @Test
    public void roleChangeIsMismatch() {
        List<Node> before = path(div(), button("go", "button", "Continue"));
        List<Node> after = path(div(), link("go", "/next", "Continue"));
        IdentityCheck check = assertVerdict(Verdict.MISMATCH, before, after);
        Assertions.assertTrue(check.describe().contains("role changed: button -> link"), check.describe());
    }

    // ---- name sources and softer signals ----

    @Test
    public void ariaLabelTakesPrecedenceOverText() {
        Node before = node("button", attrs("aria-label", "Close dialog", "type", "button"), "X");
        Node after = node("button", attrs("aria-label", "Close dialog", "type", "button"), "×");
        assertVerdict(Verdict.MATCH, path(div(), before), path(div(), after));
    }

    @Test
    public void wrappingLabelIsUsedAsName() {
        Node labelBefore = node("label", attrs(), "Remember me");
        Node labelAfter = node("label", attrs(), "Keep me signed in");
        Node box = node("input", attrs("type", "checkbox"), "");
        assertVerdict(Verdict.MISMATCH, path(labelBefore, box), path(labelAfter, box));
    }

    @Test
    public void textChangeOnNonInteractiveElementIsOnlyUncertain() {
        Node before = node("span", attrs(), "Total: $42.00");
        Node after = node("span", attrs(), "Total: $43.50");
        assertVerdict(Verdict.UNCERTAIN, path(div(), before), path(div(), after));
    }

    @Test
    public void slightlyChangedRowIsUncertain() {
        List<Node> before = path(row("Bob Ortiz bob@example.com Active 3 days ago Edit Remove"), td(), button(null, "button", "Edit"));
        List<Node> after = path(row("Bob Ortiz bob@example.com Active 4 days ago Edit Remove"), td(), button(null, "button", "Edit"));
        assertVerdict(Verdict.UNCERTAIN, before, after);
    }

    // ---- default heal-verify-name-change=uncertain: a reworded label alone does not reject ----

    @Test
    public void rewordedLabelOnSameControlIsUncertainByDefault() {
        // seen on real releases: Grafana's login button, aria-label "Login button" -> visible text "Log in"
        List<Node> before = path(form(), node("button", attrs("aria-label", "Login button", "type", "submit"), "Log in"));
        List<Node> after = path(form(), node("button", attrs("type", "submit"), "Log in"));
        IdentityCheck check = assertDefaultVerdict(Verdict.UNCERTAIN, before, after);
        Assertions.assertTrue(check.describe().contains("accessible name"), check.describe());
        assertVerdict(Verdict.MISMATCH, before, after);
    }

    @Test
    public void nameOnlyChangeIsUncertainByDefaultButMismatchWhenConfigured() {
        List<Node> before = path(div(), button("delete", "button", "Delete"));
        List<Node> after = path(div(), button("archive", "button", "Archive"));
        assertDefaultVerdict(Verdict.UNCERTAIN, before, after);
        assertVerdict(Verdict.MISMATCH, before, after);
    }

    @Test
    public void structuralSignalStillMismatchesByDefault() {
        List<Node> before = path(row("Bob Ortiz\tbob@example.com\tEdit Remove"), td(), button("edit-2", "button", "Edit"));
        List<Node> after = path(row("Alice Ng\talice@example.com\tEdit Remove"), td(), button("edit-1", "button", "Edit"));
        assertDefaultVerdict(Verdict.MISMATCH, before, after);
    }

    @Test
    public void missingPathIsUncertain() {
        assertVerdict(Verdict.UNCERTAIN, path(div(), button("a", "button", "OK")), null);
        assertVerdict(Verdict.UNCERTAIN, new ArrayList<>(), path(div(), button("a", "button", "OK")));
    }

    @Test
    public void roleAloneDoesNotConfirmIdentity() {
        Node before = node("div", attrs("class", "spacer"), "");
        Node after = node("div", attrs("class", "spacer wide"), "");
        IdentityCheck check = assertVerdict(Verdict.UNCERTAIN, path(div(), before), path(div(), after));
        Assertions.assertEquals(1, check.getComparedSignals());
    }

    // ---- helpers ----

    /** Checks the rules with heal-verify-name-change=mismatch, so a changed name can decide on its own. */
    private static IdentityCheck assertVerdict(Verdict expected, List<Node> before, List<Node> after) {
        IdentityCheck check = IdentityVerifier.verify(before, after, true);
        Assertions.assertEquals(expected, check.getVerdict(), check.describe());
        return check;
    }

    /** Checks the default, heal-verify-name-change=uncertain. */
    private static IdentityCheck assertDefaultVerdict(Verdict expected, List<Node> before, List<Node> after) {
        IdentityCheck check = IdentityVerifier.verify(before, after);
        Assertions.assertEquals(expected, check.getVerdict(), check.describe());
        return check;
    }

    private static List<Node> path(Node... nodes) {
        List<Node> result = new ArrayList<>();
        result.add(node("html", attrs(), ""));
        result.add(node("body", attrs(), ""));
        result.addAll(Arrays.asList(nodes));
        return result;
    }

    private static Node form() {
        return node("form", attrs("aria-label", "Checkout"), "");
    }

    private static Node div() {
        return node("div", attrs(), "");
    }

    private static Node td() {
        return node("td", attrs(), "");
    }

    private static Node row(String text) {
        return node("tr", attrs(), text);
    }

    private static Node button(String id, String type, String text) {
        return node("button", attrs("id", id, "type", type), text);
    }

    private static Node link(String id, String href, String text) {
        return node("a", attrs("id", id, "href", href), text);
    }

    private static Node input(String id, String name, String type) {
        return node("input", attrs("id", id, "name", name, "type", type), "");
    }

    private static Map<String, String> attrs(String... keyValues) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                map.put(keyValues[i], keyValues[i + 1]);
            }
        }
        return map;
    }

    private static Node node(String tag, Map<String, String> attributes, String innerText) {
        return new NodeBuilder()
                .setAttributes(attributes)
                .setTag(tag)
                .setIndex(0)
                .addContent(innerText)
                .build();
    }
}
