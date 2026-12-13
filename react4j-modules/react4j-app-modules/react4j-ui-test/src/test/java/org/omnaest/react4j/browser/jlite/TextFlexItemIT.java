package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.jlite.textflex.TextFlexScreen;
import org.omnaest.react4j.test.BrowserSettleUtils;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.ColorScheme;

/**
 * plan-372 R5-T in a real browser: an unstyled {@code Text} is a flex item of its own, so the gap of a {@code Stack} applies between it and its
 * neighbour, and a {@code Text} in normal flow stays where it was.
 * <ul>
 * <li>The three NodeStudioPoC shapes of {@link TextFlexScreen}: the children of the {@code .hstack} are separate elements, the gap between neighbours is
 * the 8px of {@code gap-2}.</li>
 * <li>The normal-flow card: the text runs of two Texts in a card body sit at the positions pinned in {@link #NORMAL_FLOW_PIN}, which were measured on the
 * code BEFORE the change (bare text runs).</li>
 * </ul>
 */
@Tag("browser")
public class TextFlexItemIT
{
    /**
     * text@left,top,width,height (1 decimal) of each text node inside the normal-flow card (the first card of the screen), measured before the change
     */
    static final String             NORMAL_FLOW_PIN  = "alpha@25.0,22.0,38.6,21.0 | beta@63.6,22.0,31.3,21.0";

    private static final double     GAP_PX           = 8;
    private static final double     TOLERANCE_PX     = 0.5;

    /**
     * Layout offsets, not bounding rectangles: the spinner rotates, and the bounding box of a rotated element is not its layout box.
     */
    private static final String     MEASURE_STACK_JS = "label => { const stack = document.querySelector('[aria-label=\"' + label + '\"] .hstack');"
                                                       + " const gap = getComputedStyle(stack).columnGap;"
                                                       + " const kids = Array.from(stack.childNodes).map(n => n.nodeType === 1"
                                                       + " ? { el: n.tagName, text: n.textContent, rect: { left: n.offsetLeft, width: n.offsetWidth } }"
                                                       + " : { el: '#text', text: n.textContent, rect: null });"
                                                       + " return { gap, kids }; }";

    private static final String     MEASURE_FLOW_JS  = "() => { const body = document.querySelector('[aria-label=\"" + TextFlexScreen.NORMAL_FLOW
                                                       + "\"] .card-inner-body'); const out = [];"
                                                       + " const walker = document.createTreeWalker(body, NodeFilter.SHOW_TEXT);"
                                                       + " let node; while ((node = walker.nextNode())) { const range = document.createRange();"
                                                       + " range.selectNodeContents(node); const r = range.getBoundingClientRect();"
                                                       + " out.push(node.textContent + '@' + r.left.toFixed(1) + ',' + r.top.toFixed(1) + ',' + r.width.toFixed(1)"
                                                       + " + ',' + r.height.toFixed(1)); } return out.join(' | '); }";

    private static JLiteApplication application;
    private static Playwright       playwright;
    private static Browser          browser;

    @BeforeAll
    static void start()
    {
        application = JLiteApplication.start(TextFlexScreen.class.getName());
        playwright = Playwright.create();
        browser = playwright.chromium()
                            .launch(new BrowserType.LaunchOptions().setHeadless(true));
    }

    @AfterAll
    static void stop()
    {
        browser.close();
        playwright.close();
        application.close();
    }

    private Page open(BrowserContext context)
    {
        Page page = context.newPage();
        page.navigate(application.baseUrl() + "/");
        page.waitForSelector("[aria-label=\"" + TextFlexScreen.NORMAL_FLOW + "\"] .card-inner-body");
        BrowserSettleUtils.waitForIdle(page);
        page.evaluate("document.fonts.ready.then(() => true)");
        return page;
    }

    private BrowserContext newContext()
    {
        return browser.newContext(new Browser.NewContextOptions().setViewportSize(1280, 900)
                                                                 .setDeviceScaleFactor(1)
                                                                 .setColorScheme(ColorScheme.LIGHT));
    }

    @SuppressWarnings("unchecked")
    private void assertEveryTextAndNeighbourIsItsOwnFlexItemWithTheGap(Page page, String label, List<String> expectedTexts)
    {
        java.util.Map<String, Object> measured = (java.util.Map<String, Object>) page.evaluate(MEASURE_STACK_JS, label);
        assertEquals("8px", measured.get("gap"), label + ": the stack's column gap");
        List<java.util.Map<String, Object>> kids = (List<java.util.Map<String, Object>>) measured.get("kids");
        assertEquals(expectedTexts, kids.stream()
                                        .map(kid -> kid.get("el") + ":" + kid.get("text"))
                                        .toList(),
                     label + ": every child of the stack must be an element of its own (a '#text' child merges with its neighbour into one anonymous flex item)");
        for (int i = 0; i + 1 < kids.size(); i++)
        {
            java.util.Map<String, Object> left = (java.util.Map<String, Object>) kids.get(i)
                                                                                     .get("rect");
            java.util.Map<String, Object> right = (java.util.Map<String, Object>) kids.get(i + 1)
                                                                                      .get("rect");
            double between = number(right.get("left")) - (number(left.get("left")) + number(left.get("width")));
            System.out.println("R5T " + label + " gap between child " + i + " and " + (i + 1) + " = " + between);
            assertTrue(Math.abs(between - GAP_PX) <= TOLERANCE_PX, label + ": distance between child " + i + " and " + (i + 1) + " is " + between + "px, expected 8");
        }
    }

    private static double number(Object value)
    {
        return ((Number) value).doubleValue();
    }

    @Test
    void twoTextsInAHorizontalGapTwoStackAreTwoElementsEightPixelsApart() throws Exception
    {
        try (BrowserContext context = this.newContext())
        {
            Page page = this.open(context);
            this.assertEveryTextAndNeighbourIsItsOwnFlexItemWithTheGap(page, TextFlexScreen.TWO_TEXTS, List.of("SPAN:one", "SPAN:IN2"));
        }
    }

    @Test
    void aSpinnerAndATextInACompositeInAHorizontalGapTwoStackAreEightPixelsApart()
    {
        try (BrowserContext context = this.newContext())
        {
            Page page = this.open(context);
            this.assertEveryTextAndNeighbourIsItsOwnFlexItemWithTheGap(page, TextFlexScreen.SPINNER_TEXT, List.of("DIV:", "SPAN:Loading"));
        }
    }

    @Test
    void aTextAndANestedCompositeButtonInAHorizontalGapTwoStackAreEightPixelsApart()
    {
        try (BrowserContext context = this.newContext())
        {
            Page page = this.open(context);
            this.assertEveryTextAndNeighbourIsItsOwnFlexItemWithTheGap(page, TextFlexScreen.TEXT_BUTTON, List.of("SPAN:Save as", "BUTTON:Go"));
        }
    }

    @Test
    void twoTextsInNormalFlowKeepTheirPositions()
    {
        try (BrowserContext context = this.newContext())
        {
            Page page = this.open(context);
            String measured = (String) page.evaluate(MEASURE_FLOW_JS);
            System.out.println("R5T normal flow text runs: " + measured);
            if (NORMAL_FLOW_PIN != null)
            {
                assertEquals(NORMAL_FLOW_PIN, measured);
            }
        }
    }
}
