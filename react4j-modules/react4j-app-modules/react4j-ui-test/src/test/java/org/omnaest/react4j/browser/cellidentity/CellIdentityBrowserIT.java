package org.omnaest.react4j.browser.cellidentity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.data.annotations.EnableReactUIInMemoryRepository;
import org.omnaest.react4j.security.WebSecurityConfiguration;
import org.omnaest.react4j.service.ReactUIService;
import org.omnaest.react4j.test.BrowserSettleUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

/**
 * Plan-422 (S1 and S2) in real Chromium against the served react4j-core-ui bundle.
 * <p>
 * <b>S1, cell identity.</b> A row of a first card and a second card holding a tall scrollable area of its own. The area is scrolled to 1500 px and tagged with
 * a JavaScript property; one control removes the first cell (one {@code POST /ui/event}, no reload) and the area must be the SAME element at the SAME scroll
 * position with its content, and again after the first cell is added back. The CONTROL row is built identically but without {@code withIdentity}: there the
 * browser must show the remount (scrollTop 0, tag gone), which is what shows that this test can see the defect.
 * <p>
 * <b>S2, hidden at every width.</b> The hidden cell computes {@code display: none} at one width per Bootstrap breakpoint band, its content is still in the
 * DOM and a typed value in its input survives hide and show. Controls: a cell that is removed instead of hidden loses the tagged element, and a cell with
 * hiddenBelow(SM) + hiddenFrom(XL) IS displayed at 800 px, so the probe can tell shown from hidden.
 * <p>
 * Excluded from {@code mvn test} by the {@code browser} tag; run it with {@code mvn verify "-DexcludedGroups=" "-Dit.test=CellIdentityBrowserIT"}.
 */
