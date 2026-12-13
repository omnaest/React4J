// plan-372 R4-F, kanban aa7fe0e7: the toggle's aria-controls names the id of THIS collapse's own content element, and that id is unique per
// collapse on the page. It used to be the fixed string "collapse-content", which no element carried.
import React from "react";
import { render, cleanup, fireEvent } from "@testing-library/react";
import { Collapse, CollapseNode } from "./Collapse";

jest.mock("../../backend/Backend", () => ({
    Backend: { uploadFile: jest.fn(), uploadFileRaw: jest.fn(), sendEvent: jest.fn(() => Promise.resolve()), getUI: jest.fn(), getUISubNode: jest.fn(), fetchData: jest.fn() },
    BackendUri: { URI_UI: "ui", URI_UI_HANDLER: "ui/event", URI_UI_DATA_SOURCE: "ui/data/query", URI_UPLOAD: "ui/upload", resolve: jest.fn((uri: string) => uri) }
}));

afterEach(cleanup);

function collapseNode(label: string, initiallyOpen: boolean): CollapseNode {
    return {
        target: [],
        type: Collapse.TYPE,
        toggleLabel: { DEFAULT: label },
        initiallyOpen,
        content: { target: [], type: "UNKNOWN_FOR_TEST" }
    } as unknown as CollapseNode;
}

function renderCollapses(...nodes: CollapseNode[]): HTMLElement {
    return render(<div>{nodes.map((node, index) => <Collapse key={index} node={node} />)}</div>).container;
}

describe("collapse aria-controls", () => {
    test("names exactly one element, the content element of the collapse", () => {
        const container = renderCollapses(collapseNode("Toggle", true));
        const toggle = container.querySelector("button") as HTMLElement;
        const controlled = toggle.getAttribute("aria-controls") as string;

        expect(controlled).toBeTruthy();
        expect(container.querySelectorAll("[id='" + controlled + "']").length).toBe(1);
        expect((container.querySelector("[id='" + controlled + "']") as HTMLElement).parentElement).toBe(toggle.parentElement);
    });

    test("is unique per collapse on the page, and each names its own content", () => {
        const container = renderCollapses(collapseNode("First", true), collapseNode("Second", false));
        const toggles = Array.from(container.querySelectorAll("button"));
        const controlled = toggles.map((toggle) => toggle.getAttribute("aria-controls") as string);

        expect(toggles.length).toBe(2);
        expect(new Set(controlled).size).toBe(2);
        controlled.forEach((id) => expect(container.querySelectorAll("[id='" + id + "']").length).toBe(1));
        // the content element named by a toggle follows that toggle, not the other one
        toggles.forEach((toggle, index) => expect(toggle.nextElementSibling?.getAttribute("id")).toBe(controlled[index]));
    });

    test("keeps its id when the collapse is toggled", () => {
        const container = renderCollapses(collapseNode("Toggle", false));
        const toggle = container.querySelector("button") as HTMLElement;
        const before = toggle.getAttribute("aria-controls");

        fireEvent.click(toggle);

        expect(toggle.getAttribute("aria-expanded")).toBe("true");
        expect(toggle.getAttribute("aria-controls")).toBe(before);
        expect(container.querySelectorAll("[id='" + before + "']").length).toBe(1);
    });
});
