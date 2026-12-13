package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.microsoft.playwright.Page;

/**
 * Plan-372 D1: the page-layout probes the walking skeleton checks ({@link PageWalkingSkeletonChecks}) introduced and the template checks
 * ({@link LoginSetupTemplateChecks}) reuse, so both measure the same thing the same way. Box arithmetic on {@code getBoundingClientRect}, in CSS pixels,
 * never a screenshot comparison; plus the freshness check of the served assets.
 */
final class PageLayoutProbe
{
    static final double         NARROW_MAX_WIDTH       = 640.0;
    static final double         DESKTOP_MIN_FORM_INSET = 24.0;
    static final double         PHONE_MIN_FORM_INSET   = 16.0;
    static final double         CENTRE_TOLERANCE       = 1.0;

    /**
     * Switches off what limits the page: its max width (the {@code react4j-page-width-*} rules of custom.css) and its padding (the {@code px-*} and
     * {@code py-*} utilities of the markup, which Bootstrap marks {@code !important}, so this needs {@code !important} as well; it comes later in the
     * document, so it wins at equal specificity).
     */
    static final String         NEUTRALISE_PAGE_RULES  = ".react4j-page { max-width: none !important; padding: 0 !important; }";

    /**
     * Puts back what the page had before plan-372 B1d: no margin under the title, a block fieldset without a gap, and the empty label before the button laid
     * out inline again.
     */
    static final String         REVERT_SPACING_RULES   = ".react4j-page .react4j-page-title + .react4j-page-subtitle { margin-top: 0 !important; }"
                                                         + " .react4j-page .react4j-form-fieldset { display: block !important; gap: 0 !important; }"
                                                         + " .react4j-page .react4j-form-fieldset > div > label:has(+ button) { position: static !important;"
                                                         + " width: auto !important; height: auto !important; margin: 0 !important; overflow: visible !important;"
                                                         + " clip: auto !important; white-space: normal !important; }";

    /**
     * The boxes the checks read, in CSS pixels. {@code container} is the nearest ancestor of the page that clips or scrolls (the element the page is
     * centred in), its content box excluding a scrollbar.
     */
    private static final String MEASURE_JS             = "(() => {"
                                                         + " const page = document.querySelector('.react4j-page');"
                                                         + " const form = page.querySelector('form');"
                                                         + " const bodyFull = document.querySelector('.body-full');"
                                                         + " let container = page.parentElement;"
                                                         + " while (container && container !== document.documentElement && getComputedStyle(container).overflowX === 'visible' && getComputedStyle(container).overflowY === 'visible') { container = container.parentElement; }"
                                                         + " const c = container.getBoundingClientRect(); const p = page.getBoundingClientRect(); const f = form.getBoundingClientRect();"
                                                         + " const contentLeft = c.left + container.clientLeft; const contentRight = contentLeft + container.clientWidth;"
                                                         + " return { containerClass: String(container.className), insetLeft: p.left - contentLeft, insetRight: contentRight - p.right,"
                                                         + " pageWidth: p.width, formLeft: f.left, formRight: f.right, viewportWidth: window.innerWidth,"
                                                         + " bodyFullScrollWidth: bodyFull.scrollWidth, bodyFullClientWidth: bodyFull.clientWidth }; })()";

    private PageLayoutProbe()
    {
    }

    /**
     * Freshness first (testing P12): the SERVED stylesheet and the SERVED script bundle must hold the page contract. A green build can leave a stale bundle
     * that the browser tests then pass against, so every other check is meaningless until the served assets are shown to be the new ones.
     */
    static void assertServedAssetsHoldThePageContract(Page page, String baseUrl, String servedIndexHtml, String expectedThemeSheet)
    {
        assertTrue(servedIndexHtml.contains("/css/theme/" + expectedThemeSheet + "?"), "freshness: the served page must link " + expectedThemeSheet);

        String customCss = page.request()
                               .get(baseUrl + "/css/custom.css")
                               .text();
        for (String rule : List.of(".react4j-page-width-narrow {", ".react4j-page-width-default {", ".react4j-page-width-wide {",
                                   ".react4j-page .react4j-form-fieldset:not(.row)"))
        {
            assertTrue(customCss.contains(rule), "freshness: the served /css/custom.css lacks '" + rule + "', a stale react4j-core-ui jar was probably used");
        }
        // Contract revision 2 (plan-372 section 8b): the layout comes from Bootstrap utilities, so the rules the first revision kept in custom.css are gone.
        // A served sheet that still holds one of them is the stale one.
        for (String removed : List.of(".react4j-page {", ".react4j-page-header {", ".react4j-page-content {", ".react4j-page-title {", ".react4j-page-subtitle {",
                                      ".react4j-page-actions {", ".react4j-page-heading {", ".react4j-page .react4j-page-title + .react4j-page-subtitle"))
        {
            assertFalse(customCss.contains(removed), "freshness: the served /css/custom.css still holds '" + removed + "', a stale react4j-core-ui jar was probably used");
        }

        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(servedIndexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + servedIndexHtml);
        String script = page.request()
                            .get(baseUrl + bundle.group(1))
                            .text();
        for (String token : List.of("react4j-page-width-", "react4j-page-header", "react4j-page-title", "react4j-page-content", "w-100 mx-auto px-3 px-md-4 py-4",
                                    "vstack gap-4", "text-body-secondary mt-1 mb-0"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> measure(Page page)
    {
        return (Map<String, Object>) page.evaluate(MEASURE_JS);
    }

    static List<String> desktopViolations(Map<String, Object> boxes)
    {
        List<String> violations = new ArrayList<>();
        double insetLeft = number(boxes, "insetLeft");
        double insetRight = number(boxes, "insetRight");
        if (Math.abs(insetLeft - insetRight) > CENTRE_TOLERANCE)
        {
            violations.add("page centring: inset left " + insetLeft + " differs from inset right " + insetRight + " in " + boxes.get("containerClass"));
        }
        if (number(boxes, "pageWidth") > NARROW_MAX_WIDTH)
        {
            violations.add("page width " + number(boxes, "pageWidth") + " is above " + NARROW_MAX_WIDTH);
        }
        if (number(boxes, "formLeft") < DESKTOP_MIN_FORM_INSET)
        {
            violations.add("form left edge " + number(boxes, "formLeft") + " is closer than " + DESKTOP_MIN_FORM_INSET + " to the window edge");
        }
        return violations;
    }

    static List<String> phoneViolations(Map<String, Object> boxes)
    {
        List<String> violations = new ArrayList<>();
        if (number(boxes, "formLeft") < PHONE_MIN_FORM_INSET)
        {
            violations.add("form left edge " + number(boxes, "formLeft") + " is closer than " + PHONE_MIN_FORM_INSET + " to the window edge");
        }
        double rightDistance = number(boxes, "viewportWidth") - number(boxes, "formRight");
        if (rightDistance < PHONE_MIN_FORM_INSET)
        {
            violations.add("form right edge is " + rightDistance + " from the window edge, closer than " + PHONE_MIN_FORM_INSET);
        }
        if (number(boxes, "bodyFullScrollWidth") > number(boxes, "bodyFullClientWidth"))
        {
            violations.add("body-full scrolls sideways: scrollWidth " + number(boxes, "bodyFullScrollWidth") + " > clientWidth "
                           + number(boxes, "bodyFullClientWidth"));
        }
        return violations;
    }

    static double number(Map<String, Object> boxes, String key)
    {
        return ((Number) boxes.get(key)).doubleValue();
    }
}
