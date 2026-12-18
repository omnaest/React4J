import React from "react";
import { Node } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";

export interface HeadingNode extends Node
{
    level: number;
    text: I18nTextValue;
    /** plan-410 L2: the level (1 to 6) whose look the heading takes while it keeps its own semantic level (see Heading.withVisualLevel); absent unless asked. */
    visualLevel?: number | null;
}

export interface Props
{
    node: HeadingNode;
}

/**
 * The ONE total mapping from the server's `Heading.Level` (carried as its number 1 to 6) to Bootstrap's `.h1` to `.h6` class (plan-410 L2). Anything else, an
 * absent value included, adds no class; the static renderer (HeadingImpl) writes the same `h<n>`.
 */
export function visualLevelClass(visualLevel: number | null | undefined): string | undefined
{
    return Number.isInteger(visualLevel) && (visualLevel as number) >= 1 && (visualLevel as number) <= 6 ? "h" + visualLevel : undefined;
}

export class Heading extends React.Component<Props, {}>
{
    public static TYPE: string = "HEADING";

    public render(): JSX.Element
    {
        const level = this.props.node.level;
        const className = visualLevelClass(this.props.node.visualLevel);
        const text = I18nRenderer.render(this.props.node.text);
        if (level === 1)
        {
            return (<h1 className={className}>{text}</h1>);
        }
        else if (level === 2)
        {
            return (<h2 className={className}>{text}</h2>);
        }
        else if (level === 3)
        {
            return (<h3 className={className}>{text}</h3>);
        }
        else if (level === 4)
        {
            return (<h4 className={className}>{text}</h4>);
        }
        else if (level === 5)
        {
            return (<h5 className={className}>{text}</h5>);
        }
        else if (level === 6)
        {
            return (<h6 className={className}>{text}</h6>);
        }
        else
        {
            return (<></>);
        }
    }
}
