// The REAL Backend.ts runs here (its sendEvent and getUISubNode are what is under test); only axios is replaced, through
// an explicit factory so axios's ESM build is never evaluated (react4j-core-ui-jest-mock-backend-factory-not-automock).
jest.mock("axios", () => ({
    __esModule: true,
    default: {
        post: jest.fn(),
        get: jest.fn()
    }
}));

import React from "react";
import { act, cleanup, render } from "@testing-library/react";
import { Provider } from "react-redux";
import { createStore } from "redux";
import Axios from "axios";
import { Backend } from "../backend/Backend";
import { rootReducer } from "../reducer/Reducer";
import { Node, Renderer } from "../renderer/Renderer";
import { CompositeNode } from "../renderer/components/Composite";
import { TextNode } from "../renderer/components/Text";
import { StreamingTextNode } from "../renderer/components/StreamingText";
import { PushRerenderingContainerNode } from "../renderer/components/PushRerenderingContainer";
import { PUSH_RECONNECT_DELAY_MS, PushClient, PushStreamListener } from "./PushClient";

/**
 * plan-363 S2, the client half of server push, at the boundary a page sees: nodes rendered through the real Renderer, a real
 * redux store, the real Backend with axios replaced, and the stream transport replaced by an injected factory (jsdom has no
 * EventSource). Frames are fed exactly as the server writes them (react4j-core CLAUDE.md, "Server push").
 */

const VIEW_ID = "view-0123456789abcdef";

interface FakeStream {
    url: string;
    listener: PushStreamListener;
    closed: boolean;
    close(): void;
}

let streams: FakeStream[];
let streamFactory: jest.Mock;
const mockedPost = Axios.post as jest.MockedFunction<typeof Axios.post>;

beforeEach(() => {
    PushClient.resetForTests();
    streams = [];
    streamFactory = jest.fn((url: string, listener: PushStreamListener) => {
        const stream: FakeStream = {
            url,
            listener,
            closed: false,
            close() {
                this.closed = true;
            }
        };
        streams.push(stream);
        return stream;
    });
    PushClient.configureForTests({ streamFactory, viewIdGenerator: () => VIEW_ID });
    mockedPost.mockResolvedValue({ data: {} } as any);
});

afterEach(() => {
    cleanup();
    PushClient.resetForTests();
    jest.useRealTimers();
});

function newStore() {
    return createStore(rootReducer, { uiContexts: {}, nodes: {} });
}

function textNode(target: string[], text: string): TextNode {
    return { target, type: "TEXT", texts: [{ DEFAULT: text }] };
}

function streamingText(name: string, text: string, target: string[] = ["page", name]): StreamingTextNode {
    return { target, type: "STREAMINGTEXT", name, text };
}

function pushContainer(name: string, target: string[], content: Node): PushRerenderingContainerNode {
    return { target, type: "PUSHRERENDERINGCONTAINER", name, content };
}

function composite(target: string[], elements: Node[]): CompositeNode {
    return { target, type: "COMPOSITE", elements };
}

function renderPage(node: Node, store = newStore()) {
    return render(<Provider store={store}>{Renderer.render(node)}</Provider>);
}

function sendOpenFrame(stream: FakeStream) {
    act(() => stream.listener.onOpenFrame(JSON.stringify({ view: VIEW_ID })));
}

function sendPushFrame(stream: FakeStream, frame: { seq: number, kind: string, name: string, text?: string }) {
    act(() => stream.listener.onPushFrame(JSON.stringify(frame)));
}

/** Lets the re-fetch promises (axios mock -> getUISubNode -> dispatch) settle, then one macrotask for rejection tracking. */
async function settle() {
    await act(async () => {
        await new Promise((resolve) => setTimeout(resolve, 0));
    });
}

function eventPostCalls() {
    return mockedPost.mock.calls.filter((call) => call[0] === "ui/event");
}

function subNodePostTargets(): string[] {
    return mockedPost.mock.calls.filter((call) => call[0] === "ui").map((call) => (call[1] as any).target.join("."));
}

