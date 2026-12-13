package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;

/**
 * Plan-372 K10a, AC4 and AC5, on the fixture of {@link SectionWalkingSkeletonUI} (profile {@value SectionWalkingSkeletonUI#FIXTURE_PROFILE}): the section
 * draws one gap between its content blocks whatever the blocks are, and an inner padding all round. Measured per kind of block (text, paragraph, form,
 * table) by {@link SectionLayoutProbe}; the same probe, pointed at the same kind of blocks in a plain {@code Composite} without a section, must report
 * every violation it exists to catch (testing P13).
 */
abstract class SectionLayoutChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH   = 1280;
    static final int            PHONE_WIDTH     = 400;
    static final int            VIEWPORT_HEIGHT = 900;

    private static final String NO_MOTION_STYLE = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                  + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS      = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    protected void openFixtureAt(int width)
    {
        this.page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
        this.page.setViewportSize(width, VIEWPORT_HEIGHT);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator("h1.react4j-page-title")
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(NO_MOTION_STYLE));
        this.page.evaluate("document.fonts.ready.then(() => true)");
    }

    private Map<String, Object> measureSectionOf(int nth, String blockSelector)
    {
        return SectionLayoutProbe.measure(this.page, ".react4j-page-content > section.react4j-section:nth-child(" + nth + ")", blockSelector);
    }

    private List<String> violations(String name, int nth, String blockSelector)
    {
        return SectionLayoutProbe.violations(this.measureSectionOf(nth, blockSelector), name);
    }

    @Test
    public void testTextBlocksAreOneGapApart()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openFixtureAt(width);
            assertEquals(List.of(), this.violations("texts@" + width, 1, ".react4j-section-item"));
        }
    }

    @Test
    public void testParagraphBlocksAreOneGapApart()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openFixtureAt(width);
            assertEquals(List.of(), this.violations("paragraphs@" + width, 2, ".react4j-section-item > p"));
        }
    }

    @Test
    public void testFormBlocksAreOneGapApart()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openFixtureAt(width);
            assertEquals(List.of(), this.violations("forms@" + width, 3, ".react4j-section-item form"));
        }
    }

    @Test
    public void testTableBlocksAreOneGapApart()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openFixtureAt(width);
            assertEquals(List.of(), this.violations("tables@" + width, 4, ".react4j-section-item table"));
        }
    }

    /**
     * The two custom rules of custom.css act on a block that IS a section item and on nothing else: a table inside a card that is a section item keeps the
     * margin it has everywhere else, and the one that is the item itself has none.
     */
    @Test
    public void testATableInsideACardKeepsItsMarginAndATableThatIsTheItemHasNone()
    {
        this.openFixtureAt(DESKTOP_WIDTH);

        // the reference is a table of the same kind that is in no section: the margin the preset gives it (Bootstrap 1rem, Tabler none)
        Object reference = this.page.evaluate("(() => { const wrapper = document.createElement('div'); wrapper.className = 'table-responsive';"
                                              + " wrapper.innerHTML = '<table class=\"table\"><tbody><tr><td>x</td></tr></tbody></table>'; document.querySelector('main').appendChild(wrapper);"
                                              + " const margin = getComputedStyle(wrapper.querySelector('table')).marginBottom; wrapper.remove(); return margin; })()");
        Object nested = this.page.evaluate("getComputedStyle(document.querySelector('.react4j-section-item > .card .table')).marginBottom");
        Object direct = this.page.evaluate("getComputedStyle(document.querySelector('.react4j-section-item > .table-responsive > .table')).marginBottom");

        assertEquals(reference, nested, "a table nested in a card keeps the margin a table has outside every section");
        assertEquals("0px", direct, "a table that is the item has none, so the section gap is the only space");
    }

    /**
     * Negative control (testing P13) for the checks above: the same probe over the same kind of blocks in a plain Composite, which renders no element,
     * must report the missing boundary, and the gap the page's own spacing leaves instead of the section's.
     */
    @Test
    public void testTheProbeReportsAGroupWithoutASectionAsUnpaddedAndUnevenlySpaced()
    {
        this.openFixtureAt(DESKTOP_WIDTH);

        List<String> violations = SectionLayoutProbe.violations(SectionLayoutProbe.measureUnbounded(this.page, SectionWalkingSkeletonUI.CONTROL_TEXTS), "control");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("no boundary element")),
                   "a group without a section has no boundary and so no inner padding: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("not the section gap")),
                   "a group without a section is spaced by the page, not by the section gap: " + violations);
    }

    /**
     * Negative control for the padding limb on a boundary that exists: the real section with its padding utilities switched off must be reported.
     */
    @Test
    public void testTheProbeReportsASectionWhosePaddingIsSwitchedOff()
    {
        this.openFixtureAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-section-body { padding: 0 !important; }"));

        List<String> violations = this.violations("texts-unpadded", 1, ".react4j-section-item");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("inner padding")),
                   "unpadded body must be reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("closer than")),
                   "text touching the boundary must be reported: " + violations);
        assertFalse(violations.isEmpty());
    }
}
