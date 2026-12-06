/**
 * The page's push view id as the `POST ui/event` request header (plan-363 C2), held apart from PushClient so that
 * Backend.ts can read it without importing the push client (which imports Backend.ts for its stream URL).
 *
 * The id is set only while the page's push client is active, i.e. after a push component mounted and a stream was
 * opened. A page without a push node never sets it, so its event requests stay exactly as before (plan-363 C4).
 */
export interface PushViewRequestConfig {
    headers: { [name: string]: string };
}

export class PushViewHeader {
    public static readonly HEADER_NAME = "X-React4J-View";

    private static viewId: string | null = null;

    public static setViewId(viewId: string | null): void {
        PushViewHeader.viewId = viewId;
    }

    public static getViewId(): string | null {
        return PushViewHeader.viewId;
    }

    /** The request config carrying the header, or undefined while no push client is active. */
    public static requestConfig(): PushViewRequestConfig | undefined {
        if (!PushViewHeader.viewId) {
            return undefined;
        }
        return {
            headers: {
                [PushViewHeader.HEADER_NAME]: PushViewHeader.viewId
            }
        };
    }
}