describe("AE0(c): a page without a push node opens no stream, but its requests carry the page id (plan-409 AC15, supersedes plan-363 C4)", () => {
    test("rendering a tree with no push node never invokes the stream factory, and sendEvent, getUISubNode and getUI carry the page id header", async () => {
        renderPage(composite(["page"], [textNode(["page", "t"], "plain text")]));

        await Backend.sendEvent(["page", "button"], "ctx1");
        await Backend.getUISubNode(["page", "t"]);
        Backend.getUI();

        expect(streamFactory).not.toHaveBeenCalled();
        const pageHeader = { headers: { "X-React4J-View": VIEW_ID } };
        const call = eventPostCalls()[0];
        expect(call).toBeDefined();
        // before plan-409 this was `call.length` 2: url and body only, no header on a page without a push node
        expect(call.length).toBe(3);
        expect(call[2]).toEqual(pageHeader);
        expect(mockedPost.mock.calls.filter((c) => c[0] === "ui")[0][2]).toEqual(pageHeader);
        expect((Axios.get as jest.Mock).mock.calls[0]).toEqual(["ui", pageHeader]);
    });
});

describe("with a push node mounted", () => {
    test("the page opens exactly one stream, whose url carries the view id, and sendEvent carries the same id as X-React4J-View", async () => {
        const { unmount } = renderPage(composite(["page"], [
            streamingText("reply", ""),
            streamingText("status", ""),
            pushContainer("transcript", ["page", "transcript"], textNode(["page", "transcript", "t"], "t0"))
        ]));
        unmount();
        renderPage(composite(["page"], [streamingText("reply", "")]));

        await Backend.sendEvent(["page", "button"], "ctx1");

        expect(streamFactory).toHaveBeenCalledTimes(1);
        expect(streams[0].url).toBe("ui/push?view=" + VIEW_ID);
        const config = eventPostCalls()[0][2] as any;
        expect(config.headers["X-React4J-View"]).toBe(VIEW_ID);
    });

    test("AC15: the view in the stream url equals the page id every request carries, and the same stream url is re-opened after the transport gave up", async () => {
        jest.useFakeTimers();
        renderPage(composite(["page"], [streamingText("reply", "")]));

        act(() => streams[0].listener.onClosed());
        act(() => {
            jest.advanceTimersByTime(PUSH_RECONNECT_DELAY_MS);
        });
        await Backend.sendEvent(["page", "button"], "ctx1");
        await Backend.getUISubNode(["page", "transcript"]);
        Backend.getUI();

        expect(streams.length).toBe(2);
        expect(streams[0].url).toBe("ui/push?view=" + VIEW_ID);
        expect(streams[1].url).toBe(streams[0].url);
        const pageHeader = { headers: { "X-React4J-View": VIEW_ID } };
        expect(eventPostCalls()[0][2]).toEqual(pageHeader);
        expect(mockedPost.mock.calls.filter((call) => call[0] === "ui")[0][2]).toEqual(pageHeader);
        expect((Axios.get as jest.Mock).mock.calls[0][1]).toEqual(pageHeader);
    });
});

