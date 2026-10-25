package org.omnaest.react4j.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

/**
 * The predicates of {@link BrowserSettleUtils} against a real headless Chromium, driven by {@code page.setContent(...)}: no server, no application.
 * <p>
 * Each wait is tested from both sides, because a wait that cannot fail proves nothing: it must RETURN when the page reaches the settled state (including
 * a state reached only after a delay, which is what separates a wait on a condition from a sleep), and it must NOT return - it must throw within a short
 * deadline - when the page is one defining property short of settled.
 * <p>
 * Browser tests follow the workspace convention: tagged {@code browser} and excluded from the default build through the POM property
 * {@code excludedGroups}. Run them with {@code mvn -o test "-DexcludedGroups="}.
 */
@Tag("browser")
class BrowserSettleUtilsTest
{
    /** Long enough for a healthy page to settle, short enough that the tests that expect a timeout stay quick. */
    private static final Duration SHORT = Duration.ofMillis(700);

    private static Playwright     playwright;
    private static Browser        browser;

    private Page                  page;

    @BeforeAll
    static void startBrowser()
    {
        playwright = Playwright.create();
        browser = playwright.chromium()
                            .launch(new BrowserType.LaunchOptions().setHeadless(true));
    }

    @AfterAll
    static void stopBrowser()
    {
        browser.close();
        playwright.close();
    }

    @BeforeEach
    void openPage()
    {
        this.page = browser.newPage();
    }

    @AfterEach
    void closePage()
    {
        this.page.close();
    }

    // ---- waitForSettledModal ----------------------------------------------------------------------------------------------

    @Test
    void settledModal_resolvesForOneShownOpaqueModalHoldingTheDiscriminator()
    {
        this.page.setContent(modal("opacity: 1", "<button id='disc'>Save</button>"));

        BrowserSettleUtils.waitForSettledModal(this.page, "#disc", SHORT);
    }

    @Test
    void settledModal_waitsForAModalThatOnlyFinishesFadingInLater_ratherThanSleeping()
    {
        this.page.setContent(modal("opacity: 0", "<button id='disc'>Save</button>")
                             + "<script>setTimeout(() => { document.querySelector('.modal').style.opacity = '1'; }, 400);</script>");
        assertEquals("0", this.page.evaluate("() => getComputedStyle(document.querySelector('.modal.show')).opacity"), "precondition: the modal starts shown but transparent");

        BrowserSettleUtils.waitForSettledModal(this.page, "#disc", Duration.ofSeconds(5));

        assertEquals("1", this.page.evaluate("() => getComputedStyle(document.querySelector('.modal.show')).opacity"),
                     "the wait must not return on 'a modal is shown' - only once the fade has finished");
    }

    @Test
    void settledModal_doesNotResolve_whileTwoModalsAreShown()
    {
        this.page.setContent(modal("opacity: 1", "<button id='disc'>Save</button>") + modal("opacity: 1", "<span>another</span>"));

        AssertionError failure = assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForSettledModal(this.page, "#disc", SHORT));

