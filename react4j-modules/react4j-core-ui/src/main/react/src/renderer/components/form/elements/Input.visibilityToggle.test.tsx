// plan-372 K4 (b), Form.InputFormElement#withVisibilityToggle(): a show/hide button that switches the input type in the browser only.
import React from "react";
import { render, fireEvent, cleanup } from "@testing-library/react";
import { Provider } from "react-redux";
import { createStore } from "redux";
import { rootReducer } from "../../../../reducer/Reducer";
import { Input, InputFormElement } from "./Input";
import { Form, FormElement, FormNode } from "../Form";
import { Backend } from "../../../../backend/Backend";
import { UIContext, UIContextAccessor, UIContextDataNode } from "../../../data/DataContextManager";
import { NodeContextAccessor } from "../../../Renderer";

jest.mock("../../../../backend/Backend", () => ({
    Backend: { uploadFile: jest.fn(), uploadFileRaw: jest.fn(), sendEvent: jest.fn(() => Promise.resolve()), getUI: jest.fn(), getUISubNode: jest.fn(), fetchData: jest.fn() },
    BackendUri: { URI_UI: "ui", URI_UI_HANDLER: "ui/event", URI_UI_DATA_SOURCE: "ui/data/query", URI_UPLOAD: "ui/upload", resolve: jest.fn((uri: string) => uri) }
}));

afterEach(cleanup);
beforeEach(() => jest.clearAllMocks());

const mockedSendEvent = Backend.sendEvent as jest.MockedFunction<typeof Backend.sendEvent>;

/** Markup of a password input that never asked for the toggle: the single-line markup pinned by Input.rows.test.tsx (captured before plan-353) with type=password. */
const PASSWORD_WITHOUT_TOGGLE_HTML = "<label class=\"form-label\" for=\"pw\" id=\"pw_label\">Password</label><input name=\"pw\" placeholder=\"\" feedbacktype=\"valid\" aria-label=\"Password\" type=\"password\" id=\"pw\" class=\"form-control\" value=\"\">";

function passwordElement(field: string, input: object = {}, extra: object = {}): InputFormElement {
    return {
        field, contextId: "ctx1", type: Input.TYPE, label: { DEFAULT: "Password" }, description: { DEFAULT: "" },
        disabled: false, readonly: false, required: false,
        input: { type: "password", placeholder: { DEFAULT: "" }, ...input },
        ...extra
    } as unknown as InputFormElement;
}

const TOGGLE = { visibilityToggle: true, showLabel: { DEFAULT: "Show password" }, hideLabel: { DEFAULT: "Hide password" } };

function uiContextAccessor(initial: { [key: string]: any } = {}): UIContextAccessor {
    const contexts: { [contextId: string]: UIContext } = { ctx1: { contextId: "ctx1", data: initial, internalData: {}, updateCounter: 0 } };
    return {
        getUIContextById: (contextId: string) => contexts[contextId],
        getAllUIContexts: () => Object.values(contexts),
        updateUIContext: (uiContext: UIContext) => { contexts[uiContext.contextId] = uiContext; },
        initializeUIContext: (uiContext?: UIContextDataNode) => { if (uiContext) { contexts[uiContext.contextId] = { ...uiContext, updateCounter: 0 }; } }
    };
}

function renderInput(element: InputFormElement, id: string = "pw", inline: boolean = false, onUpdate = jest.fn()) {
    return render(<Input id={id} inline={inline} element={element} onUpdate={onUpdate} updateCounter={0}
        renderingSupport={{ uiContextAccessor: uiContextAccessor(), nodeContextAccessor: {} as NodeContextAccessor }} />);
}

describe("without the toggle", () => {
    test("the markup of a password input is exactly what it always was", () => {
        expect(renderInput(passwordElement("pw")).container.innerHTML).toBe(PASSWORD_WITHOUT_TOGGLE_HTML);
    });

    test("visibilityToggle false is the same as absent", () => {
        expect(renderInput(passwordElement("pw", { visibilityToggle: false })).container.innerHTML).toBe(PASSWORD_WITHOUT_TOGGLE_HTML);
    });
});

