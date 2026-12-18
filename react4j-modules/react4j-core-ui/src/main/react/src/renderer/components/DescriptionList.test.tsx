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
    const container = render(<>{Renderer.render({ target: [], type: "DESCRIPTIONLIST", ...node } as unknown as Node)}</>).container;
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

const DT = '<dt class="col-sm-4 pe-sm-3 text-break text-body-secondary fw-normal">';
const DD = '<dd class="col-sm-8 mb-2 text-break">';

test("a description list renders the contracted markup, one dt and one dd per item in order", () => {
    expect(
        html({
            items: [
                { term: { DEFAULT: "Name" }, description: { DEFAULT: "Pumpwerk GmbH" } },
                { term: { DEFAULT: "Status" }, content: { target: [], type: "TEXT", texts: [{ DEFAULT: "active" }] } }
            ]
        })
    ).toBe(
        '<dl class="react4j-description-list row gx-0 mb-0">' +
            DT + "Name</dt>" + DD + "Pumpwerk GmbH</dd>" +
            DT + "Status</dt>" + DD + "<span>active</span></dd>" +
            "</dl>"
    );
});

test("an item without a description still renders its empty dd, and a list without items renders an empty dl", () => {
    expect(html({ items: [{ term: { DEFAULT: "Fax" } }] })).toBe('<dl class="react4j-description-list row gx-0 mb-0">' + DT + "Fax</dt>" + DD + "</dd></dl>");
    expect(html({ items: [] })).toBe('<dl class="react4j-description-list row gx-0 mb-0"></dl>');
    expect(html({})).toBe('<dl class="react4j-description-list row gx-0 mb-0"></dl>');
});

test("a component description wins over a text and texts are escaped", () => {
    expect(
        html({
            items: [
                {
                    term: { DEFAULT: "<b>T</b>" },
                    description: { DEFAULT: "a & b" },
                    content: { target: [], type: "TEXT", texts: [{ DEFAULT: "component" }] }
                }
            ]
        })
    ).toBe('<dl class="react4j-description-list row gx-0 mb-0">' + DT + "&lt;b&gt;T&lt;/b&gt;</dt>" + DD + "<span>component</span></dd></dl>");
});