describe("AE1/AE2: StreamingText shows the page-local text of its name", () => {
    test("shows the node's initial text while nothing was pushed for its name", () => {
        const { container } = renderPage(composite(["page"], [streamingText("reply", "initial")]));

        expect(container.textContent).toBe("initial");
    });

    test("appendText \"al\" then \"pha\" shows \"al\" then \"alpha\"; another name is untouched", () => {
        const { getByText, container } = renderPage(composite(["page"], [streamingText("reply", ""), streamingText("other", "unchanged")]));
        const stream = streams[0];
        sendOpenFrame(stream);

        sendPushFrame(stream, { seq: 1, kind: "appendText", name: "reply", text: "al" });
        expect(getByText("al")).toBeTruthy();

        sendPushFrame(stream, { seq: 2, kind: "appendText", name: "reply", text: "pha" });
        expect(container.textContent).toBe("alphaunchanged");
    });

    test("setText(\"\") empties the text, and a newline is kept as a line break without any class", () => {
        const { container } = renderPage(composite(["page"], [streamingText("reply", "initial")]));
        const stream = streams[0];
        sendOpenFrame(stream);

        sendPushFrame(stream, { seq: 1, kind: "setText", name: "reply", text: "line one\nline two" });
        const span = container.querySelector("span") as HTMLElement;
        expect(span.textContent).toBe("line one\nline two");
        expect(span.style.whiteSpace).toBe("pre-wrap");
        expect(span.getAttribute("class")).toBeNull();

        sendPushFrame(stream, { seq: 2, kind: "setText", name: "reply", text: "" });
        expect(container.textContent).toBe("");
    });

    test("streamed text survives an unmount/re-mount of the StreamingText and a re-mount of its ancestor", () => {
        const page = composite(["page"], [streamingText("reply", "initial")]);
        const store = newStore();
        const first = render(<Provider store={store}><div>{Renderer.render(page)}</div></Provider>);
        sendOpenFrame(streams[0]);
        sendPushFrame(streams[0], { seq: 1, kind: "appendText", name: "reply", text: "streamed" });

        // the ancestor element changes type: React re-mounts the whole subtree, StreamingText included
        first.rerender(<Provider store={store}><section>{Renderer.render(page)}</section></Provider>);
        expect(first.container.textContent).toBe("streamed");

        first.unmount();
        const second = renderPage(composite(["page"], [streamingText("reply", "initial")]));
        expect(second.container.textContent).toBe("streamed");
    });
});

describe("AE8: pushed text is text", () => {
    test("pushed <b>x</b> renders as those characters, not as a b element", () => {
        const { container } = renderPage(composite(["page"], [streamingText("reply", "")]));
        sendOpenFrame(streams[0]);

        sendPushFrame(streams[0], { seq: 1, kind: "setText", name: "reply", text: "<b>x</b>" });

        expect(container.querySelector("b")).toBeNull();
        expect(container.textContent).toBe("<b>x</b>");
    });
});

describe("AE3: rerender re-fetches the mounted containers of that name", () => {
    const TRANSCRIPT_A = ["page", "transcriptA"];
    const TRANSCRIPT_B = ["page", "transcriptB"];
    const OTHER = ["page", "other"];

    function containersPage() {
        return composite(["page"], [
            pushContainer("transcript", TRANSCRIPT_A, textNode([...TRANSCRIPT_A, "t"], "a0")),
            pushContainer("transcript", TRANSCRIPT_B, textNode([...TRANSCRIPT_B, "t"], "b0")),
            pushContainer("other", OTHER, textNode([...OTHER, "t"], "o0"))
        ]);
    }

    function answerSubNodeRequests(textPerTarget: { [target: string]: string }, failingTargets: string[] = []) {
        mockedPost.mockImplementation(((url: string, body: any) => {
            if (url === "ui") {
                const key = body.target.join(".");
                if (failingTargets.indexOf(key) >= 0) {
                    return Promise.reject(new Error("re-fetch failed for " + key));
                }
                const node = pushContainer(key === OTHER.join(".") ? "other" : "transcript", body.target, textNode([...body.target, "t"], textPerTarget[key]));
                return Promise.resolve({ data: { target: body.target, node } });
            }
            return Promise.resolve({ data: {} });
        }) as any);
    }

    test("rerender(\"transcript\") re-fetches both transcript containers through POST ui {target}, the store and the page show the new state, the other container is not re-fetched", async () => {
        answerSubNodeRequests({ "page.transcriptA": "a1", "page.transcriptB": "b1" });
        const store = newStore();
        const { container } = renderPage(containersPage(), store);
        sendOpenFrame(streams[0]);
        expect(container.textContent).toBe("a0b0o0");

        sendPushFrame(streams[0], { seq: 1, kind: "rerender", name: "transcript" });
        await settle();

        expect(subNodePostTargets().sort()).toEqual(["page.transcriptA", "page.transcriptB"]);
        expect((store.getState().nodes["page.transcriptA"] as any).content.texts[0].DEFAULT).toBe("a1");
        expect(container.textContent).toBe("a1b1o0");
    });

    // "Caught" is shown by the report only the catch handler writes. A process "unhandledRejection" listener was tried as a
    // second witness and never fired in this jest/jsdom setup even with the catch removed (mutation M11), so it proved nothing.
    test("a failed re-fetch is caught: the failure is reported naming the container, the other container still updates", async () => {
        answerSubNodeRequests({ "page.transcriptB": "b1" }, ["page.transcriptA"]);
        const warn = jest.spyOn(console, "warn").mockImplementation(() => undefined);
        try {
            const { container } = renderPage(containersPage());
            sendOpenFrame(streams[0]);

            sendPushFrame(streams[0], { seq: 1, kind: "rerender", name: "transcript" });
            await settle();

            expect(warn.mock.calls.some((call) => String(call[0]).includes("re-fetching push container page.transcriptA failed"))).toBe(true);
            expect(container.textContent).toBe("a0b1o0");
        } finally {
            warn.mockRestore();
        }
    });
});

