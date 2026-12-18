import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";
import { lastSummaryItemClass, lookOf, SECTION_ROLES } from "./Section";

// Explicit factory mock, same reason as in Page.test.tsx (axios ESM build is not transformable).
jest.mock("../../backend/Backend", () => ({
    Backend: {
        uploadFile: jest.fn(),
        sendEvent: jest.fn(),
        getUI: jest.fn(),
        getUISubNode: jest.fn(),
        fetchData: jest.fn()
    },
    BackendUri: {
        URI_UI: "ui",
        URI_UI_HANDLER: "ui/event",
        URI_UI_DATA_SOURCE: "ui/data/query",
        URI_UPLOAD: "ui/upload",
        resolve: jest.fn((uri: string) => uri)
    }
}));

// The real Renderer is used throughout (no mock of it): the dispatch is part of what is pinned.
function renderNode(node: Node): HTMLElement
{
    return render(<>{Renderer.render(node)}</>).container;
}

// The Renderer stamps data-location on the root element of a node; it is not part of what these tests pin.
function html(container: HTMLElement): string
{
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

function textNode(text: string): Node
{
    return { target: [], type: "TEXT", texts: [{ DEFAULT: text }] } as unknown as Node;
}

function sectionNode(overrides: Record<string, unknown> = {}): Node
{
    return {
        target: [],
        type: "SECTION",
        level: 1,
        headingId: "react4j-section-heading-x",
        title: { DEFAULT: "Master password" },
        subtitle: { DEFAULT: "Choose it well." },
        actions: [textNode("act")],
        content: [textNode("one"), textNode("two")],
        ...overrides
    } as unknown as Node;
}

test("a full section renders exactly the contracted markup, each content child in its own block", () => {
    expect(html(renderNode(sectionNode()))).toBe(
        "<section class=\"react4j-section card\" data-level=\"1\" aria-labelledby=\"react4j-section-heading-x\">"
        + "<div class=\"react4j-section-body card-body p-3 p-md-4\">"
        + "<header class=\"react4j-section-header d-flex flex-wrap align-items-start justify-content-between gap-2 mb-3\">"
        + "<div class=\"react4j-section-heading\">"
        + "<h2 id=\"react4j-section-heading-x\" class=\"react4j-section-title fs-5 fw-semibold m-0 p-0\">Master password</h2>"
        + "<p class=\"react4j-section-subtitle text-body-secondary mt-1 mb-0\">Choose it well.</p>"
        + "</div>"
        + "<div class=\"react4j-section-actions d-flex flex-wrap gap-2\"><span>act</span></div>"
        + "</header>"
        + "<div class=\"react4j-section-content vstack gap-3\">"
        + "<div class=\"react4j-section-item\"><span>one</span></div><div class=\"react4j-section-item\"><span>two</span></div>"
        + "</div></div></section>");
});

test("a content-only section has no header and no aria-labelledby", () => {
    const container = renderNode(sectionNode({ title: null, subtitle: null, actions: null, headingId: null }));
    expect(container.querySelector("header")).toBeNull();
    expect(container.querySelector("h2")).toBeNull();
    expect(container.querySelector("section")?.hasAttribute("aria-labelledby")).toBe(false);
    expect(container.querySelectorAll(".react4j-section-item").length).toBe(2);
});

test("an empty section is the empty content column", () => {
    expect(html(renderNode(sectionNode({ title: null, subtitle: null, actions: null, headingId: null, content: [] })))).toBe(
        "<section class=\"react4j-section card\" data-level=\"1\"><div class=\"react4j-section-body card-body p-3 p-md-4\">"
        + "<div class=\"react4j-section-content vstack gap-3\"></div></div></section>");
});

test("an action without a title opens the header with an empty heading and labels nothing", () => {
    const container = renderNode(sectionNode({ title: null, subtitle: null, headingId: null }));
    expect(container.querySelector(".react4j-section-heading")?.innerHTML).toBe("");
    expect(container.querySelector(".react4j-section-actions")?.textContent).toBe("act");
    expect(container.querySelector("section")?.hasAttribute("aria-labelledby")).toBe(false);
});

const HEADER_CLASSES = "react4j-section-header d-flex flex-wrap align-items-start justify-content-between gap-2 ";

test("a level 2 section is an inset panel: no card border, p-3, gap-2, an h3 with the hook class, the tighter header spacing", () => {
    expect(html(renderNode(sectionNode({ level: 2, headingId: "id-two" })))).toBe(
        "<section class=\"react4j-section bg-body-tertiary rounded\" data-level=\"2\" aria-labelledby=\"id-two\">"
        + "<div class=\"react4j-section-body p-3\">"
        + "<header class=\"" + HEADER_CLASSES + "mb-2\">"
        + "<div class=\"react4j-section-heading\">"
        + "<h3 id=\"id-two\" class=\"react4j-section-title react4j-section-title-level-2 fs-6 fw-semibold m-0 p-0\">Master password</h3>"
        + "<p class=\"react4j-section-subtitle text-body-secondary mt-1 mb-0\">Choose it well.</p>"
        + "</div>"
        + "<div class=\"react4j-section-actions d-flex flex-wrap gap-2\"><span>act</span></div>"
        + "</header>"
        + "<div class=\"react4j-section-content vstack gap-2\">"
        + "<div class=\"react4j-section-item\"><span>one</span></div><div class=\"react4j-section-item\"><span>two</span></div>"
        + "</div></div></section>");
});

test("a level 3 section is a detail group: a div with role group, a start rule, gap-1, a muted h4, labelled by its heading", () => {
    expect(html(renderNode(sectionNode({ level: 3, headingId: "id-three", subtitle: null, actions: null })))).toBe(
        "<div class=\"react4j-section border-start border-2 ps-3\" data-level=\"3\" role=\"group\" aria-labelledby=\"id-three\">"
        + "<div class=\"react4j-section-body\">"
        + "<header class=\"" + HEADER_CLASSES + "mb-1\">"
        + "<div class=\"react4j-section-heading\">"
        + "<h4 id=\"id-three\" class=\"react4j-section-title react4j-section-title-level-3 fs-6 text-body-secondary m-0 p-0\">Master password</h4>"
        + "</div></header>"
        + "<div class=\"react4j-section-content vstack gap-1\">"
        + "<div class=\"react4j-section-item\"><span>one</span></div><div class=\"react4j-section-item\"><span>two</span></div>"
        + "</div></div></div>");
});

test("depth 4 and deeper render the level 3 look with an h4, while data-level keeps the true depth", () => {
    for (const level of [4, 5, 9]) {
        const container = renderNode(sectionNode({ level, headingId: "deep" }));
        const root = container.firstElementChild as HTMLElement;
        expect(root.tagName).toBe("DIV");
        expect(root.getAttribute("role")).toBe("group");
        expect(root.getAttribute("data-level")).toBe(String(level));
        expect(root.className).toBe("react4j-section border-start border-2 ps-3");
        expect(container.querySelector("h2, h3")).toBeNull();
        expect(container.querySelector("h4")?.id).toBe("deep");
        expect(container.querySelector(".react4j-section-content")?.className).toBe("react4j-section-content vstack gap-1");
    }
});

// plan-372 K10c, criterion 2a: pinned BEFORE roles existed, the complete markup of the clamp
test("depth 4 renders the complete level 3 markup, with the true data-level", () => {
    expect(html(renderNode(sectionNode({ level: 4, headingId: "deep", subtitle: null, actions: null, content: [textNode("x")] })))).toBe(
        "<div class=\"react4j-section border-start border-2 ps-3\" data-level=\"4\" role=\"group\" aria-labelledby=\"deep\">"
        + "<div class=\"react4j-section-body\">"
        + "<header class=\"" + HEADER_CLASSES + "mb-1\">"
        + "<div class=\"react4j-section-heading\">"
        + "<h4 id=\"deep\" class=\"react4j-section-title react4j-section-title-level-3 fs-6 text-body-secondary m-0 p-0\">Master password</h4>"
        + "</div></header>"
        + "<div class=\"react4j-section-content vstack gap-1\"><div class=\"react4j-section-item\"><span>x</span></div></div>"
        + "</div></div>");
});

test("lookOf is one total mapping: every level has a look, levels 1 to 3 are the three looks and the clamp lives in the look", () => {
    const levels = [-3, 0, 1, 2, 3, 4, 7, 100];
    for (const level of levels) {
        expect(lookOf(level)).toBeDefined();
    }
    expect(lookOf(1).headingElement).toBe("h2");
    expect(lookOf(2).headingElement).toBe("h3");
    expect(lookOf(3).headingElement).toBe("h4");
    expect(lookOf(0)).toBe(lookOf(1));
    expect(lookOf(4)).toBe(lookOf(3));
    expect(lookOf(100)).toBe(lookOf(3));
    expect(new Set([lookOf(1), lookOf(2), lookOf(3)]).size).toBe(3);
});

// ---- plan-372 K10c: roles

const HEADER_OPEN = "<header class=\"" + HEADER_CLASSES;

function headerOf(spacing: string, heading: string): string
{
    return HEADER_OPEN + spacing + "\"><div class=\"react4j-section-heading\">" + heading + "</div></header>";
}

const ONE = "<div class=\"react4j-section-item\"><span>x</span></div>";

function roleNode(role: string, level: number, overrides: Record<string, unknown> = {}): Node
{
    return sectionNode({ level, role, headingId: "rid", subtitle: null, actions: null, title: { DEFAULT: "Lead" }, content: [textNode("x")], ...overrides });
}

test("lookOf is one total mapping over every role and every level, null and an unknown name are GROUP", () => {
    for (const role of SECTION_ROLES) {
        for (let level = -2; level <= 12; level++) {
            const look = lookOf(level, role);
            expect(look).toBeDefined();
            expect(look.contentClasses).toBeTruthy();
            expect(look.itemClasses).toBeTruthy();
            expect(look.headingElement).toBeTruthy();
        }
        // the clamp
        expect(lookOf(4, role)).toBe(lookOf(3, role));
        expect(lookOf(100, role)).toBe(lookOf(3, role));
        expect(lookOf(0, role)).toBe(lookOf(1, role));
    }
    for (let level = -2; level <= 12; level++) {
        expect(lookOf(level, null)).toBe(lookOf(level, "GROUP"));
        expect(lookOf(level, undefined)).toBe(lookOf(level));
        expect(lookOf(level, "NO_SUCH_ROLE")).toBe(lookOf(level, "GROUP"));
    }
    expect(SECTION_ROLES).toEqual(["GROUP", "SUMMARY", "DETAIL", "ASIDE", "WARNING", "NOTE"]);
});

test("every role keeps the element of its level and only a role but GROUP marks the root", () => {
    for (const role of SECTION_ROLES) {
        for (const level of [1, 2, 3]) {
            expect(lookOf(level, role).element).toBe(lookOf(level, "GROUP").element);
            expect(lookOf(level, role).group).toBe(lookOf(level, "GROUP").group);
            expect(lookOf(level, role).dataRole).toBe(role === "GROUP" ? undefined : role.toLowerCase());
        }
    }
});

test("a summary section at level 1 has no surface and no body padding and flows its children as tiles", () => {
    expect(html(renderNode(sectionNode({ level: 1, role: "SUMMARY", title: null, subtitle: null, actions: null, headingId: null, content: [textNode("a"), textNode("b")] })))).toBe(
        "<section class=\"react4j-section\" data-level=\"1\" data-role=\"summary\"><div class=\"react4j-section-body\">"
        + "<div class=\"react4j-section-content row row-cols-2 row-cols-md-4 g-3\">"
        + "<div class=\"col react4j-section-item\"><span>a</span></div><div class=\"col react4j-section-item\"><span>b</span></div>"
        + "</div></div></section>");
});

test("a summary section at level 2 and 3 keeps its boundary and flows its children as tiles", () => {
    const two = html(renderNode(roleNode("SUMMARY", 2, { title: null, headingId: null })));
    expect(two).toBe("<section class=\"react4j-section bg-body-tertiary rounded\" data-level=\"2\" data-role=\"summary\"><div class=\"react4j-section-body p-3\">"
        + "<div class=\"react4j-section-content row row-cols-2 row-cols-md-4 g-3\"><div class=\"col react4j-section-item col-12\"><span>x</span></div></div></div></section>");
    const three = html(renderNode(roleNode("SUMMARY", 3, { title: null, headingId: null })));
    expect(three).toBe("<div class=\"react4j-section border-start border-2 ps-3\" data-level=\"3\" data-role=\"summary\" role=\"group\"><div class=\"react4j-section-body\">"
        + "<div class=\"react4j-section-content row row-cols-2 row-cols-md-4 g-3\"><div class=\"col react4j-section-item col-12\"><span>x</span></div></div></div></div>");
});

test("a detail section is the level look marked as a detail", () => {
    expect(html(renderNode(roleNode("DETAIL", 1, { title: { DEFAULT: "Pump 3" } })))).toBe(
        "<section class=\"react4j-section card\" data-level=\"1\" data-role=\"detail\" aria-labelledby=\"rid\">"
        + "<div class=\"react4j-section-body card-body p-3 p-md-4\">"
        + headerOf("mb-3", "<h2 id=\"rid\" class=\"react4j-section-title fs-5 fw-semibold m-0 p-0\">Pump 3</h2>")
        + "<div class=\"react4j-section-content vstack gap-3\">" + ONE + "</div></div></section>");
});

test("an aside section is the level look with muted small content and no aside element", () => {
    const output = html(renderNode(roleNode("ASIDE", 1, { title: { DEFAULT: "Notes" } })));
    expect(output).toBe(
        "<section class=\"react4j-section card\" data-level=\"1\" data-role=\"aside\" aria-labelledby=\"rid\">"
        + "<div class=\"react4j-section-body card-body p-3 p-md-4\">"
        + headerOf("mb-3", "<h2 id=\"rid\" class=\"react4j-section-title fs-5 fw-semibold m-0 p-0\">Notes</h2>")
        + "<div class=\"react4j-section-content vstack gap-3 text-body-secondary small\">" + ONE + "</div></div></section>");
    expect(output).not.toContain("<aside");
});

test("a warning and a note at level 1 are an alert with one bold lead paragraph, no heading, no live region", () => {
    for (const [role, alertClass, dataRole] of [["WARNING", "alert-warning", "warning"], ["NOTE", "alert-info", "note"]]) {
        const output = html(renderNode(roleNode(role, 1, { title: { DEFAULT: "2 pumps report low pressure." } })));
        expect(output).toBe(
            "<section class=\"react4j-section alert " + alertClass + " mb-0\" data-level=\"1\" data-role=\"" + dataRole + "\" aria-labelledby=\"rid\">"
            + "<div class=\"react4j-section-body\">"
            + headerOf("mb-3", "<p id=\"rid\" class=\"react4j-section-lead fw-bold m-0\">2 pumps report low pressure.</p>")
            + "<div class=\"react4j-section-content vstack gap-3\">" + ONE + "</div></div></section>");
        expect(output).not.toContain("role=\"alert\"");
        expect(output).not.toContain("react4j-section-title");
        expect(output).not.toContain("<h2");
    }
});

test("a warning at level 2 and a note at level 3 keep the element of their level and replace the boundary", () => {
    expect(html(renderNode(roleNode("WARNING", 2)))).toBe(
        "<section class=\"react4j-section alert alert-warning mb-0\" data-level=\"2\" data-role=\"warning\" aria-labelledby=\"rid\">"
        + "<div class=\"react4j-section-body\">"
        + headerOf("mb-2", "<p id=\"rid\" class=\"react4j-section-lead fw-bold m-0\">Lead</p>")
        + "<div class=\"react4j-section-content vstack gap-2\">" + ONE + "</div></div></section>");
    expect(html(renderNode(roleNode("NOTE", 3)))).toBe(
        "<div class=\"react4j-section alert alert-info mb-0\" data-level=\"3\" data-role=\"note\" role=\"group\" aria-labelledby=\"rid\">"
        + "<div class=\"react4j-section-body\">"
        + headerOf("mb-1", "<p id=\"rid\" class=\"react4j-section-lead fw-bold m-0\">Lead</p>")
        + "<div class=\"react4j-section-content vstack gap-1\">" + ONE + "</div></div></div>");
});

test("a node with the role GROUP, with no role and with an unknown role render the same markup and carry no data-role", () => {
    const none = html(renderNode(sectionNode()));
    expect(html(renderNode(sectionNode({ role: "GROUP" })))).toBe(none);
    expect(html(renderNode(sectionNode({ role: null })))).toBe(none);
    expect(html(renderNode(sectionNode({ role: "FUTURE_ROLE" })))).toBe(none);
    expect(none).not.toContain("data-role");
});

test("a node without a level is rendered as level 1", () => {
    const container = renderNode(sectionNode({ level: null }));
    expect(container.querySelector("section")?.getAttribute("data-level")).toBe("1");
    expect(container.querySelector("section")?.className).toBe("react4j-section card");
});

test("the heading id and aria-labelledby come from the node, so two sections never share them", () => {
    const first = renderNode(sectionNode({ headingId: "id-one" }));
    const second = renderNode(sectionNode({ headingId: "id-two" }));
    expect(first.querySelector("h2")?.id).toBe("id-one");
    expect(first.querySelector("section")?.getAttribute("aria-labelledby")).toBe("id-one");
    expect(second.querySelector("h2")?.id).toBe("id-two");
});

test("a nested section renders through the same dispatch inside its parent's content block", () => {
    const container = renderNode(sectionNode({ title: null, subtitle: null, actions: null, headingId: null,
        content: [sectionNode({ level: 2, headingId: "inner", title: { DEFAULT: "Inner" } })] }));
    expect(container.querySelectorAll("section").length).toBe(2);
    expect(container.querySelector(".react4j-section-item > section")?.getAttribute("data-level")).toBe("2");
});

function summaryClasses(count: number, role: string = "SUMMARY"): string[] {
    const content = Array.from({ length: count }, (_, index) => textNode("t" + index));
    const container = renderNode(sectionNode({ level: 1, role, title: null, subtitle: null, actions: null, headingId: null, content }));
    return Array.from(container.querySelectorAll(".react4j-section-content > div")).map(item => (item.getAttribute("class") ?? ""));
}

test("K9 fix round 3: an odd number of summary tiles makes the LAST tile col-12 (no tile alone in a half-width slot on a phone), an even number changes nothing", () => {
    expect(summaryClasses(1)).toEqual(["col react4j-section-item col-12"]);
    expect(summaryClasses(2)).toEqual(["col react4j-section-item", "col react4j-section-item"]);
    expect(summaryClasses(3)).toEqual(["col react4j-section-item", "col react4j-section-item", "col react4j-section-item col-12"]);
    expect(summaryClasses(4)).toEqual(Array(4).fill("col react4j-section-item"));
    expect(summaryClasses(5).filter(item => item.includes("col-12"))).toHaveLength(1);
    expect(summaryClasses(5)[4]).toBe("col react4j-section-item col-12");
    expect(summaryClasses(0)).toEqual([]);
});

test("K9 fix round 3: only the SUMMARY role flows tiles, so no other role gets the full-width last item", () => {
    for (const role of ["GROUP", "DETAIL", "ASIDE", "WARNING", "NOTE"]) {
        expect(summaryClasses(3, role).filter(item => item.includes("col-12"))).toEqual([]);
    }
});

test("K9 fix round 3: lastSummaryItemClass is the one rule", () => {
    expect(lastSummaryItemClass("SUMMARY", 3, 2)).toBe(" col-12");
    expect(lastSummaryItemClass("SUMMARY", 3, 1)).toBe("");
    expect(lastSummaryItemClass("SUMMARY", 4, 3)).toBe("");
    expect(lastSummaryItemClass("NOTE", 3, 2)).toBe("");
    expect(lastSummaryItemClass(null, 1, 0)).toBe("");
});
