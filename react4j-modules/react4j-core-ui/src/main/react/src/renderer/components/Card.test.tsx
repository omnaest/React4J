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
    const container = render(<>{Renderer.render({ target: [], type: "CARD", content: TEXT, ...node } as unknown as Node)}</>).container;
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

const BODY = '<div class="card-body"><div class="card-inner-body"><span>x</span></div></div>';

// plan-410 L1, criterion D: the default markup is pinned first (captured from the unchanged Card.tsx, before the horizontal scroll option existed).
test("a card that never asked renders exactly the markup it always did", () => {
    expect(html({})).toBe('<div class="card">' + BODY + "</div>");
    expect(html({ fullHeight: true })).toBe('<div class="h-100 card">' + BODY + "</div>");
    expect(html({ fullHeight: true, ariaLabel: "lbl", locator: "loc", adjust: true })).toBe(
        '<div id="loc" role="region" aria-label="lbl" class="h-100 card"><div class="card-body"><div class="card-inner-body width-max-content"><span>x</span></div></div></div>'
    );
});

test("horizontalScroll true, null and absent render the same markup as the default", () => {
    expect(html({ horizontalScroll: true })).toBe('<div class="card">' + BODY + "</div>");
    expect(html({ horizontalScroll: null })).toBe('<div class="card">' + BODY + "</div>");
});

// plan-410 L1, criterion R: the value reaches the markup, as the framework's own hook class that custom.css gives one rule.
test("horizontalScroll false adds the framework hook class to the card and nothing else", () => {
    expect(html({ horizontalScroll: false })).toBe('<div class="react4j-card-no-hscroll card">' + BODY + "</div>");
});

test("horizontalScroll false next to fullHeight keeps h-100 and adds the hook", () => {
    expect(html({ fullHeight: true, horizontalScroll: false })).toBe('<div class="h-100 react4j-card-no-hscroll card">' + BODY + "</div>");
});
