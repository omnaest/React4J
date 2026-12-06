jest.mock("axios", () => ({
    __esModule: true,
    default: {
        post: jest.fn(),
        get: jest.fn()
    }
}));

import { eventSourceStreamFactory, PushStreamListener, randomViewIdGenerator } from "./PushClient";

/**
 * The production transport (EventSource) and id source, at their own boundary: a stand-in EventSource class is installed on
 * the global for the duration of a test, because jsdom has none.
 */

class FakeEventSource extends EventTarget {
    public static readonly CONNECTING = 0;
    public static readonly OPEN = 1;
    public static readonly CLOSED = 2;
    public static instances: FakeEventSource[] = [];

    public readyState = FakeEventSource.CONNECTING;
    public onerror: ((event: Event) => void) | null = null;
    public closed = false;

    constructor(public url: string) {
        super();
        FakeEventSource.instances.push(this);
    }

    public close(): void {
        this.closed = true;
        this.readyState = FakeEventSource.CLOSED;
    }
}

function newListener() {
    return {
        onOpenFrame: jest.fn(),
        onPushFrame: jest.fn(),
        onClosed: jest.fn()
    } as jest.Mocked<PushStreamListener>;
}

const globalWithEventSource = globalThis as unknown as { EventSource?: unknown };

afterEach(() => {
    delete globalWithEventSource.EventSource;
    FakeEventSource.instances = [];
});

test("without an EventSource (jsdom, the parity jest) the production factory opens nothing and answers null", () => {
    expect(typeof globalWithEventSource.EventSource).toBe("undefined");

    expect(eventSourceStreamFactory("ui/push?view=v", newListener())).toBeNull();
});

test("only the server's open FRAME is reported as one; the native connection-opened event of the same type is not", () => {
    globalWithEventSource.EventSource = FakeEventSource;
    const listener = newListener();

    eventSourceStreamFactory("ui/push?view=v", listener);
    const eventSource = FakeEventSource.instances[0];
    expect(eventSource.url).toBe("ui/push?view=v");

    eventSource.dispatchEvent(new Event("open"));
    expect(listener.onOpenFrame).not.toHaveBeenCalled();

    eventSource.dispatchEvent(new MessageEvent("open", { data: "{\"view\":\"v\"}" }));
    eventSource.dispatchEvent(new MessageEvent("push", { data: "{\"seq\":1}" }));
    expect(listener.onOpenFrame).toHaveBeenCalledWith("{\"view\":\"v\"}");
    expect(listener.onPushFrame).toHaveBeenCalledWith("{\"seq\":1}");
});

test("an error the EventSource recovers from itself is not reported; one that leaves it CLOSED is, and close() closes it", () => {
    globalWithEventSource.EventSource = FakeEventSource;
    const listener = newListener();
    const stream = eventSourceStreamFactory("ui/push?view=v", listener);
    const eventSource = FakeEventSource.instances[0];

    eventSource.readyState = FakeEventSource.CONNECTING;
    eventSource.onerror?.(new Event("error"));
    expect(listener.onClosed).not.toHaveBeenCalled();

    eventSource.readyState = FakeEventSource.CLOSED;
    eventSource.onerror?.(new Event("error"));
    expect(listener.onClosed).toHaveBeenCalledTimes(1);

    stream?.close();
    expect(eventSource.closed).toBe(true);
});

describe("view id", () => {
    // jsdom offers no crypto at all; Node's own implementation stands in for the browser's
    const nodeCrypto = require("crypto");
    const globalWithCrypto = globalThis as unknown as { crypto?: unknown };

    afterEach(() => {
        delete globalWithCrypto.crypto;
    });

    test("in a secure context it is crypto.randomUUID: matches the server's [A-Za-z0-9_-]{1,128}, and two are distinct", () => {
        globalWithCrypto.crypto = { randomUUID: () => nodeCrypto.randomUUID(), getRandomValues: () => { throw new Error("not expected"); } };

        const first = randomViewIdGenerator();
        const second = randomViewIdGenerator();

        expect(first).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[0-9a-f]{4}-[0-9a-f]{12}$/);
        expect(first).toMatch(/^[A-Za-z0-9_-]{1,128}$/);
        expect(second).not.toBe(first);
    });

    test("without randomUUID (plain http) it is 128 bits from getRandomValues as 32 hex digits", () => {
        globalWithCrypto.crypto = { getRandomValues: (bytes: Uint8Array) => nodeCrypto.randomFillSync(bytes) };

        const first = randomViewIdGenerator();
        const second = randomViewIdGenerator();

        expect(first).toMatch(/^[0-9a-f]{32}$/);
        expect(second).not.toBe(first);
    });

    test("without any random source it mints nothing", () => {
        expect(randomViewIdGenerator()).toBeNull();
    });
});
