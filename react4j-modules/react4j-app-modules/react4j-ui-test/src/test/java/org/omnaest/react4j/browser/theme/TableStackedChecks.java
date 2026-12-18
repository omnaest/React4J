package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.ReducedMotion;

/**
 * Plan-372 K3d (kanban 08948b4b), the browser guard of {@code Table.withStackedBelow(MD)}: below the breakpoint the pumps table is stacked records that keep every
 * field, at and above it the table is as it always was, in a real browser, on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through the
 * attribute {@code data-bs-theme}, see {@link #extraColorModes()}). The fixture is {@value SectionWalkingSkeletonUI#TABLE_PROFILE}.
 * <ul>
 * <li>at 400 every field of every row is visible, every column title is present once per record and in column order, and neither the page, the body, {@code main} nor the
 * Section scrolls sideways ({@code scrollWidth <= clientWidth});</li>
 * <li>at 1280 the pumps are a table with a header row and no records;</li>
 * <li>resizing from 1280 to 400 and back switches the form, an open menu closes cleanly and the focus is not trapped;</li>
 * <li>ids are unique and every id reference resolves in both forms (with a menu open);</li>
 * <li>the row menu of a record opens beside its toggle, unclipped, and the toggle sits at the record's top right;</li>
 * <li>a click on the link of a record selects it; the selected record is set in a weight of at least 600 and is tinted;</li>
 * <li>axe-core at 400 with a menu open: no {@code aria-allowed-attr}, nothing critical, every serious finding printed with its source.</li>
 * </ul>
 * Every limb has a negative control in this class (testing P13): the same probe, run on a page made to violate the property, must report it.
 */
