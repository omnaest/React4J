import React from "react";
import { PushClient } from "../../push/PushClient";
import { Node } from "../Renderer";

export interface StreamingTextNode extends Node
{
    name: string;
    text?: string | null;
}

export interface Props
{
    node: StreamingTextNode;
}

interface State
{
    revision: number;
}

/**
 * Line breaks of streamed text are kept by an inline style rather than a class: a class would have to exist in every theme
 * sheet (react4j-core-ui CLAUDE.md, "Known defect classes").
 */
const PRESERVE_LINE_BREAKS: React.CSSProperties = { whiteSpace: "pre-wrap" };

/**
 * The client of the server's StreamingText (plan-363). Shows the page-local pushed text of its name, or the node's initial
 * text while nothing was pushed for that name. The pushed text lives in PushClient, not here, so it survives a re-mount of
 * this component and of any ancestor. Rendered as a text node, never as markup.
 */
export class StreamingText extends React.Component<Props, State>
{
    public static TYPE: string = "STREAMINGTEXT";

    public state: State = { revision: 0 };

    private unsubscribe: (() => void) | null = null;
    private renderedPushedText: string | undefined = undefined;

    public componentDidMount(): void
    {
        PushClient.activate();
        this.subscribe();
    }

    public componentDidUpdate(previousProps: Props): void
    {
        if (previousProps.node?.name !== this.props.node?.name)
        {
            this.unsubscribeIfPresent();
            this.subscribe();
        }
    }

    public componentWillUnmount(): void
    {
        this.unsubscribeIfPresent();
    }

    private subscribe(): void
    {
        const name = this.props.node?.name;
        if (name)
        {
            this.unsubscribe = PushClient.subscribeText(name, () => this.setState((state) => ({ revision: state.revision + 1 })));
            // a frame applied between render and this subscription would otherwise stay invisible until the next one
            if (PushClient.getText(name) !== this.renderedPushedText)
            {
                this.setState((state) => ({ revision: state.revision + 1 }));
            }
        }
    }

    private unsubscribeIfPresent(): void
    {
        if (this.unsubscribe)
        {
            this.unsubscribe();
            this.unsubscribe = null;
        }
    }

    public render(): JSX.Element
    {
        const name = this.props.node?.name;
        this.renderedPushedText = name ? PushClient.getText(name) : undefined;
        const text = this.renderedPushedText ?? this.props.node?.text ?? "";
        return <span style={PRESERVE_LINE_BREAKS}>{text}</span>;
    }
}
