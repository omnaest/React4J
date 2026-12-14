import React from "react";
import { Node, Renderer } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";
import { renderIconElement } from "./Icon";

export interface EmptyStateNode extends Node
{
    icon?: string | null;
    title?: I18nTextValue | null;
    text?: I18nTextValue | null;
    action?: Node | null;
}

export interface Props
{
    node: EmptyStateNode;
}

/**
 * An empty state (plan-372 K5): the markup of the server's `empty_state.html`. Every part is optional and absent from the node when unset; the client derives
 * nothing. The icon is decorative (aria-hidden) and goes through the one `renderIconElement`, whose extra class is the unstyled hook `react4j-empty-state-glyph`
 * (the static side writes the same through `IconMarkup.decorated`). The component has no surface of its own: it sits inside a Section or a Card.
 */
export class EmptyState extends React.Component<Props, {}>
{
    public static TYPE: string = "EMPTYSTATE";

    public render(): JSX.Element
    {
        const node = this.props.node;
        return (
            <div className="react4j-empty-state d-flex flex-column align-items-center text-center gap-2 py-4 px-3">
                {node.icon && <span className="react4j-empty-state-icon text-body-secondary fs-2">{renderIconElement(node.icon, null, "react4j-empty-state-glyph")}</span>}
                {node.title && <p className="react4j-empty-state-title fs-5 fw-semibold m-0">{I18nRenderer.render(node.title)}</p>}
                {node.text && <p className="react4j-empty-state-text text-body-secondary m-0">{I18nRenderer.render(node.text)}</p>}
                {node.action && <div className="react4j-empty-state-action mt-2">{Renderer.render(node.action)}</div>}
            </div>
        );
    }
}
