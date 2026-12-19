/**
 * The id of this browser page (plan-409 C2): one document load in one tab, one id.
 *
 * It is sent as `X-React4J-View: <id>` on EVERY UI request (Backend.ts), and the push stream carries the very same value as
 * `?view=<id>` (PushClient.ts), so the server can tell two pages apart and tell a reload (a new id) from a reconnect or a
 * popstate fetch (the same id).
 *
 * Lifetime: minted once, on first need, and held in module memory, so it is the same for the life of the JS context and new
 * after a reload. Never in sessionStorage or localStorage: a duplicated tab copies sessionStorage and would share an id with
 * its origin, and a reload would keep it.
 *
 * Shape `[A-Za-z0-9_-]{1,128}` (the server's view id grammar). Where no secure random source exists there is no id: get()
 * answers null, no header is sent at all and nothing throws, which is the request the client always sent. This is a leaf module
 * (it imports nothing) so that Backend.ts and the push client can both read it.
 */

/** Mints an unguessable id matching [A-Za-z0-9_-]{1,128}, or answers null when no secure random source exists. */
export type PageIdGenerator = () => string | null;

export interface PageIdRequestConfig {
    headers: { [name: string]: string };
}

/**
 * crypto.randomUUID (122 random bits) where available; it exists only in a secure context, so on plain http to a host other
 * than localhost fall back to 128 bits from crypto.getRandomValues, which every browser offers in any context.
 */
export const randomPageIdGenerator: PageIdGenerator = () => {
    const cryptoApi: Crypto | undefined = typeof crypto !== "undefined" ? crypto : undefined;
    if (cryptoApi && typeof cryptoApi.randomUUID === "function") {
        return cryptoApi.randomUUID();
    }
    if (cryptoApi && typeof cryptoApi.getRandomValues === "function") {
        const bytes = new Uint8Array(16);
        cryptoApi.getRandomValues(bytes);
        return Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");
    }
    return null;
};

export class PageId {
    /** Must equal `PageAttachment.HEADER_NAME` on the server. */
    public static readonly HEADER_NAME = "X-React4J-View";

    private static generator: PageIdGenerator = randomPageIdGenerator;
    private static id: string | null = null;

    /** The page's id, minted on the first call; null while no secure random source exists (asked again on the next call). */
    public static get(): string | null {
        if (PageId.id === null) {
            PageId.id = PageId.generator();
        }
        return PageId.id;
    }

    /** The request config carrying the header, or undefined where the page has no id. */
    public static requestConfig(): PageIdRequestConfig | undefined {
        const id = PageId.get();
        if (!id) {
            return undefined;
        }
        return { headers: { [PageId.HEADER_NAME]: id } };
    }

    /** Test-only: replaces the id source and forgets the minted id, so the next get() mints through the new source. */
    public static configureForTests(configuration: { generator?: PageIdGenerator }): void {
        if (configuration.generator) {
            PageId.generator = configuration.generator;
        }
        PageId.id = null;
    }

    /** Test-only: the id and the source are page-level state, so tests restore both defaults between cases. */
    public static resetForTests(): void {
        PageId.generator = randomPageIdGenerator;
        PageId.id = null;
    }
}
