package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.ComponentShowcaseUI;
import org.omnaest.react4j.domain.Badge;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * plan-372 R4-F, kanban 2340d202: the text of every {@link Badge.Style} must reach WCAG AA contrast (4.5:1, normal text) on its own background, as one
 * check logic for each preset and colour mode (the concrete subclasses choose them). The badge emitted {@code badge bg-<style>} with no text colour, so
 * the text stayed white and {@code LIGHT} was white on a light background.
 * <p>
 * The subject is the real showcase card {@value ComponentShowcaseUI#STATUS_LABELS_CARD_TITLE}, which holds one badge per style, rendered by the real
 * component; the measurement is the browser's own computed colours, with a translucent background composited over what lies below it. Anti-vacuity: exactly
 * one badge per style must be found, so a loop over nothing cannot pass, and each report line names the style and both colours.
 */
abstract class BadgeContrastChecks extends ThemeBrowserSupport
{
    /**
     * WCAG 2.x AA contrast for normal text, an external standard
     */
    static final double MIN_TEXT_CONTRAST = 4.5;

    @Test
    public void testEveryBadgeStyleHasReadableTextOnItsBackground()
    {
        this.openShowcaseAndLocateOpenModalButton();
        Locator badges = this.page.locator(".card", new Page.LocatorOptions().setHasText(ComponentShowcaseUI.STATUS_LABELS_CARD_TITLE))
                                  .first()
                                  .locator(".badge");
        badges.first()
              .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        assertEquals(Badge.Style.values().length, badges.count(), "one badge per style must be rendered");

        List<String> unreadable = new ArrayList<>();
        StringBuilder report = new StringBuilder(this.getClass()
                                                     .getSimpleName()
                                                 + " measured badge contrast:");
        for (int index = 0; index < badges.count(); index++)
        {
            Locator badge = badges.nth(index);
            double contrast = this.textContrast(badge);
            String line = badge.textContent() + " (" + badge.getAttribute("class") + ") text " + computedStyle(badge, "color") + " on "
                          + computedStyle(badge, "background-color") + " = " + contrast;
            report.append("\n    ")
                  .append(line);
            if (contrast < MIN_TEXT_CONTRAST)
            {
                unreadable.add(line);
            }
        }
        System.out.println(report);

        assertTrue(unreadable.isEmpty(), "badges with text below " + MIN_TEXT_CONTRAST + ":1 on their own background: " + unreadable);
    }

    private double textContrast(Locator badge)
    {
        int[] background = this.effectiveBackground(badge);
        int[] text = this.composite(BrowserColors.rgbaBytes(this.page, computedStyle(badge, "color")), background);
        double lighter = Math.max(BrowserColors.luminance(text), BrowserColors.luminance(background));
        double darker = Math.min(BrowserColors.luminance(text), BrowserColors.luminance(background));
        return (lighter + 0.05) / (darker + 0.05);
    }

    /**
     * The colour (sRGB bytes) the element is really drawn on: its own computed background composited over its ancestors', over white at the bottom
     */
    private int[] effectiveBackground(Locator element)
    {
        @SuppressWarnings("unchecked")
        List<String> layers = (List<String>) element.evaluate("(e) => { const result = []; for (let n = e; n; n = n.parentElement) { result.push(getComputedStyle(n).backgroundColor); } return result; }");
        int[] below = {255, 255, 255};
        for (int index = layers.size() - 1; index >= 0; index--)
        {
            below = this.composite(BrowserColors.rgbaBytes(this.page, layers.get(index)), below);
        }
        return below;
    }

    private int[] composite(int[] rgba, int[] below)
    {
        double alpha = rgba[3] / 255.0;
        return new int[] {(int) Math.round(rgba[0] * alpha + below[0] * (1 - alpha)), (int) Math.round(rgba[1] * alpha + below[1] * (1 - alpha)),
                (int) Math.round(rgba[2] * alpha + below[2] * (1 - alpha))};
    }
}
