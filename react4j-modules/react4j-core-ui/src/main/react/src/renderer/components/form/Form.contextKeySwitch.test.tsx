// plan-372 K3c: a form whose context key changes (master-detail record switch) must show the NEW record's initial data.
import React from "react";
import { render, cleanup } from "@testing-library/react";
import { Provider } from "react-redux";
import { createStore } from "redux";
import { rootReducer } from "../../../reducer/Reducer";
import { Renderer } from "../../Renderer";
import { Form } from "./Form";
import { Input } from "./elements/Input";

jest.mock("../../../backend/Backend", () => ({
    Backend: { uploadFile: jest.fn(), uploadFileRaw: jest.fn(), sendEvent: jest.fn(() => Promise.resolve()), getUI: jest.fn(), getUISubNode: jest.fn(), fetchData: jest.fn() },
    BackendUri: { URI_UI: "ui", URI_UI_HANDLER: "ui/event", URI_UI_DATA_SOURCE: "ui/data/query", URI_UPLOAD: "ui/upload", resolve: jest.fn((uri: string) => uri) }
}));

afterEach(cleanup);

function formNode(key: string, city: string): any {
    return {
        target: [], type: Form.TYPE, contextId: key,
        uiContextData: { contextId: key, data: { city }, internalData: {} },
        elements: [{
            contextId: key, disabled: false, readonly: false, required: false, field: "city", type: Input.TYPE,
            label: { DEFAULT: "City" }, description: { DEFAULT: "" }, input: { type: "text", placeholder: { DEFAULT: "" } }
        }]
    };
}

test("a form node that changes its context key shows the new key's initial data", () => {
    const store = createStore(rootReducer, { uiContexts: {}, nodes: {} } as any);
    const view = render(<Provider store={store}>{Renderer.render(formNode("partner-1-r0", "Hamburg"))}</Provider>);
    expect((view.container.querySelector("input") as HTMLInputElement).value).toBe("Hamburg");
    view.rerender(<Provider store={store}>{Renderer.render(formNode("partner-2-r0", "Munich"))}</Provider>);
    expect((view.container.querySelector("input") as HTMLInputElement).value).toBe("Munich");
});
