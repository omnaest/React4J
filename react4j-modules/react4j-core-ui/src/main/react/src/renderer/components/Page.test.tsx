import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";

// Explicit factory mock, same reason as in Paragraph.test.tsx (axios ESM build is not transformable).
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

// The real Renderer is used throughout (no mock of it): AC4 is the dispatch, the rest renders through it.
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

function pageNode(overrides: Record<string, unknown> = {}): Node
{
    return {
        target: [],
        type: "PAGE",
        title: { DEFAULT: "Set up" },
        subtitle: { DEFAULT: "Choose a password" },
        width: "NARROW",
        actions: [textNode("act1"), textNode("act2")],
        content: [textNode("c1"), textNode("c2")],
        ...overrides
    } as unknown as Node;
}

test("a full page renders exactly the contracted markup (AC1)", () => {
    expect(html(renderNode(pageNode()))).toBe(
        "<div class=\"react4j-page react4j-page-width-narrow w-100 mx-auto px-3 px-md-4 py-4\">"
        + "<header class=\"react4j-page-header d-flex flex-wrap align-items-end justify-content-between gap-3 mb-4\">"
        + "<div class=\"react4j-page-heading\">"
        + "<h1 class=\"react4j-page-title fs-3 m-0 p-0\">Set up</h1>"
        + "<p class=\"react4j-page-subtitle text-body-secondary mt-1 mb-0\">Choose a password</p>"
        + "</div>"
        + "<div class=\"react4j-page-actions d-flex flex-wrap gap-2\"><span>act1</span><span>act2</span></div>"
        + "</header>"
        + "<div class=\"react4j-page-content vstack gap-4\"><span>c1</span><span>c2</span></div>"
        + "</div>");
});

test("actions and content children sit inside their own containers, in order (AC1)", () => {
    const container = renderNode(pageNode());
    expect(container.querySelector(".react4j-page-actions")?.textContent).toBe("act1act2");
    expect(container.querySelector(".react4j-page-content")?.textContent).toBe("c1c2");
    expect(container.querySelector(".react4j-page-header .react4j-page-content")).toBeNull();
});

test("a content-only page has no header element at all (AC2)", () => {
    const container = renderNode(pageNode({ title: null, subtitle: null, actions: null }));
    expect(container.querySelector("header")).toBeNull();
    expect(container.querySelector(".react4j-page-content")?.textContent).toBe("c1c2");
});

test("a title-only page has no subtitle and no actions container (AC2)", () => {
    const container = renderNode(pageNode({ subtitle: null, actions: null }));
    expect(container.querySelector("header h1.react4j-page-title")?.textContent).toBe("Set up");
    expect(container.querySelector("p.react4j-page-subtitle")).toBeNull();
    expect(container.querySelector(".react4j-page-actions")).toBeNull();
});

test("an actions-only page has the header and its actions but no h1 (AC2)", () => {
    const container = renderNode(pageNode({ title: null, subtitle: null }));
    expect(container.querySelector("header.react4j-page-header")).not.toBeNull();
    expect(container.querySelector(".react4j-page-actions")?.textContent).toBe("act1act2");
    expect(container.querySelector("h1")).toBeNull();
});

test("null actions and empty actions render identically (AC2)", () => {
    expect(html(renderNode(pageNode({ actions: null })))).toBe(html(renderNode(pageNode({ actions: [] }))));
    expect(renderNode(pageNode({ actions: [] })).querySelector(".react4j-page-actions")).toBeNull();
});

test.each([
    ["NARROW", "react4j-page-width-narrow"],
    ["DEFAULT", "react4j-page-width-default"],
    ["WIDE", "react4j-page-width-wide"],
    ["FULL", "react4j-page-width-full"]
])("width %s maps to class %s (AC3)", (width, expectedClass) => {
    const page = renderNode(pageNode({ width })).querySelector(".react4j-page") as HTMLElement;
    expect(Array.from(page.classList).filter(c => c.startsWith("react4j-page-width-"))).toEqual([expectedClass]);
});

test.each([
    ["absent", undefined],
    ["null", null],
    ["unknown", "HUGE"]
])("a %s width renders as react4j-page-width-default (AC3)", (_label, width) => {
    const page = renderNode(pageNode({ width })).querySelector(".react4j-page") as HTMLElement;
    expect(Array.from(page.classList).filter(c => c.startsWith("react4j-page-width-"))).toEqual(["react4j-page-width-default"]);
});

test("Renderer dispatches the PAGE type to the Page component (AC4)", () => {
    const container = renderNode(pageNode());
    expect(container.querySelector(".react4j-page")).not.toBeNull();
    expect(container.textContent).toContain("Set up");
});
