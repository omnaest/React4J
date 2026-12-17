package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Plan-372 section 39 (K9 fix round 1, F2b), the rule "an irreversible consequence is stated in a bold sentence before the control that commits it": inside the
 * scope there is exactly one {@code Section.Role.WARNING} section, it is visible, it opens with the given lead sentence drawn bold (weight 600 or more), it is
 * not the form's ancestor, it ends above the top of the form, the form follows it in document order, and no control of the scope (input, select, textarea,
 * button, link) stands before it. Measured in the browser on the served page, never on the Java tree.
 * <p>
 * The probe has its own negative and positive controls ({@link #assertTheProbeCanFail(Page)}), which the checks classes that use it call from one test each.
 */
final class WarningBeforeFormProbe
{
    private static final String PROBE_JS = "(scope, lead) => {"
                                           + " const out = [];"
                                           + " const warnings = Array.from(scope.querySelectorAll(\"[data-role='warning']\"));"
                                           + " const forms = Array.from(scope.querySelectorAll('form'));"
                                           + " if (forms.length !== 1) out.push('expected exactly one form in the scope, found ' + forms.length);"
                                           + " if (warnings.length !== 1) out.push('expected exactly one WARNING section in the scope, found ' + warnings.length);"
                                           + " if (out.length > 0) return out;"
                                           + " const warning = warnings[0], form = forms[0];"
                                           + " const box = warning.getBoundingClientRect();"
                                           + " if (box.width === 0 || box.height === 0) out.push('the WARNING section is not visible');"
                                           + " if (warning.contains(form)) out.push('the form is inside the WARNING section');"
                                           + " if (!(warning.compareDocumentPosition(form) & Node.DOCUMENT_POSITION_FOLLOWING)) out.push('the form comes before the WARNING section in the document');"
                                           + " const formTop = form.getBoundingClientRect().top;"
                                           + " if (box.bottom > formTop + 0.5) out.push('the WARNING section ends at ' + box.bottom + ' below the top of the form at ' + formTop);"
                                           + " if (!warning.innerText.trim().startsWith(lead)) out.push('the WARNING section does not open with the lead sentence: ' + warning.innerText.trim().substring(0, 80));"
                                           + " const leadElement = Array.from(warning.querySelectorAll('*')).find(e => e.children.length === 0 && e.textContent.trim() === lead);"
                                           + " if (!leadElement) out.push('no element of the WARNING section holds exactly the lead sentence');"
                                           + " else { const weight = parseInt(getComputedStyle(leadElement).fontWeight, 10);"
                                           + "   if (!(weight >= 600)) out.push('the lead sentence is not bold: weight ' + weight); }"
                                           + " scope.querySelectorAll('input, select, textarea, button, a[href]').forEach(control => {"
                                           + "   if (!warning.contains(control) && !(warning.compareDocumentPosition(control) & Node.DOCUMENT_POSITION_FOLLOWING))"
                                           + "     out.push('a control comes before the WARNING section: ' + (control.getAttribute('name') || control.textContent.trim() || control.tagName)); });"
                                           + " return out; }";

    private static final String LEAD     = "This cannot be undone.";

    private WarningBeforeFormProbe()
    {
    }

    /**
     * The violations of the rule inside the scope; empty when the WARNING section opens the scope before its one form
     */
    @SuppressWarnings("unchecked")
    static List<String> violations(Locator scope, String lead)
    {
        return (List<String>) scope.evaluate(PROBE_JS, lead);
    }

    /**
     * The probe on synthetic pages: a correct one is clean (positive control), and each of the five ways to break the rule is reported (negative controls)
     */
    static void assertTheProbeCanFail(Page page)
    {
        String warning = "<section data-role='warning'><p style='font-weight:700;margin:0'>" + LEAD + "</p><p>Everything is removed.</p></section>";
        String form = "<form><input name='a'><button type='button'>Go</button></form>";

        assertEquals(List.of(), probe(page, warning + form), "a warning before its form is clean");
        assertFalse(probe(page, form + warning).isEmpty(), "a warning after its form must be reported");
        assertFalse(probe(page, form).isEmpty(), "a missing warning must be reported");
        assertFalse(probe(page, warning.replace("font-weight:700", "font-weight:400") + form).isEmpty(), "a lead that is not bold must be reported");
        assertFalse(probe(page, "<button type='button'>Early</button>" + warning + form).isEmpty(), "a control before the warning must be reported");
        assertFalse(probe(page, warning.replace(LEAD, "Another sentence.") + form).isEmpty(), "a warning that opens with another sentence must be reported");
    }

    private static List<String> probe(Page page, String bodyHtml)
    {
        page.setContent("<main>" + bodyHtml + "</main>");
        return violations(page.locator("main"), LEAD);
    }
}
