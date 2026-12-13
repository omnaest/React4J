// plan-372 D1 / defect 9d67d0df: the label and the description of a form row used to share one id ("<id>_description"),
// so the control's aria-describedby resolved to the LABEL. Every id must be unique and the description must be the description.
// jest-dom 4 has no toHaveAccessibleDescription, so aria-describedby is resolved by hand.
import React from "react";
import { render } from "@testing-library/react";
import { Input, InputFormElement } from "./Input";
import { DropDown, DropDownFormElement } from "./DropDown";
import { UIContext, UIContextAccessor } from "../../../data/DataContextManager";
import { NodeContextAccessor } from "../../../Renderer";

jest.mock("../../../../backend/Backend", () => ({
    Backend: { uploadFile: jest.fn(), sendEvent: jest.fn(), getUI: jest.fn(), getUISubNode: jest.fn(), fetchData: jest.fn() },
    BackendUri: { URI_UI: "ui", URI_UI_HANDLER: "ui/event", URI_UI_DATA_SOURCE: "ui/data/query", URI_UPLOAD: "ui/upload", resolve: jest.fn((uri: string) => uri) }
}));

function support() {
    const contexts: { [contextId: string]: UIContext } = {
        ctx1: { contextId: "ctx1", data: {}, internalData: {}, updateCounter: 0 }
    };
    const uiContextAccessor = {
        getUIContextById: (contextId: string) => contexts[contextId],
        getAllUIContexts: () => Object.values(contexts),
        updateUIContext: jest.fn(),
        initializeUIContext: jest.fn()
    } as UIContextAccessor;
    return { uiContextAccessor, nodeContextAccessor: {} as NodeContextAccessor };
}

const base = {
    field: "note",
    contextId: "ctx1",
    label: { DEFAULT: "Note label" },
    description: { DEFAULT: "Note help text" },
    disabled: false,
    readonly: false,
    required: false
};

const inputElement: InputFormElement = {
    ...base,
    type: Input.TYPE,
    input: { type: "text", placeholder: { DEFAULT: "" } }
};

const dropDownElement: DropDownFormElement = {
    ...base,
    type: DropDown.TYPE,
    dropDown: { multiselect: false, options: [{ key: "a", label: { DEFAULT: "A" } }] }
};

const rows: Array<[string, () => HTMLElement, string]> = [
    ["text input", () => render(<Input id="note" element={inputElement} onUpdate={jest.fn()} updateCounter={0} renderingSupport={support()} />).container, "input"],
    ["drop down", () => render(<DropDown id="note" element={dropDownElement} onUpdate={jest.fn()} updateCounter={0} renderingSupport={support()} />).container, "select"]
];

describe.each(rows)("a %s row with a label and a description", (_name, renderRow, controlSelector) => {
    test("every id in the rendered row is unique", () => {
        const container = renderRow();
        const ids = Array.from(container.querySelectorAll("[id]")).map((element) => element.id);
        expect(ids.length).toBeGreaterThanOrEqual(3);
        expect(new Set(ids).size).toBe(ids.length);
    });

    test("the control's accessible description is the description text, not the label", () => {
        const container = renderRow();
        const control = container.querySelector(controlSelector) as HTMLElement;
        const described = (control.getAttribute("aria-describedby") || "")
            .split(/\s+/)
            .filter((id) => id.length > 0)
            .map((id) => container.querySelector("#" + id)?.textContent);
        expect(described).toEqual(["Note help text"]);
    });

    test("the label still names the control (for= points at it)", () => {
        const container = renderRow();
        const control = container.querySelector(controlSelector) as HTMLElement;
        const label = container.querySelector("label") as HTMLLabelElement;
        expect(label.getAttribute("for")).toBe(control.id);
        expect(label.textContent).toBe("Note label");
        expect(label.id).not.toBe("");
    });
});
