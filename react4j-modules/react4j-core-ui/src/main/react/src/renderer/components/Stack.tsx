
import React from "react";
import { Node, Renderer } from "../Renderer";
import { Stack as BSStack } from "react-bootstrap";

export interface StackNode extends Node {
    content: Node;
    direction: string;
    gap: number;
    /** plan-410 L1: the children of a horizontal stack wrap onto further lines (see Stack.withWrap); absent unless true. */
    wrap?: boolean | null;
}

export interface Props {
    node: StackNode;
}

export class Stack extends React.Component<Props, {}> {
    public static TYPE: string = "STACK";

    public render(): JSX.Element {
        // plan-410 L1: `wrap` adds Bootstrap's flex-wrap to a HORIZONTAL stack only; absent, false or a vertical stack leave the class list as it always was.
        const wrapClass = this.props.node.wrap === true && this.props.node.direction === "horizontal" ? "flex-wrap" : undefined;
        return (
            <BSStack direction={this.props.node.direction as "horizontal" | "vertical"} gap={this.props.node.gap} className={wrapClass}>
                {Renderer.render(this.props.node.content)}
            </BSStack>
        );
    }
}
