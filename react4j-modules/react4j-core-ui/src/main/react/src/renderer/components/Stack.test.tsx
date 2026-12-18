import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";

// Explicit factory mock, same reason as in Cell.test.tsx (axios ESM build is not transformable).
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

const TEXT = { target: [], type: "TEXT", texts: [{ DEFAULT: "x" }] };

// The real Renderer is used (no mock of it): the dispatch is part of what is pinned.
function html(node: Record<string, unknown>): string
{
    const container = render(<>{Renderer.render({ target: [], type: "STACK", content: TEXT, ...node } as unknown as Node)}</>).container;
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

// plan-410 L1, criterion D: the default markup is pinned first (captured from the unchanged Stack.tsx, before the wrap option existed).
test("a stack that never asked for wrapping renders exactly the markup it always did", () => {
    expect(html({ direction: "horizontal", gap: 2 })).toBe('<div class="hstack gap-2"><span>x</span></div>');
    expect(html({ direction: "vertical", gap: 0 })).toBe('<div class="vstack gap-0"><span>x</span></div>');
});

test("wrap false and an absent wrap render the same markup as the default", () => {
    expect(html({ direction: "horizontal", gap: 2, wrap: false })).toBe('<div class="hstack gap-2"><span>x</span></div>');
    expect(html({ direction: "horizontal", gap: 2, wrap: null })).toBe('<div class="hstack gap-2"><span>x</span></div>');
});

// plan-410 L1, criterion R: the value reaches the markup.
test("a horizontal stack with wrap adds Bootstrap's flex-wrap and nothing else", () => {
    expect(html({ direction: "horizontal", gap: 2, wrap: true })).toBe('<div class="flex-wrap hstack gap-2"><span>x</span></div>');
});

test("wrap is ignored in a vertical stack, as the javadoc of Stack#withWrap says", () => {
    expect(html({ direction: "vertical", gap: 3, wrap: true })).toBe('<div class="vstack gap-3"><span>x</span></div>');
});
