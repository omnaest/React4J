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
 * What a section looks like at a level: the ONE total mapping from level to markup of this client (the server's `SectionRenderer.Look` holds the same
 * table for the static renderer, and both are pinned). Three looks exist, one per information level (plan-372 section 17); `lookOf` clamps every level above
 * the last to it, so a section nested deeper than level 3 renders the level 3 look with the level 3 heading, and no level lacks a look. The heading element is
 * the outline level (h2, h3, h4); its size comes from the utility class or, on the Tabler sheet (which redefines Bootstrap's `fs-N` scale), from the hook class
 * `react4j-section-title-level-N` sized in `react4j-tabler.scss`.
 */
export interface SectionLook
{
    element: "section" | "div";
    group: boolean;
    rootClasses: string;
    bodyClasses: string;
    headerSpacing: string;
    contentGap: string;
    headingElement: "h2" | "h3" | "h4";
    headingClasses: string;
}

const SECTION_LOOKS: SectionLook[] = [
    // level 1: the card
    { element: "section", group: false, rootClasses: "react4j-section card", bodyClasses: "react4j-section-body card-body p-3 p-md-4", headerSpacing: "mb-3",
      contentGap: "gap-3", headingElement: "h2", headingClasses: "react4j-section-title fs-5 fw-semibold m-0 p-0" },
    // level 2: the panel, an inset surface (no second border inside the border of the card above)
    { element: "section", group: false, rootClasses: "react4j-section bg-body-tertiary rounded", bodyClasses: "react4j-section-body p-3", headerSpacing: "mb-2",
      contentGap: "gap-2", headingElement: "h3", headingClasses: "react4j-section-title react4j-section-title-level-2 fs-6 fw-semibold m-0 p-0" },
    // level 3 and deeper: the detail group, a rule on the start side
    { element: "div", group: true, rootClasses: "react4j-section border-start border-2 ps-3", bodyClasses: "react4j-section-body", headerSpacing: "mb-1",
      contentGap: "gap-1", headingElement: "h4", headingClasses: "react4j-section-title react4j-section-title-level-3 fs-6 text-body-secondary m-0 p-0" }
];

export function lookOf(level: number): SectionLook
{
    return SECTION_LOOKS[Math.min(Math.max(level, 1), SECTION_LOOKS.length) - 1];
}

/**
 * One structural block of information: at level 1 a bordered card, at level 2 an inset panel, at level 3 and deeper a detail group with a start rule, each with
 * inner padding, an optional header (title, subtitle, actions) and content blocks spaced by one gap that tightens with the level, each in a block element of
 * its own so that two texts never merge. The markup is a contract shared with the server's static HTML renderer (section.html); layout comes from Bootstrap
 * utilities only, the react4j-section* classes are unstyled structural hooks.
 *
 * The level (1 plus the number of enclosing sections) and the heading id are computed by the server and read here, never derived: this client has no notion
 * of nesting. The level is written as data-level (the true depth, also below level 3) and selects the look through `lookOf`.
 */
export class Section extends React.Component<Props, {}>
{
    public static TYPE: string = "SECTION";

    public render(): JSX.Element
    {
        const { title, subtitle, headingId } = this.props.node;
        const level = this.props.node.level && this.props.node.level > 0 ? this.props.node.level : 1;
        const look = lookOf(level);
        const Root = look.element;
        const Heading = look.headingElement;
        const actions = this.props.node.actions || [];
        const content = this.props.node.content || [];
        const hasHeader = !!title || !!subtitle || actions.length > 0;
        const labelledBy = title && headingId ? headingId : undefined;
        return (
            <Root className={look.rootClasses} data-level={level} role={look.group ? "group" : undefined} aria-labelledby={labelledBy}>
                <div className={look.bodyClasses}>
                    {hasHeader && (
                        <header className={"react4j-section-header d-flex flex-wrap align-items-start justify-content-between gap-2 " + look.headerSpacing}>
                            <div className="react4j-section-heading">
                                {title && <Heading id={headingId || undefined} className={look.headingClasses}>{I18nRenderer.render(title)}</Heading>}
                                {subtitle && <p className="react4j-section-subtitle text-body-secondary mt-1 mb-0">{I18nRenderer.render(subtitle)}</p>}
                            </div>
                            {actions.length > 0 && (
                                <div className="react4j-section-actions d-flex flex-wrap gap-2">
                                    {actions.map((action, index) => <React.Fragment key={index}>{Renderer.render(action)}</React.Fragment>)}
                                </div>
                            )}
                        </header>
                    )}
                    <div className={"react4j-section-content vstack " + look.contentGap}>
                        {content.map((child, index) => <div className="react4j-section-item" key={index}>{Renderer.render(child)}</div>)}
                    </div>
                </div>
            </Root>
        );
    }
}