describe("AE7: heal on a reconnect and on a sequence gap", () => {
    function twoContainerPage() {
        return composite(["page"], [
            pushContainer("transcript", ["page", "transcript"], textNode(["page", "transcript", "t"], "t0")),
            pushContainer("sidebar", ["page", "sidebar"], textNode(["page", "sidebar", "t"], "s0"))
        ]);
    }

    test("the first open frame re-fetches nothing; a second open frame re-fetches every mounted push container", async () => {
        renderPage(twoContainerPage());

        sendOpenFrame(streams[0]);
        await settle();
        expect(subNodePostTargets()).toEqual([]);

        sendOpenFrame(streams[0]);
        await settle();
        expect(subNodePostTargets().sort()).toEqual(["page.sidebar", "page.transcript"]);
    });

    test("a seq gap re-fetches every mounted push container; consecutive seqs do not", async () => {
        const { container } = renderPage(composite(["page"], [twoContainerPage(), streamingText("reply", "")]));
        sendOpenFrame(streams[0]);

        sendPushFrame(streams[0], { seq: 1, kind: "appendText", name: "reply", text: "a" });
        sendPushFrame(streams[0], { seq: 2, kind: "appendText", name: "reply", text: "b" });
        await settle();
        expect(subNodePostTargets()).toEqual([]);

        sendPushFrame(streams[0], { seq: 4, kind: "appendText", name: "reply", text: "d" });
        await settle();
        expect(subNodePostTargets().sort()).toEqual(["page.sidebar", "page.transcript"]);
        // the frame that revealed the gap is still applied
        expect(container.textContent).toContain("abd");
    });

    test("after the transport gives up, the stream is re-opened with the same view id and its open frame heals", async () => {
        jest.useFakeTimers();
        renderPage(twoContainerPage());
        sendOpenFrame(streams[0]);

        act(() => streams[0].listener.onClosed());
        expect(streams[0].closed).toBe(true);
        expect(streamFactory).toHaveBeenCalledTimes(1);

        act(() => {
            jest.advanceTimersByTime(PUSH_RECONNECT_DELAY_MS);
        });
        expect(streamFactory).toHaveBeenCalledTimes(2);
        expect(streams[1].url).toBe("ui/push?view=" + VIEW_ID);

        // the server restarts seq on the new connection; its open frame is a reconnect, so it heals
        sendOpenFrame(streams[1]);
        await act(async () => {
            await Promise.resolve();
            await Promise.resolve();
        });
        expect(subNodePostTargets().sort()).toEqual(["page.sidebar", "page.transcript"]);
    });
});

