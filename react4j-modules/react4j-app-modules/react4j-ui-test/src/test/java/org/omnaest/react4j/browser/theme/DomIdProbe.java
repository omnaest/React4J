package org.omnaest.react4j.browser.theme;

import java.util.List;

import com.microsoft.playwright.Page;

/**
 * Plan-372 R3-Y, defect f2886dcc: the two questions a browser test asks of the ids of a page, answered by the browser itself, so that the showcase and the
 * screen templates are checked by the same logic (testing P3, one check logic and several subjects).
 * <ul>
 * <li>{@link #duplicateIdsInMain(Page)}: the ids that occur more than once inside the {@code main} landmark. {@code getElementById} and every label,
 * description and control reference resolve a duplicated id to the first element only.</li>
 * <li>{@link #duplicateIdsInMainIgnoringInlineSvg(Page)}: the same, not counting ids of elements inside an inline {@code svg}. It exists for the showcase
 * alone, whose DiagramViewer fixtures repeat {@code marker-rect} and {@code end-marker} in several cards (a browser test addresses them within a card).
 * That is a stated blind spot, not a design: kanban card 3e380ec8 gives those ids a per-card prefix, updates {@code DiagramViewerZoomOverflowIT} and
 * removes this variant. The templates use the variant without the exclusion.</li>
 * <li>{@link #describedByViolationsInMain(Page)}: the tokens of every {@code aria-describedby} inside {@code main} that the browser cannot turn into a
 * description, because no element carries the id or the element it finds has no text. An element that no assistive technology can read is a promise of a
 * description that is never made.</li>
 * <li>{@link #idReferenceViolationsInMain(Page)}: every id reference inside {@code main} ({@code aria-controls}, {@code aria-labelledby},
 * {@code aria-describedby}, label {@code for}) must resolve to exactly one element. Added by plan-372 R4-F after a Collapse toggle pointed
 * {@code aria-controls} at an id no element carried, unseen because this probe only checked duplicates and descriptions.</li>
 * </ul>
 * All are scoped to {@code main}, the landmark that holds the page; chrome outside it (navigation, a modal portal) belongs to other checks. The probes are
 * shown able to fail by the synthetic documents of {@code ShowcaseAccessibilityIT} (testing P13).
 */
final class DomIdProbe
{
    private static final String DUPLICATE_IDS_JS        = duplicateIdsScript(false);
    private static final String DUPLICATE_IDS_NO_SVG_JS = duplicateIdsScript(true);

    /**
     * One line per aria-describedby token inside main that resolves to no element or to an element without text, naming the owner and the token
     */
    private static final String DESCRIBED_BY_JS         = "(() => { const problems = [];"
                                                          + " const name = e => e.tagName.toLowerCase() + (e.id ? '#' + e.id : '') + ' \"'"
                                                          + "   + (e.textContent || e.getAttribute('aria-label') || '').trim().slice(0, 30) + '\"';"
                                                          + " document.querySelectorAll('main [aria-describedby]').forEach(owner => {"
                                                          + "   owner.getAttribute('aria-describedby').split(/\\s+/).filter(token => token.length > 0).forEach(token => {"
                                                          + "     const target = document.getElementById(token);"
                                                          + "     if (!target) { problems.push(name(owner) + ' aria-describedby \"' + token + '\" resolves to no element'); }"
                                                          + "     else if (target.textContent.trim().length === 0) { problems.push(name(owner) + ' aria-describedby \"' + token + '\" resolves to an element without text'); }"
                                                          + "   }); });"
                                                          + " return problems; })()";

    /**
     * One line per id reference inside main that does not resolve to exactly one element of the document, naming the owner, the attribute and the token.
     * The references are the IDREF attributes the page uses: {@code aria-controls}, {@code aria-labelledby}, {@code aria-describedby} (tokens separated by
     * white space) and the {@code for} of a {@code label}. "Exactly one" is counted over every element carrying the id, because a browser resolves a
     * duplicated id to the first element only, which is a promise made to the wrong element. Unlike the description check above, the target need not hold
     * text: an {@code aria-controls} target is a region, not a description.
     */
    private static final String ID_REFERENCES_JS        = "(() => { const problems = [];"
                                                          + " const name = e => e.tagName.toLowerCase() + (e.id ? '#' + e.id : '') + ' \"'"
                                                          + "   + (e.textContent || e.getAttribute('aria-label') || '').trim().slice(0, 30) + '\"';"
                                                          + " const references = [['aria-controls', '[aria-controls]', true], ['aria-labelledby', '[aria-labelledby]', true],"
                                                          + "   ['aria-describedby', '[aria-describedby]', true], ['for', 'label[for]', false]];"
                                                          + " references.forEach(([attribute, selector, tokenList]) => {"
                                                          + "   document.querySelectorAll('main ' + selector).forEach(owner => {"
                                                          + "     const value = owner.getAttribute(attribute);"
                                                          + "     (tokenList ? value.split(/\\s+/) : [value]).filter(token => token.length > 0).forEach(token => {"
                                                          + "       const count = document.querySelectorAll('[id=\"' + CSS.escape(token) + '\"]').length;"
                                                          + "       if (count !== 1) { problems.push(name(owner) + ' ' + attribute + ' \"' + token + '\" resolves to ' + count + ' elements'); }"
                                                          + "     }); }); });"
                                                          + " return problems; })()";

    private DomIdProbe()
    {
    }

    /**
     * One description of each id reference (aria-controls, aria-labelledby, aria-describedby, label for) inside the main landmark that does not resolve
     * to exactly one element of the document, empty when there is none
     */
    @SuppressWarnings("unchecked")
    static List<String> idReferenceViolationsInMain(Page page)
    {
        return (List<String>) page.evaluate(ID_REFERENCES_JS);
    }

    /**
     * The ids that occur more than once inside the main landmark of the page, empty when there is none
     */
    @SuppressWarnings("unchecked")
    static List<String> duplicateIdsInMain(Page page)
    {
        return (List<String>) page.evaluate(DUPLICATE_IDS_JS);
    }

    /**
     * As {@link #duplicateIdsInMain(Page)}, not counting the ids of elements inside an inline svg (kanban card 3e380ec8 removes this variant)
     */
    @SuppressWarnings("unchecked")
    static List<String> duplicateIdsInMainIgnoringInlineSvg(Page page)
    {
        return (List<String>) page.evaluate(DUPLICATE_IDS_NO_SVG_JS);
    }

    /**
     * One description of each aria-describedby token inside the main landmark that resolves to no element or to an element without text, empty when there
     * is none
     */
    @SuppressWarnings("unchecked")
    static List<String> describedByViolationsInMain(Page page)
    {
        return (List<String>) page.evaluate(DESCRIBED_BY_JS);
    }

    private static String duplicateIdsScript(boolean ignoreInlineSvg)
    {
        String skip = ignoreInlineSvg ? " if (e.parentElement && e.parentElement.closest('svg')) { return; }" : "";
        return "(() => { const seen = new Set(); const duplicates = new Set();" + " document.querySelectorAll('main [id]').forEach(e => {" + skip
               + " if (seen.has(e.id)) { duplicates.add(e.id); } seen.add(e.id); });" + " return Array.from(duplicates); })()";
    }
}
