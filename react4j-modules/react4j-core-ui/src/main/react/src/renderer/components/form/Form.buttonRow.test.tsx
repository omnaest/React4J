// plan-372 K4 (a), Form.withButtonRow(): every button element renders together, in declaration order, at the position of the first one.
// The two default pins (a form without the flag) were captured from the HEAD Form.tsx BEFORE this change, by rendering a copy of it.
import React from "react";
import { render, cleanup } from "@testing-library/react";
import { Provider } from "react-redux";
import { createStore } from "redux";
import { rootReducer } from "../../../reducer/Reducer";
import { Form, FormElement, FormNode } from "./Form";

jest.mock("../../../backend/Backend", () => ({
    Backend: { uploadFile: jest.fn(), uploadFileRaw: jest.fn(), sendEvent: jest.fn(() => Promise.resolve()), getUI: jest.fn(), getUISubNode: jest.fn(), fetchData: jest.fn() },
    BackendUri: { URI_UI: "ui", URI_UI_HANDLER: "ui/event", URI_UI_DATA_SOURCE: "ui/data/query", URI_UPLOAD: "ui/upload", resolve: jest.fn((uri: string) => uri) }
}));

afterEach(cleanup);

const common = { contextId: "ctx1", disabled: false, readonly: false, required: false };
const inputElement = (field: string, extra: object = {}) => ({ ...common, field, type: "INPUT", label: { DEFAULT: field.charAt(0).toUpperCase() + field.slice(1) }, description: { DEFAULT: "" }, input: { type: "text", placeholder: { DEFAULT: "" } }, ...extra }) as unknown as FormElement;
const buttonElement = (text: string, extra: object = {}) => ({ ...common, field: null, type: "BUTTON", label: { DEFAULT: "" }, description: { DEFAULT: "" }, button: { text: { DEFAULT: text }, variant: "primary", size: "" }, ...extra }) as unknown as FormElement;

function renderForm(elements: FormElement[], buttonRow?: boolean): HTMLElement {
    const node = { target: [], type: Form.TYPE, contextId: "ctx1", inlineControls: false, responsive: true, elements, ...(buttonRow === undefined ? {} : { buttonRow }) } as unknown as FormNode;
    const store = createStore(rootReducer, { uiContexts: { ctx1: { contextId: "ctx1", data: {}, internalData: {}, updateCounter: 0 } }, nodes: {} } as any);
    return render(<Provider store={store}><Form node={node} /></Provider>).container;
}

const PIN_DEFAULT = "<form novalidate=\"\"><fieldset class=\"react4j-form-fieldset \"><div class=\"\"><label class=\"form-label\" for=\"note\" id=\"note_label\">Note</label><input name=\"note\" placeholder=\"\" feedbacktype=\"valid\" aria-label=\"Note\" type=\"text\" id=\"note\" class=\"form-control\" value=\"\"></div><div class=\"\"><label>&nbsp;</label><button type=\"button\" class=\"mt-0 btn btn-primary\">Cancel</button></div><div class=\"\"><label>&nbsp;</label><button type=\"button\" class=\"mt-0 btn btn-primary\">Save</button></div></fieldset></form>";
const PIN_DEFAULT_COLUMNS = "<form novalidate=\"\"><fieldset class=\"react4j-form-fieldset row g-3\"><div class=\"col-md-6\"><label class=\"form-label\" for=\"note\" id=\"note_label\">Note</label><input name=\"note\" placeholder=\"\" feedbacktype=\"valid\" aria-label=\"Note\" type=\"text\" id=\"note\" class=\"form-control\" value=\"\"></div><div class=\"col-md-3\"><label>&nbsp;</label><button type=\"button\" class=\"w-100 mt-0 btn btn-primary\">Cancel</button></div><div class=\"col-md-3\"><label>&nbsp;</label><button type=\"button\" class=\"w-100 mt-0 btn btn-primary\">Save</button></div></fieldset></form>";

