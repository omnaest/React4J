// plan-372 R3-X, defect f2886dcc: no id and no id reference without a real target.
// Before: every Form BUTTON (no field) emitted aria-describedby="null_description " and an empty <small id="null_description">, so two
// buttons in one form duplicated an id; an element without a description still pointed aria-describedby at an empty <small>.
// jest-dom 4 has no toHaveAccessibleDescription, so aria-describedby is resolved by hand.
import React from "react";
import { render, cleanup } from "@testing-library/react";
import { Provider } from "react-redux";
import { createStore } from "redux";
import { rootReducer } from "../../../reducer/Reducer";
import { Form, FormElement, FormNode } from "./Form";
import { Input } from "./elements/Input";
import { DropDown } from "./elements/DropDown";
import { FormCheckbox } from "./elements/FormCheckbox";
import { FileUpload } from "./elements/FileUpload";

jest.mock("../../../backend/Backend", () => ({
    Backend: { uploadFile: jest.fn(), uploadFileRaw: jest.fn(), sendEvent: jest.fn(() => Promise.resolve()), getUI: jest.fn(), getUISubNode: jest.fn(), fetchData: jest.fn() },
    BackendUri: { URI_UI: "ui", URI_UI_HANDLER: "ui/event", URI_UI_DATA_SOURCE: "ui/data/query", URI_UPLOAD: "ui/upload", resolve: jest.fn((uri: string) => uri) }
}));

afterEach(cleanup);

const common = { contextId: "ctx1", disabled: false, readonly: false, required: false };

function buttonElement(text: string, description: string = ""): FormElement {
    return {
        ...common,
        field: null,
        type: "BUTTON",
        label: { DEFAULT: "" },
        description: { DEFAULT: description },
        button: { text: { DEFAULT: text }, size: "" }
    } as unknown as FormElement;
}

function fieldElement(type: string, field: string, description: string, extra: object): FormElement {
    return { ...common, field, type, label: { DEFAULT: field + " label" }, description: { DEFAULT: description }, ...extra } as unknown as FormElement;
}

function renderForm(elements: FormElement[], inlineControls: boolean = false): HTMLElement {
    const node = { target: [], type: Form.TYPE, contextId: "ctx1", inlineControls, elements } as unknown as FormNode;
    const store = createStore(rootReducer, { uiContexts: { ctx1: { contextId: "ctx1", data: {}, internalData: {}, updateCounter: 0 } }, nodes: {} } as any);
    return render(<Provider store={store}><Form node={node} /></Provider>).container;
}

function tokensOf(control: Element): string[] {
    return (control.getAttribute("aria-describedby") || "").split(/\s+/).filter((token) => token.length > 0);
}

describe("buttons of a form have no field and therefore no id of their own to derive", () => {
    test("two buttons in one form have no duplicate id, no 'null' id and no aria-describedby", () => {
        const container = renderForm([buttonElement("Save"), buttonElement("Cancel")]);
        const ids = Array.from(container.querySelectorAll("[id]")).map((element) => element.id);
        expect(new Set(ids).size).toBe(ids.length);
        expect(ids.filter((id) => id.startsWith("null"))).toEqual([]);
        const buttons = Array.from(container.querySelectorAll("button"));
        expect(buttons.map((button) => button.textContent)).toEqual(["Save", "Cancel"]);
        buttons.forEach((button) => expect(button.hasAttribute("aria-describedby")).toBe(false));
        expect(container.querySelectorAll("small").length).toBe(0);
    });

    test("a button WITH a description still shows the text, without an id it cannot own and without a token", () => {
        const container = renderForm([buttonElement("Save", "Stores the draft"), buttonElement("Cancel")]);
        expect(container.querySelector("small")?.textContent).toBe("Stores the draft");
        expect(container.querySelector("small")?.hasAttribute("id")).toBe(false);
        container.querySelectorAll("button").forEach((button) => expect(button.hasAttribute("aria-describedby")).toBe(false));
    });
});

describe.each([
    ["text input", () => fieldElement(Input.TYPE, "note", "", { input: { type: "text", placeholder: { DEFAULT: "" } } }), "input"],
    ["drop down", () => fieldElement(DropDown.TYPE, "note", "", { dropDown: { multiselect: false, options: [{ key: "a", label: { DEFAULT: "A" } }] } }), "select"],
    ["checkbox", () => fieldElement(FormCheckbox.TYPE, "note", "", { checkbox: { checkboxType: "regular" } }), "input"],
    ["range", () => fieldElement("RANGE", "note", "", { range: { min: "0", max: "10", step: "1" } }), "input"],
    ["file upload", () => fieldElement(FileUpload.TYPE, "note", "", { fileUpload: { uploadUrl: "ui/upload", uploadId: "u", accept: "*", maxSize: 1, onComplete: undefined } }), "input"]
] as Array<[string, () => FormElement, string]>)("a %s without a description", (_name, element, controlSelector) => {
    test("emits no description element, no token and no aria-describedby attribute", () => {
        const container = renderForm([element()]);
        const control = container.querySelector(controlSelector) as HTMLElement;
        expect(control).not.toBeNull();
        expect(control.hasAttribute("aria-describedby")).toBe(false);
        expect(container.querySelector("small")).toBeNull();
        expect(container.querySelector("[id$='_description']")).toBeNull();
    });
});

describe.each([
    ["text input", () => fieldElement(Input.TYPE, "note", "Note help", { input: { type: "text", placeholder: { DEFAULT: "" } } }), "input"],
    ["drop down", () => fieldElement(DropDown.TYPE, "note", "Note help", { dropDown: { multiselect: false, options: [{ key: "a", label: { DEFAULT: "A" } }] } }), "select"],
    ["checkbox", () => fieldElement(FormCheckbox.TYPE, "note", "Note help", { checkbox: { checkboxType: "regular" } }), "input"],
    ["range", () => fieldElement("RANGE", "note", "Note help", { range: { min: "0", max: "10", step: "1" } }), "input"]
] as Array<[string, () => FormElement, string]>)("a %s with a description", (_name, element, controlSelector) => {
    test("has exactly one token and it resolves to the description text, with no trailing space", () => {
        const container = renderForm([element()]);
        const control = container.querySelector(controlSelector) as HTMLElement;
        expect(control.getAttribute("aria-describedby")).toBe("note_description");
        expect(tokensOf(control).map((id) => container.querySelector("#" + id)?.textContent)).toEqual(["Note help"]);
    });
});

describe("an inline control renders no description element", () => {
    test("so it carries no token pointing at one", () => {
        const container = renderForm([fieldElement(Input.TYPE, "note", "Note help", { input: { type: "text", placeholder: { DEFAULT: "" } } })], true);
        const control = container.querySelector("input") as HTMLElement;
        expect(container.querySelector("small")).toBeNull();
        expect(control.hasAttribute("aria-describedby")).toBe(false);
    });
});
