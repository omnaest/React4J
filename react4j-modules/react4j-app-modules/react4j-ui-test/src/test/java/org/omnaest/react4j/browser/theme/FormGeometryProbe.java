package org.omnaest.react4j.browser.theme;

import java.util.List;
import java.util.Map;

import com.microsoft.playwright.Locator;

/**
 * Plan-372 B1d: the one probe both the inside-a-{@code Page} checks ({@link PageWalkingSkeletonChecks}) and the outside-a-{@code Page} control
 * ({@link ShowcaseCoverageChecks}) use, so that both measure the same thing the same way. Box arithmetic on {@code getBoundingClientRect}, in CSS pixels.
 * <p>
 * It reads the Form's real markup ({@code form > fieldset > div (one per element) > [label] input.form-control | label + button.btn}): the LAST
 * {@code input.form-control} and the FIRST {@code button.btn} of the form, and the vertical gaps between consecutive element rows (the fieldset's children).
 */
final class FormGeometryProbe
{
    /**
     * Evaluated on the {@code <form>} element
     */
    private static final String       MEASURE_FORM_JS = "form => {"
                                                        + " const rem = parseFloat(getComputedStyle(document.documentElement).fontSize);"
                                                        + " const inputs = form.querySelectorAll('input.form-control'); const input = inputs[inputs.length - 1];"
                                                        + " const control = input.closest('.input-group.has-validation') || input;"
                                                        + " const button = form.querySelector('button.btn:not(.react4j-visibility-toggle)');"
                                                        + " const i = control.getBoundingClientRect(); const b = button.getBoundingClientRect();"
                                                        + " const rows = Array.from(form.querySelector('fieldset').children).map(row => row.getBoundingClientRect());"
                                                        + " const rowGaps = []; for (let k = 1; k < rows.length; k++) { rowGaps.push(rows[k].top - rows[k - 1].bottom); }"
                                                        + " return { rem: rem, inputBottom: i.bottom, buttonTop: b.top, inputLeft: i.left, buttonLeft: b.left,"
                                                        + " gap: b.top - i.bottom, offset: b.left - i.left, rightOffset: b.right - i.right, buttonWidth: b.width, inputWidth: i.width, rowGaps: rowGaps }; }";

    private final Map<String, Object> boxes;

    private FormGeometryProbe(Map<String, Object> boxes)
    {
        this.boxes = boxes;
    }

    @SuppressWarnings("unchecked")
    static FormGeometryProbe measure(Locator form)
    {
        return new FormGeometryProbe((Map<String, Object>) form.evaluate(MEASURE_FORM_JS));
    }

    /**
     * The root font size in pixels, the value of 1rem
     */
    double rem()
    {
        return this.number("rem");
    }

    /**
     * Vertical distance from the bottom of the last input to the top of the first button
     */
    double inputToButtonGap()
    {
        return this.number("gap");
    }

    /**
     * Horizontal distance from the left edge of the last input to the left edge of the first button
     */
    double buttonLeftOffset()
    {
        return this.number("offset");
    }

    /**
     * Horizontal distance from the right edge of the last input (its input group, when it has a visibility toggle) to the right edge of the first button
     * (plan-372 K4: a button row right-aligns the buttons from the medium breakpoint)
     */
    double buttonRightOffset()
    {
        return this.number("rightOffset");
    }

    /**
     * Width of the first button
     */
    double buttonWidth()
    {
        return this.number("buttonWidth");
    }

    /**
     * Width of the last input (its input group, when it has a visibility toggle)
     */
    double inputWidth()
    {
        return this.number("inputWidth");
    }

    /**
     * The vertical gaps between consecutive element rows of the form
     */
    @SuppressWarnings("unchecked")
    List<Number> rowGaps()
    {
        return (List<Number>) this.boxes.get("rowGaps");
    }

    @Override
    public String toString()
    {
        return this.boxes.toString();
    }

    private double number(String key)
    {
        return ((Number) this.boxes.get(key)).doubleValue();
    }
}
