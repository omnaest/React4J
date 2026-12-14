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

// The real Renderer is used (no mock of it): the dispatch is part of what is pinned.
function html(node: Record<string, unknown>): string
{
    const container = render(<>{Renderer.render({ target: [], type: "EMPTYSTATE", ...node } as unknown as Node)}</>).container;
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

const ROOT = '<div class="react4j-empty-state d-flex flex-column align-items-center text-center gap-2 py-4 px-3">';

test("a full empty state renders the contracted markup, icon above title above text above the action", () => {
    expect(
        html({
            icon: "plus",
            title: { DEFAULT: "No pumps yet" },
            text: { DEFAULT: "Add a pump to start monitoring it." },
            action: { target: [], type: "TEXT", texts: [{ DEFAULT: "Add pump" }] }
        })
    ).toBe(
        ROOT +
            '<span class="react4j-empty-state-icon text-body-secondary fs-2"><i class="fas fa-plus react4j-empty-state-glyph" aria-hidden="true"></i></span>' +
            '<p class="react4j-empty-state-title fs-5 fw-semibold m-0">No pumps yet</p>' +
            '<p class="react4j-empty-state-text text-body-secondary m-0">Add a pump to start monitoring it.</p>' +
            '<div class="react4j-empty-state-action mt-2"><span>Add pump</span></div></div>'
    );
});

test("a title-only empty state renders only the title", () => {
    expect(html({ title: { DEFAULT: "Nothing here" } })).toBe(ROOT + '<p class="react4j-empty-state-title fs-5 fw-semibold m-0">Nothing here</p></div>');
});

test("an empty empty state renders the root with no element in it", () => {
    expect(html({})).toBe(ROOT + "</div>");
});

test("each part is rendered only when the node carries it", () => {
    expect(html({ icon: "plus" })).toContain("react4j-empty-state-icon");
    expect(html({ icon: "plus" })).not.toContain("react4j-empty-state-title");
    expect(html({ text: { DEFAULT: "x" } })).toContain("react4j-empty-state-text");
    expect(html({ text: { DEFAULT: "x" } })).not.toContain("react4j-empty-state-icon");
    expect(html({ action: { target: [], type: "TEXT", texts: [{ DEFAULT: "go" }] } })).toContain("react4j-empty-state-action");
    expect(html({ title: { DEFAULT: "x" } })).not.toContain("react4j-empty-state-action");
});

test("texts are escaped", () => {
    const rendered = html({ title: { DEFAULT: "<b>T</b>" }, text: { DEFAULT: "a & b" } });
    expect(rendered).not.toContain("<b>T</b>");
    expect(rendered).toContain("&lt;b&gt;T&lt;/b&gt;");
    expect(rendered).toContain(">a &amp; b<");
});
