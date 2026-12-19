// plan-409 AC14 / AC13 at the request: each of the six Backend functions carries `X-React4J-View: <page id>` on the config the
// real Backend hands to axios, merged with the upload headers, never replacing them. Axios is replaced by an explicit factory
// (see Backend.inFlight.test.ts), so the assertions are on the real request config; PageId is real.
jest.mock("axios", () => ({
    __esModule: true,
    default: {
        get: jest.fn(),
        post: jest.fn()
    }
}));

import Axios from "axios";
import { Backend, BackendUri, Target } from "./Backend";
import { InFlightTracker } from "./InFlightTracker";
import { PageId } from "../attachment/PageId";

const mockedGet = Axios.get as jest.MockedFunction<typeof Axios.get>;
const mockedPost = Axios.post as jest.MockedFunction<typeof Axios.post>;
const target = ["form", "button"] as Target;
const PAGE_ID = "page-under-test_1";
const VIEW = "X-React4J-View";

/** Calls each of the six functions once, in a fixed order; the returned labels name the calls in the order axios saw them. */
async function callAllSix(): Promise<{ label: string, config: any }[]> {
    const file = new File(["abc"], "a b.txt", { type: "text/plain" });
    await Backend.getUI();
    await Backend.getUISubNode(target);
    await Backend.sendEvent(target, "ctx");
    await Backend.fetchData(target, 1);
    await Backend.uploadFile("ui/upload", "u1", file);
    await Backend.uploadFileRaw("ui/upload/raw", "u2", file);
    return [
        { label: "getUI", config: mockedGet.mock.calls[0][1] },
        { label: "getUISubNode", config: mockedPost.mock.calls[0][2] },
        { label: "sendEvent", config: mockedPost.mock.calls[1][2] },
        { label: "fetchData", config: mockedPost.mock.calls[2][2] },
        { label: "uploadFile", config: mockedPost.mock.calls[3][2] },
        { label: "uploadFileRaw", config: mockedPost.mock.calls[4][2] }
    ];
}

beforeEach(() => {
    // CRA sets resetMocks:true, so the stubs are re-armed per test.
    mockedGet.mockResolvedValue({ data: { root: {} } });
    mockedPost.mockResolvedValue({ data: {} });
    InFlightTracker.resetForTests();
    PageId.configureForTests({ generator: () => PAGE_ID });
});

afterEach(() => {
    PageId.resetForTests();
});

describe("AC14: the page id on every UI request", () => {
    test("each of the six functions carries the header with the page id, and the four UI requests carry nothing else", async () => {
        const calls = await callAllSix();

        calls.forEach(({ label, config }) => expect({ label, id: config?.headers?.[VIEW] }).toEqual({ label, id: PAGE_ID }));
        calls.filter(({ label }) => !label.startsWith("upload"))
            .forEach(({ label, config }) => expect({ label, config }).toEqual({ label, config: { headers: { [VIEW]: PAGE_ID } } }));
    });

    test("uploadFile keeps its multipart Content-Type next to the page id", async () => {
        await Backend.uploadFile("ui/upload", "u1", new File(["abc"], "a.txt", { type: "text/plain" }));

        expect(mockedPost.mock.calls[0][2]).toEqual({ headers: { "Content-Type": "multipart/form-data", [VIEW]: PAGE_ID } });
    });

    test("uploadFileRaw keeps X-Upload-Id, X-Filename and Content-Type next to the page id", async () => {
        await Backend.uploadFileRaw("ui/upload/raw", "u2", new File(["abc"], "a b.txt", { type: "text/plain" }));

        expect(mockedPost.mock.calls[0][2]).toEqual({
            headers: { "X-Upload-Id": "u2", "X-Filename": "a%20b.txt", "Content-Type": "text/plain", [VIEW]: PAGE_ID }
        });
    });

    test("the id is the same on every request of the page, whatever the function", async () => {
        const calls = await callAllSix();
        await Backend.sendEvent(target, "ctx");

        const ids = new Set(calls.map(({ config }) => config.headers[VIEW]).concat((mockedPost.mock.calls[5][2] as any).headers[VIEW]));
        expect(Array.from(ids)).toEqual([PAGE_ID]);
    });
});

describe("AC13: with no usable crypto there is no header on any request and nothing throws", () => {
    const globalWithCrypto = globalThis as unknown as { crypto?: unknown };
    const originalCrypto = globalWithCrypto.crypto;

    beforeEach(() => {
        // the real id source, with the browser's crypto absent (jsdom has none; deleted anyway so a later jest does not change the case)
        PageId.resetForTests();
        delete globalWithCrypto.crypto;
    });

    afterEach(() => {
        if (originalCrypto !== undefined) {
            globalWithCrypto.crypto = originalCrypto;
        }
    });

    test("the six functions send the requests they always sent: no view header, and no config argument where there was none", async () => {
        const calls = await callAllSix();

        expect(mockedGet.mock.calls[0]).toEqual([BackendUri.URI_UI]);
        expect(mockedPost.mock.calls[0].length).toBe(2);
        expect(mockedPost.mock.calls[1].length).toBe(2);
        expect(mockedPost.mock.calls[2].length).toBe(2);
        calls.forEach(({ label, config }) => expect({ label, view: config?.headers?.[VIEW] }).toEqual({ label, view: undefined }));
        expect(mockedPost.mock.calls[3][2]).toEqual({ headers: { "Content-Type": "multipart/form-data" } });
        expect(mockedPost.mock.calls[4][2]).toEqual({ headers: { "X-Upload-Id": "u2", "X-Filename": "a%20b.txt", "Content-Type": "text/plain" } });
    });
});
