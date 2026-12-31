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

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Compares the identity of a healed element with the element stored from the last successful run.
 * <p>
 * Healing picks the most <i>similar</i> element. Similar is not the same: after "Export CSV" is
 * removed, "Export PDF" is still very similar to it. This check asks a different question - is the
 * healed element <i>the same control</i>? - using only data Healenium already stores for a locator:
 * the node path captured by {@code itemsWithAttributes.js} (tag, attributes, innerText of the
 * element and of each ancestor).
 * <p>
 * Signals compared (each only when it can be read on both sides):
 * <ul>
 * <li>role, from the {@code role} attribute or from tag and type</li>
 * <li>{@code type} of inputs and buttons</li>
 * <li>accessible name: aria-label, wrapping &lt;label&gt;, value of input buttons, visible text,
 * placeholder, title, alt</li>
 * <li>form field {@code name}, and {@code value} of checkboxes and radio buttons</li>
 * <li>link {@code href} (path and query)</li>
 * <li>text of the enclosing table row or list item</li>
 * <li>{@code name}/{@code action} of the enclosing form</li>
 * </ul>
 * The element {@code id} and classes are deliberately ignored: they are what usually changes when a
 * heal is legitimate.
 */
public final class IdentityVerifier {

    static final int MAX_NAME_LENGTH = 200;

    private static final Set<String> INTERACTIVE_ROLES = new HashSet<>(Arrays.asList(
            "button", "link", "checkbox", "radio", "textbox", "combobox", "listbox", "option",
            "tab", "menuitem", "switch", "searchbox", "slider", "spinbutton"));
    private static final Set<String> BUTTON_INPUT_TYPES = new HashSet<>(Arrays.asList(
            "submit", "button", "reset", "image"));
    private static final Set<String> TEXT_INPUT_TYPES = new HashSet<>(Arrays.asList(
            "text", "email", "tel", "password", "search", "url", "number", "date", "datetime-local",
            "month", "week", "time"));
    private static final Set<String> ROW_TAGS = new HashSet<>(Arrays.asList("tr", "li"));
    private static final Set<String> ROW_ROLES = new HashSet<>(Arrays.asList("row", "listitem"));

    private IdentityVerifier() {
    }

    /**
     * @param stored node path saved after the last successful findElement (root first, target last)
     * @param healed node path of the element chosen by healing, captured the same way
     * @return identity check result, never null
     */
    public static IdentityCheck verify(List<Node> stored, List<Node> healed) {
        return verify(stored, healed, false);
    }

    /**
     * @param stored node path saved after the last successful findElement (root first, target last)
     * @param healed node path of the element chosen by healing, captured the same way
     * @param nameChangeIsMismatch if {@code false} (default, {@code heal-verify-name-change=uncertain}), a changed
     *                             accessible name alone makes the result UNCERTAIN, not MISMATCH. On real releases
     *                             labels are often reworded on the same control ("Login button" to "Log in"), so
     *                             a name change on its own is weak evidence of a different element. A MISMATCH then
     *                             needs a structural signal: role, control type, field name, value, link target,
     *                             enclosing row or form. If {@code true}, a changed name on an interactive element
     *                             is a MISMATCH on its own.
     * @return identity check result, never null
     */
    public static IdentityCheck verify(List<Node> stored, List<Node> healed, boolean nameChangeIsMismatch) {
        IdentityCheck check = new IdentityCheck();
        if (stored == null || stored.isEmpty() || healed == null || healed.isEmpty()) {
            check.uncertain("no stored or healed node path to compare");
            return check;
        }
        Node before = stored.get(stored.size() - 1);
        Node after = healed.get(healed.size() - 1);

        String roleBefore = role(before);
        String roleAfter = role(after);
        compareRole(check, roleBefore, roleAfter);
        compareType(check, before, after, roleBefore, roleAfter);

        boolean interactive = INTERACTIVE_ROLES.contains(roleBefore) || INTERACTIVE_ROLES.contains(roleAfter);
        compareText(check, "accessible name", accessibleName(stored), accessibleName(healed),
                interactive && nameChangeIsMismatch);

        compareExact(check, "field name", attr(before, "name"), attr(after, "name"));
        if ("checkbox".equals(roleBefore) || "radio".equals(roleBefore)) {
            compareExact(check, "field value", attr(before, "value"), attr(after, "value"));
        }
        compareExact(check, "link target", href(before), href(after));

        compareRow(check, rowText(stored), rowText(healed));
        compareForm(check, enclosing(stored, "form"), enclosing(healed, "form"));

        if (check.getComparedSignals() <= 1 && check.getVerdict() == IdentityCheck.Verdict.MATCH) {
            // role is always compared; on its own it does not confirm identity
            check.uncertain("only the role (" + roleAfter + ") could be compared");
        }
        return check;
    }

