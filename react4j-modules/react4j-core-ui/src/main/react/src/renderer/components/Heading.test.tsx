import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";
import { visualLevelClass } from "./Heading";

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

// The real Renderer is used (no mock of it): the dispatch is part of what is pinned.
function html(node: Record<string, unknown>): string
{
    const container = render(<>{Renderer.render({ target: [], type: "HEADING", text: { DEFAULT: "Title" }, level: 1, ...node } as unknown as Node)}</>).container;
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

// plan-410 L2, criterion D: the default markup is pinned first (captured from the unchanged Heading.tsx, before the visual level option existed).
test("a heading that never asked for a visual level renders exactly the markup it always did", () => {
    expect(html({ level: 1 })).toBe("<h1>Title</h1>");
    expect(html({ level: 4 })).toBe("<h4>Title</h4>");
    expect(html({ level: 6 })).toBe("<h6>Title</h6>");
});

test("a level outside 1 to 6 still renders nothing", () => {
    expect(html({ level: 0 })).toBe("");
    expect(html({ level: 7 })).toBe("");
});

// plan-410 L2, criterion R and E: the value reaches the markup, the element keeps its semantic level.
test("a heading with a visual level keeps its element and adds Bootstrap's class of the other level", () => {
    expect(html({ level: 1, visualLevel: 4 })).toBe('<h1 class="h4">Title</h1>');
    expect(html({ level: 6, visualLevel: 1 })).toBe('<h6 class="h1">Title</h6>');
});

// The server's Heading.Level members H1..H6 are carried by their number (HeadingImplTest pins the Java list to this one).
test("every level member maps to its own class, and the mapping is total", () => {
    for (const [name, number] of [["H1", 1], ["H2", 2], ["H3", 3], ["H4", 4], ["H5", 5], ["H6", 6]] as [string, number][])
    {
        expect({ member: name, cls: visualLevelClass(number) }).toEqual({ member: name, cls: "h" + number });
        expect(html({ level: 3, visualLevel: number })).toBe('<h3 class="h' + number + '">Title</h3>');
    }
});

test("an unknown, null or absent visual level adds no class", () => {
    for (const value of [0, 7, 2.5, -1, null, undefined])
    {
        expect(visualLevelClass(value as never)).toBeUndefined();
        expect(html({ level: 2, visualLevel: value })).toBe("<h2>Title</h2>");
    }
});
