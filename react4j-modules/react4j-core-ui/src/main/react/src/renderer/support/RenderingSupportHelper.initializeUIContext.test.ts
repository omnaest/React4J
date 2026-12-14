import { RenderingSupportHelper, UIContextsState, UpdateActions } from "./RenderingSupportHelper";
import { UIContextDataNode } from "../data/DataContextManager";

/**
 * plan-372 e71534a5 (O2): two nodes can carry ONE context id (the server derives the id from the Card-registered parent
 * chain only, so two Card>Form pairs both give "cardimpl.formimpl"). The client used to keep the first node's data and drop
 * the second's. It now copies the keys it does not hold yet, and never overwrites a key it holds.
 * The tests drive the REAL helper, with a plain state object and a counting dispatcher.
 */
function newHelper() {
    const state: UIContextsState = { uiContextRenderingCounter: 0, uiContexts: {} };
    const dispatched: string[] = [];
    const actions: UpdateActions = {
        updateUIContext: (uiContext) => { dispatched.push(uiContext.contextId); },
        updateNodeAction: () => { }
    };
    const accessor = RenderingSupportHelper.newRenderingSupport(state, actions).uiContextAccessor;
    return { state, dispatched, accessor };
}

function node(contextId: string, data: any, internalData?: any): UIContextDataNode {
    return { contextId, data, internalData };
}

test("two nodes with one id and distinct keys: both nodes' keys are kept", () => {
    const { state, accessor } = newHelper();
    accessor.initializeUIContext(node("cardimpl.formimpl", { first: "A" }, { firstInternal: { x: 1 } }));
    accessor.initializeUIContext(node("cardimpl.formimpl", { second: "B" }, { secondInternal: { y: 2 } }));

    expect(state.uiContexts["cardimpl.formimpl"].data).toEqual({ first: "A", second: "B" });
    expect(state.uiContexts["cardimpl.formimpl"].internalData).toEqual({ firstInternal: { x: 1 }, secondInternal: { y: 2 } });
});

test("two nodes with one id and the same key: the first wins", () => {
    const { state, accessor } = newHelper();
    accessor.initializeUIContext(node("id", { name: "first" }));
    accessor.initializeUIContext(node("id", { name: "second" }));

    expect(state.uiContexts["id"].data).toEqual({ name: "first" });
});

test("a value the user edited is never overwritten by a re-rendered node, a missing key is still added", () => {
    const { state, accessor } = newHelper();
    accessor.initializeUIContext(node("id", { name: "initial" }));
    state.uiContexts["id"].data["name"] = "typed by the user";

    accessor.initializeUIContext(node("id", { name: "initial", other: "added" }));

    expect(state.uiContexts["id"].data).toEqual({ name: "typed by the user", other: "added" });
});

test("an empty entry pre-created by getUIContextById is filled by the node", () => {
    const { state, accessor } = newHelper();
    accessor.getUIContextById("id");

    accessor.initializeUIContext(node("id", { name: "initial" }, { i: { a: 1 } }));

    expect(state.uiContexts["id"].data).toEqual({ name: "initial" });
    expect(state.uiContexts["id"].internalData).toEqual({ i: { a: 1 } });
});

test("it dispatches only when something was added, so a re-render of the same node cannot loop", () => {
    const { dispatched, accessor } = newHelper();
    accessor.initializeUIContext(node("id", { a: "1" }));
    expect(dispatched).toEqual(["id"]);

    accessor.initializeUIContext(node("id", { a: "1" }));
    accessor.initializeUIContext(node("id", { a: "other" }));
    expect(dispatched).toEqual(["id"]);

    accessor.initializeUIContext(node("id", { a: "1", b: "2" }));
    expect(dispatched).toEqual(["id", "id"]);
});

test("a first node keeps working as before: a missing data or internalData becomes an empty object, no contextId does nothing", () => {
    const { state, dispatched, accessor } = newHelper();
    accessor.initializeUIContext({ contextId: "id" } as any);
    accessor.initializeUIContext(undefined);
    accessor.initializeUIContext({ contextId: "", data: { a: "1" } });

    expect(state.uiContexts["id"].data).toEqual({});
    expect(state.uiContexts["id"].internalData).toEqual({});
    expect(Object.keys(state.uiContexts)).toEqual(["id"]);
    expect(dispatched).toEqual(["id"]);
});
