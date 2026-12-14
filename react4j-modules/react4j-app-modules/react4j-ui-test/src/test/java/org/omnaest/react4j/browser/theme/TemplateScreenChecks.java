package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 K7a2: what the browser checks of one served screen template have in common ({@code dashboard}, {@code settings}): opening the screen at a width and
 * waiting for it to settle, the probes for sideways scroll, clipped elements, duplicate ids and dangling references, axe, the colour modes of the stock sheet
 * (checked through {@code data-bs-theme}) and the screenshots. A subclass adds the checks of its own screen. The probes defined here have their negative
 * controls in {@link #assertProbesCanFail()}, which every subclass runs.
 * <p>
 * <b>Each IT keeps its root.</b> The served root is a cache element that the server builds again after {@code ui.cache.duration} (10 seconds by default), and
 * building it again runs the template's {@code apply}, which creates its server state anew. These checks hold server state across many seconds (a selection, a
 * saved group, a deleted account), so every IT starts with {@link #ROOT_KEPT_PROPERTY}: the precondition is explicit, not left to the timing.
 */
abstract class TemplateScreenChecks extends ThemeBrowserSupport
{
    static final String           ROOT_KEPT_PROPERTY     = "ui.cache.duration=86400";

    static final int              DESKTOP_WIDTH          = 1280;
    static final int              PHONE_WIDTH            = 400;
    static final int              VIEWPORT_HEIGHT        = 900;
    static final int              PHONE_FULL_HEIGHT      = 2600;

    protected static final String SETTLED_JS             = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final Path     AXE_SCRIPT             = Paths.get("..", "..", "react4j-core-ui", "src", "main", "react", "node_modules", "axe-core", "axe.min.js");
    private static final String   NO_MOTION_STYLE        = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                           + " caret-color: transparent !important; scroll-behavior: auto !important; }";

    private static final String   OVERFLOW_JS            = "() => ({ scrollWidth: document.documentElement.scrollWidth, clientWidth: document.documentElement.clientWidth,"
                                                           + " bodyScrollWidth: document.body.scrollWidth })";
    /** Every visible element inside main whose box leaves the viewport sideways: a clipped or overflowing element. Boxes inside an inline svg are ignored. */
    private static final String   CLIPPED_JS             = "() => { const out = []; const width = document.documentElement.clientWidth;"
                                                           + " document.querySelectorAll('main *').forEach(e => { if (e.closest('svg') || e.closest('.visually-hidden')) { return; }"
                                                           + " const r = e.getBoundingClientRect(); const s = getComputedStyle(e);"
                                                           + " if (r.width === 0 || r.height === 0 || s.visibility === 'hidden' || s.display === 'none') { return; }"
                                                           + " if (r.right > width + 1 || r.left < -1) { out.push(e.tagName.toLowerCase() + '.' + String(e.className).substring(0, 60)"
                                                           + " + ' [' + Math.round(r.left) + ',' + Math.round(r.right) + '] of ' + width); } }); return out.slice(0, 10); }";
    /** Every id of the WHOLE document (modals live in a portal outside main) that occurs more than once, ids inside an inline svg excepted. */
    private static final String   DUPLICATE_IDS_JS       = "() => { const seen = {}; const dup = [];"
                                                           + " document.querySelectorAll('[id]').forEach(e => { if (e.closest('svg')) { return; } seen[e.id] = (seen[e.id] || 0) + 1; });"
                                                           + " Object.keys(seen).forEach(id => { if (seen[id] > 1) { dup.push(id); } }); return dup; }";
    private static final String   DANGLING_REFERENCES_JS = "() => { const bad = []; ['aria-controls', 'aria-labelledby', 'aria-describedby'].forEach(attribute => {"
                                                           + " document.querySelectorAll('[' + attribute + ']').forEach(e => { (e.getAttribute(attribute) || '').split(/\\s+/).filter(t => t.length > 0)"
                                                           + ".forEach(id => { if (document.querySelectorAll('[id=\"' + id + '\"]').length !== 1) { bad.push(attribute + ' ' + id); } }); }); });"
                                                           + " document.querySelectorAll('label[for]').forEach(l => { if (document.querySelectorAll('[id=\"' + l.getAttribute('for') + '\"]').length !== 1)"
                                                           + " { bad.push('label for ' + l.getAttribute('for')); } }); return bad; }";

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    /** The directory name below {@code docs/templates}, which is the template's name */
    protected abstract String templateName();

    /**
     * The stem of the screenshot files ({@code dashboard-modern-light}), or null for a sheet that gets none
     */
    protected String screenshotStem()
    {
        return null;
    }

    /**
     * Colour modes to check besides the served one, each applied as {@code data-bs-theme} on the root element (stock Bootstrap has no colour mode of its own)
     */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    /**
     * A selector that is present once the screen is drawn
     */
    protected String readySelector()
    {
        return "h1.react4j-page-title";
    }

    // ---- freshness

    protected void assertTheServedStylesheetAndBundleAreCurrent(List<String> bundleTokens)
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet()), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : bundleTokens)
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    // ---- opening

    protected void openAt(int width, int height)
    {
        this.page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
        this.page.setViewportSize(width, height);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator(this.readySelector())
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(NO_MOTION_STYLE));
        this.page.evaluate("document.fonts.ready.then(() => true)");
    }

    protected List<String> colorModes()
    {
        List<String> modes = new ArrayList<>();
        modes.add(null);
        modes.addAll(this.extraColorModes());
        return modes;
    }

    protected void applyColorMode(String mode)
    {
        if (mode != null)
        {
            this.page.evaluate("mode => document.documentElement.setAttribute('data-bs-theme', mode)", mode);
        }
    }

    // ---- probes

    @SuppressWarnings("unchecked")
    protected Map<String, Object> measure(String script)
    {
        return (Map<String, Object>) this.page.evaluate(script);
    }

    protected List<String> overflow()
    {
        Map<String, Object> measured = this.measure(OVERFLOW_JS);
        List<String> violations = new ArrayList<>();
        if (((Number) measured.get("scrollWidth")).intValue() > ((Number) measured.get("clientWidth")).intValue()
            || ((Number) measured.get("bodyScrollWidth")).intValue() > ((Number) measured.get("clientWidth")).intValue())
        {
            violations.add("the page scrolls sideways: " + measured);
        }
        return violations;
    }

    @SuppressWarnings("unchecked")
    protected List<String> clippedElements()
    {
        return (List<String>) this.page.evaluate(CLIPPED_JS);
    }

    @SuppressWarnings("unchecked")
    protected List<String> duplicateIds()
    {
        return (List<String>) this.page.evaluate(DUPLICATE_IDS_JS);
    }

    @SuppressWarnings("unchecked")
    protected List<String> danglingReferences()
    {
        return (List<String>) this.page.evaluate(DANGLING_REFERENCES_JS);
    }

    /**
     * Ids unique, every reference resolving, nothing scrolling sideways and nothing clipped, at the current width
     */
    protected void assertCleanPage(String where)
    {
        assertEquals(List.of(), this.duplicateIds(), "duplicate ids: " + where);
        assertEquals(List.of(), this.danglingReferences(), "dangling references: " + where);
        assertEquals(List.of(), this.overflow(), "sideways scroll: " + where);
        assertEquals(List.of(), this.clippedElements(), "clipped elements: " + where);
    }

    /**
     * The negative controls of the four probes: on a page that holds a 900px wide box, a duplicated id and a reference to nothing, each reports it
     */
    protected void assertProbesCanFail()
    {
        this.page.setContent("<main><h1>probe</h1><div id='wide' style='width:900px;height:10px'>wide</div><div id='wide' aria-controls='nothing-there'>copy</div></main>");
        this.page.setViewportSize(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertFalse(this.overflow()
                        .isEmpty(),
                    "a 900px element at 400 must be reported as sideways scroll");
        assertFalse(this.clippedElements()
                        .isEmpty(),
                    "a 900px element at 400 must be reported as clipped");
        assertEquals(List.of("wide"), this.duplicateIds());
        assertEquals(List.of("aria-controls nothing-there"), this.danglingReferences());
        this.page.setContent("<main><h1>x</h1><p style='color:#ccc;background:#fff'>low contrast text here</p></main>");
        assertTrue(this.runAxeSafely()
                       .stream()
                       .anyMatch(violation -> "color-contrast".equals(violation.get("id")) && "serious".equals(violation.get("impact"))),
                   "axe must report light grey on white");
    }

    // ---- axe

    /**
     * Runs axe over the current document; a critical violation and a serious colour contrast one fail, every other finding is printed with its source
     */
    protected void collectAxe(List<String> failures, String mode, String view) throws IOException
    {
        for (Map<String, Object> violation : this.runAxe())
        {
            String impact = String.valueOf(violation.get("impact"));
            String id = String.valueOf(violation.get("id"));
            boolean blocking = "critical".equals(impact) || ("serious".equals(impact) && "color-contrast".equals(id)) || "aria-dialog-name".equals(id);
            String line = "[" + this.expectedThemeSheet() + ", mode " + mode + ", " + view + "] " + impact + " " + id + " " + violation.get("nodes");
            if (blocking)
            {
                failures.add(line);
            }
            else
            {
                System.out.println("K7a2 " + this.templateName() + " axe " + line);
            }
        }
    }

    private List<Map<String, Object>> runAxeSafely()
    {
        try
        {
            return this.runAxe();
        }
        catch (IOException e)
        {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    protected List<Map<String, Object>> runAxe() throws IOException
    {
        assertTrue(Files.exists(AXE_SCRIPT), "axe-core is read from the core-ui node_modules (built before this module): " + AXE_SCRIPT.toAbsolutePath()
                                                                                                                                       .normalize());
        this.page.evaluate(Files.readString(AXE_SCRIPT));
        Object result = this.page.evaluate("async () => { const r = await window.axe.run(document); return r.violations.map(v => ({ id: v.id, impact: v.impact,"
                                           + " nodes: v.nodes.map(n => n.target.join(' ') + ' :: ' + n.html.substring(0, 160)) })); }");
        return (List<Map<String, Object>>) result;
    }

    // ---- screenshots

    protected void persistScreenshot(String fileName) throws IOException
    {
        Path target = Paths.get("..", "..", "..", "docs", "templates", this.templateName())
                           .resolve(fileName)
                           .normalize();
        Files.createDirectories(target.getParent());
        byte[] png = this.page.screenshot(new Page.ScreenshotOptions().setAnimations(ScreenshotAnimations.DISABLED)
                                                                      .setCaret(ScreenshotCaret.HIDE));
        Files.write(target, png);
        assertTrue(Files.size(target) > 3_000, "screenshot is suspiciously small: " + target);
    }

    protected Locator byRoleName(com.microsoft.playwright.options.AriaRole role, String name)
    {
        return this.page.getByRole(role, new Page.GetByRoleOptions().setName(name)
                                                                    .setExact(true));
    }
}