    // ---- signals ----------------------------------------------------------------------------

    static String role(Node node) {
        String explicit = attr(node, "role");
        if (explicit != null) {
            return explicit.split("\\s+")[0].toLowerCase(Locale.ROOT);
        }
        String tag = tag(node);
        switch (tag) {
            case "button":
                return "button";
            case "a":
                return attr(node, "href") != null ? "link" : "a";
            case "select":
                return "combobox";
            case "textarea":
                return "textbox";
            case "option":
                return "option";
            case "input":
                String type = inputType(node);
                if (BUTTON_INPUT_TYPES.contains(type)) {
                    return "button";
                }
                if ("checkbox".equals(type) || "radio".equals(type)) {
                    return type;
                }
                if ("range".equals(type)) {
                    return "slider";
                }
                if ("hidden".equals(type) || "file".equals(type) || "color".equals(type)) {
                    return "input-" + type;
                }
                return "textbox";
            default:
                return tag;
        }
    }

    private static void compareRole(IdentityCheck check, String before, String after) {
        check.compared();
        if (!before.equals(after)) {
            check.mismatch("role changed: " + before + " -> " + after);
        }
    }

    private static void compareType(IdentityCheck check, Node before, Node after, String roleBefore, String roleAfter) {
        String typeBefore = controlType(before);
        String typeAfter = controlType(after);
        if (typeBefore == null || typeAfter == null || !roleBefore.equals(roleAfter)) {
            return;
        }
        check.compared();
        if (!typeBefore.equals(typeAfter)) {
            String reason = "type changed: " + typeBefore + " -> " + typeAfter;
            if (TEXT_INPUT_TYPES.contains(typeBefore) && TEXT_INPUT_TYPES.contains(typeAfter)) {
                check.uncertain(reason);
            } else {
                check.mismatch(reason);
            }
        }
    }

    /**
     * Accessible name approximation from stored data. aria-labelledby and &lt;label for&gt; are not
     * resolvable because the stored path holds only the element and its ancestors.
     */
    static String accessibleName(List<Node> path) {
        Node node = path.get(path.size() - 1);
        String name = attr(node, "aria-label");
        if (name == null) {
            for (int i = path.size() - 2; i >= 0 && name == null; i--) {
                if ("label".equals(tag(path.get(i)))) {
                    name = blankToNull(path.get(i).getInnerText());
                }
            }
        }
        String tag = tag(node);
        if (name == null && "input".equals(tag) && BUTTON_INPUT_TYPES.contains(inputType(node))) {
            name = attr(node, "value");
        }
        if (name == null && !"input".equals(tag) && !"select".equals(tag) && !"textarea".equals(tag)) {
            name = blankToNull(node.getInnerText());
        }
        if (name == null) {
            name = attr(node, "placeholder");
        }
        if (name == null) {
            name = attr(node, "title");
        }
        if (name == null) {
            name = attr(node, "alt");
        }
        if (name == null) {
            return null;
        }
        String normalized = normalize(name);
        return normalized.length() > MAX_NAME_LENGTH ? null : normalized;
    }

    private static void compareText(IdentityCheck check, String label, String before, String after, boolean hard) {
        if (before == null && after == null) {
            return;
        }
        check.compared();
        if (before == null || after == null) {
            check.uncertain(label + (before == null ? " appeared: '" + after + "'" : " disappeared: '" + before + "'"));
            return;
        }
        if (before.equals(after)) {
            return;
        }
        Set<String> tokensBefore = tokens(before);
        Set<String> tokensAfter = tokens(after);
        String reason = label + " changed: '" + before + "' -> '" + after + "'";
        if (tokensBefore.equals(tokensAfter) || tokensAfter.containsAll(tokensBefore) || tokensBefore.containsAll(tokensAfter)) {
            check.uncertain(reason + " (looks like a copy edit)");
        } else if (hard) {
            check.mismatch(reason);
        } else {
            check.uncertain(reason);
        }
    }

