import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";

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

test("the level is read from the node, never derived: a nested level shows as data-level and keeps the level 1 look", () => {
    const container = renderNode(sectionNode({ level: 2 }));
    expect(container.querySelector("section")?.getAttribute("data-level")).toBe("2");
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