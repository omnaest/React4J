package org.omnaest.react4j.test;

import java.time.Duration;
import java.util.Map;
import java.util.function.BooleanSupplier;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.TimeoutError;

/**
 * The shared "wait until it has settled" waits of the browser tests of React4J and of the applications built on it
 * (kanban 98b80c68).
 * <p>
 * A browser test that reads geometry or state must wait on an observable settled state, never on a fixed sleep: a
 * sleep races an entrance animation or a server round trip, and how badly it loses depends on machine load. The
 * recorded defect class has three occurrences in KanbanBoardServer, the third a load-dependent red. Every wait here
 * is a condition with a deadline: it returns the moment the condition holds, however long that takes within the
 * timeout, and on timeout it throws an {@link AssertionError} that names what it was waiting for and what the page
 * looked like instead.
 * <p>
 * The class is domain free: it knows Playwright, Bootstrap's {@code .modal.show} and React4J's
 * {@code .App[data-inflight-count]} settle signal, and nothing of any application. What identifies "the modal I
 * opened" is the caller's: a settled-modal wait takes a <b>positive discriminator</b> (something only that modal
 * contains), because a wait that resolves on "some modal is shown" resolves on the previous modal while it hands
 * over to the next one.
 * <p>
 * Every method has a variant without a timeout, which uses {@link #DEFAULT_TIMEOUT}.
 */
public final class BrowserSettleUtils
{
    /**
     * The deadline of every wait that is not given its own. Generous on purpose: a wait returns as soon as its condition holds, so a long deadline
     * costs nothing on a healthy run and buys robustness on a loaded machine.
     */
    public static final Duration DEFAULT_TIMEOUT              = Duration.ofSeconds(15);

    /** The pause between two evaluations of a polled Java condition ({@link #pollUntil}); the page's own events are pumped meanwhile. */
    private static final long    POLL_STEP_MILLIS             = 50;

    /** How many consecutive animation frames a scroll offset or a position must hold still to count as stable. */
    private static final int     STABLE_FRAMES                = 5;

    private static final String  MODAL_SHOWN                  = ".modal.show";

    /**
     * No FINITE CSS animation or transition is running anywhere in the document. An animation that repeats forever (a spinner, a placeholder glow)
     * is not on its way anywhere, would never let a wait return, and is therefore ignored.
     */
    private static final String  FINITE_ANIMATIONS_SETTLED_JS = "document.getAnimations().every((a) => a.playState !== 'running' "
                                                                + "|| (a.effect !== null && a.effect.getComputedTiming().iterations === Infinity))";

    /**
     * Exactly one modal is shown; it contains the discriminator (a CSS selector, empty for none) and the text (empty for none); its fade has finished
     * (computed opacity 1); web fonts are loaded; and no finite CSS animation or transition is running anywhere in the document - which also covers
     * the fade-out of the modal that handed over to this one.
     */
    private static final String  SETTLED_MODAL_JS             = "(args) => { const shown = document.querySelectorAll('" + MODAL_SHOWN + "'); if (shown.length !== 1) return false; "
                                                                + "const modal = shown[0]; "
                                                                + "if (args.selector !== '' && modal.querySelector(args.selector) === null) return false; "
                                                                + "if (args.text !== '' && !(modal.textContent || '').includes(args.text)) return false; "
                                                                + "return getComputedStyle(modal).opacity === '1' && document.fonts.status === 'loaded' "
                                                                + "&& " + FINITE_ANIMATIONS_SETTLED_JS + "; }";

    private static final String  SETTLED_MODAL_DIAGNOSTIC_JS  = "(args) => { const shown = Array.from(document.querySelectorAll('" + MODAL_SHOWN + "')); "
                                                                + "return JSON.stringify({ shownModals: shown.length, "
                                                                + "containDiscriminatorSelector: args.selector === '' ? null : shown.map((m) => m.querySelector(args.selector) !== null), "
                                                                + "containText: args.text === '' ? null : shown.map((m) => (m.textContent || '').includes(args.text)), "
                                                                + "opacities: shown.map((m) => getComputedStyle(m).opacity), fontsStatus: document.fonts.status, "
                                                                + "runningAnimations: document.getAnimations().filter((a) => a.playState === 'running').length }); }";

    private static final String  NO_MODAL_JS                  = "() => document.querySelectorAll('" + MODAL_SHOWN + "').length === 0 "
                                                                + "&& document.querySelectorAll('.modal-backdrop').length === 0";

