
import React from "react";
import { Node, Renderer } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";
import { Button as BSButton, Collapse as BSCollapse } from "react-bootstrap";

export interface CollapseNode extends Node {
    content: Node;
    toggleLabel: I18nTextValue;
    initiallyOpen: boolean;
}

export interface Props {
    node: CollapseNode;
}

export interface State {
    open: boolean;
}

// A static node carries no target (it is null server-side), so nothing on the node tells two collapses apart; each mounted collapse takes the next number
// of this counter instead, which is unique per page and stable for the life of the component (plan-372 R4-F, kanban aa7fe0e7).
let nextCollapseNumber = 0;

export class Collapse extends React.Component<Props, State> {
    public static TYPE: string = "COLLAPSE";

    private readonly contentId: string;

    constructor(props: Props) {
        super(props);

        this.contentId = "collapse-content-" + nextCollapseNumber++;
        this.state = {
            open: props.node.initiallyOpen
        };
    }

    public render(): JSX.Element {
        const node = this.props.node;

        return (
            <>
                <BSButton
                    onClick={() => this.setState({ open: !this.state.open })}
                    aria-controls={this.contentId}
                    aria-expanded={this.state.open}
                >
                    {I18nRenderer.render(node.toggleLabel)}
                </BSButton>
                <BSCollapse in={this.state.open}>
                    <div id={this.contentId}>{Renderer.render(node.content)}</div>
                </BSCollapse>
            </>
        );
    }
}
