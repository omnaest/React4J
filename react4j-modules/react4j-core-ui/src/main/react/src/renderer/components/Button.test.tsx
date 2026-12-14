import React from "react";
import { render, fireEvent, screen, act } from "@testing-library/react";
import { Button, ButtonNode, FOCUS_RETURN_MAX_FRAMES } from "./Button";
import { ServerHandler } from "../handler/Handler";
import { Backend } from "../../backend/Backend";

// Explicit factory mock (no automock): automocking would require Jest to load the real Backend module,
// which transitively pulls in axios's ESM-only build; CRA's default transformIgnorePatterns does not
// transform node_modules, so that path fails with "Cannot use import statement outside a module".
// A factory mock never evaluates the real module, so it sidesteps that pre-existing jest-config gap.
jest.mock("../../backend/Backend", () => ({
    Backend: {
        uploadFile: jest.fn(),
        sendEvent: jest.fn(),
        getUI: jest.fn(),
        getUISubNode: jest.fn(),
        fetchData: jest.fn()
    },
    BackendUri: {
        URI_UI: "ui",
        URI_UI_HANDLER: "ui/event",
        URI_UI_DATA_SOURCE: "ui/data/query",
        URI_UPLOAD: "ui/upload",
        resolve: jest.fn((uri: string) => uri)
    }
}));

const mockedSendEvent = Backend.sendEvent as jest.MockedFunction<typeof Backend.sendEvent>;

beforeEach(() => {
    jest.clearAllMocks();
    // sendEvent has always returned a Promise; the mock used to return undefined and got away with it because
    // nothing looked at the result. Button now waits on it to know when to stop being busy, so the double must
    // honour the same contract the real one does.
    mockedSendEvent.mockResolvedValue(undefined as never);
});

function createNode(onClick: ButtonNode["onClick"]): ButtonNode {
    return {
        target: [],
        type: Button.TYPE,
        name: { DEFAULT: "Click me" },
        style: "primary",
        onClick: onClick
    };
}

// The server serialises Button.Style as the LOWER-CASE enum name (ButtonImpl: style.name().toLowerCase()).
const SERVER_STYLE_TOKENS = ["primary", "secondary", "success", "danger", "warning", "info", "light", "dark", "link"];

describe("Button variant class list", () => {
    test.each(SERVER_STYLE_TOKENS)("style '%s' renders btn, its btn-<token> class and no bare 'btn-' token", (token) => {
        const node = { ...createNode(undefined), style: token };

        render(<Button node={node} />);

        const classes = Array.from(screen.getByRole("button").classList);
        expect(classes).toContain("btn");
        expect(classes).toContain("btn-" + token);
        expect(classes).not.toContain("btn-");
    });

    test.each([undefined, null, ""])("unset style (%p) renders plain btn with no btn-* variant class", (unset) => {
        const node = { ...createNode(undefined), style: unset as unknown as string };

        render(<Button node={node} />);

        const classes = Array.from(screen.getByRole("button").classList);
        expect(classes).toContain("btn");
        expect(classes.filter((c) => c.startsWith("btn-"))).toEqual([]);
    });
});

test("clicking a Button whose node.onClick is null does not throw and does not call Backend.sendEvent", async () => {
    const node = createNode(null as unknown as ButtonNode["onClick"]);

    render(<Button node={node} />);

    const button = await screen.findByText("Click me");

    expect(() => fireEvent.click(button)).not.toThrow();
    expect(mockedSendEvent).not.toHaveBeenCalled();
});

test("clicking a Button whose node.onClick is undefined does not throw and does not call Backend.sendEvent", async () => {
    const node = createNode(undefined);

    render(<Button node={node} />);

    const button = await screen.findByText("Click me");

    expect(() => fireEvent.click(button)).not.toThrow();
    expect(mockedSendEvent).not.toHaveBeenCalled();
});

test("clicking a Button with a SERVER onClick handler dispatches to Backend.sendEvent", async () => {
    const serverHandler: ServerHandler = {
        type: "SERVER",
        target: ["form", "submit", "button"],
        contextId: "ctx1"
    };
    const node = createNode(serverHandler);

    render(<Button node={node} />);

    const button = await screen.findByText("Click me");
    fireEvent.click(button);

    expect(mockedSendEvent).toHaveBeenCalledTimes(1);
    expect(mockedSendEvent).toHaveBeenCalledWith(
        ["form", "submit", "button"],
        "ctx1",
        undefined,
        undefined
    );
});