    private static void compareExact(IdentityCheck check, String label, String before, String after) {
        if (before == null && after == null) {
            return;
        }
        check.compared();
        if (before == null || after == null) {
            check.uncertain(label + (before == null ? " appeared: '" + after + "'" : " disappeared: '" + before + "'"));
        } else if (!before.equals(after)) {
            check.mismatch(label + " changed: '" + before + "' -> '" + after + "'");
        }
    }

    static String rowText(List<Node> path) {
        for (int i = path.size() - 2; i >= 0; i--) {
            Node node = path.get(i);
            String role = attr(node, "role");
            if (ROW_TAGS.contains(tag(node)) || (role != null && ROW_ROLES.contains(role.toLowerCase(Locale.ROOT)))) {
                String text = blankToNull(node.getInnerText());
                return text == null ? null : normalize(text);
            }
        }
        return null;
    }

    private static void compareRow(IdentityCheck check, String before, String after) {
        if (before == null && after == null) {
            return;
        }
        check.compared();
        if (before == null || after == null) {
            check.uncertain(before == null ? "healed element is inside a row, stored one was not"
                    : "stored element was inside a row, healed one is not");
            return;
        }
        if (before.equals(after)) {
            return;
        }
        Set<String> tokensBefore = tokens(before);
        Set<String> tokensAfter = tokens(after);
        Set<String> union = new HashSet<>(tokensBefore);
        union.addAll(tokensAfter);
        Set<String> common = new HashSet<>(tokensBefore);
        common.retainAll(tokensAfter);
        double similarity = union.isEmpty() ? 1.0 : (double) common.size() / union.size();
        String reason = "enclosing row changed: '" + before + "' -> '" + after + "'";
        if (similarity < 0.5) {
            check.mismatch(reason);
        } else {
            check.uncertain(reason);
        }
    }

    private static void compareForm(IdentityCheck check, Node before, Node after) {
        if (before == null && after == null) {
            return;
        }
        if (before == null || after == null) {
            check.compared();
            check.uncertain(before == null ? "healed element is inside a form, stored one was not"
                    : "stored element was inside a form, healed one is not");
            return;
        }
        compareExact(check, "form name", attr(before, "name"), attr(after, "name"));
        compareExact(check, "form action", attr(before, "action"), attr(after, "action"));
    }

    // ---- helpers ----------------------------------------------------------------------------

    private static Node enclosing(List<Node> path, String tag) {
        for (int i = path.size() - 2; i >= 0; i--) {
            if (tag.equals(tag(path.get(i)))) {
                return path.get(i);
            }
        }
        return null;
    }

    private static String controlType(Node node) {
        String tag = tag(node);
        if ("input".equals(tag)) {
            return inputType(node);
        }
        if ("button".equals(tag)) {
            String type = attr(node, "type");
            return type == null ? "submit" : type.toLowerCase(Locale.ROOT);
        }
        return null;
    }

    private static String inputType(Node node) {
        String type = attr(node, "type");
        return type == null ? "text" : type.toLowerCase(Locale.ROOT);
    }

    static String href(Node node) {
        String href = attr(node, "href");
        if (href == null || href.startsWith("#") || href.toLowerCase(Locale.ROOT).startsWith("javascript:")) {
            return null;
        }
        int fragment = href.indexOf('#');
        if (fragment >= 0) {
            href = href.substring(0, fragment);
        }
        int scheme = href.indexOf("://");
        if (scheme >= 0) {
            int pathStart = href.indexOf('/', scheme + 3);
            href = pathStart >= 0 ? href.substring(pathStart) : "/";
        }
        if (href.length() > 1 && href.endsWith("/")) {
            href = href.substring(0, href.length() - 1);
        }
        return href.isEmpty() ? null : href;
    }

    private static String tag(Node node) {
        return node.getTag() == null ? "" : node.getTag().toLowerCase(Locale.ROOT);
    }

    static String attr(Node node, String name) {
        Map<String, String> attributes = node.getOtherAttributes();
        if (attributes == null) {
            return null;
        }
        return blankToNull(attributes.get(name));
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static String normalize(String text) {
        return text.replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }

    static Set<String> tokens(String text) {
        if (text == null) {
            return Collections.emptySet();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String token : text.split(" ")) {
            String stripped = token.replaceAll("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$", "");
            if (!stripped.isEmpty()) {
                result.add(stripped);
            }
        }
        return result;
    }
}
