import React from "react";
import { Node, Renderer } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";

export interface SectionNode extends Node
{
    level?: number | null;
    headingId?: string | null;
    title?: I18nTextValue | null;
    subtitle?: I18nTextValue | null;
    actions?: Node[] | null;
    content?: Node[] | null;
}

export interface Props
{
    node: SectionNode;
}

/**
 * One structural block of information: a bordered surface with inner padding, an optional header (title, subtitle,
 * actions) and content blocks spaced by one gap, each in a block element of its own so that two texts never merge.
 * The markup is a contract shared with the server's static HTML renderer (section.html); layout comes from Bootstrap
 * utilities only, the react4j-section* classes are unstyled structural hooks.
 *
 * The level (1 plus the number of enclosing sections) and the heading id are computed by the server and read here,
 * never derived: this client has no notion of nesting. Slice K10a draws the level 1 look at every level; the level
 * is carried as data-level for the deeper looks of later slices.
 */
export class Section extends React.Component<Props, {}>
{
    public static TYPE: string = "SECTION";

    public render(): JSX.Element
    {
        const { title, subtitle, headingId } = this.props.node;
        const level = this.props.node.level && this.props.node.level > 0 ? this.props.node.level : 1;
        const actions = this.props.node.actions || [];
        const content = this.props.node.content || [];
        const hasHeader = !!title || !!subtitle || actions.length > 0;
        const labelledBy = title && headingId ? headingId : undefined;
        return (
            <section className="react4j-section card" data-level={level} aria-labelledby={labelledBy}>
                <div className="react4j-section-body card-body p-3 p-md-4">
                    {hasHeader && (
                        <header className="react4j-section-header d-flex flex-wrap align-items-start justify-content-between gap-2 mb-3">
                            <div className="react4j-section-heading">
                                {title && <h2 id={headingId || undefined} className="react4j-section-title fs-5 fw-semibold m-0 p-0">{I18nRenderer.render(title)}</h2>}
                                {subtitle && <p className="react4j-section-subtitle text-body-secondary mt-1 mb-0">{I18nRenderer.render(subtitle)}</p>}
                            </div>
                            {actions.length > 0 && (
                                <div className="react4j-section-actions d-flex flex-wrap gap-2">
                                    {actions.map((action, index) => <React.Fragment key={index}>{Renderer.render(action)}</React.Fragment>)}
                                </div>
                            )}
                        </header>
                    )}
                    <div className="react4j-section-content vstack gap-3">
                        {content.map((child, index) => <div className="react4j-section-item" key={index}>{Renderer.render(child)}</div>)}
                    </div>
                </div>
            </section>
        );
    }
}
