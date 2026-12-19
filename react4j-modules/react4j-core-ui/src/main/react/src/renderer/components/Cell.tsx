import React from "react";
import { Node, Renderer } from "../Renderer";

export interface CellNode extends Node
{
    colspan: number;
    content: Node;
    /** Spans per breakpoint (plan-372 K3a), keyed by the server's `GridContainer.Breakpoint` member name; absent when the cell has none. */
    spans?: { [breakpoint: string]: number } | null;
    /** The breakpoint name below which the cell is hidden (plan-372 K3a); absent when it is shown at every width. */
    hiddenBelow?: string | null;
    /** The breakpoint name from which the cell is hidden (plan-372 K3c); absent when it is hidden at no width. */
    hiddenFrom?: string | null;
    /** The `GridContainer.VerticalAlignment` member name of the cell (plan-410 L1); absent when the cell is placed as it always was. */
    verticalAlignment?: string | null;
    /** The cell's identity across re-renders (plan-422 S1); absent when it has none. Used by `Row` as the React key; `Cell` itself ignores it. */
    identity?: string | null;
    /** `true` when the cell is hidden at every width (plan-422 S2); absent otherwise. The content stays mounted. */
    hidden?: boolean | null;
}

export interface Props
{
    node: CellNode;
}

/**
 * The breakpoints in ascending order, with the Bootstrap infix of each: the ONE total mapping from the server's `GridContainer.Breakpoint` names to the
 * classes `col-<infix>-N` and `d-<infix>-block`. An unknown name (a newer server) yields no token and adds nothing.
 */
const BREAKPOINT_TOKENS: { [name: string]: string } = { SM: "sm", MD: "md", LG: "lg", XL: "xl", XXL: "xxl" };
const BREAKPOINT_ORDER: string[] = ["SM", "MD", "LG", "XL", "XXL"];

export function breakpointToken(name: string): string | null
{
    return Object.prototype.hasOwnProperty.call(BREAKPOINT_TOKENS, name) ? BREAKPOINT_TOKENS[name] : null;
}

/**
 * The ONE total mapping from the server's `GridContainer.VerticalAlignment` names to Bootstrap's `align-self-*` utilities (plan-410 L1). An unknown name (a
 * newer server) yields no token and adds nothing.
 */
const VERTICAL_ALIGNMENT_TOKENS: { [name: string]: string } = {
    TOP: "align-self-start",
    CENTER: "align-self-center",
    BOTTOM: "align-self-end",
    BASELINE: "align-self-baseline",
    STRETCH: "align-self-stretch"
};

export function verticalAlignmentToken(name: string): string | null
{
    return Object.prototype.hasOwnProperty.call(VERTICAL_ALIGNMENT_TOKENS, name) ? VERTICAL_ALIGNMENT_TOKENS[name] : null;
}

/**
 * The class list of a cell. Without `spans` and `hiddenBelow` it is `column col-md-<colspan>`, as it always was. A span for MD replaces the md class of the
 * plain colspan (that IS the md span); the others follow in ascending breakpoint order. `hiddenBelow` adds `d-none d-<bp>-block`; `hiddenFrom` adds `d-<bp>-none`.
 * `hidden` (plan-422 S2) adds `d-none` alone and replaces both of them.
 */
export function cellClassName(node: CellNode): string
{
    const spans = node.spans || {};
    const classes: string[] = ["column"];
    for (const name of BREAKPOINT_ORDER)
    {
        const token = breakpointToken(name);
        if (token !== null && Object.prototype.hasOwnProperty.call(spans, name))
        {
            classes.push("col-" + token + "-" + spans[name]);
        }
        else if (name === "MD")
        {
            classes.push("col-md-" + node.colspan);
        }
    }
    if (node.hidden === true)
    {
        // hidden at every width: `d-none` alone. It wins over hiddenBelow (whose `d-<bp>-block` would show the cell again) and makes hiddenFrom's
        // `d-<bp>-none` redundant, so neither adds a class.
        classes.push("d-none");
    }
    else
    {
        const hiddenToken = node.hiddenBelow ? breakpointToken(node.hiddenBelow) : null;
        if (hiddenToken !== null)
        {
            classes.push("d-none", "d-" + hiddenToken + "-block");
        }
        const hiddenFromToken = node.hiddenFrom ? breakpointToken(node.hiddenFrom) : null;
        if (hiddenFromToken !== null)
        {
            classes.push("d-" + hiddenFromToken + "-none");
        }
    }
    const alignmentToken = node.verticalAlignment ? verticalAlignmentToken(node.verticalAlignment) : null;
    if (alignmentToken !== null)
    {
        classes.push(alignmentToken);
    }
    return classes.join(" ");
}

export class Cell extends React.Component<Props, {}>
{
    public static TYPE: string = "CELL";

    public render(): JSX.Element
    {
        return (
            <div className={cellClassName(this.props.node)}>
                {Renderer.render(this.props.node.content)}
            </div>
        );
    }
}
