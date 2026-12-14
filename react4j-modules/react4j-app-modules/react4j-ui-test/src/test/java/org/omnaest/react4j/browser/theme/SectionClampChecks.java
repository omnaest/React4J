package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.omnaest.react4j.browser.theme.SectionLayoutProbe.LevelSpec;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;

/**
 * Plan-372 K10b, the clamp and the item margins at every level, on the fixture of {@link SectionWalkingSkeletonUI} (profile
 * {@value SectionWalkingSkeletonUI#CLAMP_PROFILE}): sections nested five deep, each holding a paragraph, a table and the next level.
 * <ul>
 * <li>Depth 4 and 5 render the level 3 look (a {@code div role="group"} with a start rule and an {@code h4}) while {@code data-level} keeps the true depth;</li>
 * <li>the gap of each level is the one it declares (16, 8, 4, 4, 4 pixels) and the room below the last block is the padding and nothing more, which can only
 * hold when the K10a item-margin rules zero the trailing margin of the paragraph and the table at that level;</li>
 * <li>the margin of the paragraph and of the table that are blocks of a section is read directly, at every level: {@code 0px}.</li>
 * </ul>
 */
abstract class SectionClampChecks extends ThemeBrowserSupport
{
    private static final String NO_MOTION_STYLE = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                  + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS      = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static String levelSelector(int depth)
    {
        return "main .react4j-section[data-level=\"" + depth + "\"]";
    }

    private void open(int width)
    {
        this.page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
        this.page.setViewportSize(width, 900);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator("h1.react4j-page-title")
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(NO_MOTION_STYLE));
        this.page.evaluate("document.fonts.ready.then(() => true)");
    }

    @Test
    public void testDepthFourAndFiveDrawTheLevelThreeLookWithAnH4AndKeepTheirTrueLevel()
    {
        this.open(1280);

        assertEquals(List.of("1", "2", "3", "4", "5"), this.page.locator("main .react4j-section")
                                                                .evaluateAll("ss => ss.map(s => s.getAttribute('data-level'))"));
        assertEquals(List.of("section", "section", "div", "div", "div"), this.page.locator("main .react4j-section")
                                                                                  .evaluateAll("ss => ss.map(s => s.tagName.toLowerCase())"));
        assertEquals(List.of("h2", "h3", "h4", "h4", "h4"), this.page.locator("main .react4j-section-title")
                                                                     .evaluateAll("hs => hs.map(h => h.tagName.toLowerCase())"),
                     "the heading clamps to h4");
        for (int depth = 3; depth <= SectionWalkingSkeletonUI.CLAMP_DEPTH; depth++)
        {
            Locator group = this.page.locator(levelSelector(depth));
            assertEquals("group", group.getAttribute("role"), "depth " + depth);
            assertEquals("react4j-section border-start border-2 ps-3", group.getAttribute("class"), "depth " + depth);
            assertEquals("react4j-section-content vstack gap-1", group.locator("> .react4j-section-body > .react4j-section-content")
                                                                      .getAttribute("class"),
                         "depth " + depth);
        }
    }

    @Test
    public void testTheGapAndThePaddingOfEveryDepthHoldAndTheRoomBelowTheLastBlockIsThePaddingOnly()
    {
        for (int width : new int[] {1280, 400})
        {
            this.open(width);
            List<String> violations = new ArrayList<>();
            double card = width >= 768 ? 24 : 16;
            violations.addAll(SectionLayoutProbe.levelViolations(SectionLayoutProbe.measureLevel(this.page, levelSelector(1)), "depth1@" + width,
                                                                 new LevelSpec(16, card, card, card, card)));
            violations.addAll(SectionLayoutProbe.levelViolations(SectionLayoutProbe.measureLevel(this.page, levelSelector(2)), "depth2@" + width,
                                                                 new LevelSpec(8, 16, 16, 16, 16)));
            for (int depth = 3; depth <= SectionWalkingSkeletonUI.CLAMP_DEPTH; depth++)
            {
                violations.addAll(SectionLayoutProbe.levelViolations(SectionLayoutProbe.measureLevel(this.page, levelSelector(depth)), "depth" + depth + "@" + width,
                                                                     new LevelSpec(4, 0, 0, 0, 16)));
            }
            assertEquals(List.of(), violations);
        }
    }

    @Test
    public void testTheItemMarginRulesHoldAtEveryDepth()
    {
        this.open(1280);

        for (int depth = 1; depth <= SectionWalkingSkeletonUI.CLAMP_DEPTH; depth++)
        {
            String own = levelSelector(depth) + " > .react4j-section-body > .react4j-section-content > .react4j-section-item";
            assertEquals("0px", this.page.locator(own + " > p")
                                         .first()
                                         .evaluate("e => getComputedStyle(e).marginBottom"),
                         "paragraph at depth " + depth);
            assertEquals("0px", this.page.locator(own + " > .table-responsive > table")
                                         .first()
                                         .evaluate("e => getComputedStyle(e).marginBottom"),
                         "table at depth " + depth);
        }
    }

    @Test
    public void testAnOverlappingMarginWouldBeReportedByTheGapCheck()
    {
        this.open(1280);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-section[data-level=\"4\"] .react4j-section-item > p { margin-bottom: 1rem !important; }"));

        List<String> violations = SectionLayoutProbe.levelViolations(SectionLayoutProbe.measureLevel(this.page, levelSelector(4)), "depth4",
                                                                     new LevelSpec(4, 0, 0, 0, 16));

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("level's gap")),
                   "a margin on a block of the clamped level is reported: " + violations);
    }

    @Test
    public void testHeadingIdsAreUniqueAndEveryLabelResolvesAtEveryDepth()
    {
        this.open(1280);

        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page));
        assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page));
        assertEquals(5, this.page.locator("main .react4j-section[aria-labelledby]")
                                 .count());
    }
}