abstract class TableStackedChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH   = 1280;
    static final int            PHONE_WIDTH     = 400;
    static final int            VIEWPORT_HEIGHT = 900;
    static final List<String>   TITLES          = List.of("Pump", "Location", "Status", "Flow", "Pressure", "Last service");
    /** The titles a record shows: the first column is the record's title line (its cell), so its column title is not drawn a second time. */
    static final List<String>   FIELD_TITLES    = TITLES.subList(1, TITLES.size());

    private static final Path   AXE_SCRIPT      = Paths.get("..", "..", "react4j-core-ui", "src", "main", "react", "node_modules", "axe-core", "axe.min.js");
    private static final String NO_MOTION_STYLE = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                  + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS      = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";
    private static final String RECORDS         = "main [role=list] > [role=listitem]";
    private static final String PUMPS_TABLE     = "main table.table-sm";

    private static final String COLOR_JS        = " const ctx = document.createElement('canvas').getContext('2d', { willReadFrequently: true });"
                                                  + " const rgba = c => { ctx.clearRect(0, 0, 1, 1); ctx.fillStyle = '#000'; ctx.fillStyle = c; ctx.fillRect(0, 0, 1, 1);"
                                                  + "   const d = ctx.getImageData(0, 0, 1, 1).data; return [d[0], d[1], d[2], d[3] / 255]; };"
                                                  + " const effective = el => { const layers = []; for (let e = el; e; e = e.parentElement) { const c = rgba(getComputedStyle(e).backgroundColor);"
                                                  + "   if (c[3] > 0) { layers.push(c); if (c[3] >= 0.999) { break; } } }"
                                                  + "   let base = [255, 255, 255]; layers.reverse().forEach(c => { base = base.map((v, i) => v * (1 - c[3]) + c[i] * c[3]); }); return base.map(Math.round); };";

    /** What each record looks like: its titles, the visibility of every field and the room it takes. */
    private static final String RECORDS_JS      = "(width) => { const out = []; const view = document.documentElement.clientWidth;"
                                                  + " document.querySelectorAll('main [role=list] > [role=listitem]').forEach(record => {"
                                                  + "   const dts = Array.from(record.querySelectorAll('dl dt')); const dds = Array.from(record.querySelectorAll('dl dd'));"
                                                  + "   const box = el => { const b = el.getBoundingClientRect(); const cs = getComputedStyle(el);"
                                                  + "     return { w: b.width, h: b.height, l: b.left, r: b.right, shown: b.width > 0 && b.height > 0 && cs.visibility !== 'hidden' && cs.display !== 'none' }; };"
                                                  + "   const title = record.querySelector('.react4j-table-record-title');"
                                                  + "   out.push({ titles: dts.map(e => e.textContent.trim()), values: dds.map(e => e.textContent.trim()), title: title ? title.textContent.trim() : null,"
                                                  + "     titleLine: title ? box(title) : null,"
                                                  + "     titleBoxes: dts.map(box), valueBoxes: dds.map(box), view: view }); });"
                                                  + " return out; }";

    private static final String OVERFLOW_JS     = "(sectionSelector) => { const sel = ['html', 'body', 'main', sectionSelector]; const out = {};"
                                                  + " sel.forEach(s => { const e = document.querySelector(s); out[s] = e ? [e.scrollWidth, e.clientWidth] : null; }); return out; }";

    private static final String WEIGHT_JS       = "(n) => { const r = document.querySelectorAll('main [role=list] > [role=listitem]')[n]; const dd = r.querySelector('dl dd');" + COLOR_JS
                                                  + " return { weight: parseInt(getComputedStyle(dd).fontWeight, 10), bg: effective(r), current: r.getAttribute('aria-current') }; }";

    protected abstract String expectedThemeSheet();

    /** Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element. */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    // ---- freshness

    @Test
    public void testTheServedBundleHoldsTheStackedRecords()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-table-record", "--bs-breakpoint-", "bg-body-tertiary"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    // ---- 400: every field, every title, no overflow

    @Test
    public void testAtPhoneWidthEveryFieldOfEveryRowIsVisibleEveryTitleIsPresentPerRecordAndNothingScrollsSideways()
    {
        this.checkEverywhere(PHONE_WIDTH, this::fieldViolations);
    }

    @Test
    public void testTheFieldProbeReportsARecordWithoutAFieldAndAPageThatScrollsSideways()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), this.fieldViolations(), "the controls start from a page that is fine");

        this.page.evaluate("() => { const dd = document.querySelectorAll('main [role=list] > [role=listitem]')[2].querySelectorAll('dl dd')[3]; dd.style.display = 'none'; }");
        assertTrue(this.fieldViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("not visible")),
                   "a hidden field is reported");

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { const dt = document.querySelectorAll('main [role=list] > [role=listitem]')[1].querySelectorAll('dl dt')[0]; dt.remove(); }");
        assertTrue(this.fieldViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("titles")),
                   "a missing column title is reported");

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] { min-width: 900px !important; }"));
        assertTrue(this.fieldViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("scrolls sideways") || violation.contains("outside the viewport")),
                   "a list wider than the phone is reported: " + this.fieldViolations());
    }

    // ---- the shape of a record (plan-372 section 39, K9 fix round 1)

    /**
     * Per record: the title line and the list, with each field's label and value (boxes, font size and colour)
     */
    private static final String SHAPE_JS   = """
            () => {
              const box = e => { const r = e.getBoundingClientRect(); return { l: r.left, t: r.top, r: r.right, b: r.bottom, w: r.width, h: r.height }; };
              return Array.from(document.querySelectorAll('main [role=list] > [role=listitem]')).map(record => {
                const title = record.querySelector('.react4j-table-record-title');
                const fields = Array.from(record.querySelectorAll('dl > .col')).map(f => {
                  const dt = f.querySelector('dt'); const dd = f.querySelector('dd'); const cdt = getComputedStyle(dt); const cdd = getComputedStyle(dd);
                  return { field: box(f), dt: box(dt), dd: box(dd), dtSize: parseFloat(cdt.fontSize), ddSize: parseFloat(cdd.fontSize), dtColor: cdt.color, ddColor: cdd.color }; });
                return { record: box(record), title: title ? box(title) : null, fields: fields, direct: record.querySelectorAll('dl > dt, dl > dd').length }; }); }
            """;

    /**
     * The height of every record now, in the OLD shape (a one-column list of title and value pairs, rebuilt in the page from the markup the framework drew before this
     * change) under the same sheets, and in the old shape with the 44px floor switched off, which is what the framework looked like before the change.
     */
    private static final String HEIGHTS_JS = """
            (arg) => {
              const titles = arg.titles;
              const list = document.querySelector('main [role=list]'); const records = Array.from(list.children);
              if (arg.longValue) { records.forEach(r => r.querySelectorAll('dl dd').forEach(dd => { dd.textContent = arg.longValue; })); }
              const style = document.createElement('style'); style.textContent = '.react4j-floor-off .btn, .react4j-floor-off .react4j-inline-link { min-height: 0 !important; }';
              document.head.appendChild(style);
              const build = (record, floorOff) => {
                const old = document.createElement('div');
                old.className = 'react4j-table-record border-bottom py-2 d-flex align-items-start gap-2' + (record.classList.contains('fw-semibold') ? ' fw-semibold' : '');
                old.setAttribute('role', 'listitem');
                const dl = document.createElement('dl'); dl.className = 'row gx-2 mb-0 flex-grow-1';
                const pair = (title, content) => {
                  const dt = document.createElement('dt'); dt.className = 'col-5 text-body-secondary fw-normal'; dt.textContent = title;
                  const dd = document.createElement('dd'); dd.className = 'col-7 mb-1 text-break'; Array.from(content.childNodes).forEach(n => dd.appendChild(n.cloneNode(true)));
                  dl.appendChild(dt); dl.appendChild(dd); };
                pair(titles[0], record.querySelector('.react4j-table-record-title'));
                Array.from(record.querySelectorAll('dl > .col')).forEach(f => pair(f.querySelector('dt').textContent, f.querySelector('dd')));
                old.appendChild(dl);
                const menu = record.querySelector('.react4j-table-record-head > .flex-shrink-0');
                if (menu) { const holder = document.createElement('div'); holder.className = 'flex-shrink-0'; Array.from(menu.childNodes).forEach(n => holder.appendChild(n.cloneNode(true))); old.appendChild(holder); }
                return old; };
              const measure = floorOff => {
                const host = document.createElement('div'); host.setAttribute('role', 'presentation'); if (floorOff) { host.className = 'react4j-floor-off'; }
                list.parentElement.insertBefore(host, list.nextSibling);
                records.forEach(record => host.appendChild(build(record, floorOff)));
                const heights = Array.from(host.children).map(c => c.getBoundingClientRect().height); host.remove(); return heights; };
              const out = { now: records.map(r => r.getBoundingClientRect().height), oldWithFloor: measure(false), oldFloorOff: measure(true) };
              style.remove(); return out; }
            """;

    @Test
    public void testAtPhoneWidthEachRecordShowsItsTitleLineFirstThenTheFieldsInTwoColumnsWithASmallMutedLabelAboveEachValue()
    {
        this.checkEverywhere(PHONE_WIDTH, this::shapeViolations);
    }

    /**
     * Negative controls: the probe reports the old one-column pairs (no title line, labels beside the values), a title line that is not first and a record whose
     * fields were stacked in one column.
     */
    @Test
    public void testTheShapeProbeReportsAOneColumnListALabelBesideItsValueAndATitleThatIsNotFirst()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), this.shapeViolations(), "the controls start from a page that is fine");

        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] dl.row > .col { flex: 0 0 100% !important; max-width: 100% !important; width: 100% !important; }"));
        assertTrue(this.shapeViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("column")),
                   "fields in one column are reported: " + this.shapeViolations());

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] .react4j-table-record-head { order: 2 !important; }"
                                                                       + " main [role=list] .react4j-table-record { display: flex !important; flex-direction: column !important; }"));
        assertTrue(this.shapeViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("title line")),
                   "a title line below the fields is reported: " + this.shapeViolations());

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] dl.row dt { display: inline-block !important; width: 40% !important; }"
                                                                       + " main [role=list] dl.row dd { display: inline-block !important; width: 55% !important; }"));
        assertTrue(this.shapeViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("above")),
                   "a label beside its value is reported: " + this.shapeViolations());
    }

    /**
     * The point of the change: a record is not taller than the old shape was, and is clearly shorter once the values need room. Compared under the same sheets (so the
     * 44px floor weighs on both) and against the old shape without the floor, which is what the framework drew before. Two data sets: the pumps of the fixture (short
     * values, one line each in the old shape too) and the same records with values of about 40 characters, which wrap in the old shape's narrow value column and
     * are the situation of a real list on a phone.
     */
    @Test
    public void testARecordIsNotTallerThanTheOldShapeWasAndClearlyShorterWhenTheValuesWrap()
    {
        List<String> violations = new ArrayList<>();
        for (String mode : this.colorModes())
        {
            for (String longValue : new String[] {null, "Building 4, east wing, second floor"})
            {
                this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
                this.applyColorMode(mode);
                Map<String, Object> arg = new java.util.HashMap<>();
                arg.put("titles", TITLES);
                arg.put("longValue", longValue);
                @SuppressWarnings("unchecked")
                Map<String, List<Number>> heights = (Map<String, List<Number>>) this.page.evaluate(HEIGHTS_JS, arg);
                double now = average(heights.get("now"));
                double oldSame = average(heights.get("oldWithFloor"));
                double oldBefore = average(heights.get("oldFloorOff"));
                String data = longValue == null ? "short values" : "wrapping values";
                System.out.println("K9R1 record height " + this.expectedThemeSheet() + " mode " + mode + ", " + data + ": now " + now + "px, old shape under the same sheets " + oldSame
                                   + "px, old shape without the floor (before) " + oldBefore + "px");
                assertTrue(now > 100 && oldSame > 100 && oldBefore > 100, "the heights were measured on real records: " + heights);
                double allowed = longValue == null ? oldSame + 0.5 : oldSame * 0.9;
                if (now > allowed)
                {
                    violations.add("[" + this.expectedThemeSheet() + ", mode " + mode + ", " + data + "] a record is " + now + "px against " + oldSame + "px for the old shape under the same sheets, "
                                   + "allowed at most " + allowed);
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    // ---- no box overlap within a record (plan-372 section 39, K9 fix round 2, R2-F)

    /** Two painted boxes of one record that intersect by more than this many CSS px on both axes overlap (the rubric check C2 allows 1px). */
    static final double         OVERLAP_LIMIT = 0.5;

    /**
     * Per record, every painted box (the title line's text or link, each label's and each value's text lines, the row menu toggle) and each pair of them that
     * intersect, unless one contains the other. Text boxes are the client rectangles of the text itself, which is what the rubric check C2 measures.
     */
    private static final String OVERLAP_JS    = """
            (limit) => {
              const rectsOf = el => {
                const out = [];
                const controls = Array.from(el.querySelectorAll('button, a.btn')); if (el.matches('button, a.btn')) { controls.push(el); }
                controls.forEach(b => { const r = b.getBoundingClientRect(); if (r.width > 0 && r.height > 0) { out.push(r); } });
                const walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
                for (let n = walker.nextNode(); n; n = walker.nextNode()) {
                  if (!n.nodeValue.trim() || n.parentElement.closest('button, a.btn')) { continue; }
                  const range = document.createRange(); range.selectNodeContents(n);
                  Array.from(range.getClientRects()).forEach(x => { if (x.width > 0 && x.height > 0) { out.push(x); } });
                }
                return out; };
              const contains = (a, b) => a.left <= b.left + 1 && a.top <= b.top + 1 && a.right >= b.right - 1 && a.bottom >= b.bottom - 1;
              const found = []; let boxes = 0;
              Array.from(document.querySelectorAll('main [role=list] > [role=listitem]')).forEach((record, index) => {
                const items = [];
                const add = (what, el) => { if (el) { rectsOf(el).forEach(r => items.push({ what: what, r: r })); } };
                add('title', record.querySelector('.react4j-table-record-title'));
                add('row menu toggle', record.querySelector('.react4j-table-record-head > .flex-shrink-0'));
                Array.from(record.querySelectorAll('dl > .col')).forEach(f => { add('label "' + f.querySelector('dt').textContent.trim() + '"', f.querySelector('dt'));
                  add('value of "' + f.querySelector('dt').textContent.trim() + '"', f.querySelector('dd')); });
                boxes += items.length;
                for (let i = 0; i < items.length; i++) { for (let j = i + 1; j < items.length; j++) {
                  const a = items[i].r, b = items[j].r;
                  const ix = Math.min(a.right, b.right) - Math.max(a.left, b.left); const iy = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
                  if (ix > limit && iy > limit && !contains(a, b) && !contains(b, a)) { found.push({ record: index + 1, a: items[i].what, b: items[j].what, ix: Math.round(ix * 100) / 100, iy: Math.round(iy * 100) / 100 }); }
                } } });
              return { found: found, boxes: boxes }; }
            """;

    private List<String> overlapViolations()
    {
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) this.page.evaluate(OVERLAP_JS, OVERLAP_LIMIT);
        List<String> violations = new ArrayList<>();
        int boxes = ((Number) result.get("boxes")).intValue();
        if (boxes < SectionWalkingSkeletonUI.TABLE_PUMP_COUNT * (2 * FIELD_TITLES.size() + 2))
        {
            violations.add("only " + boxes + " boxes were measured, the records are not all on the page");
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> found = (List<Map<String, Object>>) result.get("found");
        for (Map<String, Object> overlap : found)
        {
            violations.add("record " + overlap.get("record") + ": " + overlap.get("a") + " overlaps " + overlap.get("b") + " by " + overlap.get("ix") + " x " + overlap.get("iy") + "px");
        }
        return violations;
    }

    @Test
    public void testAtPhoneWidthNoTwoBoxesWithinARecordOverlap()
    {
        this.checkEverywhere(PHONE_WIDTH, this::overlapViolations);
    }

    // ---- the text inset of a record (plan-372 section 39, K9 fix round 2, R2-F; the C1 finding)

    static final double         MIN_INSET = 8.0;

    /** Per record: whether it is the selected one, and the distance of its title text, its first value's text and its row menu toggle from the record's own edges. */
    private static final String INSET_JS  = """
            () => {
              const textLeft = el => { const w = document.createTreeWalker(el, NodeFilter.SHOW_TEXT); let left = Infinity;
                for (let n = w.nextNode(); n; n = w.nextNode()) { if (!n.nodeValue.trim()) { continue; } const r = document.createRange(); r.selectNodeContents(n);
                  Array.from(r.getClientRects()).forEach(x => { if (x.width > 0) { left = Math.min(left, x.left); } }); }
                return left; };
              return Array.from(document.querySelectorAll('main [role=list] > [role=listitem]')).map(record => {
                const rr = record.getBoundingClientRect(); const toggle = record.querySelector('.react4j-table-record-head > .flex-shrink-0 button');
                return { selected: record.getAttribute('aria-current') === 'true',
                  title: textLeft(record.querySelector('.react4j-table-record-title')) - rr.left,
                  value: textLeft(record.querySelector('dl dd')) - rr.left,
                  toggle: toggle ? rr.right - toggle.getBoundingClientRect().right : null }; }); }
            """;

    @SuppressWarnings("unchecked")
    private List<String> insetViolations()
    {
        List<String> violations = new ArrayList<>();
        List<Map<String, Object>> records = (List<Map<String, Object>>) this.page.evaluate(INSET_JS);
        if (records.size() != SectionWalkingSkeletonUI.TABLE_PUMP_COUNT)
        {
            violations.add("expected " + SectionWalkingSkeletonUI.TABLE_PUMP_COUNT + " records, found " + records.size());
        }
        long selected = records.stream()
                               .filter(record -> Boolean.TRUE.equals(record.get("selected")))
                               .count();
        if (selected != 1)
        {
            violations.add("expected exactly one selected record, found " + selected);
        }
        double firstTitle = records.isEmpty() ? 0
                : ((Number) records.get(0)
                                   .get("title")).doubleValue();
        int index = 0;
        for (Map<String, Object> record : records)
        {
            index++;
            for (String part : new String[] {"title", "value", "toggle"})
            {
                Number inset = (Number) record.get(part);
                if (inset == null || inset.doubleValue() < MIN_INSET - 0.01)
                {
                    violations.add("record " + index + (Boolean.TRUE.equals(record.get("selected")) ? " (selected)" : "") + ": the " + part + " is " + inset + "px from the record's edge, under "
                                   + MIN_INSET + "px");
                }
            }
            if (Math.abs(((Number) record.get("title")).doubleValue() - firstTitle) > 0.5)
            {
                violations.add("record " + index + ": its title text is not aligned with the first record's (" + record.get("title") + " against " + firstTitle + ")");
            }
        }
        return violations;
    }

    /** At 400 the text of every record, the selected and tinted one included, stands at least 8px inside the record's edge, aligned between records. */
    @Test
    public void testAtPhoneWidthTheTextOfEveryRecordStandsAtLeast8PixelsInsideItsEdgeAndAlignedBetweenSelectedAndUnselectedRecords()
    {
        this.checkEverywhere(PHONE_WIDTH, this::insetViolations);
    }

    /** Negative controls: no horizontal padding is reported for every part, and an inset on the selected record alone is reported as misaligned. */
    @Test
    public void testTheInsetProbeReportsARecordWithoutHorizontalPaddingAndAnInsetOnTheSelectedRecordOnly()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), this.insetViolations(), "the controls start from a page that is fine");
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] > [role=listitem] { padding-left: 0 !important; padding-right: 0 !important; }"));
        List<String> bare = this.insetViolations();
        for (String part : new String[] {"title", "value", "toggle"})
        {
            assertTrue(bare.stream()
                           .anyMatch(violation -> violation.contains("the " + part + " is")),
                       "no padding: the " + part + " is reported: " + bare);
        }

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] > [role=listitem]:not([aria-current=true]) { padding-left: 0 !important; padding-right: 0 !important; }"));
        assertTrue(this.insetViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("not aligned")),
                   "records that differ in inset are reported as not aligned");
    }

    /**
     * The same guard with values that wrap onto several lines: the lines of one value must not overlap either (the rubric check C2 measured 3px between the two
     * lines of an email address on TABLER at 400, where the 1.25 line of {@code lh-sm} is shorter than the font's content area). The probe says so when the values
     * did not wrap, so it cannot pass on one-line values.
     */
    @Test
    public void testAtPhoneWidthNoTwoBoxesOverlapWhenTheValuesWrapOntoSeveralLines()
    {
        this.checkEverywhere(PHONE_WIDTH, () ->
        {
            this.page.evaluate("() => document.querySelectorAll('main [role=list] dl dd').forEach(dd => { dd.textContent = 'office@aqua-systems.example near the north-east loading dock'; })");
            List<String> violations = new ArrayList<>(this.overlapViolations());
            Number lines = (Number) this.page.evaluate("() => { const dd = document.querySelector('main [role=list] dl dd'); const r = document.createRange(); r.selectNodeContents(dd);"
                                                       + " return r.getClientRects().length; }");
            if (lines.intValue() < 2)
            {
                violations.add("the first value did not wrap (" + lines + " line), the probe would prove nothing");
            }
            return violations;
        });
    }

    /**
     * Negative control: a value pulled up 3px into its label, and a title line pulled down into the first row of fields, are reported; and a page with no records
     * measures too few boxes to count as passing.
     */
    @Test
    public void testTheOverlapProbeReportsAValuePulledIntoItsLabelAndATitleLineThatCoversTheFieldsAndAPageWithoutRecords()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), this.overlapViolations(), "the controls start from a page that is fine");

        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] dl dd { margin-top: -8px !important; }"));
        assertTrue(this.overlapViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("overlaps value of")),
                   "a value pulled into its label is reported: " + this.overlapViolations());

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] .react4j-table-record-head { margin-bottom: -30px !important; }"));
        assertTrue(this.overlapViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("title") && violation.contains("overlaps")),
                   "a title line over the fields is reported: " + this.overlapViolations());

        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertFalse(this.overlapViolations()
                        .isEmpty(),
                    "a page with a table and no records is reported, so the probe cannot pass by finding nothing");
    }

    private static double average(List<Number> values)
    {
        return values.stream()
                     .mapToDouble(Number::doubleValue)
                     .average()
                     .orElse(0);
    }
    private List<String> shapeViolations()
    {
        List<String> violations = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) this.page.evaluate(SHAPE_JS);
        if (records.size() != SectionWalkingSkeletonUI.TABLE_PUMP_COUNT)
        {
            violations.add("expected " + SectionWalkingSkeletonUI.TABLE_PUMP_COUNT + " records, found " + records.size());
        }
        int index = 0;
        for (Map<String, Object> record : records)
        {
            index++;
            @SuppressWarnings("unchecked")
            Map<String, Number> title = (Map<String, Number>) record.get("title");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> fields = (List<Map<String, Object>>) record.get("fields");
            if (title == null)
            {
                violations.add("record " + index + ": it has no title line");
                continue;
            }
            if (fields.size() != FIELD_TITLES.size())
            {
                violations.add("record " + index + ": " + fields.size() + " labelled fields, expected " + FIELD_TITLES.size());
            }
            if (((Number) record.get("direct")).intValue() != 0)
            {
                violations.add("record " + index + ": a term or description is a direct child of the list, not inside a field's own box");
            }
            double firstFieldTop = Double.MAX_VALUE;
            java.util.TreeSet<Long> lefts = new java.util.TreeSet<>();
            java.util.TreeSet<Long> tops = new java.util.TreeSet<>();
            for (Map<String, Object> field : fields)
            {
                Map<String, Number> box = this.box(field, "field");
                firstFieldTop = Math.min(firstFieldTop, box.get("t")
                                                           .doubleValue());
                lefts.add(Math.round(box.get("l")
                                        .doubleValue()));
                tops.add(Math.round(box.get("t")
                                       .doubleValue()
                                    / 4));
                Map<String, Number> label = this.box(field, "dt");
                Map<String, Number> value = this.box(field, "dd");
                if (label.get("b")
                         .doubleValue() > value.get("t")
                                               .doubleValue()
                                          + 1
                    || Math.abs(label.get("l")
                                     .doubleValue()
                                - value.get("l")
                                       .doubleValue()) > 1)
                {
                    violations.add("record " + index + ": the label (" + label + ") is not above its value (" + value + ")");
                }
                if (((Number) field.get("dtSize")).doubleValue() >= ((Number) field.get("ddSize")).doubleValue())
                {
                    violations.add("record " + index + ": the label is not smaller than its value (" + field.get("dtSize") + " against " + field.get("ddSize") + ")");
                }
                if (String.valueOf(field.get("dtColor"))
                          .equals(String.valueOf(field.get("ddColor"))))
                {
                    violations.add("record " + index + ": the label is not muted, it has the colour of the value (" + field.get("dtColor") + ")");
                }
            }
            if (title.get("t")
                     .doubleValue() >= firstFieldTop - 0.5)
            {
                violations.add("record " + index + ": the title line is not first, it starts at " + title.get("t") + " and the first field at " + firstFieldTop);
            }
            if (lefts.size() != 2)
            {
                violations.add("record " + index + ": the fields stand in " + lefts.size() + " column(s) " + lefts + ", expected two");
            }
            long rows = tops.size();
            long expectedRows = (fields.size() + 1) / 2;
            if (rows != expectedRows)
            {
                violations.add("record " + index + ": the " + fields.size() + " fields take " + rows + " line(s), expected " + expectedRows);
            }
        }
        return violations;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Number> box(Map<String, Object> field, String key)
    {
        return (Map<String, Number>) field.get(key);
    }
    // ---- 1280: a table

    @Test
    public void testAtDesktopWidthThePumpsAreATableWithItsHeaderAndNoRecords()
    {
        this.checkEverywhere(DESKTOP_WIDTH, () ->
        {
            List<String> violations = new ArrayList<>();
            long rows = this.page.locator(PUMPS_TABLE + " tbody tr")
                                 .count();
            if (rows != SectionWalkingSkeletonUI.TABLE_PUMP_COUNT)
            {
                violations.add("expected " + SectionWalkingSkeletonUI.TABLE_PUMP_COUNT + " table rows, found " + rows);
            }
            if (this.page.locator(RECORDS)
                         .count() != 0)
            {
                violations.add("records are drawn beside the table");
            }
            List<String> headers = new ArrayList<>(this.page.locator(PUMPS_TABLE + " thead th")
                                                            .allTextContents()
                                                            .stream()
                                                            .map(String::trim)
                                                            .toList());
            headers.removeIf(String::isEmpty);
            headers.remove("Actions"); // the visually hidden header of the row menu column
            if (!headers.equals(TITLES))
            {
                violations.add("table headers " + headers + " differ from " + TITLES);
            }
            return violations;
        });
    }

    // ---- the switch

    @Test
    public void testResizingFromDesktopToPhoneAndBackSwitchesTheFormAndClosesAnOpenMenuCleanly()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals("table", this.formOfPumps());

        this.page.setViewportSize(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.waitForForm("records");
        assertEquals(List.of(), this.fieldViolations(), "the records after the resize");

        this.openRowMenu(2);
        assertEquals(1, this.page.locator("main .dropdown-menu.show")
                                 .count());
        this.page.setViewportSize(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.waitForForm("table");
        assertEquals(0, this.page.locator("main .dropdown-menu.show")
                                 .count(),
                     "the open menu does not survive the switch");
        assertEquals(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, this.page.locator("main table.table-sm tbody button.dropdown-toggle")
                                                                         .count(),
                     "the table form holds its toggles again");
        String focus = (String) this.page.evaluate("() => document.activeElement ? document.activeElement.tagName : 'none'");
        assertTrue("BODY".equals(focus) || "HTML".equals(focus) || "BUTTON".equals(focus), "the focus is on the page, not lost in a removed node: " + focus);
        this.page.keyboard()
                 .press("Tab");
        assertTrue((Boolean) this.page.evaluate("() => document.activeElement !== document.body && document.activeElement !== document.documentElement"),
                   "Tab still reaches a control after the switch");

        this.page.setViewportSize(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.waitForForm("records");
        assertEquals(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, this.page.locator(RECORDS)
                                                                         .count());
    }

    @Test
    public void testTheFormProbeNamesNeitherFormForAPageWithoutThePumps()
    {
        this.page.setContent("<main><h1>x</h1><p>nothing</p></main>");
        assertEquals("none", this.formOfPumps());
        this.page.setContent("<main><div role='list'><div role='listitem'></div></div><table class='table-sm'></table></main>");
        assertEquals("both", this.formOfPumps(), "a page holding both forms is reported as both");
    }

    // ---- ids

    @Test
    public void testIdsAreUniqueAndEveryReferenceResolvesInBothFormsWithAMenuOpen()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            for (String mode : this.colorModes())
            {
                this.openAt(width, VIEWPORT_HEIGHT);
                this.applyColorMode(mode);
                this.openRowMenu(4);
                assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page), "duplicate ids at " + width + ", mode " + mode);
                assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "dangling id references at " + width + ", mode " + mode);
            }
        }
        long toggles = this.page.locator("main button.dropdown-toggle")
                                .count();
        assertTrue(toggles >= SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, "the eight row toggles were on the page the probe read: " + toggles);
    }

    @Test
    public void testTheIdProbeReportsTwoRecordTogglesThatShareAnId()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { const toggles = document.querySelectorAll('main [role=list] button.dropdown-toggle'); toggles[1].id = toggles[0].id; }");
        assertEquals(1, DomIdProbe.duplicateIdsInMain(this.page)
                                  .size(),
                     "the shared id is reported");
    }

    // ---- the menu

    @Test
    public void testTheRowMenuOfARecordOpensBesideItsToggleUncippedAndTheToggleSitsAtTheTopRightOfItsRecord()
    {
        for (String mode : this.colorModes())
        {
            this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
            this.applyColorMode(mode);
            for (int pump : new int[] {1, 3, SectionWalkingSkeletonUI.TABLE_PUMP_COUNT})
            {
                String corner = this.toggleOutsideTopRight(pump);
                assertEquals(null, corner, "mode " + mode);
                Locator menu = this.openRowMenu(pump);
                assertEquals(null, this.menuDetachedFromToggle(pump), "the menu opens at its own toggle (pump " + pump + ", mode " + mode + ")");
                OverlayProbes.assertMenuVisibleInsideViewportAndUnclipped(menu, SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(0), SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(2));
                assertEquals("fixed", computedStyle(menu, "position"), "the menu is positioned fixed (pump " + pump + ", mode " + mode + ")");
                this.page.keyboard()
                         .press("Escape");
            }
        }
    }

    @Test
    public void testTheClippingProbeReportsAMenuThatTheListClips()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] { transform: translateZ(0) !important; max-height: 150px !important; overflow: auto !important; }"));
        Locator menu = this.openRowMenu(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT);
        assertThrows(AssertionError.class, () -> OverlayProbes.assertMenuVisibleInsideViewportAndUnclipped(menu, SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(0),
                                                                                                           SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(2)),
                     "a menu clipped by an overflow container must be reported in the stacked form");
    }

    @Test
    public void testTheToggleProbeReportsAToggleThatIsNotAtTheTopRight()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] .react4j-table-record-head { flex-direction: column-reverse !important; align-items: flex-start !important; }"));
        assertTrue(this.toggleOutsideTopRight(2) != null, "a toggle below the fields, at the left, is reported");
    }

    // ---- selection

    @Test
    public void testAClickOnTheLinkOfARecordSelectsThatRecordAloneAndTheHistoryPanelFollows()
    {
        try
        {
            this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
            this.page.locator(RECORDS)
                     .nth(4)
                     .locator(".react4j-table-record-title button")
                     .first()
                     .click();
            this.waitUntilSelected(5);
            assertEquals(1, this.page.locator("main [aria-current=true]")
                                     .count(),
                         "exactly one record is current");
            assertEquals(SectionWalkingSkeletonUI.tablePanelTitle(5), this.page.locator("main h3")
                                                                               .first()
                                                                               .textContent()
                                                                               .trim(),
                         "the history panel follows the selection");
            assertEquals(FIELD_TITLES.size(), this.page.locator(RECORDS)
                                                       .nth(4)
                                                       .locator("dl dt")
                                                       .count(),
                         "the form is still the stacked one after the round trip");
        }
        finally
        {
            this.restoreInitialPump();
        }
    }

    @Test
    public void testTheSelectedRecordIsTintedAndSetInASemiboldWeightWhileEveryOtherRecordIsRegular()
    {
        this.checkEverywhere(PHONE_WIDTH, this::selectionViolations);
    }

    @Test
    public void testTheSelectionProbeReportsARecordWithoutWeightWithoutTintAndASecondCurrentOne()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), this.selectionViolations(), "the controls start from a page that is fine");

        this.page.evaluate("() => { const r = document.querySelectorAll('main [role=list] > [role=listitem]')[" + (SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                           + "]; r.classList.remove('fw-semibold'); }");
        assertTrue(this.selectionViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("weight")),
                   "a selected record without the weight is reported");

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { const r = document.querySelectorAll('main [role=list] > [role=listitem]')[" + (SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                           + "]; r.classList.remove('bg-body-tertiary'); }");
        assertTrue(this.selectionViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("tint")),
                   "a selected record without the tint is reported");

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { document.querySelectorAll('main [role=list] > [role=listitem]')[0].setAttribute('aria-current', 'true'); }");
        assertTrue(this.selectionViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("aria-current")),
                   "a second current record is reported");
    }

    // ---- accessibility (axe-core)

    @Test
    public void testAxeFindsNoAriaAllowedAttrAndNothingCriticalAtPhoneWidthWithAnOpenRowMenu() throws IOException
    {
        for (String mode : this.colorModes())
        {
            this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
            this.applyColorMode(mode);
            this.openRowMenu(2);
            assertEquals(1, this.page.locator("main [role=listitem][aria-current=true]")
                                     .count(),
                         "the page axe runs over holds a selected record");

            List<String> critical = new ArrayList<>();
            for (Map<String, Object> violation : this.runAxe())
            {
                String line = violation.get("id") + " (" + violation.get("impact") + ") " + violation.get("nodes");
                if ("serious".equals(violation.get("impact")))
                {
                    System.out.println("K3d axe serious [" + this.expectedThemeSheet() + ", mode " + mode + "]: " + line);
                }
                if ("critical".equals(violation.get("impact")) || "aria-allowed-attr".equals(violation.get("id")))
                {
                    critical.add(line);
                }
            }
            assertEquals(List.of(), critical, "axe must report no aria-allowed-attr and nothing critical at 400 with an open row menu (mode " + mode + ")");
        }
    }

    @Test
    public void testAxeReportsAListWhoseChildIsNotAListitemSoTheAxeCheckCanFail() throws IOException
    {
        this.page.setContent("<main><h1>x</h1><div role='list'><div>not an item</div></div></main>");
        List<String> ids = this.runAxe()
                               .stream()
                               .map(violation -> String.valueOf(violation.get("id")))
                               .toList();
        assertTrue(ids.contains("aria-required-children") || ids.contains("list"), "axe reports a role=list without listitem children, got " + ids);
    }

    private static final String LINK_CONTRAST_JS = "(n) => {" + COLOR_JS + " const record = document.querySelectorAll('main [role=list] > [role=listitem]')[n];"
                                                   + " const link = record.querySelector('button.react4j-inline-link');"
                                                   + " return { fg: rgba(getComputedStyle(link).color), bg: effective(record), cls: link.className }; }";

    /**
     * Plan-372 K3c, the finding of the K3d review: the primary link on the {@code bg-body-tertiary} tint of the selected record measured under 4.5:1 on the stock
     * sheet in light mode (axe serious {@code color-contrast}). The link of the selected record takes {@code text-body-emphasis}; its computed colour against the
     * record's effective background must reach {@link TableChecks#MIN_LINK_CONTRAST} on every sheet and colour mode at 400.
     */
    @Test
    public void testTheLinkOfTheSelectedRecordContrastsAtLeast4Point5WithItsTintOnEveryPresetAndMode()
    {
        this.checkEverywhere(PHONE_WIDTH, () ->
        {
            this.waitForForm("records");
            int selected = SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1;
            double ratio = this.linkContrast(selected);
            System.out.println("K3c selected record link contrast " + this.expectedThemeSheet() + ": " + String.format("%.2f", ratio));
            List<String> violations = new ArrayList<>(TableChecks.linkContrastViolations(ratio));
            @SuppressWarnings("unchecked")
            Map<String, Object> measured = (Map<String, Object>) this.page.evaluate(LINK_CONTRAST_JS, selected);
            if (!String.valueOf(measured.get("cls"))
                       .contains("text-body-emphasis"))
            {
                violations.add("the link of the selected record does not carry text-body-emphasis: " + measured.get("cls"));
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> other = (Map<String, Object>) this.page.evaluate(LINK_CONTRAST_JS, 0);
            if (String.valueOf(other.get("cls"))
                      .contains("text-body-emphasis"))
            {
                violations.add("the link of a record that is not selected carries text-body-emphasis");
            }
            return violations;
        });
    }

    /**
     * Negative control: a record link painted in the colour of its own background has contrast 1.0 and is reported.
     */
    @Test
    public void testTheRecordLinkContrastGuardReportsALinkPaintedInTheColourOfItsBackground()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.waitForForm("records");
        int selected = SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1;
        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) this.page.evaluate(LINK_CONTRAST_JS, selected);
        @SuppressWarnings("unchecked")
        List<Number> bg = (List<Number>) measured.get("bg");
        this.page.locator(RECORDS)
                 .nth(selected)
                 .locator("button.react4j-inline-link")
                 .evaluate("(link, color) => link.style.setProperty('color', color, 'important')", "rgb(" + bg.get(0) + "," + bg.get(1) + "," + bg.get(2) + ")");

        double ratio = this.linkContrast(selected);

        assertTrue(ratio < 1.05, "a link in its background colour has contrast " + ratio);
        assertFalse(TableChecks.linkContrastViolations(ratio)
                               .isEmpty());
    }

    private double linkContrast(int record)
    {
        // the link AT REST (see TableChecks#linkContrast)
        this.page.mouse()
                 .move(0, 0);
        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) this.page.evaluate(LINK_CONTRAST_JS, record);
        @SuppressWarnings("unchecked")
        List<Number> bg = (List<Number>) measured.get("bg");
        @SuppressWarnings("unchecked")
        List<Number> fg = (List<Number>) measured.get("fg");
        return TableChecks.contrast(fg, (bg.get(0)
                                           .intValue() << 16)
                                        | (bg.get(1)
                                             .intValue() << 8)
                                        | bg.get(2)
                                            .intValue());
    }
    // ---- probes

    private List<String> fieldViolations()
    {
        List<String> violations = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) this.page.evaluate(RECORDS_JS, PHONE_WIDTH);
        if (records.size() != SectionWalkingSkeletonUI.TABLE_PUMP_COUNT)
        {
            violations.add("expected " + SectionWalkingSkeletonUI.TABLE_PUMP_COUNT + " records, found " + records.size());
        }
        if (this.page.locator(PUMPS_TABLE)
                     .count() != 0)
        {
            violations.add("a table is drawn beside the records");
        }
        int index = 0;
        for (Map<String, Object> record : records)
        {
            index++;
            if (!FIELD_TITLES.equals(record.get("titles")))
            {
                violations.add("record " + index + ": titles " + record.get("titles") + " differ from " + FIELD_TITLES);
            }
            if (!(record.get("title") instanceof String title) || !title.equals("Pump " + index))
            {
                violations.add("record " + index + ": the title line is '" + record.get("title") + "', expected 'Pump " + index + "' (the first column)");
            }
            @SuppressWarnings("unchecked")
            List<String> values = (List<String>) record.get("values");
            if (values.size() != FIELD_TITLES.size() || values.stream()
                                                              .anyMatch(String::isBlank))
            {
                violations.add("record " + index + ": fields " + values + " are not all present");
            }
            for (String key : new String[] {"titleBoxes", "valueBoxes", "titleLine"})
            {
                Object found = record.get(key);
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> boxes = found instanceof List ? (List<Map<String, Object>>) found : found == null ? List.of() : List.of((Map<String, Object>) found);
                if (boxes.isEmpty())
                {
                    violations.add("record " + index + ": no " + key + " on the page");
                }
                for (Map<String, Object> box : boxes)
                {
                    double view = ((Number) record.get("view")).doubleValue();
                    if (!Boolean.TRUE.equals(box.get("shown")))
                    {
                        violations.add("record " + index + ": a field is not visible (" + key + ")");
                    }
                    else if (((Number) box.get("l")).doubleValue() < -0.5 || ((Number) box.get("r")).doubleValue() > view + 0.5)
                    {
                        violations.add("record " + index + ": a field lies outside the viewport (" + key + " " + box + ")");
                    }
                }
            }
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> overflow = (Map<String, Object>) this.page.evaluate(OVERFLOW_JS, SectionLevelsChecks.LEVEL_1);
        for (Map.Entry<String, Object> entry : overflow.entrySet())
        {
            if (entry.getValue() == null)
            {
                violations.add(entry.getKey() + " is not on the page");
                continue;
            }
            @SuppressWarnings("unchecked")
            List<Number> sizes = (List<Number>) entry.getValue();
            if (sizes.get(0)
                     .doubleValue() > sizes.get(1)
                                           .doubleValue())
            {
                violations.add(entry.getKey() + " scrolls sideways: scrollWidth " + sizes.get(0) + " > clientWidth " + sizes.get(1));
            }
        }
        return violations;
    }

    private List<String> selectionViolations()
    {
        List<String> violations = new ArrayList<>();
        int selected = SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1;
        int current = 0;
        Map<String, Object> measuredSelected = this.measure(selected);
        @SuppressWarnings("unchecked")
        List<Number> selectedBg = (List<Number>) measuredSelected.get("bg");
        for (int record = 0; record < SectionWalkingSkeletonUI.TABLE_PUMP_COUNT; record++)
        {
            Map<String, Object> measured = this.measure(record);
            if ("true".equals(measured.get("current")))
            {
                current++;
            }
            int weight = ((Number) measured.get("weight")).intValue();
            if (record == selected)
            {
                if (weight < TableChecks.MIN_SELECTED_WEIGHT)
                {
                    violations.add("the selected record has weight " + weight + ", below " + TableChecks.MIN_SELECTED_WEIGHT);
                }
            }
            else
            {
                if (weight > TableChecks.MAX_PLAIN_WEIGHT)
                {
                    violations.add("record " + (record + 1) + " has weight " + weight + ", above " + TableChecks.MAX_PLAIN_WEIGHT);
                }
                @SuppressWarnings("unchecked")
                List<Number> bg = (List<Number>) measured.get("bg");
                int difference = 0;
                for (int channel = 0; channel < 3; channel++)
                {
                    difference += Math.abs(bg.get(channel)
                                             .intValue()
                                           - selectedBg.get(channel)
                                                       .intValue());
                }
                if (difference < TableChecks.MIN_PIXEL_DIFFERENCE)
                {
                    violations.add("the selected record has no tint: its background " + selectedBg + " differs from record " + (record + 1) + " " + bg + " by only " + difference);
                }
            }
        }
        if (current != 1)
        {
            violations.add(current + " records carry aria-current, expected exactly one");
        }
        return violations;
    }

    private Map<String, Object> measure(int record)
    {
        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) this.page.evaluate(WEIGHT_JS, record);
        return measured;
    }

    private String formOfPumps()
    {
        boolean table = this.page.locator(PUMPS_TABLE)
                                 .count() > 0;
        boolean records = this.page.locator(RECORDS)
                                   .count() > 0;
        return table && records ? "both" : table ? "table" : records ? "records" : "none";
    }

    private void waitForForm(String form)
    {
        this.page.waitForFunction("form => { const table = !!document.querySelector('main table.table-sm'); const records = !!document.querySelector('main [role=list] > [role=listitem]');"
                                  + " return form === 'table' ? table && !records : records && !table; }",
                                  form);
        assertEquals(form, this.formOfPumps());
    }

    /** The toggle of the pump's record must sit in its top right corner: within 24px of the right edge and of the top of the record. */
    private String toggleOutsideTopRight(int pump)
    {
        BoundingBox toggle = this.rowToggle(pump)
                                 .boundingBox();
        BoundingBox record = this.page.locator(RECORDS)
                                      .nth(pump - 1)
                                      .boundingBox();
        boolean right = record.x + record.width - (toggle.x + toggle.width) <= 24 && toggle.x + toggle.width <= record.x + record.width + 1;
        boolean top = toggle.y - record.y <= 24 && toggle.y >= record.y - 1;
        return right && top ? null
                : "the toggle (" + toggle.x + "," + toggle.y + " " + toggle.width + "x" + toggle.height + ") is not at the top right of its record (" + record.x + ","
                  + record.y + " " + record.width + "x" + record.height + ")";
    }

    private String menuDetachedFromToggle(int pump)
    {
        BoundingBox toggle = this.rowToggle(pump)
                                 .boundingBox();
        BoundingBox menu = this.page.locator("main .dropdown-menu.show")
                                    .boundingBox();
        boolean sideways = menu.x + menu.width >= toggle.x - 1 && menu.x <= toggle.x + toggle.width + 1;
        boolean vertical = Math.abs(menu.y - (toggle.y + toggle.height)) <= 16 || Math.abs(menu.y + menu.height - toggle.y) <= 16;
        return sideways && vertical ? null
                : "the open menu (" + menu.x + "," + menu.y + " " + menu.width + "x" + menu.height + ") is not beside its toggle (" + toggle.x + "," + toggle.y + " "
                  + toggle.width + "x" + toggle.height + ")";
    }

    // ---- plumbing

    private void waitUntilSelected(int pump)
    {
        this.page.waitForFunction("n => document.querySelectorAll('main [role=list] > [role=listitem]')[n - 1].getAttribute('aria-current') === 'true'", pump);
        this.page.waitForFunction(SETTLED_JS);
    }

    private void restoreInitialPump()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        if (!"true".equals(this.page.locator(RECORDS)
                                    .nth(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                                    .getAttribute("aria-current")))
        {
            this.page.locator(RECORDS)
                     .nth(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                     .locator(".react4j-table-record-title button")
                     .first()
                     .click();
            this.waitUntilSelected(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP);
        }
    }

    private Locator rowToggle(int pump)
    {
        return this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SectionWalkingSkeletonUI.TABLE_ACTIONS_LABEL + pump)
                                                                               .setExact(true));
    }

    private Locator openRowMenu(int pump)
    {
        this.rowToggle(pump)
            .click();
        Locator menu = this.page.locator("main .dropdown-menu.show");
        menu.waitFor(new Locator.WaitForOptions().setTimeout(10000));
        this.page.evaluate("async () => { const m = document.querySelector('main .dropdown-menu.show'); const at = () => { const b = m.getBoundingClientRect(); return b.left + ',' + b.top; };"
                           + " let previous = at(); for (let i = 0; i < 30; i++) { await new Promise(f => requestAnimationFrame(f)); await new Promise(f => requestAnimationFrame(f));"
                           + " const current = at(); if (current === previous) { return true; } previous = current; } return false; }");
        return menu;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> runAxe() throws IOException
    {
        assertTrue(Files.exists(AXE_SCRIPT), "axe-core is read from the core-ui node_modules (built before this module): " + AXE_SCRIPT.toAbsolutePath()
                                                                                                                                       .normalize());
        this.page.evaluate(Files.readString(AXE_SCRIPT));
        Object result = this.page.evaluate("async () => { const r = await window.axe.run(document); return r.violations.map(v => ({ id: v.id, impact: v.impact,"
                                           + " nodes: v.nodes.map(n => n.target.join(' ') + ' :: ' + n.html.substring(0, 160)) })); }");
        return (List<Map<String, Object>>) result;
    }

    private interface Probe
    {
        List<String> violations();
    }

    private void checkEverywhere(int width, Probe probe)
    {
        List<String> violations = new ArrayList<>();
        for (String mode : this.colorModes())
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            this.applyColorMode(mode);
            violations.addAll(probe.violations()
                                   .stream()
                                   .map(violation -> "[" + this.expectedThemeSheet() + ", mode " + mode + ", width " + width + "] " + violation)
                                   .toList());
        }
        assertEquals(List.of(), violations);
    }

    private List<String> colorModes()
    {
        List<String> modes = new ArrayList<>();
        modes.add(null);
        modes.addAll(this.extraColorModes());
        return modes;
    }

    private void applyColorMode(String mode)
    {
        if (mode != null)
        {
            this.page.evaluate("mode => document.documentElement.setAttribute('data-bs-theme', mode)", mode);
        }
    }

    private void openAt(int width, int height)
    {
        this.page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
        this.page.setViewportSize(width, height);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator("h1.react4j-page-title")
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(NO_MOTION_STYLE));
        this.page.evaluate("document.fonts.ready.then(() => true)");
    }
}