describe("S2b: for each container, only the response of its most recently started re-fetch reaches the store", () => {
    const TRANSCRIPT = ["page", "transcript"];
    const SIDEBAR = ["page", "sidebar"];

    interface HeldSubNodeRequest {
        target: string;
        answer(text: string): void;
        fail(): void;
    }

    let held: HeldSubNodeRequest[];

    /**
     * Holds every `POST ui {target}` open until the test answers it, so the test decides the order in which responses arrive.
     * The answered node is a push container named after the last target segment, holding one text node with the given text.
     */
    function holdSubNodeRequests() {
        held = [];
        mockedPost.mockImplementation(((url: string, body: any) => {
            if (url !== "ui") {
                return Promise.resolve({ data: {} });
            }
            return new Promise((resolve, reject) => {
                const target: string[] = body.target;
                held.push({
                    target: target.join("."),
                    answer: (text: string) => resolve({ data: { target, node: pushContainer(target[target.length - 1], target, textNode([...target, "t"], text)) } }),
                    fail: () => reject(new Error("re-fetch failed for " + target.join(".")))
                });
            });
        }) as any);
    }

    function storedText(store: ReturnType<typeof newStore>, target: string[]): string | undefined {
        return (store.getState().nodes[target.join(".")] as any)?.content?.texts?.[0]?.DEFAULT;
    }

    function transcriptPage() {
        return pushContainer("transcript", TRANSCRIPT, textNode([...TRANSCRIPT, "t"], "t0"));
    }

    function rerenderTranscriptTwice() {
        sendOpenFrame(streams[0]);
        sendPushFrame(streams[0], { seq: 1, kind: "rerender", name: "transcript" });
        sendPushFrame(streams[0], { seq: 2, kind: "rerender", name: "transcript" });
        // both re-fetches are in flight at once: the second started before the first was answered
        expect(held.map((request) => request.target)).toEqual(["page.transcript", "page.transcript"]);
    }

    test("two rerenders whose re-fetches resolve in reverse order (second first): the store and the page end with the second response", async () => {
        holdSubNodeRequests();
        const store = newStore();
        const { container } = renderPage(transcriptPage(), store);
        rerenderTranscriptTwice();

        held[1].answer("second");
        await settle();
        expect(container.textContent).toBe("second");

        held[0].answer("first");
        await settle();

        expect(storedText(store, TRANSCRIPT)).toBe("second");
        expect(container.textContent).toBe("second");
    });

    test("two rerenders whose re-fetches resolve in order (first first): the store and the page still end with the second response", async () => {
        holdSubNodeRequests();
        const store = newStore();
        const { container } = renderPage(transcriptPage(), store);
        rerenderTranscriptTwice();

        held[0].answer("first");
        await settle();
        held[1].answer("second");
        await settle();

        expect(storedText(store, TRANSCRIPT)).toBe("second");
        expect(container.textContent).toBe("second");
    });

    test("a failed latest re-fetch does not let the older response through: the page keeps what it showed", async () => {
        holdSubNodeRequests();
        const warn = jest.spyOn(console, "warn").mockImplementation(() => undefined);
        try {
            const store = newStore();
            const { container } = renderPage(transcriptPage(), store);
            rerenderTranscriptTwice();

            held[1].fail();
            await settle();
            held[0].answer("first");
            await settle();

            expect(storedText(store, TRANSCRIPT)).not.toBe("first");
            expect(container.textContent).toBe("t0");
            expect(warn.mock.calls.some((call) => String(call[0]).includes("re-fetching push container page.transcript failed"))).toBe(true);
        } finally {
            warn.mockRestore();
        }
    });

    test("containers of different names re-fetched concurrently are independent: each shows its own response whatever the order", async () => {
        holdSubNodeRequests();
        const store = newStore();
        const { container } = renderPage(composite(["page"], [
            transcriptPage(),
            pushContainer("sidebar", SIDEBAR, textNode([...SIDEBAR, "t"], "s0"))
        ]), store);
        sendOpenFrame(streams[0]);
        sendPushFrame(streams[0], { seq: 1, kind: "rerender", name: "transcript" });
        sendPushFrame(streams[0], { seq: 2, kind: "rerender", name: "sidebar" });
        expect(held.map((request) => request.target)).toEqual(["page.transcript", "page.sidebar"]);

        // the sidebar's re-fetch started last and is answered first; the transcript's answer arrives after it
        held[1].answer("s1");
        await settle();
        held[0].answer("t1");
        await settle();

        expect(storedText(store, TRANSCRIPT)).toBe("t1");
        expect(storedText(store, SIDEBAR)).toBe("s1");
        expect(container.textContent).toBe("t1s1");
    });
});
