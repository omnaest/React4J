package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.ComponentShowcaseUI;
import org.omnaest.react4j.MockApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Plan-372 R2-Y, acceptance criterion 3.1: after the standalone {@code Range} component was deleted, the range slider of a {@link org.omnaest.react4j.component.form.Form}
 * ({@code Form#addRange}, rendered inline by {@code Form.tsx}) still works in a real browser, and the SERVER receives the value the user chose.
 * <p>
 * The fixture is the "{@value ComponentShowcaseUI#SLIDER_CARD_TITLE}" card of {@link ComponentShowcaseUI}: a form of one slider (0 to 10, starting at 3) and one
 * button whose server side handler answers with the slider value found in the data the browser sent, as the slider's validation feedback. The text the
 * server writes is the only evidence these tests accept, never the browser's own idea of the slider value.
 * <ul>
 * <li>The slider is moved by the keyboard (arrow keys) and by the mouse (a click on the far end of the track), each a real input event of the browser.</li>
 * <li>The server's initial value for the slider is {@value ComponentShowcaseUI#SLIDER_INITIAL_VALUE}. A server that never saw the change, or that echoed a constant, would
 * answer with that value (or with another one than the slider shows), so each test compares the server's answer with the value the slider shows after the
 * user moved it, and requires that value to differ from the initial one.</li>
 * </ul>
 * Plan-372 R3-Y, defect 9cccd3a4: {@link #testTheSliderShowsTheServersInitialValueBeforeAnyInteraction()} pins that the slider shows that initial value
 * before the user touches it. It was written against the {@code react4j-core-ui} jar that still has the defect and is RED until R3-X fixes it: the range
 * branch of {@code Form.tsx} reads its value through {@code this.props.renderingSupport} instead of the {@code renderingSupport} of its own rendering
 * callback, so inside a Card the slider renders {@code value=""} and the browser shows the midpoint (5) while the server holds 3. The two round trip tests
 * read the value the slider shows before moving it and assert relative to that, so they are green with and without the defect, and they must stay so.
 * Why this fixture: a Form with a slider belongs in no template and not in the page walking skeleton (their geometry contracts), and the one provider the
 * showcase screenshot tests already rely on is {@link ComponentShowcaseUI} under the {@code showcase-screenshot-isolated} profile, which gives these tests a
 * Spring context of their own. The fixture's form sits in an inner Card on purpose: two {@code Card>Form} pairs get the same server-side context id
 * ({@code cardimpl.formimpl}) and the client used to drop the second form's initial data. That framework defect (kanban card e71534a5) is fixed (the client
 * merges the keys of a shared id; {@code Form#withContextKey} names an id; see {@code SharedContextIdIT}), and the inner Card is kept so that this fixture's ids and the
 * other showcase ITs stay as they were. That profile does not pick the provider; the default path is claimed by {@link ComponentShowcaseUI} alone (the mock provider
 * is opt-in, see {@code PageProviderProfileExclusivityTest}), and every test still starts by asserting that the slider card is on the page.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles(ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE)
public class FormRangeRoundTripIT extends ThemeBrowserSupport
{
    private static final String SETTLED_JS = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    /**
     * Plan-372 R3-Y, defect 9cccd3a4: before any interaction the slider shows the value the server holds. The value is read from the input element the
     * browser draws, not from anything the server wrote, and the server's initial value differs from the midpoint (5) the browser shows for a slider that
     * has no value, so a slider that showed nothing could not pass.
     */
    @Test
    public void testTheSliderShowsTheServersInitialValueBeforeAnyInteraction()
    {
        Locator card = this.openSliderCard();
        Locator slider = card.getByLabel(ComponentShowcaseUI.SLIDER_LABEL);

        int midpoint = (ComponentShowcaseUI.SLIDER_MIN_VALUE + ComponentShowcaseUI.SLIDER_MAX_VALUE) / 2;
        assertTrue(ComponentShowcaseUI.SLIDER_INITIAL_VALUE != midpoint, "the initial value must differ from the midpoint, or the test could not tell");
        assertEquals(Integer.toString(ComponentShowcaseUI.SLIDER_INITIAL_VALUE), slider.inputValue(), "the slider shows the server's initial value before any interaction");
    }

    @Test
    public void testTheArrowKeysMoveTheSliderAndTheServerReceivesTheNewValue()
    {
        Locator card = this.openSliderCard();
        Locator slider = card.getByLabel(ComponentShowcaseUI.SLIDER_LABEL);
        int before = Integer.parseInt(slider.inputValue());

        slider.focus();
        slider.press("ArrowRight");
        slider.press("ArrowRight");
        int moved = before + 2;
        assertEquals(Integer.toString(moved), slider.inputValue(), "two arrow key presses move the slider two steps");
        assertTrue(moved != ComponentShowcaseUI.SLIDER_INITIAL_VALUE, "the moved value must differ from the server's initial value, or the test could not tell");

        this.reportAndAssertServerValue(card, moved);
    }

    @Test
    public void testAClickOnTheFarEndOfTheTrackMovesTheSliderToItsMaximumAndTheServerReceivesIt()
    {
        Locator card = this.openSliderCard();
        Locator slider = card.getByLabel(ComponentShowcaseUI.SLIDER_LABEL);

        double width = slider.boundingBox().width;
        double height = slider.boundingBox().height;
        slider.click(new Locator.ClickOptions().setPosition(width - 1, height / 2));
        assertEquals(Integer.toString(ComponentShowcaseUI.SLIDER_MAX_VALUE), slider.inputValue(), "a click on the far end of the track moves the thumb to the maximum");
        assertTrue(ComponentShowcaseUI.SLIDER_MAX_VALUE != ComponentShowcaseUI.SLIDER_INITIAL_VALUE, "the maximum must differ from the server's initial value");

        this.reportAndAssertServerValue(card, ComponentShowcaseUI.SLIDER_MAX_VALUE);
    }

    private Locator openSliderCard()
    {
        this.page.setViewportSize(ComputedStyleProbes.VIEWPORT_WIDTH, ComputedStyleProbes.VIEWPORT_HEIGHT);
        this.page.navigate(this.baseUrl() + "/");
        Locator card = this.page.locator(".card", new Page.LocatorOptions().setHasText(ComponentShowcaseUI.SLIDER_CARD_TITLE))
                                .last();
        card.waitFor(new Locator.WaitForOptions().setTimeout(15000));
        assertEquals(1, this.page.locator(".card", new Page.LocatorOptions().setHasText(ComponentShowcaseUI.SLIDER_CARD_TITLE))
                                 .count(),
                     "exactly one card holds the slider, so the provider served is the showcase");
        card.scrollIntoViewIfNeeded();
        return card;
    }

    /**
     * Clicks the report button and waits for the round trip to settle, then requires the server's answer for exactly this value, and no answer for any other
     */
    private void reportAndAssertServerValue(Locator card, int expected)
    {
        card.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(ComponentShowcaseUI.SLIDER_BUTTON_NAME)
                                                                      .setExact(true))
            .click();
        this.page.waitForFunction(SETTLED_JS);

        Locator feedback = card.getByText(ComponentShowcaseUI.SLIDER_REPORT_PREFIX + "%d".formatted(expected), new Locator.GetByTextOptions().setExact(true));
        feedback.waitFor(new Locator.WaitForOptions().setTimeout(10000));
        assertTrue(feedback.isVisible(), "the server's answer is visible");
        assertEquals(1, card.getByText(ComponentShowcaseUI.SLIDER_REPORT_PREFIX, new Locator.GetByTextOptions().setExact(false))
                            .count(),
                     "the card shows one server answer, and it is the one for " + expected);
    }
}
