// plan-409 AC13: one id per JS context. The algorithmic leaf, so no mocks: only the crypto global is stood in for, because jsdom
// offers none and the browser's is what mints the id in production.
import { PageId, randomPageIdGenerator } from "./PageId";

const GRAMMAR = /^[A-Za-z0-9_-]{1,128}$/;
const nodeCrypto = require("crypto");
const globalWithCrypto = globalThis as unknown as { crypto?: unknown };
const originalCrypto = globalWithCrypto.crypto;

function installSecureContextCrypto() {
    globalWithCrypto.crypto = { randomUUID: () => nodeCrypto.randomUUID(), getRandomValues: () => { throw new Error("not expected"); } };
}

beforeEach(() => {
    PageId.resetForTests();
    installSecureContextCrypto();
});

afterEach(() => {
    PageId.resetForTests();
    if (originalCrypto === undefined) {
        delete globalWithCrypto.crypto;
    } else {
        globalWithCrypto.crypto = originalCrypto;
    }
});

describe("one id per JS context", () => {
    test("repeated get() calls and request configs all answer the very same id, which matches the server's grammar", () => {
        const first = PageId.get();
        const second = PageId.get();
        const config = PageId.requestConfig();

        expect(first).toMatch(GRAMMAR);
        expect(second).toBe(first);
        expect(config).toEqual({ headers: { "X-React4J-View": first } });
        expect(PageId.requestConfig()).toEqual(config);
    });

    test("the source is asked exactly once, on the first need", () => {
        const generator = jest.fn(() => "minted-once");
        PageId.configureForTests({ generator });

        PageId.get();
        PageId.get();
        PageId.requestConfig();

        expect(generator).toHaveBeenCalledTimes(1);
    });

    test("a new JS context (a reload) mints a different id", () => {
        const beforeReload = PageId.get();
        PageId.resetForTests();
        installSecureContextCrypto();

        const afterReload = PageId.get();

        expect(afterReload).toMatch(GRAMMAR);
        expect(afterReload).not.toBe(beforeReload);
    });

    test("the id lives in module memory only: nothing reaches sessionStorage or localStorage", () => {
        PageId.get();

        expect(window.sessionStorage.length).toBe(0);
        expect(window.localStorage.length).toBe(0);
    });

    test("outside a secure context the 128 bit getRandomValues fallback matches the grammar and two differ", () => {
        globalWithCrypto.crypto = { getRandomValues: (bytes: Uint8Array) => nodeCrypto.randomFillSync(bytes) };

        const first = randomPageIdGenerator();
        const second = randomPageIdGenerator();

        expect(first).toMatch(GRAMMAR);
        expect(first).toHaveLength(32);
        expect(second).not.toBe(first);
    });
});

describe("with no usable crypto there is no id", () => {
    beforeEach(() => {
        delete globalWithCrypto.crypto;
    });

    test("get() answers null and requestConfig() undefined, without throwing", () => {
        expect(() => PageId.get()).not.toThrow();
        expect(PageId.get()).toBeNull();
        expect(PageId.requestConfig()).toBeUndefined();
    });

    test("a crypto object with neither source is the same as none", () => {
        globalWithCrypto.crypto = {};

        expect(PageId.get()).toBeNull();
        expect(PageId.requestConfig()).toBeUndefined();
    });
});
