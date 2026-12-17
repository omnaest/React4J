// plan-372 section 39 (K9 fix round 1, F1), Form.ButtonFormElement#withDisabledUntilChecked: a button of a form is disabled until a named checkbox of the same form is
// ticked, in the browser only. The default pins (a form that never asks) were captured from the HEAD Form.tsx and FormCheckbox.tsx BEFORE this change.
import React from "react";
import { render, cleanup, fireEvent } from "@testing-library/react";
import { Provider } from "react-redux";
import { createStore } from "redux";
import { rootReducer } from "../../../reducer/Reducer";
import { Form, FormElement, FormNode } from "./Form";
import { Backend } from "../../../backend/Backend";

jest.mock("../../../backend/Backend", () => ({
    Backend: { uploadFile: jest.fn(), uploadFileRaw: jest.fn(), sendEvent: jest.fn(() => Promise.resolve()), getUI: jest.fn(), getUISubNode: jest.fn(), fetchData: jest.fn() },
    BackendUri: { URI_UI: "ui", URI_UI_HANDLER: "ui/event", URI_UI_DATA_SOURCE: "ui/data/query", URI_UPLOAD: "ui/upload", resolve: jest.fn((uri: string) => uri) }
}));

afterEach(cleanup);

const mockedSendEvent = Backend.sendEvent as jest.MockedFunction<typeof Backend.sendEvent>;
beforeEach(() => mockedSendEvent.mockClear());

const common = { contextId: "ctx1", disabled: false, readonly: false, required: false };
const inputElement = (field: string) => ({ ...common, field, type: "INPUT", label: { DEFAULT: field.charAt(0).toUpperCase() + field.slice(1) }, description: { DEFAULT: "" }, input: { type: "text", placeholder: { DEFAULT: "" } } }) as unknown as FormElement;
const checkboxElement = (field: string, label: string) => ({ ...common, field, type: "FORMCHECKBOX", label: { DEFAULT: label }, description: { DEFAULT: "" }, checkbox: { checkboxType: "regular" } }) as unknown as FormElement;
const buttonElement = (text: string, button: object = {}, extra: object = {}) => ({ ...common, field: null, type: "BUTTON", label: { DEFAULT: "" }, description: { DEFAULT: "" }, button: { text: { DEFAULT: text }, variant: "danger", size: "", onClick: { type: "SERVER", target: ["delete"] }, ...button }, ...extra }) as unknown as FormElement;

function renderForm(elements: FormElement[], data: object = {}): HTMLElement {
    const node = { target: [], type: Form.TYPE, contextId: "ctx1", inlineControls: false, responsive: true, elements } as unknown as FormNode;
    const store = createStore(rootReducer, { uiContexts: { ctx1: { contextId: "ctx1", data, internalData: {}, updateCounter: 0 } }, nodes: {} } as any);
    return render(<Provider store={store}><Form node={node} /></Provider>).container;
}

const ACK = "I understand that the vault cannot be recovered";
const gated = () => [inputElement("note"), checkboxElement("ack", ACK), buttonElement("Delete vault", { disabledUntilChecked: "ack" })];
const deleteButton = (container: HTMLElement) => Array.from(container.querySelectorAll("button")).find((button) => button.textContent === "Delete vault") as HTMLButtonElement;
const box = (container: HTMLElement) => container.querySelector("input[type=checkbox]") as HTMLInputElement;

const PIN_CHECKBOX_AND_BUTTON = "<form novalidate=\"\"><fieldset class=\"react4j-form-fieldset \"><div class=\"\"><div class=\"form-check\"><input type=\"checkbox\" id=\"ack\" class=\"form-check-input\"><label title=\"\" for=\"ack\" class=\"form-check-label\">I agree</label></div></div><div class=\"\"><label>&nbsp;</label><button type=\"button\" class=\"mt-0 btn btn-danger\">Delete vault</button></div></fieldset></form>";

describe("a form that never asks for the gate", () => {
    test("the markup of a checkbox and a button is exactly what it always was (no span in the label, no disabled, no aria-describedby)", () => {
        const html = renderForm([checkboxElement("ack", "I agree"), buttonElement("Delete vault", { onClick: undefined })]).innerHTML;
        expect(html).toBe(PIN_CHECKBOX_AND_BUTTON);
    });
});

describe("with withDisabledUntilChecked", () => {
    test("the button is disabled while the box is unticked, enabled as soon as it is ticked and disabled again when it is unticked, with no round trip", () => {
        const container = renderForm(gated());
        expect(deleteButton(container).disabled).toBe(true);

        fireEvent.click(box(container));
        expect(box(container).checked).toBe(true);
        expect(deleteButton(container).disabled).toBe(false);

        fireEvent.click(box(container));
        expect(box(container).checked).toBe(false);
        expect(deleteButton(container).disabled).toBe(true);
        expect(mockedSendEvent).not.toHaveBeenCalled();
    });

    test("a box that starts ticked leaves the button enabled", () => {
        const container = renderForm(gated(), { ack: "true" });
        expect(box(container).checked).toBe(true);
        expect(deleteButton(container).disabled).toBe(false);
    });

    test("while disabled the button is described by the checkbox's label (a span with the label text and an id), and once enabled it is not", () => {
        const container = renderForm(gated());
        const describedBy = deleteButton(container).getAttribute("aria-describedby");
        expect(describedBy).toBe("ack_label");
        const target = container.querySelector("#ack_label");
        expect(target?.tagName).toBe("SPAN");
        expect(target?.textContent).toBe(ACK);
        // the span sits INSIDE the label, so clicking the text still ticks the box
        expect(container.querySelector("label.form-check-label")?.contains(target!)).toBe(true);

        fireEvent.click(box(container));
        expect(deleteButton(container).hasAttribute("aria-describedby")).toBe(false);
    });

    test("another checkbox of the form is not the gate: ticking it changes nothing", () => {
        const container = renderForm([checkboxElement("other", "Other"), ...gated()]);
        fireEvent.click(container.querySelector("input#other") as HTMLInputElement);
        expect(deleteButton(container).disabled).toBe(true);
        expect(container.querySelector("#other_label")).toBeNull();
    });

    test("a button that is disabled for its own reason stays disabled when the gate is open", () => {
        const container = renderForm([checkboxElement("ack", ACK), buttonElement("Delete vault", { disabledUntilChecked: "ack" }, { disabled: true })], { ack: "true" });
        expect(deleteButton(container).disabled).toBe(true);
    });

    test("a gate that names a field that is no checkbox of this form leaves the button as it was (the server refuses that when it renders)", () => {
        const container = renderForm([inputElement("note"), buttonElement("Delete vault", { disabledUntilChecked: "note" })]);
        expect(deleteButton(container).disabled).toBe(false);
    });

    test("Enter in a field presses no button while the gate is closed and presses the first enabled button once it is open", () => {
        const container = renderForm(gated());
        const form = container.querySelector("form") as HTMLFormElement;
        fireEvent.submit(form);
        expect(mockedSendEvent).not.toHaveBeenCalled();

        fireEvent.click(box(container));
        fireEvent.submit(form);
        expect(mockedSendEvent).toHaveBeenCalledTimes(1);
    });
});
