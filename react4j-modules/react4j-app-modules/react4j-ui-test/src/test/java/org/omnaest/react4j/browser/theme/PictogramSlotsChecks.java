package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.ComponentShowcaseUI;
import org.omnaest.react4j.test.BrowserSettleUtils;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * plan-372 K6 (kanban 710e54b2), the browser proof of the icon slots, as one check logic for each preset and colour mode (the concrete subclasses choose
 * them): the real showcase card {@value ComponentShowcaseUI#PICTOGRAM_CARD_TITLE} holds a Button with icon and text, an icon-only Button with an aria
 * label, a Dropdown whose toggle is icon-only (MORE) with an aria label, and a form button with an icon.
 * <ul>
 * <li>each slot icon is a real glyph of the Font Awesome face, and is hidden from assistive technology;</li>
 * <li>the accessible names the browser computes are exactly the application's text or label;</li>
 * <li>at 400px wide the card and the page have no horizontal overflow;</li>
 * <li>while the showcase renders, nothing is requested from a host other than the loopback one;</li>
 * <li>screenshots of the card (desktop and 400px) are saved under {@code docs/icons}.</li>
 * </ul>
 */
abstract class PictogramSlotsChecks extends ThemeBrowserSupport
{
    private static final Path         SCREENSHOT_DIRECTORY   = Paths.get("..", "..", "..", "docs", "icons");
    private static final Set<String>  LOOPBACK_HOSTS         = Set.of("localhost", "127.0.0.1", "[::1]", "::1");
    /** The four slot icons of the card: ADD, DELETE, MORE and CHECK (Font Awesome keys) */
    private static final List<String> SLOT_ICON_KEYS         = List.of("plus", "trash-alt", "ellipsis-v", "check");

    /** The slot icons that visible text follows: the text button and the form button; the other two controls are icon-only */
    private static final Set<String>  TEXT_FOLLOWS_ICON_KEYS = Set.of("plus", "check");

    private final List<String>        requestedUrls          = new CopyOnWriteArrayList<>();

    private Locator openShowcaseAndLocateCard()
    {
        this.page.onRequest(request -> this.requestedUrls.add(request.url()));
        this.openShowcaseAndLocateOpenModalButton();
        Locator card = this.page.locator(".card", new Page.LocatorOptions().setHasText(ComponentShowcaseUI.PICTOGRAM_CARD_TITLE));
        card.first()
            .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        assertEquals(1, card.count(), "exactly one card matching '" + ComponentShowcaseUI.PICTOGRAM_CARD_TITLE + "' expected, a collision with another showcase card?");
        BrowserSettleUtils.waitForIdle(this.page);
        OverlayProbes.scrollToCenter(this.page, card);
        return card;
    }

    @Test
    public void testEverySlotIconIsARealGlyphAndHiddenFromAssistiveTechnology()
    {
        Locator card = this.openShowcaseAndLocateCard();
        this.waitForTheFontAwesomeFace();

        Locator icons = card.locator("i.fas");
        assertEquals(SLOT_ICON_KEYS.size(), icons.count(), "one icon per slot expected in the card, one per button, toggle and form button");
        List<String> glyphs = new ArrayList<>();
        for (String key : SLOT_ICON_KEYS)
        {
            Locator icon = card.locator("i.fa-" + key);
            assertEquals(1, icon.count(), "exactly one <i> for fa-" + key);
            assertEquals("true", icon.getAttribute("aria-hidden"), "the slot icon fa-" + key + " is decorative and must be hidden from assistive technology");
            assertFalse(icon.getAttribute("class")
                            .isBlank());
            boolean textFollows = TEXT_FOLLOWS_ICON_KEYS.contains(key);
            assertEquals(textFollows, icon.getAttribute("class")
                                          .contains("me-2"),
                         "the Bootstrap utility me-2 spaces an icon from the text after it, and only then (an icon-only control has none): fa-" + key);
            glyphs.add(GlyphProbe.assertRealGlyph(icon, this.getClass()
                                                            .getSimpleName()
                                                        + " fa-" + key));
        }
        assertEquals(SLOT_ICON_KEYS.size(), glyphs.stream()
                                                  .distinct()
                                                  .count(),
                     "every slot icon must resolve to its own glyph: " + glyphs);
    }

    @Test
    public void testTheBrowserComputesTheAccessibleNamesTheApplicationGave()
    {
        Locator card = this.openShowcaseAndLocateCard();

        this.assertExactlyOneButtonNamed(card, ComponentShowcaseUI.PICTOGRAM_TEXT_BUTTON_NAME);
        this.assertExactlyOneButtonNamed(card, ComponentShowcaseUI.PICTOGRAM_ICON_ONLY_LABEL);
        this.assertExactlyOneButtonNamed(card, ComponentShowcaseUI.PICTOGRAM_MENU_LABEL);
        this.assertExactlyOneButtonNamed(card, ComponentShowcaseUI.PICTOGRAM_FORM_BUTTON_NAME);

        // an icon-only control has no visible text of its own: the name is the label and nothing else
        Locator iconOnly = card.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(ComponentShowcaseUI.PICTOGRAM_ICON_ONLY_LABEL)
                                                                                         .setExact(true));
        assertEquals("", iconOnly.textContent()
                                 .trim());
        assertEquals(ComponentShowcaseUI.PICTOGRAM_ICON_ONLY_LABEL, iconOnly.getAttribute("aria-label"));
        // the text buttons are named by their text, not by their icon
        Locator withText = card.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(ComponentShowcaseUI.PICTOGRAM_TEXT_BUTTON_NAME)
                                                                                         .setExact(true));
        assertEquals(ComponentShowcaseUI.PICTOGRAM_TEXT_BUTTON_NAME, withText.textContent()
                                                                             .trim());
    }

    @Test
    public void testTheGlyphOfTheIconOnlyButtonIsCentredInItsContentBox()
    {
        Locator card = this.openShowcaseAndLocateCard();
        this.waitForTheFontAwesomeFace();
        Locator button = card.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(ComponentShowcaseUI.PICTOGRAM_ICON_ONLY_LABEL)
                                                                                       .setExact(true));

        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) button.evaluate("button => { const icon = button.querySelector('i'); const b = button.getBoundingClientRect(); const g = icon.getBoundingClientRect();"
                                                                             + " const s = getComputedStyle(button); const left = b.left + parseFloat(s.borderLeftWidth) + parseFloat(s.paddingLeft);"
                                                                             + " const right = b.right - parseFloat(s.borderRightWidth) - parseFloat(s.paddingRight);"
                                                                             + " return { leftInset: g.left - left, rightInset: right - g.right, glyphWidth: g.width, iconClass: icon.className }; }");
        System.out.println(this.getClass()
                               .getSimpleName()
                           + " icon-only button glyph insets: " + measured);
        double leftInset = ((Number) measured.get("leftInset")).doubleValue();
        double rightInset = ((Number) measured.get("rightInset")).doubleValue();
        assertTrue(((Number) measured.get("glyphWidth")).doubleValue() > 4, "the glyph must have a box: " + measured);
        assertTrue(Math.abs(leftInset - rightInset) <= 1.0, "the glyph of an icon-only button sits centred in the button's content box, left inset == right inset within 1px: " + measured);
    }

    @Test
    public void testTheGlyphOfTheIconOnlyToggleIsNotSpacedFurtherFromTheCaretThanBootstrapSpacesItsOwnCaret()
    {
        Locator card = this.openShowcaseAndLocateCard();
        this.waitForTheFontAwesomeFace();
        Locator toggle = card.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(ComponentShowcaseUI.PICTOGRAM_MENU_LABEL)
                                                                                       .setExact(true));

        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) toggle.evaluate("toggle => { const icon = toggle.querySelector('i'); const g = icon.getBoundingClientRect(); const b = toggle.getBoundingClientRect();"
                                                                             + " const s = getComputedStyle(toggle); const caret = getComputedStyle(toggle, '::after');"
                                                                             + " const contentRight = b.right - parseFloat(s.borderRightWidth) - parseFloat(s.paddingRight);"
                                                                             + " const caretWidth = (caret.boxSizing === 'border-box' ? parseFloat(caret.width) : parseFloat(caret.borderLeftWidth) + parseFloat(caret.borderRightWidth) + parseFloat(caret.width) + parseFloat(caret.paddingLeft) + parseFloat(caret.paddingRight));"
                                                                             + " const caretMarginRight = parseFloat(caret.marginRight); const caretLeft = contentRight - caretMarginRight - caretWidth; const caretMargin = parseFloat(caret.marginLeft);"
                                                                             + " return { gap: caretLeft - g.right, boxSizing: caret.boxSizing, caretMargin: caretMargin, caretMarginRight: caretMarginRight, caretWidth: caretWidth, caretDisplay: caret.display, glyphWidth: g.width }; }");
        System.out.println(this.getClass()
                               .getSimpleName()
                           + " icon-only toggle, glyph to caret: " + measured);
        double gap = ((Number) measured.get("gap")).doubleValue();
        double caretMargin = ((Number) measured.get("caretMargin")).doubleValue();
        assertTrue(((Number) measured.get("glyphWidth")).doubleValue() > 4, "the glyph must have a box: " + measured);
        assertTrue(((Number) measured.get("caretWidth")).doubleValue() > 0, "the caret must have a width, or the measurement derives nothing: " + measured);
        assertTrue(gap <= caretMargin + 1.0, "the gap from the glyph to the caret must be no larger than Bootstrap's own caret margin (" + caretMargin + "px): " + measured);
    }
    @Test
    public void testTheIconOnlyDropdownToggleOpensAndShowsItsItemUnclipped()
    {
        Locator card = this.openShowcaseAndLocateCard();
        Locator toggle = card.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(ComponentShowcaseUI.PICTOGRAM_MENU_LABEL)
                                                                                       .setExact(true));
        assertEquals(1, toggle.count());
        assertEquals(1, toggle.locator("i.fa-ellipsis-v")
                              .count(),
                     "the toggle shows the MORE icon");

        toggle.click();

        Locator menu = card.locator(".dropdown-menu.show");
        OverlayProbes.assertMenuVisibleInsideViewportAndUnclipped(menu, ComponentShowcaseUI.PICTOGRAM_MENU_ITEM, ComponentShowcaseUI.PICTOGRAM_MENU_ITEM);
    }

    @Test
    public void testAtPhoneWidthNeitherThePageNorTheCardOverflowsHorizontally()
    {
        Locator card = this.openShowcaseAndLocateCard();
        this.page.setViewportSize(400, 900);
        BrowserSettleUtils.waitForIdle(this.page);
        OverlayProbes.scrollToCenter(this.page, card);

        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) card.evaluate("card => { const limit = window.innerWidth; let furthest = 0;"
                                                                           + " for (const e of card.querySelectorAll('*')) { furthest = Math.max(furthest, e.getBoundingClientRect().right); }"
                                                                           + " const scrollers = Array.from(document.querySelectorAll('*')).filter(e => e.scrollWidth > e.clientWidth + 1 && getComputedStyle(e).overflowX === 'visible'"
                                                                           + " && e.clientWidth > 0).map(e => e.tagName + '.' + e.className + ' ' + e.scrollWidth + '>' + e.clientWidth).slice(0, 5);"
                                                                           + " return { limit: limit, furthest: furthest, documentScroll: document.documentElement.scrollWidth, bodyScroll: document.body.scrollWidth,"
                                                                           + " cardScroll: card.scrollWidth, cardClient: card.clientWidth, scrollers: scrollers.join(' | ') }; }");
        System.out.println(this.getClass()
                               .getSimpleName()
                           + " measured at 400px: " + measured);
        int limit = ((Number) measured.get("limit")).intValue();
        assertTrue(((Number) measured.get("documentScroll")).intValue() <= limit, "the document must not scroll horizontally: " + measured);
        assertTrue(((Number) measured.get("bodyScroll")).intValue() <= limit, "the body must not scroll horizontally: " + measured);
        assertTrue(((Number) measured.get("cardScroll")).intValue() <= ((Number) measured.get("cardClient")).intValue(), "the card must not overflow itself: " + measured);
        assertTrue(((Number) measured.get("furthest")).doubleValue() <= limit, "nothing inside the card may reach past the viewport's right edge: " + measured);
    }

    @Test
    public void testWhileTheShowcaseRendersNothingIsRequestedFromANonLoopbackHost()
    {
        Locator card = this.openShowcaseAndLocateCard();
        this.waitForTheFontAwesomeFace();
        BrowserSettleUtils.waitForIdle(this.page);
        OverlayProbes.scrollToCenter(this.page, card);

        List<String> external = new ArrayList<>();
        int checked = 0;
        boolean fontRequested = false;
        for (String url : this.requestedUrls)
        {
            if (url.startsWith("data:") || url.startsWith("blob:") || url.startsWith("about:"))
            {
                continue;
            }
            checked++;
            String host = URI.create(url)
                             .getHost();
            if (host == null || !LOOPBACK_HOSTS.contains(host))
            {
                external.add(url);
            }
            fontRequested |= url.contains("/webfonts/fa-solid-900");
        }
        System.out.println(this.getClass()
                               .getSimpleName()
                           + " checked " + checked + " requests, " + external.size() + " to a non-loopback host");
        assertTrue(checked > 10, "the listener must have seen the page's own requests (HTML, bundle, stylesheets), saw " + checked + ": " + this.requestedUrls);
        assertTrue(fontRequested, "the Font Awesome solid face must have been requested, and from the loopback host: " + this.requestedUrls);
        assertEquals(List.of(), external, "no request may leave the machine");
    }

    @Test
    public void testScreenshotsOfTheCardAtDesktopAndPhoneWidthAreSaved() throws IOException
    {
        Locator card = this.openShowcaseAndLocateCard();
        this.waitForTheFontAwesomeFace();
        Files.createDirectories(SCREENSHOT_DIRECTORY);
        String name = this.screenshotName();

        this.page.setViewportSize(1280, 900);
        BrowserSettleUtils.waitForIdle(this.page);
        OverlayProbes.scrollToCenter(this.page, card);
        Path desktop = SCREENSHOT_DIRECTORY.resolve(name + "-desktop.png");
        card.screenshot(new Locator.ScreenshotOptions().setPath(desktop));

        this.page.setViewportSize(400, 900);
        BrowserSettleUtils.waitForIdle(this.page);
        OverlayProbes.scrollToCenter(this.page, card);
        Path phone = SCREENSHOT_DIRECTORY.resolve(name + "-400.png");
        card.screenshot(new Locator.ScreenshotOptions().setPath(phone));

        assertTrue(Files.size(desktop) > 1000 && Files.size(phone) > 1000, "both screenshots must hold an image");
        System.out.println(this.getClass()
                               .getSimpleName()
                           + " wrote " + desktop.toAbsolutePath()
                                                .normalize()
                           + " and " + phone.toAbsolutePath()
                                            .normalize());
    }

    /** The file name stem of the screenshots, naming the preset and the colour mode of the concrete subclass */
    protected abstract String screenshotName();

    private void assertExactlyOneButtonNamed(Locator card, String name)
    {
        Locator button = card.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(name)
                                                                                       .setExact(true));
        assertEquals(1, button.count(), "exactly one control with the accessible name '" + name + "' expected in the card");
    }

    private void waitForTheFontAwesomeFace()
    {
        this.page.waitForFunction("() => [...document.fonts].some(f => f.family.replace(/[\"']/g, '') === 'Font Awesome 5 Free' && f.status === 'loaded')", null,
                                  new Page.WaitForFunctionOptions().setTimeout(10000));
    }
}
