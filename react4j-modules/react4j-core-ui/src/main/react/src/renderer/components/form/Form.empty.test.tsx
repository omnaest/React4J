// plan-372 slice R4-F, kanban 19fe0f81: a Form node with no elements must render (an empty form), not throw.
// Form.tsx used `.map(...).reduce((l, r) => l || r)` with no initial value, which throws a TypeError on an empty array.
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

function renderForm(elements: FormElement[]): HTMLElement {
    const node = { target: [], type: Form.TYPE, contextId: "ctx1", inlineControls: false, elements } as unknown as FormNode;
    const store = createStore(rootReducer, { uiContexts: { ctx1: { contextId: "ctx1", data: {}, internalData: {}, updateCounter: 0 } }, nodes: {} } as any);
    return render(<Provider store={store}><Form node={node} /></Provider>).container;
}

describe("a form with no elements", () => {
    test("an empty element list renders an empty form and does not throw", () => {
        const container = renderForm([]);
        expect(container.querySelector("form")).not.toBeNull();
        expect(container.querySelectorAll("input, select, button, textarea").length).toBe(0);
    });

    test("an empty form uses no layout column class", () => {
        const container = renderForm([]);
        expect(container.querySelector(".col-12")).toBeNull();
    });
});
