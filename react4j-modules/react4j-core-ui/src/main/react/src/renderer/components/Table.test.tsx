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
    const container = render(<>{Renderer.render({ target: [], type: "TABLE", ...node } as unknown as Node)}</>).container;
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

const TEXT_CELL = { type: "CELL", content: { target: [], type: "TEXT", texts: [{ DEFAULT: "cell" }] } };
const BASE = {
    columnTitles: [{ DEFAULT: "Col" }],
    rows: [{ type: "ROW", cells: [TEXT_CELL] }]
};

const PLAIN_TABLE =
    '<table class="table"><thead><tr><th scope="col">Col</th></tr></thead><tbody><tr><td><span>cell</span></td></tr></tbody></table>';

// Pinned BEFORE any option was added (plan-372 K2, plan-261 policy criterion 2a): the markup of a table with the options the server has always sent.
test("a table with the default options renders exactly as it always did, wrapped in table-responsive", () => {
    expect(html({ ...BASE, options: { size: "", responsive: true } })).toBe('<div class="table-responsive">' + PLAIN_TABLE + "</div>");
});

test("a sized responsive table is wrapped in the sized responsive element", () => {
    expect(html({ ...BASE, options: { size: "md", responsive: true } })).toBe('<div class="table-responsive-md">' + PLAIN_TABLE + "</div>");
});

test("a table that is not responsive renders without a wrapper", () => {
    expect(html({ ...BASE, options: { size: "", responsive: false } })).toBe(PLAIN_TABLE);
});

test("a table node without options renders without a wrapper, as before", () => {
    expect(html({ ...BASE })).toBe(PLAIN_TABLE);
});

// ---- plan-372 K2: the options

const TABLE_OPEN = (classes: string) => '<table class="' + classes + '"><thead>';

test("COMPACT adds table-sm, REGULAR and an absent density add nothing", () => {
    expect(html({ ...BASE, options: { size: "", responsive: false, density: "COMPACT" } })).toContain(TABLE_OPEN("table table-sm"));
    expect(html({ ...BASE, options: { size: "", responsive: false, density: "REGULAR" } })).toContain(TABLE_OPEN("table"));
    expect(html({ ...BASE, options: { size: "", responsive: false } })).toContain(TABLE_OPEN("table"));
});

test("an unknown density from a newer server renders like the default", () => {
    expect(html({ ...BASE, options: { size: "", responsive: false, density: "SPACIOUS" } })).toContain(TABLE_OPEN("table"));
});

test("hover and striped add their classes, each on its own, and false adds nothing", () => {
    expect(html({ ...BASE, options: { size: "", responsive: false, hover: true } })).toContain(TABLE_OPEN("table table-hover"));
    expect(html({ ...BASE, options: { size: "", responsive: false, striped: true } })).toContain(TABLE_OPEN("table table-striped"));
    expect(html({ ...BASE, options: { size: "", responsive: false, hover: false, striped: false } })).toContain(TABLE_OPEN("table"));
});

test("all three options together, in the order of the server's static renderer", () => {
    expect(html({ ...BASE, options: { size: "", responsive: false, density: "COMPACT", hover: true, striped: true } })).toContain(
        TABLE_OPEN("table table-sm table-hover table-striped")
    );
});

test("the options never change the wrapper", () => {
    expect(html({ ...BASE, options: { size: "md", responsive: true, density: "COMPACT" } })).toMatch(/^<div class="table-responsive-md"><table class="table table-sm">/);
});

// ---- plan-372 K2: the row actions

const ACTIONS = (label: string) => ({
    target: ["actions"],
    type: "DROPDOWN",
    presentation: "BUTTON",
    rowActions: true,
    icon: "ellipsis-v",
    ariaLabel: label,
    items: [{ kind: "LINK", text: { DEFAULT: "Edit" }, active: false, disabled: false }]
});

test("a table whose rows have actions gets a hidden-text header cell and a text-end cell with the toggle per row", () => {
    const rendered = html({
        ...BASE,
        rowActionsLabel: { DEFAULT: "Aktionen" },
        rows: [{ type: "ROW", cells: [TEXT_CELL], actions: ACTIONS("Actions for pump 1") }],
        options: { size: "", responsive: false }
    });
    expect(rendered).toContain('<th scope="col"><span class="visually-hidden">Aktionen</span></th>');
    expect(rendered).toContain('<td class="text-end">');
    expect(rendered).toContain("dropdown-toggle btn btn-outline-secondary btn-sm");
    expect(rendered).toContain('<span class="visually-hidden">Actions for pump 1</span>');
});

test("the header text falls back to the English Actions without a label on the node", () => {
    const rendered = html({ ...BASE, rows: [{ type: "ROW", cells: [TEXT_CELL], actions: ACTIONS("x") }], options: { size: "", responsive: false } });
    expect(rendered).toContain('<th scope="col"><span class="visually-hidden">Actions</span></th>');
});

test("a row without actions in a table that has some gets an empty trailing cell", () => {
    const rendered = html({
        ...BASE,
        rows: [
            { type: "ROW", cells: [TEXT_CELL], actions: ACTIONS("First") },
            { type: "ROW", cells: [TEXT_CELL] }
        ],
        options: { size: "", responsive: false }
    });
    expect(rendered).toContain('<td><span>cell</span></td><td class="text-end"></td></tr>');
    expect(rendered.match(/<td class="text-end">/g)).toHaveLength(2);
});

