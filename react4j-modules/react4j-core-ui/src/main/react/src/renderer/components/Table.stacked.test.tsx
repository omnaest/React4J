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

test("below the breakpoint the complete markup is div[role=list] of listitem records, every field with its column title, in column order", () => {
    mockMatchMedia(false);
    const container = draw({ ...TWO_COLUMNS, rows: [{ type: "ROW", cells: [text("a1"), text("a2")] }, { type: "ROW", cells: [text("b1"), text("b2")] }] });
    const record = (first: string, second: string) =>
        '<div class="react4j-table-record border-bottom py-2 d-flex align-items-start gap-2" role="listitem">' +
        '<dl class="row gx-2 mb-0 flex-grow-1">' +
        '<dt class="col-5 text-body-secondary fw-normal">Name</dt><dd class="col-7 mb-1 text-break"><span>' + first + "</span></dd>" +
        '<dt class="col-5 text-body-secondary fw-normal">State</dt><dd class="col-7 mb-1 text-break"><span>' + second + "</span></dd>" +
        "</dl></div>";
    expect(innerHtml(container)).toBe('<div role="list">' + record("a1", "a2") + record("b1", "b2") + "</div>");
    expect(container.querySelector("table")).toBeNull();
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

test("a link cell stays a link button inside its dd, and the row menu sits in its own element after the fields", () => {
    mockMatchMedia(false);
    const container = draw({
        ...TWO_COLUMNS,
        rowActionsLabel: { DEFAULT: "Actions" },
        rows: [{ type: "ROW", cells: [LINK_CELL, text("ok")], actions: ACTIONS("Actions for pump 3") }, { type: "ROW", cells: [text("x"), text("y")] }]
    });
    const link = container.querySelector("dd button");
    expect(link?.textContent).toBe("Pump 3");
    expect(tokens(link)).toEqual(expect.arrayContaining(["btn", "btn-link", "p-0", "border-0", "align-baseline", "text-start", "react4j-inline-link"]));
    const records = container.querySelectorAll("[role=listitem]");
    expect(records).toHaveLength(2);
    const menuHolder = records[0].querySelector(":scope > div.flex-shrink-0");
    expect(menuHolder?.querySelector("button.dropdown-toggle")).not.toBeNull();
    expect(menuHolder?.previousElementSibling?.tagName).toBe("DL");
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