        assertTrue(failure.getMessage()
                          .contains("\"shownModals\":2"),
                   "the failure must say how many modals were shown: " + failure.getMessage());
    }

    @Test
    void settledModal_doesNotResolve_whileTheModalIsBelowFullOpacity()
    {
        this.page.setContent(modal("opacity: 0.5", "<button id='disc'>Save</button>"));

        AssertionError failure = assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForSettledModal(this.page, "#disc", SHORT));

        assertTrue(failure.getMessage()
                          .contains("0.5"),
                   "the failure must report the opacity it saw: " + failure.getMessage());
    }

    @Test
    void settledModal_doesNotResolve_forAShownModalWithoutTheDiscriminator()
    {
        this.page.setContent(modal("opacity: 1", "<span>some other dialog</span>"));

        AssertionError failure = assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForSettledModal(this.page, "#disc", SHORT));

        assertTrue(failure.getMessage()
                          .contains("\"containDiscriminatorSelector\":[false]"),
                   "the failure must say the shown modal lacks the discriminator: " + failure.getMessage());
    }

    @Test
    void settledModal_doesNotResolve_whileAnAnimationIsStillRunning()
    {
        this.page.setContent("<style>@keyframes spin { from { transform: rotate(0deg); } to { transform: rotate(360deg); } }"
                             + " .spinner { animation: spin 60s linear; }</style><div class='spinner'>.</div>"
                             + modal("opacity: 1", "<button id='disc'>Save</button>"));

        AssertionError failure = assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForSettledModal(this.page, "#disc", SHORT));

        assertTrue(failure.getMessage()
                          .contains("\"runningAnimations\":1"),
                   "the failure must count the running animation: " + failure.getMessage());
    }

    @Test
    void settledModal_resolves_whileAnAnimationThatRepeatsForeverRunsElsewhereOnThePage()
    {
        // A page with a spinner (the showcase has one) never reaches "no animation running"; the animation that is not going anywhere must not block.
        this.page.setContent("<style>@keyframes spin { from { transform: rotate(0deg); } to { transform: rotate(360deg); } }"
                             + " .spinner { animation: spin 1s linear infinite; }</style><div class='spinner'>.</div>"
                             + modal("opacity: 1", "<button id='disc'>Save</button>"));

        BrowserSettleUtils.waitForSettledModal(this.page, "#disc", Duration.ofSeconds(5));
    }

    @Test
    void settledModal_doesNotResolveOnThePreviousModalWhileItHandsOverToTheNextOne()
    {
        // The recorded failure: a wait on "a modal is shown" resolved on the old modal, and the measurement then read the old one. The first
        // modal is replaced by the second after 500ms; waiting for the second one's discriminator must wait for the replacement.
        this.page.setContent(modal("opacity: 1", "<button id='first'>first</button>")
                             + "<script>setTimeout(() => { document.querySelector('.modal').innerHTML = \"<div class='modal-body'><button id='second'>second</button></div>\"; }, 500);</script>");

        BrowserSettleUtils.waitForSettledModal(this.page, "#second", Duration.ofSeconds(5));

        assertEquals(1L, ((Number) this.page.evaluate("() => document.querySelectorAll('#second').length")).longValue());
        assertEquals(0L, ((Number) this.page.evaluate("() => document.querySelectorAll('#first').length")).longValue(), "the old modal's content must be gone");
    }

    @Test
    void settledModalContainingText_resolvesOnTheTextAndNotWithoutIt()
    {
        this.page.setContent(modal("opacity: 1", "<h5 class='modal-title'>Demo Modal</h5>"));

        BrowserSettleUtils.waitForSettledModalContainingText(this.page, "Demo Modal", SHORT);
        assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForSettledModalContainingText(this.page, "Another Modal", SHORT));
    }

    @Test
    void settledModal_refusesABlankDiscriminator()
    {
        this.page.setContent(modal("opacity: 1", "<button id='disc'>Save</button>"));

        assertThrows(IllegalArgumentException.class, () -> BrowserSettleUtils.waitForSettledModal(this.page, " ", SHORT));
        assertThrows(IllegalArgumentException.class, () -> BrowserSettleUtils.waitForSettledModalContainingText(this.page, "", SHORT));
    }

    // ---- waitForNoModalShown ----------------------------------------------------------------------------------------------

    @Test
    void noModalShown_waitsUntilTheModalAndItsBackdropAreGone()
    {
        this.page.setContent(modal("opacity: 1", "<span>x</span>") + "<div class='modal-backdrop'></div>"
                             + "<script>setTimeout(() => { document.querySelector('.modal').classList.remove('show'); }, 300);"
                             + " setTimeout(() => { document.querySelector('.modal-backdrop').remove(); }, 600);</script>");

        assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForNoModalShown(this.page, Duration.ofMillis(100)));
        BrowserSettleUtils.waitForNoModalShown(this.page, Duration.ofSeconds(5));
        assertEquals(0L, ((Number) this.page.evaluate("() => document.querySelectorAll('.modal.show, .modal-backdrop').length")).longValue());
    }

    @Test
    void noModalShown_doesNotResolve_whileALeftOverBackdropIsStillThere()
    {
        this.page.setContent("<div class='modal' style='opacity: 0'></div><div class='modal-backdrop'></div>");

        assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForNoModalShown(this.page, SHORT));
    }

    // ---- waitForIdle --------------------------------------------------------------------------------------------------------

    @Test
    void idle_waitsForTheInFlightCountToReachZero()
    {
        this.page.setContent("<div class='App' data-inflight-count='1'>app</div>"
                             + "<script>setTimeout(() => { document.querySelector('.App').setAttribute('data-inflight-count', '0'); }, 400);</script>");
        assertEquals("1", this.page.evaluate("() => document.querySelector('.App').getAttribute('data-inflight-count')"), "precondition: a round trip is in flight");

        BrowserSettleUtils.waitForIdle(this.page, Duration.ofSeconds(5));

        assertEquals("0", this.page.evaluate("() => document.querySelector('.App').getAttribute('data-inflight-count')"),
                     "idle must not be reported while a round trip is in flight");
    }

    @Test
    void idle_doesNotResolve_whileARoundTripIsInFlight()
    {
        this.page.setContent("<div class='App' data-inflight-count='2'>app</div>");

        AssertionError failure = assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForIdle(this.page, SHORT));

        assertTrue(failure.getMessage()
                          .contains("data-inflight-count"),
                   failure.getMessage());
    }

    @Test
    void idle_doesNotResolve_onAPageWithoutTheReact4jRoot()
    {
        this.page.setContent("<div>no App root here</div>");

        assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForIdle(this.page, SHORT));
    }

    // ---- animations, scroll, position ---------------------------------------------------------------------------------------

    @Test
    void noRunningAnimations_waitsForATransitionToEnd_failsWhileALongFiniteOneRuns_andIgnoresOneThatRepeatsForever()
    {
        this.page.setContent("<style>#box { width: 10px; transition: width 400ms linear; }</style><div id='box'>x</div>"
                             + "<script>const b = document.getElementById('box'); b.offsetWidth; b.style.width = '200px';</script>");

        BrowserSettleUtils.waitForNoRunningAnimations(this.page, Duration.ofSeconds(5));
        assertEquals("200px", this.page.evaluate("() => getComputedStyle(document.getElementById('box')).width"));

        this.page.setContent("<style>@keyframes spin { to { transform: rotate(360deg); } } #s { animation: spin 60s linear; }</style><div id='s'>x</div>");
        assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForNoRunningAnimations(this.page, SHORT));

        this.page.setContent("<style>@keyframes spin { to { transform: rotate(360deg); } } #s { animation: spin 1s linear infinite; }</style><div id='s'>x</div>");
        BrowserSettleUtils.waitForNoRunningAnimations(this.page, Duration.ofSeconds(5));
    }

    @Test
    void stableScroll_returnsOnlyAfterTheScrollingHasStopped()
    {
        this.page.setContent("<div id='host' style='width:200px;height:100px;overflow:auto'><div style='height:5000px'>tall</div></div>"
                             + "<script>const host = document.getElementById('host'); const start = performance.now();"
                             + " const step = () => { host.scrollTop = Math.min(1000, (performance.now() - start) * 2); if (host.scrollTop < 1000) requestAnimationFrame(step); };"
                             + " requestAnimationFrame(step);</script>");

        BrowserSettleUtils.waitForStableScroll(this.page.locator("#host"), Duration.ofSeconds(10));

        assertEquals(1000L, ((Number) this.page.evaluate("() => document.getElementById('host').scrollTop")).longValue(),
                     "stable must mean the scroll animation has finished, not that it had not started yet");
    }

    @Test
    void stableScroll_doesNotResolve_whileTheScrollKeepsMoving()
    {
        this.page.setContent("<div id='host' style='width:200px;height:100px;overflow:auto'><div style='height:900000px'>tall</div></div>"
                             + "<script>const host = document.getElementById('host');"
                             + " const step = () => { host.scrollTop += 1; requestAnimationFrame(step); }; requestAnimationFrame(step);</script>");

        assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForStableScroll(this.page.locator("#host"), SHORT));
    }

    @Test
    void stablePosition_waitsForAMovingElementToComeToRest_andFailsWhileItKeepsMoving()
    {
        this.page.setContent("<style>#box { position: absolute; left: 0; top: 0; transition: left 500ms linear; }</style><div id='box'>x</div>"
                             + "<script>const b = document.getElementById('box'); b.offsetLeft; b.style.left = '300px';</script>");

        BrowserSettleUtils.waitForStablePosition(this.page.locator("#box"), Duration.ofSeconds(10));
        assertEquals(300L, ((Number) this.page.evaluate("() => document.getElementById('box').getBoundingClientRect().left")).longValue());

        this.page.setContent("<div id='box' style='position:absolute;top:0'>x</div>"
                             + "<script>let x = 0; const step = () => { document.getElementById('box').style.left = (x++) + 'px'; requestAnimationFrame(step); }; requestAnimationFrame(step);</script>");
        assertThrows(AssertionError.class, () -> BrowserSettleUtils.waitForStablePosition(this.page.locator("#box"), SHORT));
    }

    // ---- awaitCondition / pollUntil -----------------------------------------------------------------------------------------

    @Test
    void awaitCondition_returnsAsSoonAsTheConditionHolds_andNamesWhatItWaitedForOtherwise()
    {
        AtomicInteger reads = new AtomicInteger();

        BrowserSettleUtils.awaitCondition(this.page, "third read", () -> reads.incrementAndGet() >= 3, Duration.ofSeconds(5));

        assertEquals(3, reads.get(), "the condition must be read until it holds and not any longer");
        AssertionError failure = assertThrows(AssertionError.class,
                                              () -> BrowserSettleUtils.awaitCondition(this.page, "the card to reach column Done", () -> false, Duration.ofMillis(200)));
        assertTrue(failure.getMessage()
                          .contains("the card to reach column Done"),
                   failure.getMessage());
    }

    @Test
    void pollUntil_reportsWhetherTheConditionHeldInTime_andNeverThrows()
    {
        assertTrue(BrowserSettleUtils.pollUntil(this.page, () -> true, Duration.ZERO), "an already true condition holds even with no time at all");
        assertFalse(BrowserSettleUtils.pollUntil(this.page, () -> false, Duration.ofMillis(150)));
    }

    // ---- fixtures ---------------------------------------------------------------------------------------------------------------

    private static String modal(String style, String body)
    {
        return "<div class='modal show' style='" + style + "'><div class='modal-dialog'><div class='modal-body'>" + body + "</div></div></div>";
    }
}
