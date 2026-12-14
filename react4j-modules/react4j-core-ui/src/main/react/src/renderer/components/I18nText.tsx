

export interface I18nTextValue extends ObjectMap<string>
{
}

export interface ObjectMap<E>
{
    [property: string]: E;
}

export class I18nRenderer
{
    public static render(value: I18nTextValue): string
    {
        return value ? value["DEFAULT"] : "";
    }

    /**
     * Renders a FRAMEWORK label (plan-372 A2): the server's value when the node carries one, otherwise today's English.
     * The fallback is for a server that predates the label (or a hand-built node), never a second source of text: the
     * English a label is translated from lives in the server's FrameworkLabel enum, and a new label adds a member there.
     */
    public static renderLabel(value: I18nTextValue | undefined, fallback: string): string
    {
        const text = value ? value["DEFAULT"] : undefined;
        return text ? text : fallback;
    }
}