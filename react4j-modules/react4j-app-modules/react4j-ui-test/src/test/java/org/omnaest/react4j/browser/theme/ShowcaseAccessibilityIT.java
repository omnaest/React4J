package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.MockApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/**
 * Plan-372 R3-Y, defect f2886dcc, over the component showcase: the ids of the page the showcase serves are unique inside its {@code main} landmark, and every
 * {@code aria-describedby} token of it resolves to an element that has text. The showcase holds many forms, and every {@code Form} used to write the
 * description id of its button as {@code null_description}: the same id in each form, referenced by a button's {@code aria-describedby} and carried by an
 * empty element. The login-setup template is checked by the same probes in {@code LoginSetupTemplateChecks}.
 * <p>
 * Written against the {@code react4j-core-ui} jar that still has the defect, so the two checks of the showcase are expected to be RED until the jar is
 * fixed (R3-X); the synthetic documents below show that the probes themselves report each kind of violation and pass a clean page (testing P13), so the
 * red is the page's and not the probe's.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
public class ShowcaseAccessibilityIT extends ThemeBrowserSupport
{
    private static final String SETTLED_JS = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    @Test
    public void testNoIdOccursTwiceInsideTheMainLandmarkOfTheShowcase()
    {
        this.openShowcase();

        assertEquals(List.of(), DomIdProbe.duplicateIdsInMainIgnoringInlineSvg(this.page), "no id may occur twice in the showcase page (inline svg fixtures aside)");
    }

    @Test
    public void testEveryAriaDescribedByTokenOfTheShowcaseResolvesToAnElementWithText()
    {
        this.openShowcase();

        assertEquals(List.of(), DomIdProbe.describedByViolationsInMain(this.page), "every description the showcase promises must exist and say something");
    }

    /**
     * Denominators of the two checks above: they say nothing about a page that holds no form and no description reference
     */
    @Test
    public void testTheShowcaseHoldsTheFormsAndTheDescriptionReferencesThatTheChecksAreAbout()
    {
        this.openShowcase();

        assertTrue(this.page.locator("main form")
                            .count() > 1,
                   "the showcase holds several forms, which is what makes a duplicated form id possible");
        assertTrue(this.page.locator("main [aria-describedby]")
                            .count() > 0,
                   "the showcase holds elements that reference a description");
    }

    // ---- negative and positive controls of the probes (testing P13) -----------------------------------------------------------

    @Test
    public void testTheDuplicateIdProbeReportsAnIdThatOccursTwiceInsideMainAndNothingElse()
    {
        this.page.setContent("<main><input id='a'><small id='twice'>x</small><small id='twice'>y</small><input id='b'></main><div id='a'></div>");

        assertEquals(List.of("twice"), DomIdProbe.duplicateIdsInMain(this.page));
    }

    /**
     * The one deliberate blind spot of the showcase variant (see {@link DomIdProbe}, kanban card 3e380ec8): ids of elements inside inline svg markup are
     * not counted, so a repeat there is not reported (nor is a collision of such an id with an HTML id), while an id repeated in HTML next to it still is.
     * The variant without the exclusion, which the templates use, reports the repeat inside svg as well.
     */
    @Test
    public void testTheShowcaseVariantIgnoresIdsRepeatedInsideInlineSvgButStillReportsHtmlIdsAndTheTemplateVariantReportsBoth()
    {
        this.page.setContent("<main><svg id='one'><rect id='marker'/></svg><svg id='two'><rect id='marker'/></svg><p id='html'>x</p><p id='html'>y</p>"
                             + "<svg id='three'><rect id='html2'/></svg><p id='html2'>z</p></main>");

        assertEquals(List.of("html"), DomIdProbe.duplicateIdsInMainIgnoringInlineSvg(this.page));
        assertEquals(List.of("marker", "html", "html2"), DomIdProbe.duplicateIdsInMain(this.page));
    }

    @Test
    public void testTheDuplicateIdProbePassesAMainWithUniqueIds()
    {
        this.page.setContent("<main><input id='a'><small id='b'>x</small></main>");

        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page));
    }

    @Test
    public void testTheDescribedByProbeReportsATokenWithoutAnElementAndATokenWithoutText()
    {
        this.page.setContent("<main>" + "<input id='empty-owner' aria-describedby='empty'><small id='empty'> </small>"
                             + "<input id='missing-owner' aria-describedby='nothing'>"
                             + "<input id='mixed-owner' aria-describedby='full empty'><small id='full'>help</small>" + "</main>");

        List<String> violations = DomIdProbe.describedByViolationsInMain(this.page);

        assertEquals(3, violations.size(), "" + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.startsWith("input#empty-owner") && violation.contains("\"empty\" resolves to an element without text")),
                   "" + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.startsWith("input#missing-owner") && violation.contains("\"nothing\" resolves to no element")),
                   "" + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.startsWith("input#mixed-owner") && violation.contains("\"empty\" resolves to an element without text")),
                   "" + violations);
    }

    @Test
    public void testTheDescribedByProbePassesDescriptionsThatResolveToText()
    {
        this.page.setContent("<main><input aria-describedby='full'><small id='full'>help</small><button aria-describedby='full other'>Go</button>"
                             + "<span id='other'><b>more</b></span><p aria-describedby=''>no token</p></main>");

        assertEquals(List.of(), DomIdProbe.describedByViolationsInMain(this.page));
    }

    private void openShowcase()
    {
        this.openShowcaseAndLocateOpenModalButton();
        this.page.waitForFunction(SETTLED_JS);
    }
}
