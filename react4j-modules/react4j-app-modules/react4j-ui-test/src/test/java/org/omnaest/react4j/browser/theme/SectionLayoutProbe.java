package org.omnaest.react4j.browser.theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.microsoft.playwright.Page;

/**
 * Plan-372 K10a, AC4 and AC5: the computed-style and box probes of the section layout, in the style of {@link PageLayoutProbe}. Box arithmetic on
 * {@code getBoundingClientRect} and on computed styles, in CSS pixels, never a screenshot comparison.
 * <p>
 * One probe, several subjects (testing P3): it measures a <i>group</i>, which is a boundary element plus the painted block of each of its children, whether
 * the boundary is a {@code section} or the plain content of a page that does not use one (the deliberately unpadded control that shows the probe can fail,
 * testing P13). It answers three questions:
 * <ul>
 * <li>the inner padding between the boundary's border box and the first and last block, and to its sides: the boundary must have one, and it must not be
 * uneven by more than a child's own trailing margin;</li>
 * <li>the gap between consecutive blocks, which must equal the gap the section declares ({@code gap-3}, the {@code 1rem} of the page's root font size) within
 * {@link #GAP_TOLERANCE} pixels;</li>
 * <li>that no text touches the boundary: the distance from every text line to the nearest edge of the boundary is at least {@link #MIN_TEXT_CLEARANCE}.</li>
 * </ul>
 * A <i>painted block</i> is the element that shows: the item's own box for a text (a line box), the {@code p} of a paragraph, the {@code form} of a form,
 * the {@code table} of a table. The box of the item that holds it would hide a trailing margin of the child inside it, which is exactly what this probe
 * exists to see.
 */
final class SectionLayoutProbe
{
    static final double         GAP_TOLERANCE      = 1.0;
    static final double         MIN_TEXT_CLEARANCE = 8.0;
    static final double         MIN_INNER_PADDING  = 12.0;

    /**
     * Measures a group: {@code boundary} is a selector (the first match is used), {@code blocks} a selector for the painted block of each child (all matches
     * inside the boundary, in document order), or {@code blocksOutside} an explicit list of texts that locate the blocks of a group that has no boundary
     * element of its own.
     * <p>
     * Returns {@code {rem, padding: {top,right,bottom,left}, gaps: [..], clearance: {top,bottom,left,right}, hasBoundary, found}}.
     */
    private static final String MEASURE_JS         = "([boundarySelector, blockSelector, blockTexts]) => {"
                                                     + " const rem = parseFloat(getComputedStyle(document.documentElement).fontSize);"
                                                     + " let blocks = []; let boundary = null;"
                                                     + " if (boundarySelector) { boundary = document.querySelector(boundarySelector); if (!boundary) { return { found: false }; }"
                                                     + "   blocks = Array.from(boundary.querySelectorAll(blockSelector)); }"
                                                     + " else { blocks = blockTexts.map(t => Array.from(document.querySelectorAll('main *')).filter(e => e.children.length === 0 && e.textContent.trim() === t)[0]).filter(e => !!e); }"
                                                     + " if (blocks.length === 0) { return { found: false }; }"
                                                     + " const rects = blocks.map(b => b.getBoundingClientRect());"
                                                     + " const gaps = []; for (let i = 1; i < rects.length; i++) { gaps.push(rects[i].top - rects[i - 1].bottom); }"
                                                     + " const result = { found: true, rem: rem, gaps: gaps, count: blocks.length, hasBoundary: !!boundary };"
                                                     + " if (boundary) {"
                                                     + "   const b = boundary.getBoundingClientRect(); const bs = getComputedStyle(boundary);"
                                                     + "   const borderTop = parseFloat(bs.borderTopWidth); const borderLeft = parseFloat(bs.borderLeftWidth);"
                                                     + "   const body = boundary.querySelector('.card-body') || boundary; const cs = getComputedStyle(body);"
                                                     + "   result.padding = { top: parseFloat(cs.paddingTop), right: parseFloat(cs.paddingRight), bottom: parseFloat(cs.paddingBottom), left: parseFloat(cs.paddingLeft) };"
                                                     + "   const first = rects[0]; const last = rects[rects.length - 1];"
                                                     + "   let left = Infinity; let right = Infinity;"
                                                     + "   rects.forEach(r => { left = Math.min(left, r.left - b.left); right = Math.min(right, b.right - r.right); });"
                                                     + "   result.clearance = { top: first.top - b.top, bottom: b.bottom - last.bottom, left: left, right: right };"
                                                     + "   result.textClearance = (() => { let min = Infinity; const range = document.createRange();"
                                                     + "     const walker = document.createTreeWalker(boundary, NodeFilter.SHOW_TEXT);"
                                                     + "     while (walker.nextNode()) { const n = walker.currentNode; if (n.textContent.trim().length === 0) { continue; }"
                                                     + "       range.selectNodeContents(n); Array.from(range.getClientRects()).forEach(r => { if (r.width === 0) { return; }"
                                                     + "         min = Math.min(min, r.left - b.left, b.right - r.right, r.top - b.top, b.bottom - r.bottom); }); }"
                                                     + "     return min; })();"
                                                     + "   result.border = { top: borderTop, left: borderLeft };"
                                                     + "   result.hasHeader = !!boundary.querySelector('header');"
                                                     + " }"
                                                     + " return result; }";

