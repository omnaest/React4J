import { BackendUri } from "../backend/Backend";
import { PushViewHeader } from "./PushViewHeader";

/**
 * The page's server push client (plan-363 S2; the server half is "Server push" in react4j-core/CLAUDE.md).
 *
 * One per page, and dormant until the first push component (StreamingText, PushRerenderingContainer) mounts and calls
 * activate(): only then is a view id minted and ONE stream `GET ui/push?view=<id>` opened. A page without a push node
 * therefore opens no stream and sends no view header (plan-363 C4).
 *
 * Frames are dispatched by kind and by a page-local name chosen by the app:
 * - `appendText` / `setText` change the page-local text of that name, which lives HERE, not in a component, so it survives
 *   a re-mount of the StreamingText and of any ancestor (plan-363 AE2). The first pushed text of a name replaces the
 *   node's initial text: appendText appends to the PUSHED text, which starts empty.
 * - `rerender` makes every mounted PushRerenderingContainer of that name re-fetch itself.
 *
 * Delivery is at most once with no replay, so the client heals by re-fetching EVERY mounted container whenever it may
 * have missed a frame: on every `open` frame after the first (a reconnect; the server restarts `seq` per connection) and
 * on a `seq` gap. Pushed text is preview by contract, the app finishes with setText/rerender from its own state.
 *
 * The transport is behind a PushStreamFactory so jest can drive it (jsdom has no EventSource). Production uses
 * EventSource (eventSourceStreamFactory), see there for why.
 */
export interface PushStreamListener {
    /** The `data` of an `event: open` frame. */
    onOpenFrame(data: string): void;

    /** The `data` of an `event: push` frame. */
    onPushFrame(data: string): void;

    /** The transport gave up for good (it will not reconnect by itself). */
    onClosed(): void;
}

export interface PushStream {
    close(): void;
}

/** Opens a stream to the url, or answers null when the environment offers no transport. */
export type PushStreamFactory = (url: string, listener: PushStreamListener) => PushStream | null;

/** Mints an unguessable view id matching [A-Za-z0-9_-]{1,128}, or answers null when no secure random source exists. */
export type ViewIdGenerator = () => string | null;

export type TextListener = () => void;

interface PushFrame {
    seq?: number;
    kind?: string;
    name?: string;
    text?: string;
}

interface RegisteredContainer {
    name: () => string | undefined;
    refresh: () => void;
}

/** How long the client waits before re-opening a stream the transport gave up on (for example a 503 while the server stops). */
export const PUSH_RECONNECT_DELAY_MS = 5000;

/**
 * The production transport: the browser's EventSource.
 *
 * Chosen over a fetch body reader because it reconnects by itself (a stream completed at the server's max age is re-opened
 * with the same url and heals through the next `open` frame), it sends the page's cookies on a same-origin GET as every
 * other client request does, and the view id travels in the url, so the one thing EventSource cannot do - send headers -
 * is not needed. What it cannot do either is read a status code: a refused stream (409, 503) just closes, which is why
 * onClosed re-opens after a delay.
 *
 * TRAP: the native "connection opened" event and the server's named `event: open` frame share the event type "open".
 * Only the frame is a MessageEvent carrying `data`, so only that one is reported as an open frame.
 */
export const eventSourceStreamFactory: PushStreamFactory = (url: string, listener: PushStreamListener) => {
    if (typeof EventSource === "undefined") {
        return null;
    }
    const eventSource = new EventSource(url);
    eventSource.addEventListener("open", (event: Event) => {
        if (event instanceof MessageEvent) {
            listener.onOpenFrame(event.data);
        }
    });
    eventSource.addEventListener("push", (event: Event) => {
        if (event instanceof MessageEvent) {
            listener.onPushFrame(event.data);
        }
    });
    eventSource.onerror = () => {
        if (eventSource.readyState === EventSource.CLOSED) {
            listener.onClosed();
        }
    };
    return {
        close: () => eventSource.close()
    };
};

/**
 * crypto.randomUUID (122 random bits) where available; it exists only in a secure context, so on plain http to a host other
 * than localhost fall back to 128 bits from crypto.getRandomValues, which every browser offers in any context.
 */