test("a Button disables itself and shows a spinner while its own round trip is in flight, and recovers afterwards", async () => {
    let settleRoundTrip!: () => void;
    mockedSendEvent.mockImplementation(() => new Promise<void>((resolve) => {
        settleRoundTrip = resolve;
    }) as never);

    const node = createNode({ type: "SERVER", target: ["t"], contextId: "ctx1" } as ServerHandler);
    render(<Button node={node} />);

    const button = await screen.findByRole("button");
    expect(button).not.toBeDisabled();

    await act(async () => {
        fireEvent.click(button);
    });

    // Disabled is the part that prevents a second submission of a mutating handler; the spinner only explains it.
    expect(button).toBeDisabled();
    expect(button).toHaveAttribute("aria-busy", "true");
    expect(button.querySelector(".spinner-border")).not.toBeNull();

    await act(async () => {
        settleRoundTrip();
    });

    expect(button).not.toBeDisabled();
    expect(button.querySelector(".spinner-border")).toBeNull();
});

test("a Button whose round trip FAILS still becomes usable again", async () => {
    let rejectRoundTrip!: (reason?: unknown) => void;
    mockedSendEvent.mockImplementation(() => new Promise<void>((resolve, reject) => {
        rejectRoundTrip = reject;
    }) as never);

    const node = createNode({ type: "SERVER", target: ["t"], contextId: "ctx1" } as ServerHandler);
    render(<Button node={node} />);

    const button = await screen.findByRole("button");
    await act(async () => {
        fireEvent.click(button);
    });
    expect(button).toBeDisabled();

    await act(async () => {
        rejectRoundTrip(new Error("network down"));
    });

    // The decisive one. A control left disabled after an error is a dead end on the single occasion the user most
    // needs to retry - which is why handleEvent resolves rather than rejects when a round trip fails.
    expect(button).not.toBeDisabled();
});

// ---- plan-372 K2b: the inline name link of a table row keeps the keyboard focus while its round trip runs

describe("inline link button while its round trip is running", () => {
    const handler = { type: "SERVER", target: ["row0", "cell0"] } as unknown as ButtonNode["onClick"];

    function pendingRoundTrip(): () => void {
        let resolve: () => void = () => undefined;
        mockedSendEvent.mockImplementation(() => new Promise<never>((done) => { resolve = () => done(undefined as never); }));
        return () => resolve();
    }

    test("an inline link stays enabled (aria-disabled) and keeps the focus, and a second click is ignored", async () => {
        const finish = pendingRoundTrip();
        render(<Button node={{ ...createNode(handler), style: "link", inlineLink: true }} />);
        const button = screen.getByRole("button");
        button.focus();

        fireEvent.click(button);

        expect(button.hasAttribute("disabled")).toBe(false);
        expect(button.getAttribute("aria-disabled")).toBe("true");
        expect(document.activeElement).toBe(button);
        fireEvent.click(button);
        expect(mockedSendEvent).toHaveBeenCalledTimes(1);
        await act(async () => finish());
        expect(button.getAttribute("aria-disabled")).toBeNull();
        expect(document.activeElement).toBe(button);
    });

    test("an ordinary button is still disabled while busy (control: the inline link rule does not leak)", async () => {
        const finish = pendingRoundTrip();
        render(<Button node={createNode(handler)} />);
        const button = screen.getByRole("button");

        fireEvent.click(button);

        expect(button.hasAttribute("disabled")).toBe(true);
        expect(button.getAttribute("aria-disabled")).toBeNull();
        await act(async () => finish());
    });
});