describe("with the toggle", () => {
    test("the input and one button sit in a has-validation input group, the label outside it", () => {
        const { container } = renderInput(passwordElement("pw", TOGGLE));

        const group = container.querySelector("div.input-group.has-validation") as HTMLElement;
        expect(group).not.toBeNull();
        expect(group.querySelector("input#pw")).not.toBeNull();
        const buttons = group.querySelectorAll("button");
        expect(buttons.length).toBe(1);
        expect(container.querySelector("label")!.parentElement).toBe(container);
        const toggle = buttons[0];
        expect(toggle.getAttribute("type")).toBe("button");
        // plan-372 e71534a5 (K4 carried item): Bootstrap's addon class gives the toggle the input's border colour on every sheet (btn-outline-secondary's border was
        // clearly darker); the computed equality is FormButtonRowChecks'
        expect(toggle.classList.contains("input-group-text")).toBe(true);
        expect(toggle.classList.contains("btn-outline-secondary")).toBe(false);
        expect(toggle.getAttribute("aria-controls")).toBe("pw");
        expect(toggle.getAttribute("aria-pressed")).toBe("false");
        expect(toggle.getAttribute("aria-label")).toBe("Show password");
        expect(toggle.querySelector("i.fas.fa-eye[aria-hidden='true']")).not.toBeNull();
    });

    test("pressing it shows the password as text, flips aria-pressed, the label and the icon, and keeps the focus on the toggle", () => {
        const { container } = renderInput(passwordElement("pw", TOGGLE));
        const input = container.querySelector("input") as HTMLInputElement;
        const toggle = container.querySelector("button") as HTMLButtonElement;
        toggle.focus();

        fireEvent.click(toggle);

        expect(input.getAttribute("type")).toBe("text");
        expect(toggle.getAttribute("aria-pressed")).toBe("true");
        expect(toggle.getAttribute("aria-label")).toBe("Hide password");
        expect(toggle.querySelector("i.fa-eye-slash")).not.toBeNull();
        expect(document.activeElement).toBe(toggle);

        fireEvent.click(toggle);

        expect(input.getAttribute("type")).toBe("password");
        expect(toggle.getAttribute("aria-pressed")).toBe("false");
        expect(toggle.getAttribute("aria-label")).toBe("Show password");
    });

    test("the toggle sends nothing to the server and never calls onUpdate: the value is not touched", () => {
        const onUpdate = jest.fn();
        const { container } = renderInput(passwordElement("pw", TOGGLE), "pw", false, onUpdate);

        fireEvent.click(container.querySelector("button") as HTMLButtonElement);

        expect(mockedSendEvent).not.toHaveBeenCalled();
        expect(onUpdate).not.toHaveBeenCalled();
    });

    test("the labels come from the node (a translation) and fall back to the English when the node has none", () => {
        const german = renderInput(passwordElement("pw", { ...TOGGLE, showLabel: { DEFAULT: "Passwort anzeigen" }, hideLabel: { DEFAULT: "Passwort verbergen" } })).container;
        expect(german.querySelector("button")!.getAttribute("aria-label")).toBe("Passwort anzeigen");
        fireEvent.click(german.querySelector("button") as HTMLButtonElement);
        expect(german.querySelector("button")!.getAttribute("aria-label")).toBe("Passwort verbergen");
        cleanup();

        const plain = renderInput(passwordElement("pw", { visibilityToggle: true })).container;
        expect(plain.querySelector("button")!.getAttribute("aria-label")).toBe("Show password");
    });

    test("a description keeps its id and the input's aria-describedby, and sits after the group", () => {
        const { container } = renderInput(passwordElement("pw", TOGGLE, { description: { DEFAULT: "At least 12 characters" } }));

        expect(container.querySelector("input")!.getAttribute("aria-describedby")).toBe("pw_description");
        const description = container.querySelector("#pw_description") as HTMLElement;
        expect(description.textContent).toBe("At least 12 characters");
        expect(container.querySelector(".input-group")!.contains(description)).toBe(false);
    });

    test("a disabled input disables its toggle", () => {
        const { container } = renderInput(passwordElement("pw", TOGGLE, { disabled: true }));

        expect((container.querySelector("button") as HTMLButtonElement).disabled).toBe(true);
    });

    test("inside an inline input group the toggle joins it with no group of its own, and carries no label", () => {
        const { container } = renderInput(passwordElement("pw", TOGGLE), "pw", true);

        expect(container.querySelector(".input-group")).toBeNull();
        expect(container.querySelector("label")).toBeNull();
        expect(Array.from(container.children).map((child) => child.tagName)).toEqual(["INPUT", "BUTTON"]);
    });
});

describe("two password inputs in one form", () => {
    function renderForm(elements: FormElement[]): HTMLElement {
        const node = { target: [], type: Form.TYPE, contextId: "ctx1", inlineControls: false, responsive: true, elements } as unknown as FormNode;
        const store = createStore(rootReducer, { uiContexts: { ctx1: { contextId: "ctx1", data: {}, internalData: {}, updateCounter: 0 } }, nodes: {} } as any);
        return render(<Provider store={store}><Form node={node} /></Provider>).container;
    }

    test("give two distinct toggles whose aria-controls resolve each to its own input, and each toggles only its own", () => {
        const container = renderForm([passwordElement("first", TOGGLE), passwordElement("second", TOGGLE)] as unknown as FormElement[]);

        const toggles = Array.from(container.querySelectorAll("button")) as HTMLButtonElement[];
        expect(toggles.map((toggle) => toggle.getAttribute("aria-controls"))).toEqual(["first", "second"]);
        toggles.forEach((toggle) => expect(container.querySelectorAll("#" + toggle.getAttribute("aria-controls")).length).toBe(1));
        const ids = Array.from(container.querySelectorAll("[id]")).map((element) => element.id);
        expect(new Set(ids).size).toBe(ids.length);

        fireEvent.click(toggles[1]);

        expect(container.querySelector("#first")!.getAttribute("type")).toBe("password");
        expect(container.querySelector("#second")!.getAttribute("type")).toBe("text");
    });

    test("Enter in the form presses the form's first button, never the visibility toggle in front of it", () => {
        const submit = {
            contextId: "ctx1", field: null, type: "BUTTON", label: { DEFAULT: "" }, description: { DEFAULT: "" }, disabled: false, readonly: false, required: false,
            button: { text: { DEFAULT: "Save" }, size: "", onClick: { type: "SERVER", target: ["form", "save"], contextId: "ctx1" } }
        } as unknown as FormElement;
        const container = renderForm([passwordElement("first", TOGGLE), submit]);

        fireEvent.submit(container.querySelector("form") as HTMLFormElement);

        expect(container.querySelector("#first")!.getAttribute("type")).toBe("password");
        expect(container.querySelector("button")!.getAttribute("aria-pressed")).toBe("false");
        expect(mockedSendEvent).toHaveBeenCalledTimes(1);
    });
});