export const randomViewIdGenerator: ViewIdGenerator = () => {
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

export class PushClient {
    private static streamFactory: PushStreamFactory = eventSourceStreamFactory;
    private static viewIdGenerator: ViewIdGenerator = randomViewIdGenerator;

    private static activationAttempted = false;
    private static viewId: string | null = null;
    private static stream: PushStream | null = null;
    /** Incremented per opened stream, so frames of a stream that was replaced are ignored. */
    private static streamGeneration = 0;
    private static reconnectTimer: ReturnType<typeof setTimeout> | null = null;
    private static openFrameCount = 0;
    private static lastSeq = 0;

    private static texts = new Map<string, string>();
    private static textListeners = new Map<string, Set<TextListener>>();
    private static containers = new Map<number, RegisteredContainer>();
    private static nextContainerKey = 1;

    /** Called by every push component on mount. Opens the page's one stream on the first call; later calls do nothing. */
    public static activate(): void {
        if (PushClient.activationAttempted) {
            return;
        }
        PushClient.activationAttempted = true;
        const viewId = PushClient.viewIdGenerator();
        if (!viewId) {
            console.warn("React4J server push: no secure random source to mint a view id, so this page receives no pushes");
            return;
        }
        PushClient.viewId = viewId;
        PushClient.openStream();
    }

    /** The pushed text of the name, or undefined when nothing was pushed for it on this page. */
    public static getText(name: string): string | undefined {
        return PushClient.texts.get(name);
    }

    /** Notifies the listener whenever the pushed text of the name changes. Returns the unsubscribe function. */
    public static subscribeText(name: string, listener: TextListener): () => void {
        let listeners = PushClient.textListeners.get(name);
        if (!listeners) {
            listeners = new Set<TextListener>();
            PushClient.textListeners.set(name, listeners);
        }
        listeners.add(listener);
        return () => {
            PushClient.textListeners.get(name)?.delete(listener);
        };
    }

    /**
     * Registers a mounted container: `refresh` runs on a `rerender` frame for the name `name()` answers at that moment, and on
     * every heal. Returns the unregister function.
     */
    public static registerContainer(name: () => string | undefined, refresh: () => void): () => void {
        const key = PushClient.nextContainerKey++;
        PushClient.containers.set(key, { name, refresh });
        return () => {
            PushClient.containers.delete(key);
        };
    }

    /** Test-only: replaces the transport and/or the id source. Call before anything mounts. */
    public static configureForTests(configuration: { streamFactory?: PushStreamFactory, viewIdGenerator?: ViewIdGenerator }): void {
        if (configuration.streamFactory) {
            PushClient.streamFactory = configuration.streamFactory;
        }
        if (configuration.viewIdGenerator) {
            PushClient.viewIdGenerator = configuration.viewIdGenerator;
        }
    }

    /** Test-only: this is a page-level singleton, so tests reset it (and the defaults) between cases. */
    public static resetForTests(): void {
        PushClient.stream?.close();
        if (PushClient.reconnectTimer !== null) {
            clearTimeout(PushClient.reconnectTimer);
        }
        PushClient.streamFactory = eventSourceStreamFactory;
        PushClient.viewIdGenerator = randomViewIdGenerator;
        PushClient.activationAttempted = false;
        PushClient.viewId = null;
        PushClient.stream = null;
        PushClient.streamGeneration = 0;
        PushClient.reconnectTimer = null;
        PushClient.openFrameCount = 0;
        PushClient.lastSeq = 0;
        PushClient.texts = new Map<string, string>();
        PushClient.textListeners = new Map<string, Set<TextListener>>();
        PushClient.containers = new Map<number, RegisteredContainer>();
        PushClient.nextContainerKey = 1;
        PushViewHeader.setViewId(null);
    }

    private static openStream(): void {
        const viewId = PushClient.viewId as string;
        const generation = ++PushClient.streamGeneration;
        const isCurrent = () => generation === PushClient.streamGeneration;
        const url = BackendUri.URI_UI + "/push?view=" + encodeURIComponent(viewId);
        PushClient.stream = PushClient.streamFactory(url, {
            onOpenFrame: () => isCurrent() && PushClient.handleOpenFrame(),
            onPushFrame: (data: string) => isCurrent() && PushClient.handlePushFrame(data),
            onClosed: () => isCurrent() && PushClient.handleClosed()
        });
        if (PushClient.stream && !PushViewHeader.getViewId()) {
            PushViewHeader.setViewId(viewId);
        }
    }

    private static handleOpenFrame(): void {
        PushClient.openFrameCount += 1;
        PushClient.lastSeq = 0;
        if (PushClient.openFrameCount > 1) {
            PushClient.heal();
        }
    }

    private static handlePushFrame(data: string): void {
        let frame: PushFrame;
        try {
            frame = JSON.parse(data);
        } catch (error) {
            console.warn("React4J server push: unreadable frame, re-fetching every push container", error);
            PushClient.heal();
            return;
        }
        let gap = false;
        if (typeof frame.seq === "number") {
            gap = frame.seq !== PushClient.lastSeq + 1;
            PushClient.lastSeq = frame.seq;
        }
        PushClient.apply(frame);
        if (gap) {
            PushClient.heal();
        }
    }

    private static handleClosed(): void {
        PushClient.stream?.close();
        PushClient.stream = null;
        PushClient.streamGeneration += 1;
        PushClient.reconnectTimer = setTimeout(() => {
            PushClient.reconnectTimer = null;
            PushClient.openStream();
        }, PUSH_RECONNECT_DELAY_MS);
    }

    private static apply(frame: PushFrame): void {
        const name = frame.name;
        if (typeof name !== "string") {
            console.warn("React4J server push: frame without a name", frame);
            return;
        }
        if (frame.kind === "appendText") {
            PushClient.setText(name, (PushClient.texts.get(name) ?? "") + (frame.text ?? ""));
        } else if (frame.kind === "setText") {
            PushClient.setText(name, frame.text ?? "");
        } else if (frame.kind === "rerender") {
            PushClient.containers.forEach((container) => {
                if (container.name() === name) {
                    PushClient.refreshSafely(container);
                }
            });
        } else {
            console.warn("React4J server push: unknown frame kind", frame.kind);
        }
    }

    private static setText(name: string, text: string): void {
        PushClient.texts.set(name, text);
        PushClient.textListeners.get(name)?.forEach((listener) => listener());
    }

    private static heal(): void {
        PushClient.containers.forEach((container) => PushClient.refreshSafely(container));
    }

    private static refreshSafely(container: RegisteredContainer): void {
        try {
            container.refresh();
        } catch (error) {
            console.warn("React4J server push: refreshing a push container failed", error);
        }
    }
}