describe("without the button row (the default)", () => {
    test("the markup of a form with an input and two buttons is exactly what it always was", () => {
        expect(renderForm([inputElement("note"), buttonElement("Cancel"), buttonElement("Save")]).innerHTML).toBe(PIN_DEFAULT);
    });

    test("the markup under column layout is exactly what it always was (column spans, w-100 buttons)", () => {
        const html = renderForm([inputElement("note", { colspan: "6" }), buttonElement("Cancel", { colspan: "3" }), buttonElement("Save", { colspan: "3" })]).innerHTML;
        expect(html).toBe(PIN_DEFAULT_COLUMNS);
    });

    test("an explicit buttonRow false is the default too", () => {
        expect(renderForm([inputElement("note"), buttonElement("Cancel"), buttonElement("Save")], false).innerHTML).toBe(PIN_DEFAULT);
    });
});

describe("with the button row", () => {
    test("both buttons sit in ONE block after the input, with the documented classes, in declaration order and with no label", () => {
        const container = renderForm([inputElement("note"), buttonElement("Cancel"), buttonElement("Save")], true);

        const blocks = container.querySelectorAll("div.react4j-form-buttons.d-grid.gap-2.d-md-flex.justify-content-md-end");
        expect(blocks.length).toBe(1);
        expect(Array.from(blocks[0].querySelectorAll("button")).map((button) => button.textContent)).toEqual(["Cancel", "Save"]);
        expect(blocks[0].querySelectorAll("label").length).toBe(0);
        // The block takes the place of the first button: after the input's row, and nothing else follows it.
        const rows = Array.from(container.querySelector("fieldset")!.children);
        expect(rows.length).toBe(2);
        expect(rows[1].contains(blocks[0])).toBe(true);
        expect(container.querySelectorAll("button").length).toBe(2);
    });

    test("the framework never reorders: the order of declaration is the order shown, whatever the buttons are", () => {
        const container = renderForm([buttonElement("Save"), inputElement("note"), buttonElement("Cancel"), buttonElement("Help")], true);

        expect(Array.from(container.querySelectorAll("button")).map((button) => button.textContent)).toEqual(["Save", "Cancel", "Help"]);
        // The block sits where the FIRST button was declared: before the input.
        const rows = Array.from(container.querySelector("fieldset")!.children);
        expect(rows.length).toBe(2);
        expect(rows[0].querySelector(".react4j-form-buttons")).not.toBeNull();
        expect(rows[1].querySelector("input")).not.toBeNull();
    });

    test("under column layout the block takes col-12, and a column span no longer pins a button to w-100", () => {
        const container = renderForm([inputElement("note", { colspan: "6" }), buttonElement("Cancel", { colspan: "3" }), buttonElement("Save", { colspan: "3" })], true);

        const block = container.querySelector(".react4j-form-buttons") as HTMLElement;
        expect(block.parentElement!.className).toBe("col-12");
        block.querySelectorAll("button").forEach((button) => expect(button.className).not.toContain("w-100"));
    });

    test("without column layout the wrapper carries no column class", () => {
        const container = renderForm([buttonElement("Save")], true);

        expect(container.querySelector(".react4j-form-buttons")!.parentElement!.hasAttribute("class")).toBe(false);
    });

    test("a form without a button renders no block at all", () => {
        const container = renderForm([inputElement("note")], true);

        expect(container.querySelector(".react4j-form-buttons")).toBeNull();
    });

    test("no id repeats and no id is 'null': two buttons in the row keep the unique-id class closed", () => {
        const container = renderForm([inputElement("note"), buttonElement("Cancel"), buttonElement("Save")], true);
        const ids = Array.from(container.querySelectorAll("[id]")).map((element) => element.id);

        expect(new Set(ids).size).toBe(ids.length);
        expect(ids.filter((id) => id.startsWith("null"))).toEqual([]);
    });
});
