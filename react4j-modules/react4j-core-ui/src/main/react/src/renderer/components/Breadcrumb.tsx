
import React from "react";
import { Node, RenderingSupport } from "../Renderer";
import { RenderingSupportContext } from "../support/RenderingSupportContext";
import { I18nRenderer, I18nTextValue } from "./I18nText";
import { Handler, HandlerFactory } from "../handler/Handler";
import { Breadcrumb as BSBreadcrumb } from "react-bootstrap";

export interface BreadcrumbEntryNode {
    text: I18nTextValue;
    link: string;
    linkedId: string;
    active: boolean;
    onClick?: Handler;
    /** The accessible name of the anchor (plan-422 S3); absent when the entry has none. Never on an active entry, which has no anchor. */
    ariaLabel?: I18nTextValue | null;
    /** The `title` of the anchor (plan-422 S3); absent when the entry has none. Never on an active entry. */
    tooltip?: I18nTextValue | null;
}

/**
 * The props of an entry's anchor besides its click handler. `aria-label` is added only when the entry carries one, so an entry without it renders the markup it
 * always did. An active entry renders no anchor, so react-bootstrap drops these props for it. The tooltip is NOT here: react-bootstrap's Item passes its own
 * `title` prop to the anchor after `linkProps`, so a `title` in `linkProps` would be overwritten by undefined.
 */
function linkProps(entry: BreadcrumbEntryNode, onClick: React.MouseEventHandler | undefined): Record<string, unknown>
{
    const props: Record<string, unknown> = { onClick: onClick };
    const ariaLabel = entry.ariaLabel ? I18nRenderer.render(entry.ariaLabel) : null;
    if (ariaLabel)
    {
        props["aria-label"] = ariaLabel;
    }
    return props;
}
export interface BreadcrumbNode extends Node {
    entries: BreadcrumbEntryNode[];
    locator?: string;
}

export interface Props {
    node: BreadcrumbNode;
}

export class Breadcrumb extends React.Component<Props, {}> {
    public static TYPE: string = "BREADCRUMB";
    public static contextType = RenderingSupportContext;

    public render(): JSX.Element {
        const renderingSupport = this.context as RenderingSupport | undefined;
        return (
            <BSBreadcrumb id={this.props.node.locator}>
                {this.props.node.entries.map((entry, index) => {
                    // Precedence (frozen at plan-262 Cliff C4): active beats everything; then onClick > link > linkedId.
                    // The handler is wired via linkProps so it lands on the <a>, not the <li> - the "/" separator is a
                    // ::before pseudo-element on the FOLLOWING item, so an <li>-level handler would misroute clicks.
                    const href = entry.link ? entry.link : (entry.linkedId ? "#" + entry.linkedId : undefined);
                    const onClick = entry.onClick
                        ? HandlerFactory.onClick(entry.onClick as Handler, renderingSupport?.uiContextAccessor, renderingSupport?.nodeContextAccessor)
                        : undefined;
                    // Neither href nor onClick: render a bare <a> - the default Anchor would rewrite the missing href to "#".
                    const tooltip = entry.tooltip ? I18nRenderer.render(entry.tooltip) : undefined;
                    return (
                        <BSBreadcrumb.Item key={index} active={entry.active} href={href} title={tooltip || undefined} linkAs={href || onClick ? undefined : "a"} linkProps={linkProps(entry, onClick)}>
                            {I18nRenderer.render(entry.text)}
                        </BSBreadcrumb.Item>
                    );
                })}
            </BSBreadcrumb>
        );
    }
}