test("a table without any row action renders no actions column at all", () => {
    expect(html({ ...BASE, options: { size: "", responsive: false } })).toBe(PLAIN_TABLE);
});

test("two rows render two toggles with distinct ids", () => {
    const container = render(
        <>
            {Renderer.render({
                target: [],
                type: "TABLE",
                ...BASE,
                rows: [
                    { type: "ROW", cells: [TEXT_CELL], actions: ACTIONS("First") },
                    { type: "ROW", cells: [TEXT_CELL], actions: ACTIONS("Second") }
                ],
                options: { size: "", responsive: false }
            } as unknown as Node)}
        </>
    ).container;
    const toggles = Array.from(container.querySelectorAll("button.dropdown-toggle"));
    expect(toggles).toHaveLength(2);
    const ids = toggles.map(toggle => toggle.id);
    expect(ids[0]).not.toEqual(ids[1]);
});
// ---- plan-372 K2b: the selected row and the name link

const LINK_CELL = {
    type: "CELL",
    content: { target: ["row0", "cell0"], type: "BUTTON", name: { DEFAULT: "Pump 3" }, style: "link", inlineLink: true }
};
const tokens = (element: Element | null): string[] => (element?.getAttribute("class") ?? "").split(/\s+/).filter(Boolean).sort();

test("the selected row is complete: table-active, semibold and aria-current, no cell marked, and no other row", () => {
    const rows = [
        { type: "ROW", cells: [TEXT_CELL, TEXT_CELL] },
        { type: "ROW", selected: true, cells: [TEXT_CELL, TEXT_CELL] }
    ];
    expect(html({ ...BASE, rows, options: { size: "", responsive: false } })).toBe(
        '<table class="table"><thead><tr><th scope="col">Col</th></tr></thead><tbody>' +
            "<tr><td><span>cell</span></td><td><span>cell</span></td></tr>" +
            '<tr class="table-active fw-semibold" aria-current="true"><td><span>cell</span></td><td><span>cell</span></td></tr>' +
            "</tbody></table>"
    );
});

test("a row that is not selected, or selected false, renders exactly as before and never writes aria-selected", () => {
    const plain = html({ ...BASE });
    expect(plain).toBe(PLAIN_TABLE);
    expect(html({ ...BASE, rows: [{ type: "ROW", selected: false, cells: [TEXT_CELL] }] })).toBe(PLAIN_TABLE);
    expect(html({ ...BASE, rows: [{ type: "ROW", selected: true, cells: [TEXT_CELL] }] })).not.toContain("aria-selected");
});

test("a link cell renders the inline link button with the five link tokens and the Tabler hook and no handler", () => {
    const container = render(<>{Renderer.render({ target: [], type: "TABLE", ...BASE, rows: [{ type: "ROW", cells: [LINK_CELL] }] } as unknown as Node)}</>).container;
    const button = container.querySelector("td > button");
    expect(button?.getAttribute("type")).toBe("button");
    expect(tokens(button)).toEqual(["align-baseline", "border-0", "btn", "btn-link", "p-0", "react4j-inline-link", "text-start"]);
    expect(button?.textContent).toBe("Pump 3");
    expect(button?.hasAttribute("disabled")).toBe(false);
});

test("a button without inlineLink keeps its own classes (no link tokens leak onto an ordinary button)", () => {
    const plainButton = { type: "CELL", content: { target: ["row0", "cell0"], type: "BUTTON", name: { DEFAULT: "Open" }, style: "link" } };
    const container = render(<>{Renderer.render({ target: [], type: "TABLE", ...BASE, rows: [{ type: "ROW", cells: [plainButton] }] } as unknown as Node)}</>).container;
    expect(tokens(container.querySelector("td > button"))).toEqual(["btn", "btn-link"]);
});

// plan-372 K3c: the link of the selected row (and only that one) takes the body emphasis colour; the primary link colour misses 4.5:1 on its tint on the stock sheet.
test("only the name link of the selected row carries text-body-emphasis", () => {
    const rows = [
        { type: "ROW", selected: true, cells: [LINK_CELL] },
        { type: "ROW", cells: [LINK_CELL] }
    ];
    const container = render(<>{Renderer.render({ target: [], type: "TABLE", ...BASE, rows } as unknown as Node)}</>).container;
    const buttons = container.querySelectorAll("td > button");
    expect(tokens(buttons[0])).toContain("text-body-emphasis");
    expect(tokens(buttons[1])).not.toContain("text-body-emphasis");
    expect(tokens(buttons[1])).toEqual(["align-baseline", "border-0", "btn", "btn-link", "p-0", "react4j-inline-link", "text-start"]);
});

test("an ordinary link-style button in a selected row does not take the text-body-emphasis class (negative control)", () => {
    const plainButton = { type: "CELL", content: { target: ["row0", "cell0"], type: "BUTTON", name: { DEFAULT: "Open" }, style: "link" } };
    const container = render(<>{Renderer.render({ target: [], type: "TABLE", ...BASE, rows: [{ type: "ROW", selected: true, cells: [plainButton] }] } as unknown as Node)}</>).container;
    expect(tokens(container.querySelector("td > button"))).toEqual(["btn", "btn-link"]);
});