    private static final String  IDLE_JS                      = "() => document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final String  FRAME_BARRIER_JS             = "() => new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(() => resolve(null))))";

    private static final String  NO_RUNNING_ANIMATIONS_JS     = "() => " + FINITE_ANIMATIONS_SETTLED_JS;

    /**
     * The scroll offsets of the element as one comparable string.
     */
    private static final String  SCROLL_MEASURE_JS            = "(el) => el.scrollLeft + ',' + el.scrollTop";

    /**
     * The element's box in the viewport as one comparable string.
     */
    private static final String  POSITION_MEASURE_JS          = "(el) => { const r = el.getBoundingClientRect(); return r.left + ',' + r.top + ',' + r.width + ',' + r.height; }";

    private BrowserSettleUtils()
    {
        // static helper
    }

    // ---- modals ------------------------------------------------------------------------------------------------------------

    /**
     * Waits until the modal that contains an element matching {@code discriminatorSelector} is the ONLY shown modal and has settled: fully faded in
     * (opacity 1), fonts loaded, nothing animating. The discriminator is a CSS selector evaluated inside the modal, something only the modal you
     * opened has (a field, a button, a heading); without it the wait would resolve on whichever modal happens to be shown while one hands over to
     * the next.
     */
    public static void waitForSettledModal(Page page, String discriminatorSelector)
    {
        waitForSettledModal(page, discriminatorSelector, DEFAULT_TIMEOUT);
    }

    /** As {@link #waitForSettledModal(Page, String)}, with an explicit deadline. */
    public static void waitForSettledModal(Page page, String discriminatorSelector, Duration timeout)
    {
        requireNotBlank(discriminatorSelector, "discriminatorSelector");
        waitForSettledModal(page, discriminatorSelector, "", timeout);
    }

    /**
     * As {@link #waitForSettledModal(Page, String)}, with the discriminator being text the modal shows (a title, a heading) instead of a selector.
     */
    public static void waitForSettledModalContainingText(Page page, String discriminatorText)
    {
        waitForSettledModalContainingText(page, discriminatorText, DEFAULT_TIMEOUT);
    }

    /** As {@link #waitForSettledModalContainingText(Page, String)}, with an explicit deadline. */
    public static void waitForSettledModalContainingText(Page page, String discriminatorText, Duration timeout)
    {
        requireNotBlank(discriminatorText, "discriminatorText");
        waitForSettledModal(page, "", discriminatorText, timeout);
    }

    private static void waitForSettledModal(Page page, String selector, String text, Duration timeout)
    {
        Map<String, Object> args = Map.of("selector", selector, "text", text);
        try
        {
            page.waitForFunction(SETTLED_MODAL_JS, args, new Page.WaitForFunctionOptions().setTimeout(millis(timeout)));
        }
        catch (TimeoutError e)
        {
            throw new AssertionError("no settled modal within " + timeout + " (exactly one shown modal containing "
                                     + (selector.isEmpty() ? "the text '" + text + "'" : "an element matching '" + selector + "'")
                                     + ", opacity 1, fonts loaded, no running animation). The page looked like this: " + diagnostic(page, SETTLED_MODAL_DIAGNOSTIC_JS, args),
                                     e);
        }
    }

    /** Waits until no modal is shown and no modal backdrop is left behind (a leftover backdrop intercepts every click). */
    public static void waitForNoModalShown(Page page)
    {
        waitForNoModalShown(page, DEFAULT_TIMEOUT);
    }

    /** As {@link #waitForNoModalShown(Page)}, with an explicit deadline. */
    public static void waitForNoModalShown(Page page, Duration timeout)
    {
        waitForFunction(page, NO_MODAL_JS, null, timeout, "no shown modal and no modal backdrop");
    }

    // ---- React4J ------------------------------------------------------------------------------------------------------------

    /**
     * Waits until React4J has no server round trip in flight ({@code .App[data-inflight-count="0"]}) and the render that answered the last one has
     * been committed (two animation frames). Use it after any click, drop or submit that goes through {@code /ui/event}, instead of a sleep. It needs a
     * React4J page: on a page without the {@code .App} root it times out.
     */
    public static void waitForIdle(Page page)
    {
        waitForIdle(page, DEFAULT_TIMEOUT);
    }

    /** As {@link #waitForIdle(Page)}, with an explicit deadline. */
    public static void waitForIdle(Page page, Duration timeout)
    {
        waitForFunction(page, IDLE_JS, null, timeout, "React4J idle (.App[data-inflight-count=\"0\"])");
        page.evaluate(FRAME_BARRIER_JS);
    }

    // ---- animation, scroll, position ---------------------------------------------------------------------------------------

    /**
     * Waits until no finite CSS animation or transition is running anywhere in the document. An animation that repeats forever (a spinner, a
     * placeholder glow) is deliberately ignored: it never ends, so waiting for it would never return, and it is not a state that is on its way to
     * somewhere.
     */
    public static void waitForNoRunningAnimations(Page page)
    {
        waitForNoRunningAnimations(page, DEFAULT_TIMEOUT);
    }

    /** As {@link #waitForNoRunningAnimations(Page)}, with an explicit deadline. */
    public static void waitForNoRunningAnimations(Page page, Duration timeout)
    {
        waitForFunction(page, NO_RUNNING_ANIMATIONS_JS, null, timeout, "no running finite CSS animation or transition");
    }

    /**
     * Waits until the scroll offsets of {@code scrollHost} have not changed for five consecutive animation frames. Chromium animates
     * a synthesized scroll gesture over several frames while the dispatching Playwright call returns at once, so an immediate read can return the
     * pre-gesture value. This is a stability wait, blind to direction and magnitude: it references no target, so it cannot manufacture the outcome the
     * assertion that follows checks, and a gesture that does nothing settles at once and still fails that assertion.
     */
    public static void waitForStableScroll(Locator scrollHost)
    {
        waitForStableScroll(scrollHost, DEFAULT_TIMEOUT);
    }

    /** As {@link #waitForStableScroll(Locator)}, with an explicit deadline. */
    public static void waitForStableScroll(Locator scrollHost, Duration timeout)
    {
        waitForStable(scrollHost, SCROLL_MEASURE_JS, timeout, "scroll offsets of the scroll host to hold still for " + STABLE_FRAMES + " frames");
    }

    /**
     * Waits until the element's box in the viewport (left, top, width, height) has not changed for five consecutive animation
     * frames. Use it after {@code scrollIntoView} or a layout change when the scrolling container is not known to the caller.
     */
    public static void waitForStablePosition(Locator element)
    {
        waitForStablePosition(element, DEFAULT_TIMEOUT);
    }

    /** As {@link #waitForStablePosition(Locator)}, with an explicit deadline. */
    public static void waitForStablePosition(Locator element, Duration timeout)
    {
        waitForStable(element, POSITION_MEASURE_JS, timeout, "the element's box in the viewport to hold still for " + STABLE_FRAMES + " frames");
    }

    /**
     * Resolves {@code true} once {@code measure(el)} has returned the same string for five consecutive animation frames,
     * {@code false} when the deadline passes first.
     */
    private static String stableJs(String measureJs)
    {
        return "(el, args) => new Promise((resolve) => { const deadline = performance.now() + args.timeoutMillis; const read = () => (" + measureJs
               + ")(el); let last = read(); let stable = 0; "
               + "const tick = () => { const now = read(); "
               + "if (now === last) { if (++stable >= args.frames) { resolve(true); return; } } else { stable = 0; last = now; } "
               + "if (performance.now() > deadline) { resolve(false); return; } requestAnimationFrame(tick); }; requestAnimationFrame(tick); })";
    }

    private static void waitForStable(Locator element, String measureJs, Duration timeout, String waitingFor)
    {
        Map<String, Object> args = Map.of("frames", STABLE_FRAMES, "timeoutMillis", millis(timeout));
        Object stable = element.evaluate(stableJs(measureJs), args);
        if (!Boolean.TRUE.equals(stable))
        {
            throw new AssertionError("timed out after " + timeout + " waiting for " + waitingFor + " - it kept changing");
        }
    }

    // ---- server state and anything else -------------------------------------------------------------------------------------

    /**
     * Polls {@code condition} until it holds, for at most {@code timeout}, and throws an {@link AssertionError} naming {@code description} when it
     * does not. The condition is Java, so it can read anything - a server-side service, a repository, a captured request list. The polling pumps the
     * page's events between evaluations, so listeners registered on the page keep being delivered.
     */
    public static void awaitCondition(Page page, String description, BooleanSupplier condition)
    {
        awaitCondition(page, description, condition, DEFAULT_TIMEOUT);
    }

    /** As {@link #awaitCondition(Page, String, BooleanSupplier)}, with an explicit deadline. */
    public static void awaitCondition(Page page, String description, BooleanSupplier condition, Duration timeout)
    {
        if (!pollUntil(page, condition, timeout))
        {
            throw new AssertionError("timed out after " + timeout + " waiting for: " + description);
        }
    }

    /**
     * Polls {@code condition} until it holds or {@code timeout} passes, and reports which. Unlike {@link #awaitCondition} it never throws on timeout,
     * for a caller that wants the last reading of what it polled (to put it into its own assertion message). The condition is evaluated once more
     * after the deadline, so a condition that became true during the last pause is not missed.
     */
    public static boolean pollUntil(Page page, BooleanSupplier condition, Duration timeout)
    {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!condition.getAsBoolean())
        {
            if (System.nanoTime() >= deadline)
            {
                return condition.getAsBoolean();
            }
            page.waitForTimeout(POLL_STEP_MILLIS);
        }
        return true;
    }

    // ---- internals -----------------------------------------------------------------------------------------------------------

    private static void waitForFunction(Page page, String js, Object arg, Duration timeout, String waitingFor)
    {
        try
        {
            page.waitForFunction(js, arg, new Page.WaitForFunctionOptions().setTimeout(millis(timeout)));
        }
        catch (TimeoutError e)
        {
            throw new AssertionError("timed out after " + timeout + " waiting for: " + waitingFor, e);
        }
    }

    private static String diagnostic(Page page, String js, Object arg)
    {
        try
        {
            return String.valueOf(page.evaluate(js, arg));
        }
        catch (PlaywrightException e)
        {
            return "(the diagnostic could not be read: " + e.getMessage() + ")";
        }
    }

    private static double millis(Duration timeout)
    {
        return timeout.toMillis();
    }

    private static void requireNotBlank(String value, String name)
    {
        if (value == null || value.isBlank())
        {
            throw new IllegalArgumentException(name + " must not be blank: a settled-modal wait without a positive discriminator resolves on the previous modal");
        }
    }
}
