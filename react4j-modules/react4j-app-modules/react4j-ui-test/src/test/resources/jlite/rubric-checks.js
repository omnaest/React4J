/*
 * Plan-372 K9-O: the in-page half of the J-lite rubric checks (JLiteRubricChecks installs it with page.addScriptTag).
 *
 * Every function answers a plain object { result, evidence, data? } where result is PASS, FAIL, N_A or MEASURED and evidence says what was found and where
 * (selectors, text snippets, measured numbers). A check that asks for the presence of something (C5, C8, C10) answers PASS only from positive evidence.
 * The functions measure the screen as it is drawn now: they change nothing on the page, except the two *Prepare functions, which only tag the element the
 * caller is about to click with a data-rubric-* attribute.
 *
 * The scope is the <main> element of the application (the whole application is one main; there is no frame around it), or the body when there is none.
 */
(function () {
  'use strict';

  var MIN_FRAMED_AREA = 2000;
  var MIN_PADDING = 8;
  var TOLERANCE = 0.25;
  var OVERLAP_LIMIT = 1;
  var TAP_TARGET = 44;
  var colorCache = new Map();
  var canvasContext = null;

  var EXCLUDED_TAGS = ['BUTTON', 'INPUT', 'SELECT', 'TEXTAREA', 'TD', 'TH', 'TR', 'TABLE', 'THEAD', 'TBODY', 'TFOOT', 'CAPTION', 'OPTION', 'IMG', 'SVG', 'CANVAS', 'VIDEO', 'LABEL'];
  var EXCLUDED_SELECTOR = '.btn, .badge, .form-control, .form-select, .form-check-input, .progress, .input-group-text, .page-link, .dropdown-menu, .tooltip, .popover, .react4j-inline-link';
  var LEAF_SELECTOR = 'button, input:not([type=hidden]), select, textarea, img, svg, canvas, video, [role=button], a.btn, .btn';
  var INTERACTIVE_SELECTOR = 'a[href], button, input:not([type=hidden]), select, textarea, [role=button]';
  var DIALOG_SELECTOR = '[role=dialog], [role=alertdialog], .modal.show, dialog[open]';

  // ---------------------------------------------------------------------------------------------------------------- basics

  function scope() { return document.querySelector('main') || document.body; }
  function style(e) { return window.getComputedStyle(e); }
  function box(e) { return e.getBoundingClientRect(); }
  function result(kind, evidence, data) { var r = { result: kind, evidence: evidence }; if (data) { r.data = data; } return r; }
  function pass(evidence, data) { return result('PASS', evidence, data); }
  function fail(evidence, data) { return result('FAIL', evidence, data); }
  function notApplicable(evidence) { return result('N_A', evidence); }
  function round(v) { return Math.round(v * 10) / 10; }

  function visible(e) {
    if (!e || e.nodeType !== 1) { return false; }
    var s = style(e);
    if (s.display === 'none' || s.visibility === 'hidden' || s.visibility === 'collapse') { return false; }
    if (parseFloat(s.opacity) === 0) { return false; }
    var r = box(e);
    if (r.width <= 0 || r.height <= 0) { return false; }
    if (r.width <= 1 && r.height <= 1) { return false; }
    return true;
  }

  function describe(e) {
    if (!e) { return '(none)'; }
    var d = e.tagName.toLowerCase();
    if (e.id) { d += '#' + e.id; }
    var classes = (typeof e.className === 'string' ? e.className : '').trim().split(/\s+/).filter(function (c) { return c; }).slice(0, 3);
    if (classes.length) { d += '.' + classes.join('.'); }
    return d;
  }

  function snippet(text, n) {
    var t = String(text || '').replace(/\s+/g, ' ').trim();
    var limit = n || 40;
    return t.length > limit ? t.slice(0, limit - 3) + '...' : t;
  }

  function toRgba(text) {
    if (colorCache.has(text)) { return colorCache.get(text); }
    if (!canvasContext) {
      var canvas = document.createElement('canvas');
      canvas.width = 1;
      canvas.height = 1;
      canvasContext = canvas.getContext('2d', { willReadFrequently: true });
    }
    canvasContext.clearRect(0, 0, 1, 1);
    canvasContext.fillStyle = 'rgba(1, 2, 3, 0.5)';
    canvasContext.fillStyle = text;
    canvasContext.fillRect(0, 0, 1, 1);
    var d = canvasContext.getImageData(0, 0, 1, 1).data;
    var rgba = [d[0], d[1], d[2], d[3]];
    colorCache.set(text, rgba);
    return rgba;
  }

  function blend(color, under) {
    var a = color[3] / 255;
    return [color[0] * a + under[0] * (1 - a), color[1] * a + under[1] * (1 - a), color[2] * a + under[2] * (1 - a)];
  }

  /** The colour the pixels under e's own background are painted with: the backgrounds from the root down to e, composited over white */
  function paintedBackground(e) {
    var chain = [];
    for (var n = e; n; n = n.parentElement) { chain.push(n); }
    var rgb = [255, 255, 255];
    for (var i = chain.length - 1; i >= 0; i--) {
      var c = toRgba(style(chain[i]).backgroundColor);
      if (c[3] > 0) { rgb = blend(c, rgb); }
    }
    return rgb;
  }

  function maxChannelDifference(a, b) { return Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1]), Math.abs(a[2] - b[2])); }

  function normalise(text) { return String(text || '').replace(/\s+/g, ' ').trim(); }

  function firstLine(text) {
    var lines = String(text || '').split(/\n+/).map(normalise).filter(function (l) { return l; });
    return lines.length ? lines[0] : '';
  }

  // ---------------------------------------------------------------------------------------------------------------- text runs and leaves

  /** Every visible, non-blank text node below the container, with the client rectangles of its lines */
  function textRuns(container) {
    var out = [];
    var walker = document.createTreeWalker(container, NodeFilter.SHOW_TEXT);
    var n;
    while ((n = walker.nextNode())) {
      var t = n.nodeValue;
      if (!t || !t.trim()) { continue; }
      var p = n.parentElement;
      if (!p || p.closest('script, style, noscript, option, svg, template')) { continue; }
      if (!visible(p)) { continue; }
      var range = document.createRange();
      range.selectNodeContents(n);
      var rects = Array.prototype.slice.call(range.getClientRects()).filter(function (r) { return r.width > 0 && r.height > 0; });
      if (rects.length === 0) { continue; }
      out.push({ node: n, parent: p, rects: rects, text: t.trim() });
    }
    return out;
  }

  function union(rects) {
    var left = Infinity, top = Infinity, right = -Infinity, bottom = -Infinity;
    rects.forEach(function (r) { left = Math.min(left, r.left); top = Math.min(top, r.top); right = Math.max(right, r.right); bottom = Math.max(bottom, r.bottom); });
    return { left: left, top: top, right: right, bottom: bottom, width: right - left, height: bottom - top };
  }

  function normalisedLines(runs) {
    return runs.map(function (r) { return normalise(r.text); }).filter(function (l) { return l; });
  }

  function visibleLines(container) { return normalisedLines(textRuns(container || document.body)); }

  // ---------------------------------------------------------------------------------------------------------------- framed containers

  var ALL_SIDES = ['top', 'right', 'bottom', 'left'];

  /** The sides of a box that carry a visible border (1px or more, a style, a colour that is not transparent) */
  function borderSides(s) {
    return ALL_SIDES.filter(function (side) {
      var name = side.charAt(0).toUpperCase() + side.substring(1);
      return parseFloat(s['border' + name + 'Width']) >= 1 && s['border' + name + 'Style'] !== 'none' && s['border' + name + 'Style'] !== 'hidden'
             && toRgba(s['border' + name + 'Color'])[3] > 0;
    });
  }

  function bordersVisible(s) {
    return borderSides(s).length;
  }

  function backgroundDiffers(e, s) {
    var c = toRgba(s.backgroundColor);
    if (c[3] === 0) { return false; }
    var parentBackground = paintedBackground(e.parentElement);
    return maxChannelDifference(blend(c, parentBackground), parentBackground) >= 3;
  }

  /**
   * The sides of a framed container that have an edge to keep text away from, or null when it is not framed: a visible border on two sides or more, or a background
   * that differs from its parent's painted one, 2000 px2 or more; no button, badge, form control or table part. A differing background is an edge on all four sides; a
   * border is an edge only on the sides that carry it (plan-372 section 39, K9 fix round 2: a rule on the top and bottom of a container has no left edge, and text flush
   * left in it is not text at the edge of a frame).
   */
  function frameSides(e) {
    if (EXCLUDED_TAGS.indexOf(e.tagName.toUpperCase()) >= 0) { return null; }
    if (e.matches(EXCLUDED_SELECTOR) || e.closest('svg')) { return null; }
    var s = style(e);
    if (s.display === 'inline' || s.display === 'contents' || s.display === 'none' || s.display.indexOf('table') === 0) { return null; }
    var r = box(e);
    if (r.width * r.height < MIN_FRAMED_AREA) { return null; }
    if (!visible(e)) { return null; }
    if (backgroundDiffers(e, s)) { return ALL_SIDES; }
    var sides = borderSides(s);
    return sides.length >= 2 ? sides : null;
  }

  function framed(e) {
    return frameSides(e) !== null;
  }

  function framedElements(sc) {
    return Array.prototype.slice.call(sc.querySelectorAll('*')).filter(framed);
  }

  // ---------------------------------------------------------------------------------------------------------------- collections (tables and lists)

  function rowsOf(table) {
    return Array.prototype.slice.call(table.querySelectorAll('tbody tr')).filter(visible);
  }

  function itemsOf(list) {
    return Array.prototype.slice.call(list.children).filter(function (c) { return visible(c) && (c.tagName === 'LI' || c.matches('.list-group-item, [role=listitem]')); });
  }

  /** The first visible table with two entries or more, else the first visible list with two items or more */
  function firstCollection(sc) {
    var tables = Array.prototype.slice.call(sc.querySelectorAll('table')).filter(visible);
    for (var i = 0; i < tables.length; i++) {
      var rows = rowsOf(tables[i]);
      if (rows.length >= 2) { return { kind: 'table', el: tables[i], rows: rows }; }
    }
    var lists = Array.prototype.slice.call(sc.querySelectorAll('ul, ol, [role=list], .list-group')).filter(function (l) { return visible(l) && !l.closest('nav'); });
    for (var j = 0; j < lists.length; j++) {
      var items = itemsOf(lists[j]);
      if (items.length >= 2) { return { kind: 'list', el: lists[j], rows: items }; }
    }
    return null;
  }

  /** The fields of an entry: the cells of a table row, the values (dd) of a stacked record, else the item itself */
  function cellsOf(row) {
    if (row.tagName === 'TR') { return Array.prototype.slice.call(row.children).filter(function (c) { return c.tagName === 'TD' || c.tagName === 'TH'; }); }
    var values = Array.prototype.slice.call(row.querySelectorAll('dd'));
    return values.length ? values : [row];
  }

  /** The titles of the columns: the header cells of a table, the terms (dt) of the first stacked record */
  function columnTitles(collection) {
    if (collection.kind === 'table') { return Array.prototype.slice.call(collection.el.querySelectorAll('thead th')).map(function (h) { return normalise(h.textContent); }); }
    return Array.prototype.slice.call(collection.rows[0].querySelectorAll('dt')).map(function (t) { return normalise(t.textContent); });
  }

  /**
   * The cell that holds the entry's name: the first cell of a table row, the first value of a plain stacked record, and, since plan-372 section 39 (F1), the title line
   * of a React4J stacked record (the first column is shown there, and its fields are in the dd values), found by its hook class
   */
  function nameCellOf(row) {
    var title = row.tagName === 'TR' ? null : row.querySelector('.react4j-table-record-title');
    if (title && visible(title)) { return title; }
    var cells = cellsOf(row).filter(visible);
    return cells.length ? cells[0] : row;
  }

  function precedes(a, b) { return !!(a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING); }

  // ---------------------------------------------------------------------------------------------------------------- C1

  /** What is painted of a text box: its rectangle cut to every scrolling or clipping box between it and the container (null when nothing of it is painted) */
  function clippedTo(rect, from, container) {
    var r = { left: rect.left, top: rect.top, right: rect.right, bottom: rect.bottom };
    for (var n = from; n && n !== container; n = n.parentElement) {
      var s = style(n);
      if (s.overflowX === 'visible' && s.overflowY === 'visible') { continue; }
      var nr = box(n);
      if (s.overflowX !== 'visible') { r.left = Math.max(r.left, nr.left); r.right = Math.min(r.right, nr.right); }
      if (s.overflowY !== 'visible') { r.top = Math.max(r.top, nr.top); r.bottom = Math.min(r.bottom, nr.bottom); }
    }
    return r.right > r.left && r.bottom > r.top ? r : null;
  }

  function c1() {
    var sc = scope();
    var containers = framedElements(sc);
    if (containers.length === 0) { return notApplicable('no framed container (visible border or differing background, 2000 px2 or more) found in ' + describe(sc)); }
    var runs = textRuns(sc);
    var worst = null;
    var offenders = [];
    var examined = 0;
    containers.forEach(function (c) {
      var cr = box(c);
      var min = { left: Infinity, right: Infinity, top: Infinity, bottom: Infinity };
      var texts = 0;
      runs.forEach(function (run) {
        if (!c.contains(run.parent) || run.parent.closest('.dropdown-menu')) { return; }
        var r = clippedTo(union(run.rects), run.parent, c);
        if (!r) { return; }
        if (r.right <= cr.left || r.left >= cr.right || r.bottom <= cr.top || r.top >= cr.bottom) { return; }
        texts++;
        var d = { left: r.left - cr.left, right: cr.right - r.right, top: r.top - cr.top, bottom: cr.bottom - r.bottom };
        Object.keys(d).forEach(function (side) {
          if (d[side] < min[side]) { min[side] = d[side]; min[side + 'Text'] = run.text; }
        });
      });
      if (texts === 0) { return; }
      examined++;
      frameSides(c).forEach(function (side) {
        var entry = { container: describe(c), side: side, distance: round(min[side]), text: snippet(min[side + 'Text'], 30) };
        if (!worst || entry.distance < worst.distance) { worst = entry; }
        if (min[side] < MIN_PADDING - TOLERANCE) { offenders.push(entry); }
      });
    });
    if (examined === 0) { return notApplicable(containers.length + ' framed containers found, none holds text'); }
    var summary = examined + ' framed containers with text; worst: ' + worst.container + ' ' + worst.side + ' ' + worst.distance + 'px from "' + worst.text + '"';
    if (offenders.length === 0) { return pass(summary + ' (needs ' + MIN_PADDING + 'px)', { examined: examined, worst: worst.distance }); }
    return fail(offenders.length + ' text boxes closer than ' + MIN_PADDING + 'px to the edge of a framed container; ' + summary + '; first: '
                + offenders.slice(0, 4).map(function (o) { return o.container + ' ' + o.side + ' ' + o.distance + 'px "' + o.text + '"'; }).join(' | '),
                { examined: examined, worst: worst.distance, offenders: offenders.length });
  }

  // ---------------------------------------------------------------------------------------------------------------- C2

  function leafBoxes(sc) {
    var leaves = [];
    var elements = Array.prototype.slice.call(sc.querySelectorAll('*'));
    elements.forEach(function (e) {
      var isIcon = e.tagName === 'I' && /(^|\s)fa[a-z]?(\s|$)|fa-/.test(typeof e.className === 'string' ? e.className : '');
      if (!(e.matches(LEAF_SELECTOR) || isIcon)) { return; }
      if (e.parentElement && e.parentElement.closest(LEAF_SELECTOR)) { return; }
      if (e.tagName !== 'svg' && e.closest('svg')) { return; }
      if (!visible(e)) { return; }
      var r = box(e);
      leaves.push({ what: describe(e) + (e.textContent ? ' "' + snippet(e.textContent, 20) + '"' : ''), left: r.left, top: r.top, right: r.right, bottom: r.bottom });
    });
    textRuns(sc).forEach(function (run) {
      if (run.parent.closest(LEAF_SELECTOR) || run.parent.closest('i[class*=fa]')) { return; }
      run.rects.forEach(function (r) { leaves.push({ what: 'text "' + snippet(run.text, 20) + '"', left: r.left, top: r.top, right: r.right, bottom: r.bottom }); });
    });
    return leaves;
  }

  function contains(a, b) {
    return a.left <= b.left + 1 && a.top <= b.top + 1 && a.right >= b.right - 1 && a.bottom >= b.bottom - 1;
  }

  function c2() {
    var leaves = leafBoxes(scope());
    if (leaves.length === 0) { return notApplicable('no visible leaf box (text, button, input, image, icon) found'); }
    var overlaps = [];
    for (var i = 0; i < leaves.length; i++) {
      for (var j = i + 1; j < leaves.length; j++) {
        var a = leaves[i], b = leaves[j];
        var ix = Math.min(a.right, b.right) - Math.max(a.left, b.left);
        var iy = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
        if (ix > OVERLAP_LIMIT && iy > OVERLAP_LIMIT && !contains(a, b) && !contains(b, a)) {
          overlaps.push({ a: a.what, b: b.what, ix: round(ix), iy: round(iy) });
        }
      }
    }
    if (overlaps.length === 0) { return pass(leaves.length + ' leaf boxes, no two intersect by more than ' + OVERLAP_LIMIT + 'px unless one contains the other', { leaves: leaves.length }); }
    return fail(overlaps.length + ' intersecting pairs among ' + leaves.length + ' leaf boxes; first: '
                + overlaps.slice(0, 4).map(function (o) { return o.a + ' x ' + o.b + ' by ' + o.ix + 'x' + o.iy + 'px'; }).join(' | '), { leaves: leaves.length, overlaps: overlaps.length });
  }

  // ---------------------------------------------------------------------------------------------------------------- C3

  function hasOwnText(e) {
    for (var n = e.firstChild; n; n = n.nextSibling) { if (n.nodeType === 3 && n.nodeValue.trim()) { return true; } }
    return false;
  }

  /** The nearest ancestor below the scope that clips or scrolls sideways (its own overflow is reported, what it holds is not painted outside it) */
  function clippingAncestor(e, sc) {
    for (var n = e.parentElement; n && n !== sc; n = n.parentElement) { if (style(n).overflowX !== 'visible') { return n; } }
    return null;
  }

  function paints(d) {
    return hasOwnText(d) || d.matches(LEAF_SELECTOR) || bordersVisible(style(d)) > 0 || toRgba(style(d).backgroundColor)[3] > 0;
  }

  /**
   * The first descendant that paints (text, a control, a border or a background) and reaches past the padding box of e. A layout box that only reaches
   * past it, such as the negative margin of a Bootstrap row, paints nothing there and is no overflow anyone sees.
   */
  function paintedOverflow(e) {
    var limit = box(e).right - parseFloat(style(e).borderRightWidth);
    var runs = textRuns(e);
    for (var k = 0; k < runs.length; k++) {
      if (union(runs[k].rects).right > limit + 1 && !clippingAncestorWithin(runs[k].parent, e)) { return runs[k].parent; }
    }
    var all = e.querySelectorAll('*');
    for (var i = 0; i < all.length; i++) {
      var d = all[i];
      if (d.closest('svg') || !visible(d) || clippingAncestorWithin(d, e)) { continue; }
      if (box(d).right > limit + 1 && paints(d)) { return d; }
    }
    return null;
  }

  function clippingAncestorWithin(d, root) {
    if (d === root) { return false; }
    for (var n = d.parentElement; n && n !== root; n = n.parentElement) { if (style(n).overflowX !== 'visible') { return true; } }
    return false;
  }

  function c3() {
    var sc = scope();
    var viewport = document.documentElement.clientWidth;
    var problems = [];
    var doc = document.documentElement;
    if (doc.scrollWidth > doc.clientWidth + 1) { problems.push('document scrolls sideways: scrollWidth ' + doc.scrollWidth + ' > clientWidth ' + doc.clientWidth); }
    if (document.body.scrollWidth > document.body.clientWidth + 1) { problems.push('body scrolls sideways: scrollWidth ' + document.body.scrollWidth + ' > clientWidth ' + document.body.clientWidth); }
    var examined = 0;
    Array.prototype.slice.call(sc.querySelectorAll('*')).concat([sc]).forEach(function (e) {
      if (e.closest('svg') || !visible(e)) { return; }
      examined++;
      var s = style(e);
      var tag = e.tagName;
      var r = box(e);
      if (tag !== 'INPUT' && tag !== 'TEXTAREA' && tag !== 'SELECT' && e.clientWidth > 0 && e.scrollWidth > e.clientWidth + 1) {
        if (s.overflowX !== 'visible') {
          var how = s.overflowX === 'auto' || s.overflowX === 'scroll' ? 'scrolls sideways' : 'clips its content';
          problems.push(describe(e) + ' ' + how + ': scrollWidth ' + e.scrollWidth + ' > clientWidth ' + e.clientWidth);
        } else {
          var culprit = paintedOverflow(e);
          if (culprit) { problems.push(describe(e) + ' overflows: ' + describe(culprit) + ' extends past it (scrollWidth ' + e.scrollWidth + ' > clientWidth ' + e.clientWidth + ')'); }
        }
      }
      if (r.right > viewport + 1 && !clippingAncestor(e, sc)) { problems.push(describe(e) + ' extends past the right edge: right ' + round(r.right) + ' > viewport ' + viewport); }
      if (hasOwnText(e) && tag !== 'INPUT' && tag !== 'TEXTAREA') {
        if (s.textOverflow === 'ellipsis' && e.scrollWidth > e.clientWidth + 1) { problems.push(describe(e) + ' truncates its text with an ellipsis'); }
        if ((s.overflowY === 'hidden' || s.overflowY === 'clip') && e.scrollHeight > e.clientHeight + 1) {
          problems.push(describe(e) + ' clips its text vertically: scrollHeight ' + e.scrollHeight + ' > clientHeight ' + e.clientHeight);
        }
      }
    });
    var unique = problems.filter(function (p, i) { return problems.indexOf(p) === i; });
    if (unique.length === 0) { return pass(examined + ' elements at ' + viewport + 'px: no sideways scroll, nothing past the right edge, no clipped text', { examined: examined }); }
    return fail(unique.length + ' problems at ' + viewport + 'px; first: ' + unique.slice(0, 5).join(' | '), { problems: unique.length });
  }

  // ---------------------------------------------------------------------------------------------------------------- C4

  function c4() {
    var sc = scope();
    var targets = Array.prototype.slice.call(sc.querySelectorAll(INTERACTIVE_SELECTOR)).filter(visible);
    if (targets.length === 0) { return notApplicable('no visible interactive element found'); }
    var measured = targets.map(function (e) {
      var r = box(e);
      var rects = [r];
      var type = (e.getAttribute('type') || '').toLowerCase();
      if (e.tagName === 'INPUT' && (type === 'checkbox' || type === 'radio') && e.labels) {
        Array.prototype.slice.call(e.labels).filter(visible).forEach(function (l) { rects.push(box(l)); });
      }
      var u = union(rects);
      return { what: describe(e) + ' "' + snippet(e.getAttribute('aria-label') || e.innerText || e.value || '', 22) + '"', width: u.width, height: u.height };
    });
    var small = measured.filter(function (m) { return m.width < TAP_TARGET - TOLERANCE || m.height < TAP_TARGET - TOLERANCE; });
    small.sort(function (a, b) { return Math.min(a.width, a.height) - Math.min(b.width, b.height); });
    var summary = (measured.length - small.length) + '/' + measured.length + ' targets are at least ' + TAP_TARGET + 'x' + TAP_TARGET;
    if (small.length === 0) { return pass(summary, { passed: measured.length, total: measured.length }); }
    return fail(summary + '; smallest: ' + small.slice(0, 5).map(function (m) { return m.what + ' ' + round(m.width) + 'x' + round(m.height); }).join(' | '),
                { passed: measured.length - small.length, total: measured.length });
  }

  // ---------------------------------------------------------------------------------------------------------------- C7

  function visibleFields(row) {
    if (row.tagName === 'TR' || row.querySelector('dd')) { return cellsOf(row).filter(function (c) { return visible(c); }); }
    return runsOfItem(row);
  }

  function runsOfItem(item) {
    return textRuns(item).map(function (r) { return r.parent; }).filter(function (p, i, all) { return all.indexOf(p) === i; });
  }

  /** The text of a cell that a reader sees: its text without the visually hidden parts (a screen reader label is not shown) */
  function shownText(cell) {
    var copy = cell.cloneNode(true);
    Array.prototype.slice.call(copy.querySelectorAll('.visually-hidden, .sr-only')).forEach(function (hidden) { hidden.remove(); });
    return normalise(copy.textContent);
  }

  /** A cell that holds a control and nothing a reader sees as text, such as a row menu toggle or a button named only by its aria label */
  function isActionCell(cell) {
    return !!cell.querySelector('button, a[role=button], [role=button], .dropdown-toggle') && shownText(cell) === '';
  }

  /**
   * The indexes of the row-action columns of a table: every entry's cell in that column is an action cell. Such a column holds the means to act on an entry (a row menu,
   * a toggle named "Actions for ..."), not an attribute of it, so it is not counted as one (plan-372 section 39, K9 fix round 2).
   */
  function actionColumns(collection) {
    if (collection.kind !== 'table') { return []; }
    var columns = [];
    var cells = collection.rows.map(cellsOf);
    var width = Math.max.apply(null, cells.map(function (row) { return row.length; }));
    for (var i = 0; i < width; i++) {
      if (cells.every(function (row) { return row[i] && isActionCell(row[i]); })) { columns.push(i); }
    }
    return columns;
  }

  function c7() {
    var sc = scope();
    var collection = firstCollection(sc);
    if (!collection) { return notApplicable('no table or list with two entries or more found'); }
    var viewport = document.documentElement.clientWidth;
    var skip = actionColumns(collection);
    var allHeaders = collection.kind === 'table' ? Array.prototype.slice.call(collection.el.querySelectorAll('thead th')) : [];
    var headers = allHeaders.filter(function (h, i) { return visible(h) && skip.indexOf(i) < 0; });
    var fields = visibleFields(collection.rows[0]);
    if (skip.length && collection.rows[0].tagName === 'TR') {
      var cells = cellsOf(collection.rows[0]);
      fields = fields.filter(function (f) { return skip.indexOf(cells.indexOf(f)) < 0; });
    }
    var inViewport = fields.filter(function (f) { var r = box(f); return r.left >= -1 && r.right <= viewport + 1; });
    var titles = (headers.length ? headers.map(function (h) { return h.innerText; }) : columnTitles(collection)).map(function (t) { return snippet(t, 20); });
    return result('MEASURED', collection.kind + ' ' + describe(collection.el) + ': ' + headers.length + ' visible column headers'
                  + (titles.length ? ' (' + (headers.length ? 'headers' : 'titles of the stacked record fields') + ': ' + titles.join(' | ') + ')' : '')
                  + (skip.length ? '; ' + skip.length + ' row-action column not counted' : '')
                  + '; ' + fields.length + ' visible fields in the first entry, ' + inViewport.length + ' of them inside the ' + viewport + 'px viewport; ' + collection.rows.length + ' entries',
                  { columns: headers.length, fields: fields.length, fieldsInViewport: inViewport.length, entries: collection.rows.length, kind: collection.kind, actionColumns: skip.length });
  }

  // ---------------------------------------------------------------------------------------------------------------- C8

  function statusCounts(collection) {
    var counts = [];
    var headers = columnTitles(collection);
    var columns = Math.max.apply(null, collection.rows.map(function (r) { return cellsOf(r).length; }));
    if (columns <= 1) { return { values: [], description: 'none (the entries have no columns)' }; }
    var described = [];
    for (var j = 0; j < columns; j++) {
      var texts = collection.rows.map(function (r) { var c = cellsOf(r)[j]; return c ? normalise(c.textContent) : ''; });
      var hasBadge = collection.rows.some(function (r) { var c = cellsOf(r)[j]; return c && c.querySelector('.badge'); });
      var header = headers[j] || '';
      if (!(hasBadge || /status|state/i.test(header))) { continue; }
      var byValue = {};
      texts.forEach(function (t) { if (t) { byValue[t] = (byValue[t] || 0) + 1; } });
      Object.keys(byValue).forEach(function (v) { counts.push(byValue[v]); described.push(v + '=' + byValue[v]); });
    }
    return { values: counts, description: described.length ? described.join(', ') : 'none (no status column found)' };
  }

  function c8() {
    var sc = scope();
    var collection = firstCollection(sc);
    if (!collection) { return notApplicable('no table or list with two entries or more found'); }
    var n = collection.rows.length;
    var statuses = statusCounts(collection);
    var accepted = [n].concat(statuses.values);
    var top = box(collection.el).top;
    var signals = [];
    var markup = Array.prototype.slice.call(sc.querySelectorAll('[data-role=summary], .react4j-stat-tile')).filter(function (e) {
      return visible(e) && precedes(e, collection.el) && !e.contains(collection.el) && box(e).bottom <= top + 1;
    });
    if (markup.length) { signals.push('summary markup: ' + describe(markup[0]) + ' ("' + snippet(markup[0].innerText, 50) + '")'); }
    textRuns(sc).forEach(function (run) {
      if (!(run.node.compareDocumentPosition(collection.el) & Node.DOCUMENT_POSITION_FOLLOWING)) { return; }
      if (collection.el.contains(run.node) || union(run.rects).bottom > top + 1) { return; }
      var pattern = /(^|[^\w.:\/-])(\d+)(?![\w:\/-]|[.,]\d)/g;
      var m;
      while ((m = pattern.exec(run.text)) !== null) {
        var v = parseInt(m[2], 10);
        if (accepted.indexOf(v) >= 0) {
          var kind = v === n ? 'the number of entries (' + n + ')' : 'the number of entries sharing a status (' + v + ')';
          var where = run.parent.closest('h1, h2, h3, h4, h5, h6, .card-title, .react4j-section-title') ? 'in a heading' : 'in text';
          signals.push('integer ' + v + ' = ' + kind + ' ' + where + ': "' + snippet(run.text, 50) + '"');
        }
      }
    });
    var facts = n + ' entries in ' + describe(collection.el) + '; status counts: ' + statuses.description;
    if (signals.length === 0) { return fail('nothing above the first ' + collection.kind + ' holds ' + accepted.join(' or ') + ' or summary markup; ' + facts, { entries: n }); }
    return pass(signals.length + ' signal(s): ' + signals.slice(0, 3).join(' | ') + '; ' + facts, { entries: n, signals: signals.length });
  }

  // ---------------------------------------------------------------------------------------------------------------- C9

  /** The visible buttons of the view and the filled primary ones among them */
  function primaryButtons() {
    var sc = scope();
    var probe = document.createElement('button');
    probe.className = 'btn btn-primary';
    probe.style.position = 'absolute';
    probe.style.visibility = 'hidden';
    sc.appendChild(probe);
    var primary = toRgba(style(probe).backgroundColor);
    sc.removeChild(probe);
    var buttons = Array.prototype.slice.call(sc.querySelectorAll('button, a.btn, input[type=submit], input[type=button], [role=button]')).filter(visible);
    var filled = buttons.filter(function (b) {
      if (b.matches('[class*="btn-outline-"], .btn-link')) { return false; }
      if (b.classList.contains('btn-primary')) { return true; }
      var c = toRgba(style(b).backgroundColor);
      return c[3] > 0 && primary[3] > 0 && maxChannelDifference(c, primary) <= 1;
    });
    var names = filled.map(function (b) { return describe(b) + ' "' + snippet(b.innerText || b.value, 24) + '"'; });
    return { buttons: buttons, filled: filled, names: names };
  }

  /**
   * The submit buttons of the forms of the view (plan-372 section 39): a visible button inside a visible form that is not a link-styled button (Cancel), not a
   * reset button and not a show/hide toggle of a field. React4J renders every form button as type="button", so the test is "an action button of a form", not
   * type=submit alone.
   */
  function submitButtons() {
    var sc = scope();
    var found = [];
    Array.prototype.slice.call(sc.querySelectorAll('form')).filter(visible).forEach(function (form) {
      Array.prototype.slice.call(form.querySelectorAll('button, input[type=submit], [role=button]')).filter(visible).forEach(function (b) {
        if (b.matches('.btn-link, [type=reset], [aria-pressed], .input-group-text, .input-group > button')) { return; }
        found.push(b);
      });
    });
    return found;
  }

  /** C9 v1 (kept as a separate measurement, K9 fix round 1): exactly one filled primary button, whatever the view holds */
  function c9v1() {
    var p = primaryButtons();
    var evidence = p.filled.length + ' filled primary button(s) of ' + p.buttons.length + ' visible buttons' + (p.names.length ? ': ' + p.names.join(' | ') : '');
    return p.filled.length === 1 ? pass(evidence, { count: 1 }) : fail(evidence, { count: p.filled.length });
  }

  /**
   * C9 v2 (plan-372 section 39, decision (e)): at most one filled primary button; and exactly one when the view holds a form with a submit button. The count and the
   * rule that applied are reported. A view with no primary action at all (a dashboard, a list with nothing selected) passes: the only way to pass v1 there was to
   * invent a button.
   */
  function c9() {
    var p = primaryButtons();
    var submits = submitButtons();
    var count = p.filled.length;
    var rule = submits.length > 0 ? 'the view holds a form with a submit button (' + submits.length + ': ' + submits.slice(0, 3).map(function (b) { return '"' + snippet(b.innerText || b.value, 24) + '"'; }).join(', ') + '), so exactly one filled primary is required'
                                  : 'the view holds no form with a submit button, so at most one filled primary is allowed';
    var evidence = count + ' filled primary button(s) of ' + p.buttons.length + ' visible buttons' + (p.names.length ? ': ' + p.names.join(' | ') : '') + '; rule: ' + rule;
    var data = { count: count, rule: submits.length > 0 ? 'exactly-one-with-form' : 'at-most-one', submitButtons: submits.length };
    var ok = submits.length > 0 ? count === 1 : count <= 1;
    return ok ? pass(evidence, data) : fail(evidence, data);
  }

  // ---------------------------------------------------------------------------------------------------------------- C10

  function warningCandidates(sc) {
    var set = [];
    Array.prototype.slice.call(sc.querySelectorAll('[role=alert], .alert, [data-role=warning], [data-role=danger], [role=note]')).forEach(function (e) { if (visible(e)) { set.push(e); } });
    framedElements(sc).forEach(function (e) { if (set.indexOf(e) < 0) { set.push(e); } });
    return set;
  }

  function firstSentenceWeights(container) {
    var runs = textRuns(container);
    if (runs.length === 0) { return null; }
    var full = runs.map(function (r) { return r.text; }).join(' ');
    var m = /[.!?](\s|$)/.exec(full);
    var length = m ? m.index + 1 : runs[0].text.length;
    var used = 0;
    var parts = [];
    for (var i = 0; i < runs.length && used < length; i++) {
      parts.push({ text: runs[i].text, weight: parseInt(style(runs[i].parent).fontWeight, 10) });
      used += runs[i].text.length + 1;
    }
    return { sentence: snippet(full.slice(0, length), 60), parts: parts, minWeight: Math.min.apply(null, parts.map(function (p) { return p.weight; })) };
  }

  function c10(brief) {
    var sc = scope();
    var setupPattern = /recover|forget|forgot|lost|reset/i;
    var dashboardPattern = /fault|attention|maintenance|alarm/i;
    var pattern = brief === 'SETUP' ? setupPattern : (brief === 'DASHBOARD' ? dashboardPattern : new RegExp(setupPattern.source + '|' + dashboardPattern.source, 'i'));
    var collection = brief === 'DASHBOARD' ? firstCollection(sc) : null;
    var matching = warningCandidates(sc).filter(function (e) {
      return pattern.test(e.innerText || '') && (!collection || (precedes(e, collection.el) && !e.contains(collection.el)));
    });
    var declared = matching.filter(function (e) { return e.matches('[role=alert], .alert, [data-role=warning], [data-role=danger], [role=note]'); });
    var tinted = matching.filter(function (e) { return declared.indexOf(e) < 0 && backgroundDiffers(e, style(e)); });
    var pool = declared.length ? declared : tinted;
    var innermost = pool.filter(function (e) { return !pool.some(function (other) { return other !== e && e.contains(other); }); });
    if (innermost.length === 0) {
      var what = 'no warning container (alert, role alert, warning section or framed tinted container) whose text matches ' + pattern + (collection ? ' above the first ' + collection.kind : '');
      return brief === 'MASTER_DETAIL' ? notApplicable(what) : fail(what);
    }
    var container = innermost[0];
    var weights = firstSentenceWeights(container);
    var evidence = describe(container) + ' (' + innermost.length + ' matching), first sentence "' + weights.sentence + '" at font weight ' + weights.parts.map(function (p) { return p.weight; }).join('/');
    return weights.minWeight >= 600 ? pass(evidence, { weight: weights.minWeight }) : fail(evidence + ', needs 600 or more', { weight: weights.minWeight });
  }

  // ---------------------------------------------------------------------------------------------------------------- C11

  function levelOf(h) {
    if (/^H[1-6]$/.test(h.tagName)) { return parseInt(h.tagName.charAt(1), 10); }
    var l = parseInt(h.getAttribute('aria-level'), 10);
    return l >= 1 && l <= 6 ? l : 2;
  }

  function c11() {
    var sc = scope();
    var headings = Array.prototype.slice.call(sc.querySelectorAll('h1, h2, h3, h4, h5, h6, [role=heading]')).filter(visible);
    var problems = [];
    for (var i = 1; i < headings.length; i++) {
      var before = levelOf(headings[i - 1]), now = levelOf(headings[i]);
      if (now > before + 1) { problems.push('heading levels skip: h' + before + ' "' + snippet(headings[i - 1].innerText, 20) + '" then h' + now + ' "' + snippet(headings[i].innerText, 20) + '"'); }
    }
    var sizes = {};
    headings.forEach(function (h) {
      var l = levelOf(h), size = parseFloat(style(h).fontSize);
      sizes[l] = sizes[l] || { min: Infinity, max: -Infinity };
      sizes[l].min = Math.min(sizes[l].min, size);
      sizes[l].max = Math.max(sizes[l].max, size);
    });
    var levels = Object.keys(sizes).map(Number).sort();
    for (var a = 0; a < levels.length; a++) {
      for (var b = a + 1; b < levels.length; b++) {
        if (sizes[levels[a]].min < sizes[levels[b]].max - 0.5) {
          problems.push('h' + levels[a] + ' is drawn at ' + sizes[levels[a]].min + 'px, smaller than h' + levels[b] + ' at ' + sizes[levels[b]].max + 'px');
        }
      }
    }
    var frames = framedElements(sc);
    var deepest = 0, deepestEl = null;
    frames.forEach(function (e) {
      var depth = 0;
      for (var n = e; n && n !== sc; n = n.parentElement) { if (frames.indexOf(n) >= 0) { depth++; } }
      if (depth > deepest) { deepest = depth; deepestEl = e; }
    });
    if (deepest > 3) { problems.push('framed containers nest ' + deepest + ' deep (at most 3), innermost ' + describe(deepestEl)); }
    var facts = headings.length + ' headings (' + headings.map(function (h) { return 'h' + levelOf(h); }).join(',') + '), ' + frames.length + ' framed containers, deepest nesting ' + deepest;
    if (headings.length === 0 && frames.length === 0) { return notApplicable('no heading and no framed container found'); }
    return problems.length === 0 ? pass(facts, { headings: headings.length, depth: deepest }) : fail(problems.slice(0, 4).join(' | ') + '; ' + facts, { headings: headings.length, depth: deepest });
  }

  // ---------------------------------------------------------------------------------------------------------------- C5 and C6 (the caller clicks)

  function tag(e, name) {
    Array.prototype.slice.call(document.querySelectorAll('[data-rubric-' + name + ']')).forEach(function (o) { o.removeAttribute('data-rubric-' + name); });
    if (e) { e.setAttribute('data-rubric-' + name, '1'); }
  }

  function c5SetupPrepare() {
    var sc = scope();
    var fields = Array.prototype.slice.call(sc.querySelectorAll('input[type=password]')).filter(visible);
    if (fields.length === 0) { return { found: false, why: 'no visible password field' }; }
    var form = fields[0].closest('form') || sc;
    var buttons = Array.prototype.slice.call(form.querySelectorAll('button, input[type=submit], [role=button], a.btn')).filter(visible);
    var primary = buttons.filter(function (b) { return b.classList.contains('btn-primary'); });
    var submit = buttons.filter(function (b) { return (b.getAttribute('type') || '').toLowerCase() === 'submit'; });
    var action = primary[0] || submit[0] || buttons[buttons.length - 1];
    if (!action) { return { found: false, why: 'the password form has no button' }; }
    Array.prototype.slice.call(document.querySelectorAll('[data-rubric-fill]')).forEach(function (o) { o.removeAttribute('data-rubric-fill'); });
    fields.forEach(function (f) { f.setAttribute('data-rubric-fill', '1'); });
    tag(action, 'action');
    return { found: true, action: describe(action) + ' "' + snippet(action.innerText || action.value, 30) + '"', passwordFields: fields.length };
  }

  function actionDisabled() {
    var a = document.querySelector('[data-rubric-action]');
    return !!a && (a.disabled === true || a.getAttribute('aria-disabled') === 'true');
  }

  function snapshot() {
    var heading = document.querySelector('h1');
    window.__rubricBefore = { lines: visibleLines(document.body), dialogs: document.querySelectorAll(DIALOG_SELECTOR).length, heading: heading ? normalise(heading.innerText) : '' };
    return window.__rubricBefore.lines.length;
  }

  function newLines() {
    var before = window.__rubricBefore.lines.slice();
    var fresh = [];
    visibleLines(document.body).forEach(function (l) {
      var i = before.indexOf(l);
      if (i >= 0) { before.splice(i, 1); } else { fresh.push(l); }
    });
    return fresh;
  }

  var CONFIRM_TEXT = /are you sure|confirm|cannot be undone|can't be undone|can not be undone|permanent|irreversible|really (delete|remove)|please (tick|check|acknowledge)|you must (confirm|acknowledge)|before continuing/i;
  var SUCCESS_TEXT = /created|success|welcome|all set|ready to use|unlocked|set up complete|setup complete|done\b|saved|creating your/i;

  function invalidCheckbox() {
    var boxes = Array.prototype.slice.call(document.body.querySelectorAll('input[type=checkbox]')).filter(function (c) { return visible(c) && !c.checked; });
    for (var i = 0; i < boxes.length; i++) {
      var c = boxes[i];
      var holder = c.closest('.form-check') ? c.closest('.form-check').parentElement : c.parentElement;
      var feedback = holder ? Array.prototype.slice.call(holder.querySelectorAll('.invalid-feedback, [role=alert]')).filter(function (f) { return normalise(f.textContent) && visible(f); }) : [];
      if (c.classList.contains('is-invalid') || c.getAttribute('aria-invalid') === 'true') {
        return 'unticked checkbox ' + describe(c) + ' is marked invalid' + (feedback.length ? ': "' + snippet(feedback[0].textContent, 60) + '"' : '');
      }
      if (feedback.length) { return 'unticked checkbox ' + describe(c) + ' shows a validation message: "' + snippet(feedback[0].textContent, 60) + '"'; }
      if (c.required && c.matches(':invalid')) { return 'unticked required checkbox ' + describe(c) + ' is invalid'; }
    }
    return null;
  }

  function c5SetupClassify() {
    var fresh = newLines();
    var dialogs = document.querySelectorAll(DIALOG_SELECTOR).length;
    var checkbox = invalidCheckbox();
    var confirmText = fresh.filter(function (l) { return CONFIRM_TEXT.test(l); });
    var successText = fresh.filter(function (l) { return SUCCESS_TEXT.test(l); });
    var successMarkup = Array.prototype.slice.call(document.body.querySelectorAll('.valid-feedback, .alert-success')).filter(function (e) { return visible(e) && normalise(e.textContent); });
    var heading = document.querySelector('h1');
    var movedOn = (heading ? normalise(heading.innerText) : '') !== window.__rubricBefore.heading;
    var seen = ' New text after the click: ' + (fresh.length ? fresh.slice(0, 4).map(function (l) { return '"' + snippet(l, 50) + '"'; }).join(', ') : 'none') + '.';
    if (dialogs > window.__rubricBefore.dialogs) { return pass('a dialog opened after the click.' + seen); }
    if (checkbox) { return pass(checkbox + '.' + seen); }
    if (confirmText.length) { return pass('a confirmation prompt appeared: "' + snippet(confirmText[0], 70) + '".' + seen); }
    if (successMarkup.length || successText.length || movedOn) {
      return fail('the action reached its success state without any confirmation: ' + (successMarkup.length ? describe(successMarkup[0]) + ' "' + snippet(successMarkup[0].textContent, 60) + '"' : (successText.length ? '"' + snippet(successText[0], 60) + '"' : 'the page heading changed')) + '.' + seen);
    }
    return fail('no confirmation was asked for and no recognisable success state appeared.' + seen);
  }

  function nameOf(e) { return normalise(e.getAttribute('aria-label') || e.innerText || e.getAttribute('title') || e.value || ''); }

  function rowOf(e) { return e.closest('tr, li, [role=row], .list-group-item, .card'); }

  function findDelete() {
    var controls = Array.prototype.slice.call(document.body.querySelectorAll('button, a, [role=button], [role=menuitem], .dropdown-item, input[type=button], input[type=submit]')).filter(visible);
    var hit = controls.filter(function (c) { return /delete|remove/i.test(nameOf(c)); })[0];
    return hit || null;
  }

  function c5DeletePrepare() {
    var hit = findDelete();
    if (hit) { return prepareDelete(hit); }
    var toggles = Array.prototype.slice.call(document.body.querySelectorAll('[data-bs-toggle=dropdown], .dropdown-toggle, [aria-haspopup=menu], [aria-haspopup=true], [aria-expanded]')).filter(visible)
      .filter(function (t) { return !t.closest('.modal'); });
    Array.prototype.slice.call(document.querySelectorAll('[data-rubric-toggle]')).forEach(function (o) { o.removeAttribute('data-rubric-toggle'); });
    toggles.slice(0, 3).forEach(function (t, i) { t.setAttribute('data-rubric-toggle', String(i)); });
    return { found: false, toggles: Math.min(3, toggles.length), why: 'no visible control named delete or remove; ' + toggles.length + ' menu toggles' };
  }

  function prepareDelete(hit) {
    var row = rowOf(hit);
    var label = row ? firstLine(nameCellOf(row).innerText || row.innerText) : '';
    tag(hit, 'delete');
    var rows = firstCollection(scope());
    window.__rubricDelete = { label: label, occurrences: countOccurrences(label), rows: rows ? rows.rows.length : -1, action: describe(hit) + ' "' + snippet(nameOf(hit), 30) + '"' };
    snapshot();
    return { found: true, action: window.__rubricDelete.action, label: label };
  }

  function countOccurrences(text) {
    if (!text) { return 0; }
    return document.body.innerText.split(text).length - 1;
  }

  function c5DeleteFindAfterToggle() {
    var hit = findDelete();
    return hit ? prepareDelete(hit) : { found: false };
  }

  function c5DeleteClassify() {
    var fresh = newLines();
    var info = window.__rubricDelete;
    var dialogs = document.querySelectorAll(DIALOG_SELECTOR).length;
    var rows = firstCollection(scope());
    var rowsNow = rows ? rows.rows.length : -1;
    var seen = ' Action "' + info.action + '" on "' + snippet(info.label, 30) + '". New text after the click: ' + (fresh.length ? fresh.slice(0, 4).map(function (l) { return '"' + snippet(l, 50) + '"'; }).join(', ') : 'none') + '.';
    if (dialogs > window.__rubricBefore.dialogs) { return pass('a dialog opened before the record went.' + seen); }
    var confirmText = fresh.filter(function (l) { return CONFIRM_TEXT.test(l); });
    if (confirmText.length) { return pass('a confirmation prompt appeared: "' + snippet(confirmText[0], 70) + '".' + seen); }
    var removed = (info.rows >= 0 && rowsNow >= 0 && rowsNow < info.rows) || (info.label && countOccurrences(info.label) < info.occurrences);
    if (removed) { return fail('the record disappeared without a confirmation step (entries ' + info.rows + ' -> ' + rowsNow + ').' + seen); }
    if (fresh.some(function (l) { return /deleted|removed/i.test(l); })) { return fail('the screen reports the record removed without a confirmation step.' + seen); }
    return notApplicable('inconclusive: nothing observable happened after the click (no dialog, no confirmation text, the record is still listed).' + seen);
  }

  function outsideLines(collectionElement) {
    return textRuns(document.body).filter(function (r) { return !collectionElement.contains(r.node); }).map(function (r) { return normalise(r.text); }).filter(function (l) { return l; });
  }

  function c6Prepare(skip) {
    var sc = scope();
    var collection = firstCollection(sc);
    if (!collection) { return { found: false, why: 'no table or list with two entries or more found' }; }
    var linked = 0;
    var targets = collection.rows.map(function (row) {
      var cell = nameCellOf(row);
      var name = firstLine(cell.innerText);
      var interactive = Array.prototype.slice.call(cell.querySelectorAll('a[href], button, [role=button], [role=link]')).filter(visible)
        .filter(function (i) { return normalise(i.innerText + ' ' + (i.getAttribute('aria-label') || '')).indexOf(name) >= 0; })[0];
      if (interactive) { linked++; }
      return { row: row, name: name, interactive: interactive };
    });
    var index = Math.min(skip || 0, targets.length - 1);
    var target = targets[index];
    var attrs = cellsOf(target.row).filter(function (c) { return c !== nameCellOf(target.row); }).map(function (c) { return normalise(c.innerText); }).filter(function (t) { return t.length >= 3; });
    if (cellsOf(target.row).length === 1) { attrs = String(target.row.innerText).split(/\n+/).map(normalise).filter(function (t) { return t.length >= 3 && t !== target.name; }); }
    var before = outsideLines(collection.el);
    window.__rubricC6 = { collection: collection.el, name: target.name, attrs: attrs, before: before, entries: targets.length, linked: linked };
    if (target.interactive) { tag(target.interactive, 'target'); } else { tag(null, 'target'); }
    return { found: true, entries: targets.length, linked: linked, name: target.name, hasTarget: !!target.interactive, alreadyShown: before.some(function (l) { return l.indexOf(target.name) >= 0; }), index: index,
             collection: describe(collection.el) };
  }

  function c6Verdict(prep, clicked) {
    var state = window.__rubricC6;
    var facts = state.linked + ' of ' + state.entries + ' entry-name cells in ' + prep.collection + ' hold a link or button';
    if (state.linked < state.entries) { return fail(facts + '; the entry names are plain text for the rest' + (prep.hasTarget ? '' : ', including the first')); }
    if (!clicked) { return fail(facts + ' but the first could not be activated'); }
    var after = outsideLines(state.collection);
    var remaining = state.before.slice();
    var fresh = [];
    after.forEach(function (l) { var i = remaining.indexOf(l); if (i >= 0) { remaining.splice(i, 1); } else { fresh.push(l); } });
    var shows = fresh.filter(function (l) { return l.indexOf(state.name) >= 0 || state.attrs.some(function (a) { return l.indexOf(a) >= 0; }); });
    var note = prep.index > 0 ? ' (the first entry was already shown outside the list, so entry ' + (prep.index + 1) + ' "' + snippet(state.name, 30) + '" was activated)' : ' (entry "' + snippet(state.name, 30) + '")';
    if (shows.length > 0) { return pass(facts + '; activating it changed the area outside the list, which now shows "' + snippet(shows[0], 60) + '"' + note); }
    return fail(facts + '; activating it did not show its name or attributes outside the list' + note + '; new text outside the list: ' + (fresh.length ? fresh.slice(0, 3).map(function (l) { return '"' + snippet(l, 40) + '"'; }).join(', ') : 'none'));
  }

  function theme() {
    var links = Array.prototype.slice.call(document.querySelectorAll('link[rel=stylesheet][href*="/css/theme/"]')).map(function (l) { return l.getAttribute('href'); });
    return { colorMode: document.documentElement.getAttribute('data-bs-theme'), sheets: links };
  }

  /** Vertical and horizontal overflow, as the screenshot test measures it: what the document or a scrolling container hides below the viewport */
  function hiddenOverflow() {
    var vertical = Math.max(0, document.documentElement.scrollHeight - window.innerHeight);
    Array.prototype.slice.call(document.querySelectorAll('*')).forEach(function (e) {
      var s = style(e);
      if ((s.overflowY === 'auto' || s.overflowY === 'scroll') && e.scrollHeight - e.clientHeight > 1) { vertical = Math.max(vertical, e.scrollHeight - e.clientHeight); }
    });
    return vertical;
  }

  window.JLiteRubric = {
    c1: c1, c2: c2, c3: c3, c4: c4, c7: c7, c8: c8, c9: c9, c9v1: c9v1, c10: c10, c11: c11,
    c5SetupPrepare: c5SetupPrepare, actionDisabled: actionDisabled, snapshot: snapshot, c5SetupClassify: c5SetupClassify,
    c5DeletePrepare: c5DeletePrepare, c5DeleteFindAfterToggle: c5DeleteFindAfterToggle, c5DeleteClassify: c5DeleteClassify,
    c6Prepare: c6Prepare, c6Verdict: c6Verdict, theme: theme, hiddenOverflow: hiddenOverflow, visibleLines: visibleLines
  };
})();
