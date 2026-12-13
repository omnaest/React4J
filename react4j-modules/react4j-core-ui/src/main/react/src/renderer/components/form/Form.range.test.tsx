// plan-372 R3-X, defect 9cccd3a4: the form's RANGE branch read its value through this.props.renderingSupport, which a form nested in a
// Card (or anywhere the Renderer hands it no support) does not have, instead of the renderingSupport of its own rendering callback.
// The slider then showed the browser default (the middle of the range) instead of the field's value in the ui context.
import React from "react";
import { render, cleanup } from "@testing-library/react";
import { Provider } from "react-redux";
import { createStore } from "redux";
import { rootReducer } from "../../../reducer/Reducer";
import { Form, FormNode } from "./Form";
import { UIContext, UIContextAccessor } from "../../data/DataContextManager";

jest.mock("../../../backend/Backend", () => ({
    Backend: { uploadFile: jest.fn(), sendEvent: jest.fn(() => Promise.resolve()), getUI: jest.fn(), getUISubNode: jest.fn(), fetchData: jest.fn() },
    BackendUri: { URI_UI: "ui", URI_UI_HANDLER: "ui/event", URI_UI_DATA_SOURCE: "ui/data/query", URI_UPLOAD: "ui/upload", resolve: jest.fn((uri: string) => uri) }
}));

afterEach(cleanup);

const rangeNode = {
    target: [], type: Form.TYPE, contextId: "ctx1", inlineControls: false,
    elements: [{
        field: "level", contextId: "ctx1", type: "RANGE", label: { DEFAULT: "Level" }, description: { DEFAULT: "" },
        disabled: false, readonly: false, required: false, range: { min: "0", max: "10", step: "1" }
    }]
} as unknown as FormNode;

function storeWithLevel(level: string) {
    return createStore(rootReducer, { uiContexts: { ctx1: { contextId: "ctx1", data: { level }, internalData: {}, updateCounter: 0 } }, nodes: {} } as any);
}

describe("the form slider", () => {
    test("shows the field's value from the ui context when the form is given no rendering support of its own", () => {
        const { container } = render(<Provider store={storeWithLevel("3")}><Form node={rangeNode} /></Provider>);
        expect((container.querySelector("input[type=range]") as HTMLInputElement).value).toBe("3");
    });

    test("shows the value of its own rendering callback, not the one of a differing support passed as a prop", () => {
        const other: UIContext = { contextId: "ctx1", data: { level: "9" }, internalData: {}, updateCounter: 0 };
        const propSupport = {
            uiContextAccessor: { getUIContextById: () => other, getAllUIContexts: () => [other], updateUIContext: jest.fn(), initializeUIContext: jest.fn() } as UIContextAccessor,
            nodeContextAccessor: {}
        };
        const { container } = render(<Provider store={storeWithLevel("3")}><Form node={rangeNode} renderingSupport={propSupport as any} /></Provider>);
        expect((container.querySelector("input[type=range]") as HTMLInputElement).value).toBe("3");
    });
});