    private SectionLayoutProbe()
    {
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> measure(Page page, String boundarySelector, String blockSelector)
    {
        return (Map<String, Object>) page.evaluate(MEASURE_JS, java.util.Arrays.asList(boundarySelector, blockSelector, List.of()));
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> measureUnbounded(Page page, List<String> blockTexts)
    {
        return (Map<String, Object>) page.evaluate(MEASURE_JS, java.util.Arrays.asList(null, "", blockTexts));
    }

    /**
     * What is wrong with a measured group, one line per violation, empty when it is laid out as a section lays it out: a boundary with inner padding on all
     * four sides, every gap equal to {@code gap-3} within the tolerance, and no text closer than the clearance to the boundary.
     */
    @SuppressWarnings("unchecked")
    static List<String> violations(Map<String, Object> measured, String name)
    {
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(measured.get("found")))
        {
            violations.add(name + ": nothing found to measure");
            return violations;
        }
        double rem = number(measured, "rem");
        if (!Boolean.TRUE.equals(measured.get("hasBoundary")))
        {
            violations.add(name + ": no boundary element, so no inner padding and nothing to keep text away from");
        }
        else
        {
            Map<String, Object> padding = (Map<String, Object>) measured.get("padding");
            for (String side : List.of("top", "right", "bottom", "left"))
            {
                if (number(padding, side) < MIN_INNER_PADDING)
                {
                    violations.add(name + ": inner padding " + side + " " + number(padding, side) + "px is below " + MIN_INNER_PADDING + "px");
                }
            }
            Map<String, Object> clearance = (Map<String, Object>) measured.get("clearance");
            // the room below the last block is the padding and nothing more; above the first block it is too, unless a header sits there
            if (Math.abs(number(clearance, "bottom") - number(padding, "bottom")) > GAP_TOLERANCE)
            {
                violations.add(name + ": the room below the last block is " + number(clearance, "bottom") + "px, not the inner padding " + number(padding, "bottom")
                               + "px: a trailing margin of the last block adds to it");
            }
            if (!Boolean.TRUE.equals(measured.get("hasHeader")) && Math.abs(number(clearance, "top") - number(padding, "top")) > GAP_TOLERANCE)
            {
                violations.add(name + ": the room above the first block is " + number(clearance, "top") + "px, not the inner padding " + number(padding, "top") + "px");
            }
            double textClearance = number(measured, "textClearance");
            if (textClearance < MIN_TEXT_CLEARANCE)
            {
                violations.add(name + ": a text line is " + textClearance + "px from the boundary, closer than " + MIN_TEXT_CLEARANCE + "px");
            }
        }
        List<Number> gaps = (List<Number>) measured.get("gaps");
        for (int index = 0; index < gaps.size(); index++)
        {
            double gap = gaps.get(index)
                             .doubleValue();
            if (Math.abs(gap - rem) > GAP_TOLERANCE)
            {
                violations.add(name + ": gap " + index + " is " + gap + "px, not the section gap " + rem + "px");
            }
        }
        return violations;
    }

    /**
     * Plan-372 K10b: the same questions per LEVEL. Measures one section (or group) by the painted block of each of its OWN content items, so a nested section is
     * one block of its parent and its own items are not counted twice. The inner padding of a level is the padding of its root element plus that of its body
     * (a card keeps it in the body, a panel in the body too, a detail group in the root as {@code ps-3}), and the clearance to the text is measured to the INNER
     * edge of the border, so a start rule is not mistaken for room. Returns {@code {found, rem, gaps, padding, border, clearance, textClearance, hasHeader}}
     * with the four sides {@code top,right,bottom,left} in each of the last four.
     */
    private static final String MEASURE_LEVEL_JS = "(sel) => {"
                                                   + " const root = document.querySelector(sel); if (!root) { return { found: false }; }"
                                                   + " const body = root.querySelector(':scope > .react4j-section-body');"
                                                   + " const content = body.querySelector(':scope > .react4j-section-content');"
                                                   + " const items = Array.from(content.querySelectorAll(':scope > .react4j-section-item'));"
                                                   + " const painted = items.map(item => { const c = item.firstElementChild;"
                                                   + "   if (c && c.matches('p, form, table, .react4j-section')) { return c; }"
                                                   + "   if (c && c.matches('.table-responsive') && c.querySelector(':scope > table')) { return c.querySelector(':scope > table'); }"
                                                   + "   return item; });"
                                                   + " const rects = painted.map(e => e.getBoundingClientRect());"
                                                   + " const gaps = []; for (let i = 1; i < rects.length; i++) { gaps.push(rects[i].top - rects[i - 1].bottom); }"
                                                   + " const b = root.getBoundingClientRect(); const rs = getComputedStyle(root); const bs = getComputedStyle(body);"
                                                   + " const sides = ['Top', 'Right', 'Bottom', 'Left'];"
                                                   + " const pick = (fn) => { const r = {}; sides.forEach(s => { r[s.toLowerCase()] = fn(s); }); return r; };"
                                                   + " const padding = pick(s => parseFloat(rs['padding' + s]) + parseFloat(bs['padding' + s]));"
                                                   + " const border = pick(s => parseFloat(rs['border' + s + 'Width']));"
                                                   + " const first = rects[0]; const last = rects[rects.length - 1];"
                                                   + " let left = Infinity; let right = Infinity;"
                                                   + " rects.forEach(r => { left = Math.min(left, r.left - b.left); right = Math.min(right, b.right - r.right); });"
                                                   + " const clearance = { top: first.top - b.top, bottom: b.bottom - last.bottom, left: left, right: right };"
                                                   + " const text = { top: Infinity, right: Infinity, bottom: Infinity, left: Infinity };"
                                                   + " const range = document.createRange(); const walker = document.createTreeWalker(body, NodeFilter.SHOW_TEXT);"
                                                   + " while (walker.nextNode()) { const n = walker.currentNode; if (n.textContent.trim().length === 0) { continue; }"
                                                   + "   range.selectNodeContents(n); Array.from(range.getClientRects()).forEach(r => { if (r.width === 0) { return; }"
                                                   + "     text.top = Math.min(text.top, r.top - b.top - border.top); text.bottom = Math.min(text.bottom, b.bottom - r.bottom - border.bottom);"
                                                   + "     text.left = Math.min(text.left, r.left - b.left - border.left); text.right = Math.min(text.right, b.right - r.right - border.right); }); }"
                                                   + " return { found: true, rem: parseFloat(getComputedStyle(document.documentElement).fontSize), gaps: gaps, count: painted.length,"
                                                   + " padding: padding, border: border, clearance: clearance, textClearance: text, hasHeader: !!body.querySelector(':scope > header') }; }";

    @SuppressWarnings("unchecked")
    static Map<String, Object> measureLevel(Page page, String boundarySelector)
    {
        return (Map<String, Object>) page.evaluate(MEASURE_LEVEL_JS, boundarySelector);
    }

    /**
     * What a level promises: the gap between its content blocks and the padding on each side (an absent side means zero), measured by
     * {@link #measureLevel}.
     */
    static final class LevelSpec
    {
        final double gap;
        final double top;
        final double right;
        final double bottom;
        final double left;

        LevelSpec(double gap, double top, double right, double bottom, double left)
        {
            this.gap = gap;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.left = left;
        }

        double side(String side)
        {
            switch (side)
            {
                case "top" :
                    return this.top;
                case "right" :
                    return this.right;
                case "bottom" :
                    return this.bottom;
                default :
                    return this.left;
            }
        }
    }

    /**
     * What is wrong with a measured level, one line per violation: a side whose padding is not the promised one, a gap that is not the promised one, room
     * below the last block (or above the first, with no header) that is not the padding, and a text line closer than {@link #MIN_TEXT_CLEARANCE} to a side that
     * is padded at least {@link #MIN_INNER_PADDING}.
     */
    @SuppressWarnings("unchecked")
    static List<String> levelViolations(Map<String, Object> measured, String name, LevelSpec spec)
    {
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(measured.get("found")))
        {
            violations.add(name + ": nothing found to measure");
            return violations;
        }
        Map<String, Object> padding = (Map<String, Object>) measured.get("padding");
        Map<String, Object> border = (Map<String, Object>) measured.get("border");
        Map<String, Object> clearance = (Map<String, Object>) measured.get("clearance");
        Map<String, Object> textClearance = (Map<String, Object>) measured.get("textClearance");
        for (String side : List.of("top", "right", "bottom", "left"))
        {
            if (Math.abs(number(padding, side) - spec.side(side)) > GAP_TOLERANCE)
            {
                violations.add(name + ": inner padding " + side + " is " + number(padding, side) + "px, not the promised " + spec.side(side) + "px");
            }
            if (spec.side(side) >= MIN_INNER_PADDING && number(textClearance, side) < MIN_TEXT_CLEARANCE)
            {
                violations.add(name + ": a text line is " + number(textClearance, side) + "px from the " + side + " edge, closer than " + MIN_TEXT_CLEARANCE + "px");
            }
        }
        if (Math.abs(number(clearance, "bottom") - number(border, "bottom") - number(padding, "bottom")) > GAP_TOLERANCE)
        {
            violations.add(name + ": the room below the last block is " + number(clearance, "bottom") + "px, not the inner padding " + number(padding, "bottom")
                           + "px: a trailing margin of the last block adds to it");
        }
        if (!Boolean.TRUE.equals(measured.get("hasHeader")) && Math.abs(number(clearance, "top") - number(border, "top") - number(padding, "top")) > GAP_TOLERANCE)
        {
            violations.add(name + ": the room above the first block is " + number(clearance, "top") + "px, not the inner padding " + number(padding, "top") + "px");
        }
        List<Number> gaps = (List<Number>) measured.get("gaps");
        if (gaps.isEmpty())
        {
            violations.add(name + ": fewer than two blocks, so no gap was measured");
        }
        for (int index = 0; index < gaps.size(); index++)
        {
            double gap = gaps.get(index)
                             .doubleValue();
            if (Math.abs(gap - spec.gap) > GAP_TOLERANCE)
            {
                violations.add(name + ": gap " + index + " is " + gap + "px, not the level's gap " + spec.gap + "px");
            }
        }
        return violations;
    }

    static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }
}
