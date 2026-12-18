package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-410 L1: {@code Card#withHorizontalScroll} in a real browser, on the fixture of {@code SectionWalkingSkeletonUI} (profile {@code cardScrollFixture}): four
 * cards, each holding a 2000 pixel wide container, wider than the card. The sheet guard of the defect class "a CSS rule must have its intended computed effect on
 * every served sheet", on MODERN, TABLER and stock Bootstrap, at 1280 wide:
 * <ul>
 * <li>AC3.1, the default card body computes {@code overflow-x: auto} (it is the scroller);</li>
 * <li>a card with {@code withHorizontalScroll(false)} computes {@code overflow-x: visible} on its body, the content really is wider than the card, and the last
 * text is painted beyond the card's right edge (nothing is clipped silently);</li>
 * <li>the documented limit: a full-height card (its body scrolls vertically) computes {@code auto} for {@code overflow-x} whether or not the option is set, and the
 * values are printed so that the method's javadoc can quote them.</li>
 * </ul>
 */
abstract class CardScrollChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH        = 1280;
    static final int            PHONE_WIDTH          = 400;
    static final int            VIEWPORT_HEIGHT      = 900;

    private static final Path   SCREENSHOT_DIRECTORY = Paths.get("..", "..", "..", "docs", "layoutoptions");
    private static final String NO_MOTION_STYLE      = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                       + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS           = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final String MEASURE_BODY_JS      = """
            id => {
              const card = document.getElementById(id);
              if (!card) { return null; }
              const body = card.querySelector(':scope > .card-body');
              const style = getComputedStyle(body);
              const range = document.createRange(); range.selectNodeContents(card.querySelector('.card-inner-body'));
              const last = range.getBoundingClientRect();
              return { overflowX: style.overflowX, overflowY: style.overflowY, scrollWidth: body.scrollWidth, clientWidth: body.clientWidth,
                cardRight: card.getBoundingClientRect().right, contentRight: last.right, cardClasses: card.className }; }
            """;

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    /** The stem of the screenshot files ({@code cardscroll-modern-light}), or null for a sheet that gets none. */
    protected abstract String screenshotStem();

    @Test
    public void testTheServedSheetHoldsTheHookRuleAndTheBundleTheHookClass()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        String custom = this.page.request()
                                 .get(this.baseUrl() + "/css/custom.css")
                                 .text();
        assertTrue(custom.contains(".card.react4j-card-no-hscroll > .card-body"), "freshness: the served custom.css lacks the hook rule");
        java.util.regex.Matcher bundle = java.util.regex.Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        assertTrue(this.page.request()
                            .get(this.baseUrl() + bundle.group(1))
                            .text()
                            .contains("react4j-card-no-hscroll"),
                   "freshness: the served bundle lacks the hook class");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> measure(String locator)
    {
        Object measured = this.page.evaluate(MEASURE_BODY_JS, locator);
        assertTrue(measured != null, "the fixture holds no card with the id " + locator);
        return (Map<String, Object>) measured;
    }

    private static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }

    /**
     * AC3.1.
     */
    @Test
    public void testTheBodyOfACardThatSwitchedHorizontalScrollOffIsNotAScrollerAndTheDefaultIs()
    {
        this.openAt(DESKTOP_WIDTH);
        Map<String, Object> scrolling = this.measure(SectionWalkingSkeletonUI.SCROLL_CARD_LOCATOR);
        Map<String, Object> notScrolling = this.measure(SectionWalkingSkeletonUI.NO_SCROLL_CARD_LOCATOR);
        System.out.println("L1 card " + this.expectedThemeSheet() + "@1280: default " + scrolling + " | no scroll " + notScrolling);

        assertTrue(number(scrolling, "scrollWidth") > number(scrolling, "clientWidth"), "the content must be wider than the card, else nothing is measured: " + scrolling);
        assertEquals("auto", scrolling.get("overflowX"), "the default card body keeps its sideways scroller");
        assertTrue(number(notScrolling, "scrollWidth") > number(notScrolling, "clientWidth"), "the content must be wider than the card, else nothing is measured: " + notScrolling);
        assertEquals("visible", notScrolling.get("overflowX"), "the body of a card with withHorizontalScroll(false) is not a scroller");
        assertTrue(number(notScrolling, "contentRight") > number(notScrolling, "cardRight"),
                   "nothing is clipped silently: the content is painted beyond the card edge: " + notScrolling);
        // the control of the control: the default card clips what is beyond its edge by scrolling, so its content also lies beyond the edge, but behind the scroller
        assertTrue(number(scrolling, "contentRight") > number(scrolling, "cardRight"), "the default card's content is wider than the card: " + scrolling);
    }

    /**
     * The documented limit, measured: a full-height card scrolls its body vertically, so CSS computes the visible overflow-x to auto.
     */
    @Test
    public void testAFullHeightCardKeepsASidewaysScrollerWhetherOrNotTheOptionIsSet()
    {
        this.openAt(DESKTOP_WIDTH);
        Map<String, Object> fullHeight = this.measure(SectionWalkingSkeletonUI.FULL_HEIGHT_CARD_LOCATOR);
        Map<String, Object> fullHeightNoScroll = this.measure(SectionWalkingSkeletonUI.FULL_HEIGHT_NO_SCROLL_LOCATOR);
        System.out.println("L1 card full height " + this.expectedThemeSheet() + "@1280: full height " + fullHeight + " | full height + option " + fullHeightNoScroll);

        assertEquals("auto", fullHeight.get("overflowY"), "a full-height body scrolls vertically");
        assertEquals("auto", fullHeight.get("overflowX"));
        assertEquals("auto", fullHeightNoScroll.get("overflowY"), "a full-height body scrolls vertically");
        assertEquals("auto", fullHeightNoScroll.get("overflowX"), "the documented limit: the option cannot remove the scroller of a full-height card");
    }

    @Test
    public void testScreenshots() throws IOException
    {
        if (this.screenshotStem() == null)
        {
            return;
        }
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            Path target = SCREENSHOT_DIRECTORY.resolve(this.screenshotStem() + "-" + width + ".png")
                                              .normalize();
            Files.createDirectories(target.getParent());
            Files.write(target, this.page.screenshot(new Page.ScreenshotOptions().setFullPage(true)
                                                                                 .setAnimations(ScreenshotAnimations.DISABLED)
                                                                                 .setCaret(ScreenshotCaret.HIDE)));
            assertTrue(Files.size(target) > 3_000, "screenshot is suspiciously small: " + target);
        }
    }

    void openAt(int width)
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
}
