import React from "react";
import { act, render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";
import { stackedBelowWidth } from "./Table";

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

// plan-372 K3d: Table.withStackedBelow. window.matchMedia is mocked both ways; the real Renderer is used.

type Listener = () => void;
let queries: string[] = [];
let listeners: Listener[] = [];
let matches = true;

function mockMatchMedia(initial: boolean): void {
    matches = initial;
    queries = [];
    listeners = [];
    (window as any).matchMedia = (query: string) => {
        queries.push(query);
        return {
            get matches() { return matches; },
            media: query,
            addEventListener: (_type: string, listener: Listener) => { listeners.push(listener); },
            removeEventListener: (_type: string, listener: Listener) => { listeners = listeners.filter(l => l !== listener); },
            addListener: () => undefined,
            removeListener: () => undefined
        };
    };
}

function crossTo(value: boolean): void {
    matches = value;
    act(() => { listeners.forEach(listener => listener()); });
}

afterEach(() => {
    delete (window as any).matchMedia;
    document.documentElement.style.removeProperty("--bs-breakpoint-md");
});

function draw(node: Record<string, unknown>): HTMLElement {
    return render(<>{Renderer.render({ target: [], type: "TABLE", ...node } as unknown as Node)}</>).container;
}

const innerHtml = (container: HTMLElement): string => container.innerHTML.replace(/ data-location="[^"]*"/g, "");
const text = (value: string) => ({ type: "CELL", content: { target: [], type: "TEXT", texts: [{ DEFAULT: value }] } });
const LINK_CELL = { type: "CELL", content: { target: ["row0", "cell0"], type: "BUTTON", name: { DEFAULT: "Pump 3" }, style: "link", inlineLink: true } };
const ACTIONS = (label: string) => ({
    target: ["actions"],
    type: "DROPDOWN",
    presentation: "BUTTON",
    rowActions: true,
    icon: "ellipsis-v",
    ariaLabel: label,
    items: [{ kind: "LINK", text: { DEFAULT: "Edit" }, active: false, disabled: false }]
});
const OPTIONS = { size: "", responsive: true, stackedBelow: "MD" };
const TWO_COLUMNS = {
    columnTitles: [{ DEFAULT: "Name" }, { DEFAULT: "State" }],
    options: OPTIONS
};
const tokens = (element: Element | null): string[] => (element?.getAttribute("class") ?? "").split(/\s+/).filter(Boolean).sort();

test("below the breakpoint the complete markup is div[role=list] of listitem records: the first column is the title line, the others are fields with a small muted title above the value", () => {
    mockMatchMedia(false);
    const container = draw({ ...TWO_COLUMNS, rows: [{ type: "ROW", cells: [text("a1"), text("a2")] }, { type: "ROW", cells: [text("b1"), text("b2")] }] });
    const record = (first: string, second: string) =>
        '<div class="react4j-table-record border-bottom py-2 px-2" role="listitem">' +
        '<div class="react4j-table-record-head d-flex align-items-center gap-2"><div class="react4j-table-record-title flex-grow-1 text-break"><span>' + first + "</span></div></div>" +
        '<dl class="row row-cols-2 gx-2 gy-0 mb-0 mt-1">' +
        '<div class="col"><dt class="small lh-base text-body-secondary fw-normal">State</dt><dd class="mb-0 lh-base text-break"><span>' + second + "</span></dd></div>" +
        "</dl></div>";
    expect(innerHtml(container)).toBe('<div role="list">' + record("a1", "a2") + record("b1", "b2") + "</div>");
    expect(container.querySelector("table")).toBeNull();
});

test("a five-field record is a title line plus the other four fields in two columns: every column but the first has its title and its value once, in column order", () => {
    mockMatchMedia(false);
    const titles = ["Pump", "Location", "Status", "Flow", "Pressure"];
    const container = draw({
        columnTitles: titles.map((title) => ({ DEFAULT: title })),
        options: OPTIONS,
        rows: [{ type: "ROW", cells: ["Pump 3", "Hall 2", "Online", "4 m3/h", "2.1 bar"].map(text) }]
    });
    const record = container.querySelector("[role=listitem]")!;
    expect(record.querySelector(".react4j-table-record-title")?.textContent).toBe("Pump 3");
    expect(Array.from(record.querySelectorAll("dl > .col > dt")).map((dt) => dt.textContent)).toEqual(["Location", "Status", "Flow", "Pressure"]);
    expect(Array.from(record.querySelectorAll("dl > .col > dd")).map((dd) => dd.textContent)).toEqual(["Hall 2", "Online", "4 m3/h", "2.1 bar"]);
    expect(record.querySelector("dl")?.className).toContain("row-cols-2");
    expect(record.querySelectorAll("dt")).toHaveLength(4);
    // the first column's title is not drawn a second time: the title line IS that field
    expect(Array.from(record.querySelectorAll("dt")).map((dt) => dt.textContent)).not.toContain("Pump");
});

test("a record whose table has one column is its title line alone, with an empty field list", () => {
    mockMatchMedia(false);
    const container = draw({ columnTitles: [{ DEFAULT: "Name" }], options: OPTIONS, rows: [{ type: "ROW", cells: [text("only")] }] });
    expect(container.querySelector(".react4j-table-record-title")?.textContent).toBe("only");
    expect(container.querySelectorAll("dt")).toHaveLength(0);
});

test("at and above the breakpoint it is exactly today's table, wrapped as before, and the stackedBelow option writes nothing of its own", () => {
    mockMatchMedia(true);
    const stacked = innerHtml(draw({ ...TWO_COLUMNS, rows: [{ type: "ROW", cells: [text("a1"), text("a2")] }] }));
    delete (window as any).matchMedia;
    const plain = innerHtml(draw({ ...TWO_COLUMNS, options: { size: "", responsive: true }, rows: [{ type: "ROW", cells: [text("a1"), text("a2")] }] }));
    expect(stacked).toBe(plain);
    expect(stacked).toContain('<div class="table-responsive"><table class="table">');
    expect(stacked).not.toContain("role=\"list\"");
});

test("the query is min-width at the breakpoint: the documented 768px for MD when the sheet defines no custom property", () => {
    mockMatchMedia(true);
    draw({ ...TWO_COLUMNS, rows: [{ type: "ROW", cells: [text("a1"), text("a2")] }] });
    expect(queries).toContain("(min-width: 768px)");
    expect(stackedBelowWidth("MD")).toEqual({ px: 768, source: "fallback" });
    expect(stackedBelowWidth("SM")?.px).toBe(576);
    expect(stackedBelowWidth("LG")?.px).toBe(992);
    expect(stackedBelowWidth("XL")?.px).toBe(1200);
    expect(stackedBelowWidth("XXL")?.px).toBe(1400);
    expect(stackedBelowWidth("HUGE")).toBeUndefined();
});

test("the width is read from the served sheet's --bs-breakpoint custom property when it defines one", () => {
    document.documentElement.style.setProperty("--bs-breakpoint-md", "800px");
    expect(stackedBelowWidth("MD")).toEqual({ px: 800, source: "sheet" });
});

test("an unknown breakpoint name from a newer server and a browser without matchMedia both render the table", () => {
    mockMatchMedia(false);
    expect(draw({ ...TWO_COLUMNS, options: { ...OPTIONS, stackedBelow: "HUGE" }, rows: [{ type: "ROW", cells: [text("a1"), text("a2")] }] }).querySelector("table")).not.toBeNull();
    delete (window as any).matchMedia;
    expect(draw({ ...TWO_COLUMNS, rows: [{ type: "ROW", cells: [text("a1"), text("a2")] }] }).querySelector("table")).not.toBeNull();
});

test("crossing the breakpoint switches the form in both directions, one DOM at a time", () => {
    mockMatchMedia(true);
    const container = draw({ ...TWO_COLUMNS, rows: [{ type: "ROW", cells: [text("a1"), text("a2")] }] });
    expect(container.querySelector("table")).not.toBeNull();
    expect(container.querySelector("[role=list]")).toBeNull();
    crossTo(false);
    expect(container.querySelector("table")).toBeNull();
    expect(container.querySelectorAll("[role=list]")).toHaveLength(1);
    expect(container.textContent).toContain("a2");
    crossTo(true);
    expect(container.querySelector("table")).not.toBeNull();
    expect(container.querySelector("[role=list]")).toBeNull();
});

test("a link cell is the title line and stays a link button, and the row menu sits in its own element beside it at the top right", () => {
    mockMatchMedia(false);
    const container = draw({
        ...TWO_COLUMNS,
        rowActionsLabel: { DEFAULT: "Actions" },
        rows: [{ type: "ROW", cells: [LINK_CELL, text("ok")], actions: ACTIONS("Actions for pump 3") }, { type: "ROW", cells: [text("x"), text("y")] }]
    });
    const link = container.querySelector(".react4j-table-record-title button");
    expect(link?.textContent).toBe("Pump 3");
    expect(tokens(link)).toEqual(expect.arrayContaining(["btn", "btn-link", "p-0", "border-0", "align-baseline", "text-start", "react4j-inline-link"]));
    const records = container.querySelectorAll("[role=listitem]");
    expect(records).toHaveLength(2);
    const menuHolder = records[0].querySelector(":scope > .react4j-table-record-head > div.flex-shrink-0");
    expect(menuHolder?.querySelector("button.dropdown-toggle")).not.toBeNull();
    expect(menuHolder?.previousElementSibling?.className).toContain("react4j-table-record-title");
    // the menu is NOT inside the field list, so the list holds fields only
    expect(records[0].querySelector("dl button.dropdown-toggle")).toBeNull();
    expect(records[1].querySelector("button.dropdown-toggle")).toBeNull();
    expect(container.querySelector("th")).toBeNull();
});

test("a selected row keeps fw-semibold and aria-current and gets the tint, and no other record does", () => {
    mockMatchMedia(false);
    const container = draw({
        ...TWO_COLUMNS,
        rows: [{ type: "ROW", cells: [text("a1"), text("a2")] }, { type: "ROW", selected: true, cells: [text("b1"), text("b2")] }]
    });
    const records = container.querySelectorAll("[role=listitem]");
    expect(records[0].getAttribute("aria-current")).toBeNull();
    expect(tokens(records[0])).not.toContain("bg-body-tertiary");
    expect(tokens(records[0])).not.toContain("fw-semibold");
    expect(records[1].getAttribute("aria-current")).toBe("true");
    expect(tokens(records[1])).toEqual(expect.arrayContaining(["bg-body-tertiary", "fw-semibold"]));
    expect(container.querySelectorAll("[aria-selected]")).toHaveLength(0);
    expect(container.querySelectorAll("[aria-current]")).toHaveLength(1);
});

// K9 fix round 3: Table#withStackedFullWidthColumns. A declared column is col-12, so its label and value use the record's whole content width; the others keep row-cols-2.
const FOUR_COLUMNS = (stackedFullWidthColumns?: number[]) => ({
    columnTitles: [{ DEFAULT: "Name" }, { DEFAULT: "City" }, { DEFAULT: "Status" }, { DEFAULT: "Email" }],
    options: { ...OPTIONS, ...(stackedFullWidthColumns ? { stackedFullWidthColumns } : {}) },
    rows: [{ type: "ROW", cells: [text("Cascade"), text("Bonn"), text("active"), text("contact@cascade-water.example")] }]
});
const fieldClasses = (container: HTMLElement): string[] => Array.from(container.querySelectorAll("dl > div")).map(field => field.getAttribute("class") ?? "");

test("a declared column is col-12 and every undeclared field keeps the half-width slot", () => {
    mockMatchMedia(false);
    expect(fieldClasses(draw(FOUR_COLUMNS([3])))).toEqual(["col", "col", "col col-12"]);
});

test("nothing declared, or an empty declaration, renders exactly as before", () => {
    mockMatchMedia(false);
    const before = innerHtml(draw(FOUR_COLUMNS()));
    expect(fieldClasses(draw(FOUR_COLUMNS()))).toEqual(["col", "col", "col"]);
    expect(innerHtml(draw(FOUR_COLUMNS([])))).toBe(before);
});

test("several declared columns are each col-12, the title line (column 0) and an index outside the table are ignored", () => {
    mockMatchMedia(false);
    expect(fieldClasses(draw(FOUR_COLUMNS([1, 3])))).toEqual(["col col-12", "col", "col col-12"]);
    expect(fieldClasses(draw(FOUR_COLUMNS([0, 7, -1])))).toEqual(["col", "col", "col"]);
});

test("a declared column keeps its title above its value and the value of the column stays present", () => {
    mockMatchMedia(false);
    const field = draw(FOUR_COLUMNS([3])).querySelectorAll("dl > div")[2];
    expect(field.querySelector("dt")?.textContent).toBe("Email");
    expect(field.querySelector("dd")?.textContent).toBe("contact@cascade-water.example");
});

test("at and above the breakpoint the table form is unchanged by a declaration", () => {
    mockMatchMedia(true);
    const withDeclaration = innerHtml(draw(FOUR_COLUMNS([3])));
    const without = innerHtml(draw(FOUR_COLUMNS()));
    expect(withDeclaration).toBe(without);
    expect(withDeclaration).toContain("<table");
});