@Tag("browser")
@SpringBootTest(classes = CellIdentityBrowserIT.TestApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
public class CellIdentityBrowserIT
{
    private static final double TIMEOUT_MILLIS  = 15000;
    private static final int    SCROLL_TARGET   = 1500;
    private static final String HEADED_PROPERTY = "react4j.browser.headed";

    @LocalServerPort
    private int                 port;

    @Autowired
    private ReactUIService      reactUIService;

    private Playwright          playwright;
    private Browser             browser;
    private Page                page;
    private final AtomicInteger eventPosts      = new AtomicInteger();

    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIInMemoryRepository
    @Import(WebSecurityConfiguration.class)
    public static class TestApplication
    {
    }

    @BeforeEach
    public void openBrowserAndRegisterPage()
    {
        CellIdentityFixture fixture = new CellIdentityFixture();
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(fixture::create));
        this.playwright = Playwright.create();
        this.browser = this.playwright.chromium()
                                      .launch(new BrowserType.LaunchOptions().setHeadless(!Boolean.getBoolean(HEADED_PROPERTY)));
        System.out.println("CELL-IDENTITY-MODE headed=" + Boolean.getBoolean(HEADED_PROPERTY));
        this.page = this.browser.newPage();
        this.page.setViewportSize(1280, 900);
        this.page.onRequest(request ->
        {
            if ("POST".equals(request.method()) && request.url()
                                                          .contains("/ui/event"))
            {
                this.eventPosts.incrementAndGet();
            }
        });
        this.page.navigate("http://localhost:" + this.port + "/");
        this.page.waitForSelector("#second-identified .scrollbar-container", new Page.WaitForSelectorOptions().setTimeout(TIMEOUT_MILLIS));
        // a JS property on window is lost by any reload, which the test must not see
        this.page.evaluate("window.__noReload = 'same document'");
    }

    @AfterEach
    public void closeBrowser()
    {
        if (this.browser != null)
        {
            this.browser.close();
        }
        if (this.playwright != null)
        {
            this.playwright.close();
        }
    }

    /** AC1.4: the identified row keeps the scroller (same element, same scroll, same content) across removing and re-adding the first cell. */
    @Test
    public void testAnIdentifiedCellKeepsItsScrollerWhenTheCellInFrontOfItIsRemovedAndAddedBack()
    {
        Locator scroller = this.scroller("identified");
        this.scrollAndTag(scroller, "scroller-identified");
        assertEquals(1, this.page.locator("#first-identified")
                                 .count());

        int postsBefore = this.eventPosts.get();
        this.press("Remove first identified");
        assertEquals(postsBefore + 1, this.eventPosts.get(), "one POST /ui/event for the removal");
        assertEquals(0, this.page.locator("#first-identified")
                                 .count(),
                     "the first cell is gone");
        this.assertScrollerKept(scroller, "scroller-identified", "identified");

        this.press("Add first identified");
        assertEquals(postsBefore + 2, this.eventPosts.get(), "one more POST /ui/event for adding it back");
        assertEquals(1, this.page.locator("#first-identified")
                                 .count(),
                     "the first cell is back");
        this.assertScrollerKept(scroller, "scroller-identified", "identified");
        assertEquals("same document", this.page.evaluate("window.__noReload"), "the page was not reloaded");
    }

    /** AC1.4, the control: without identities the same removal remounts the second card (the defect), which is what shows that the test can see it. */
    @Test
    public void testWithoutIdentitiesTheSameRemovalRemountsTheScroller()
    {
        Locator scroller = this.scroller("control");
        this.scrollAndTag(scroller, "scroller-control");

        int postsBefore = this.eventPosts.get();
        this.press("Remove first control");
        assertEquals(postsBefore + 1, this.eventPosts.get(), "one POST /ui/event for the removal");
        assertEquals(0, this.page.locator("#first-control")
                                 .count(),
                     "the first cell is gone");

        System.out.println("CELL-IDENTITY-MEASURE control after removal tag=" + this.scroller("control").evaluate("element => String(element.__tag)") + " scrollTop="
                           + this.scroller("control").evaluate("element => element.scrollTop"));
        assertEquals("missing", this.page.locator("#second-control .scrollbar-container")
                                         .evaluate("element => element.__tag === 'scroller-control' ? 'kept' : 'missing'"),
                     "the scroller element of the second card was replaced: a positional match re-uses the first cell's slot for it");
        assertEquals(0.0, ((Number) this.scroller("control")
                                        .evaluate("element => element.scrollTop")).doubleValue(),
                     1.0, "and the scroll position is lost");
        assertEquals("same document", this.page.evaluate("window.__noReload"), "the page was not reloaded");
    }

    /** The served bundle is the one built from this tree: it holds the position key that only the plan-422 Row.tsx writes. */
    @Test
    public void testTheServedBundleIsTheFreshOneThatCarriesTheCellKey()
    {
        String indexHtml = this.page.request()
                                    .get("http://localhost:" + this.port + "/")
                                    .text();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("/static/js/(main\\.[0-9a-f]+\\.js)")
                                                                 .matcher(indexHtml);
        assertTrue(matcher.find(), "the index references a main bundle: " + indexHtml);
        String bundle = this.page.request()
                                 .get("http://localhost:" + this.port + "/static/js/" + matcher.group(1))
                                 .text();
        assertTrue(bundle.contains("\"pos:\""), "the served bundle must contain the cell key literal of the plan-422 Row.tsx (a stale bundle does not)");
        assertTrue(bundle.contains("\"id:\""), "and the identity key literal");
    }

    /** AC2.3: hidden is display none at one width per breakpoint band, the content stays in the DOM, and client state survives hide and show. */
    @Test
    public void testAHiddenCellIsNotDisplayedAtAnyWidthKeepsItsContentAndItsTypedValue()
    {
        Locator cell = this.page.locator("#cell-hidden");
        Locator input = cell.locator("input");
        input.fill("typed before hiding");
        input.evaluate("element => { element.__tag = 'input-hidden'; }");

        this.press("Hide hidden");
        for (int width : new int[] {400, 800, 1100, 1300, 1500})
        {
            this.page.setViewportSize(width, 900);
            assertEquals("none", this.displayOfCellWrapper("#cell-hidden"), "the hidden cell is display none at " + width + " px");
            assertEquals(1, this.page.locator("#cell-hidden input")
                                     .count(),
                         "its content is still in the DOM at " + width + " px");
        }
        this.page.setViewportSize(1280, 900);

        this.press("Show hidden");
        assertNotEquals("none", this.displayOfCellWrapper("#cell-hidden"), "the cell is displayed again");
        assertEquals("input-hidden", input.evaluate("element => element.__tag"), "the very input element is still there");
        assertEquals("typed before hiding", input.inputValue(), "and its typed value");
    }

    /** AC2.3, the controls: a cell that is REMOVED instead of hidden loses its element, and a hiddenBelow+hiddenFrom window is displayed in between. */
    @Test
    public void testControlsShowThatTheProbesCanSeeALostElementAndADisplayedCell()
    {
        Locator input = this.page.locator("#cell-removed input");
        input.evaluate("element => { element.__tag = 'input-removed'; }");
        this.press("Remove removed");
        assertEquals(0, this.page.locator("#cell-removed")
                                 .count(),
                     "the removed cell is out of the DOM");
        this.press("Show removed");
        assertEquals("missing", this.page.locator("#cell-removed input")
                                         .evaluate("element => element.__tag === 'input-removed' ? 'kept' : 'missing'"),
                     "removal throws the element away: this is what hiding avoids");

        this.page.setViewportSize(400, 900);
        assertEquals("none", this.displayOfCellWrapper("#cell-window"), "hiddenBelow(SM): hidden at 400");
        this.page.setViewportSize(800, 900);
        assertNotEquals("none", this.displayOfCellWrapper("#cell-window"), "hiddenBelow(SM) + hiddenFrom(XL) is displayed at 800: the probe sees a shown cell");
        this.page.setViewportSize(1500, 900);
        assertEquals("none", this.displayOfCellWrapper("#cell-window"), "hiddenFrom(XL): hidden at 1500");
    }

    private Locator scroller(String kind)
    {
        return this.page.locator("#second-" + kind + " .scrollbar-container");
    }

    private void scrollAndTag(Locator scroller, String tag)
    {
        scroller.evaluate("element => { element.scrollTop = " + SCROLL_TARGET + "; element.__tag = '" + tag + "'; }");
        BrowserSettleUtils.waitForStableScroll(scroller);
        double scrollTop = ((Number) scroller.evaluate("element => element.scrollTop")).doubleValue();
        System.out.println("CELL-IDENTITY-MEASURE " + tag + " scrollTop after scrolling = " + scrollTop);
        assertEquals(SCROLL_TARGET, scrollTop, 1.0, "the scroller can be scrolled to " + SCROLL_TARGET + " px (content tall enough, scroll area of its own)");
    }

    private void assertScrollerKept(Locator scroller, String tag, String kind)
    {
        System.out.println("CELL-IDENTITY-MEASURE " + tag + " " + kind + " tag=" + scroller.evaluate("element => String(element.__tag)") + " scrollTop="
                           + scroller.evaluate("element => element.scrollTop"));
        assertEquals("kept", scroller.evaluate("element => element.__tag === '" + tag + "' ? 'kept' : 'missing'"), "the very same scroller element");
        assertEquals(SCROLL_TARGET, ((Number) scroller.evaluate("element => element.scrollTop")).doubleValue(), 1.0, "at the same scroll position");
        assertTrue(scroller.textContent()
                           .contains(CellIdentityFixture.MARKER_PREFIX + kind),
                   "and still holding the second card's content");
    }

    private void press(String buttonName)
    {
        this.page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON, new Page.GetByRoleOptions().setName(buttonName)
                                                                                                         .setExact(true))
                 .click();
        BrowserSettleUtils.waitForIdle(this.page, Duration.ofSeconds(15));
    }

    private String displayOfCellWrapper(String contentSelector)
    {
        return (String) this.page.locator(contentSelector)
                                 .evaluate("element => getComputedStyle(element.closest('.column')).display");
    }
}