// plan-372 K3c: the focus return of the back action of MasterDetails.withBackAction.
describe("returnFocusToSelection (the back button of a master-detail screen)", () => {
    function panesMarkup(detailsNode: ButtonNode, extraBefore: string = ""): HTMLElement {
        const host = document.createElement("div");
        host.innerHTML = extraBefore
            + '<div class="row">'
            + '<div class="column" id="master"><table><tr aria-current="true"><td><button class="react4j-inline-link" id="sel">B</button><button id="menu">m</button></td></tr>'
            + '<tr><td><button class="react4j-inline-link" id="other">A</button></td></tr></table></div>'
            + '<div class="column" id="details"><div class="row"><div class="column" id="inner"></div></div></div></div>';
        document.body.appendChild(host);
        const inner = host.querySelector("#inner") as HTMLElement;
        const container = document.createElement("div");
        inner.appendChild(container);
        render(<Button node={detailsNode} />, { container });
        return host;
    }

    beforeEach(() => {
        document.body.innerHTML = "";
        let frame = 0;
        jest.spyOn(window, "requestAnimationFrame").mockImplementation((cb: FrameRequestCallback) => { frame++; return window.setTimeout(() => cb(frame), 0); });
    });
    afterEach(() => jest.restoreAllMocks());

    function backNode(flag: boolean): ButtonNode {
        return { ...createNode({ type: "SERVER", target: [] } as never), returnFocusToSelection: flag ? true : undefined } as ButtonNode;
    }

    test("focus lands on the selected row's link of the master pane beside the button, not on the row's menu or another row", async () => {
        const host = panesMarkup(backNode(true));
        fireEvent.click(host.querySelector("#inner button") as HTMLElement);
        await act(async () => { await new Promise((resolve) => setTimeout(resolve, 20)); });
        expect(document.activeElement).toBe(host.querySelector("#sel"));
    });

    test("the button is removed from the page by the re-render before the round trip ends: the focus still lands on the selected link (regression of the first IT run)", async () => {
        const host = panesMarkup(backNode(true));
        mockedSendEvent.mockImplementation(() => {
            (host.querySelector("#inner") as HTMLElement).innerHTML = "";
            return Promise.resolve(undefined) as never;
        });
        fireEvent.click(host.querySelector("#inner button") as HTMLElement);
        await act(async () => { await new Promise((resolve) => setTimeout(resolve, 20)); });
        expect(host.querySelector("#inner button")).toBeNull();
        expect(document.activeElement).toBe(host.querySelector("#sel"));
    });

    test("an element marked aria-current=page (the navigation) is never the target", async () => {
        const host = panesMarkup(backNode(true), '<nav><a href="#x" aria-current="page" id="nav">Home</a></nav>');
        fireEvent.click(host.querySelector("#inner button") as HTMLElement);
        await act(async () => { await new Promise((resolve) => setTimeout(resolve, 20)); });
        expect(document.activeElement).not.toBe(host.querySelector("#nav"));
        expect(document.activeElement).toBe(host.querySelector("#sel"));
    });

    test("without a selected row the first link of the master pane takes the focus", async () => {
        const host = panesMarkup(backNode(true));
        host.querySelector("tr")!.removeAttribute("aria-current");
        fireEvent.click(host.querySelector("#inner button") as HTMLElement);
        await act(async () => { await new Promise((resolve) => setTimeout(resolve, 20)); });
        expect(document.activeElement).toBe(host.querySelector("#sel"));
    });

    test("a button without the flag moves no focus (negative control: focus stays where the click left it)", async () => {
        const host = panesMarkup(backNode(false));
        const button = host.querySelector("#inner button") as HTMLElement;
        button.focus();
        fireEvent.click(button);
        await act(async () => { await new Promise((resolve) => setTimeout(resolve, 20)); });
        expect(document.activeElement).not.toBe(host.querySelector("#sel"));
    });

    test("a master pane that never becomes visible is given up silently after the bounded number of frames", async () => {
        const host = panesMarkup(backNode(true));
        const sel = host.querySelector("#sel") as HTMLElement;
        const focusCalls = jest.fn();
        sel.focus = focusCalls;
        fireEvent.click(host.querySelector("#inner button") as HTMLElement);
        await act(async () => { await new Promise((resolve) => setTimeout(resolve, 400)); });
        expect(document.activeElement).not.toBe(sel);
        expect(focusCalls.mock.calls.length).toBeLessThanOrEqual(FOCUS_RETURN_MAX_FRAMES);
        expect(focusCalls.mock.calls.length).toBeGreaterThan(1);
    });
});
