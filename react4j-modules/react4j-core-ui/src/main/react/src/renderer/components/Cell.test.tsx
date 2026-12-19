import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";
import { breakpointToken, cellClassName, verticalAlignmentToken } from "./Cell";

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

const TEXT = { target: [], type: "TEXT", texts: [{ DEFAULT: "x" }] };

// The real Renderer is used (no mock of it): the dispatch is part of what is pinned.
function html(node: Record<string, unknown>): string
{
    const container = render(<>{Renderer.render({ target: [], type: "CELL", content: TEXT, ...node } as unknown as Node)}</>).container;
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

// AC2, cells: the default is pinned first (captured from the unchanged Cell.tsx), then each combination of the new fields.
test("a cell without spans or hiddenBelow renders exactly the markup it always did", () => {
    expect(html({ colspan: 6 })).toBe('<div class="column col-md-6"><span>x</span></div>');
    expect(html({ colspan: 12 })).toBe('<div class="column col-md-12"><span>x</span></div>');
});

test("one breakpoint span adds its col class next to the md span of the plain colspan", () => {
    expect(html({ colspan: 6, spans: { LG: 4 } })).toBe('<div class="column col-md-6 col-lg-4"><span>x</span></div>');
});

test("several breakpoint spans are written in ascending breakpoint order whatever the order in the node", () => {
    expect(html({ colspan: 12, spans: { LG: 4, MD: 6 } })).toBe('<div class="column col-md-6 col-lg-4"><span>x</span></div>');
    expect(html({ colspan: 12, spans: { XXL: 2, SM: 12, XL: 3 } })).toBe(
        '<div class="column col-sm-12 col-md-12 col-xl-3 col-xxl-2"><span>x</span></div>'
    );
});

test("a span for MD replaces the md class of the plain colspan instead of duplicating it", () => {
    expect(html({ colspan: 12, spans: { MD: 6 } })).toBe('<div class="column col-md-6"><span>x</span></div>');
});

test("hiddenBelow adds the two display classes of its breakpoint", () => {
    expect(html({ colspan: 6, hiddenBelow: "MD" })).toBe('<div class="column col-md-6 d-none d-md-block"><span>x</span></div>');
    expect(html({ colspan: 6, spans: { LG: 4 }, hiddenBelow: "LG" })).toBe(
        '<div class="column col-md-6 col-lg-4 d-none d-lg-block"><span>x</span></div>'
    );
});

test("every breakpoint maps to its Bootstrap infix, and an unknown name adds nothing", () => {
    expect(["SM", "MD", "LG", "XL", "XXL"].map(breakpointToken)).toEqual(["sm", "md", "lg", "xl", "xxl"]);
    expect(breakpointToken("HUGE")).toBeNull();
    expect(cellClassName({ colspan: 6, spans: { HUGE: 3 } as any, hiddenBelow: "HUGE" } as any)).toBe("column col-md-6");
});

// plan-372 K3c: hiddenFrom is the counterpart of hiddenBelow (the back button of a phone is hidden from md upwards).
test("hiddenFrom adds the one display class of its breakpoint and nothing when absent", () => {
    expect(html({ colspan: 12, hiddenFrom: "MD" })).toBe('<div class="column col-md-12 d-md-none"><span>x</span></div>');
    expect(html({ colspan: 12, hiddenFrom: null })).toBe('<div class="column col-md-12"><span>x</span></div>');
    expect(html({ colspan: 12 })).toBe('<div class="column col-md-12"><span>x</span></div>');
});

test("hiddenFrom maps every breakpoint to d-<bp>-none and an unknown name adds nothing", () => {
    const tokens: { [name: string]: string } = { SM: "sm", MD: "md", LG: "lg", XL: "xl", XXL: "xxl" };
    Object.keys(tokens).forEach((name) => {
        expect(cellClassName({ colspan: 6, hiddenFrom: name } as never)).toBe("column col-md-6 d-" + tokens[name] + "-none");
    });
    expect(cellClassName({ colspan: 6, hiddenFrom: "HUGE" } as never)).toBe("column col-md-6");
});

test("hiddenBelow and hiddenFrom combine into a window of widths", () => {
    expect(cellClassName({ colspan: 6, hiddenBelow: "SM", hiddenFrom: "LG" } as never)).toBe("column col-md-6 d-none d-sm-block d-lg-none");
});

// plan-410 L1: verticalAlignment is the cell's own align-self utility; absent adds nothing, the default markup above stays pinned.
test("every vertical alignment maps to its Bootstrap align-self class, and the mapping is total", () => {
    const expected: { [name: string]: string } = {
        TOP: "align-self-start",
        CENTER: "align-self-center",
        BOTTOM: "align-self-end",
        BASELINE: "align-self-baseline",
        STRETCH: "align-self-stretch"
    };
    // The server's GridContainer.VerticalAlignment members, in declaration order (GridContainerImplTest pins the Java list to this one).
    expect(Object.keys(expected)).toEqual(["TOP", "CENTER", "BOTTOM", "BASELINE", "STRETCH"]);
    Object.keys(expected).forEach((name) => {
        expect(verticalAlignmentToken(name)).toBe(expected[name]);
        expect(html({ colspan: 6, verticalAlignment: name })).toBe('<div class="column col-md-6 ' + expected[name] + '"><span>x</span></div>');
    });
});

test("an unknown, null or absent vertical alignment adds nothing", () => {
    expect(verticalAlignmentToken("MIDDLE")).toBeNull();
    expect(cellClassName({ colspan: 6, verticalAlignment: "MIDDLE" } as never)).toBe("column col-md-6");
    expect(cellClassName({ colspan: 6, verticalAlignment: null } as never)).toBe("column col-md-6");
    expect(html({ colspan: 6 })).toBe('<div class="column col-md-6"><span>x</span></div>');
});

test("the vertical alignment comes after every other class of the cell", () => {
    expect(cellClassName({ colspan: 6, hiddenBelow: "MD", hiddenFrom: "XL", verticalAlignment: "BASELINE" } as never)).toBe(
        "column col-md-6 d-none d-md-block d-xl-none align-self-baseline"
    );
});

// AC2.1 (plan-422 S2): `hidden` is `d-none` alone and wins over the breakpoint options; the content stays in the markup.
test("hidden adds exactly d-none and keeps the content mounted", () => {
    expect(html({ colspan: 6, hidden: true })).toBe('<div class="column col-md-6 d-none"><span>x</span></div>');
    expect(cellClassName({ colspan: 6, hidden: true } as never)).toBe("column col-md-6 d-none");
});

test("hidden wins over hiddenBelow: no d-<bp>-block is added that would show the cell again", () => {
    expect(cellClassName({ colspan: 6, hidden: true, hiddenBelow: "MD" } as never)).toBe("column col-md-6 d-none");
    expect(cellClassName({ colspan: 6, hidden: true, hiddenBelow: "MD" } as never)).not.toContain("d-md-block");
});

test("hidden makes hiddenFrom redundant and keeps the other classes of the cell", () => {
    expect(cellClassName({ colspan: 6, spans: { LG: 4 }, hidden: true, hiddenBelow: "SM", hiddenFrom: "XL", verticalAlignment: "TOP" } as never)).toBe(
        "column col-md-6 col-lg-4 d-none align-self-start"
    );
});

test("a cell that is not hidden (false, null or absent) is classed exactly as before", () => {
    expect(cellClassName({ colspan: 6, hidden: false } as never)).toBe("column col-md-6");
    expect(cellClassName({ colspan: 6, hidden: null } as never)).toBe("column col-md-6");
    expect(cellClassName({ colspan: 6, hiddenBelow: "MD", hiddenFrom: "XL", hidden: false } as never)).toBe("column col-md-6 d-none d-md-block d-xl-none");
});