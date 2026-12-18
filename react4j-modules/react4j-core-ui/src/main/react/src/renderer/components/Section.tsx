import React from "react";
import { Node, Renderer } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";

/**
 * What a section is for: the names of the server's `Section.Role`. The node carries the name, and carries none for GROUP.
 */
export type SectionRole = "GROUP" | "SUMMARY" | "DETAIL" | "ASIDE" | "WARNING" | "NOTE";

export const SECTION_ROLES: SectionRole[] = ["GROUP", "SUMMARY", "DETAIL", "ASIDE", "WARNING", "NOTE"];

export interface SectionNode extends Node
{
    level?: number | null;
    role?: string | null;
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
 * What a section looks like: the ONE total mapping from (level, role) to markup of this client (the server's `SectionRenderer.Look` holds the same table for the
 * static renderer, and both are pinned).
 *
 * Levels: three looks exist, one per information level (plan-372 section 17); `lookOf` clamps every level above the last to it, so a section nested deeper than
 * level 3 renders the level 3 look with the level 3 heading, and no level lacks a look. The heading element is the outline level (h2, h3, h4); its size comes from the
 * utility class or, on the Tabler sheet (which redefines Bootstrap's `fs-N` scale), from the hook class `react4j-section-title-level-N` sized in `react4j-tabler.scss`.
 *
 * Roles (plan-372 K10c) modify the level look and never replace the element the root stands on: GROUP and DETAIL keep the level look (DETAIL only marks the root),
 * SUMMARY flows the content as a grid of tiles (and at level 1 has no surface and no body padding), ASIDE mutes and shrinks the content, WARNING and NOTE replace the
 * boundary by an alert and the title by one bold lead sentence in a `p`, which must not carry the heading hook class. Every role but GROUP writes `data-role`.
 */
export interface SectionLook
{
    element: "section" | "div";
    group: boolean;
    rootClasses: string;
    bodyClasses: string;
    headerSpacing: string;
    contentGap: string;
    headingElement: "h2" | "h3" | "h4" | "p";
    headingClasses: string;
    contentClasses: string;
    itemClasses: string;
    dataRole?: string;
}

function levelLook(look: Omit<SectionLook, "contentClasses" | "itemClasses">): SectionLook
{
    return { ...look, contentClasses: "react4j-section-content vstack " + look.contentGap, itemClasses: "react4j-section-item" };
}

const SECTION_LOOKS: SectionLook[] = [
    // level 1: the card
    levelLook({ element: "section", group: false, rootClasses: "react4j-section card", bodyClasses: "react4j-section-body card-body p-3 p-md-4", headerSpacing: "mb-3",
      contentGap: "gap-3", headingElement: "h2", headingClasses: "react4j-section-title fs-5 fw-semibold m-0 p-0" }),
    // level 2: the panel, an inset surface (no second border inside the border of the card above)
    levelLook({ element: "section", group: false, rootClasses: "react4j-section bg-body-tertiary rounded", bodyClasses: "react4j-section-body p-3", headerSpacing: "mb-2",
      contentGap: "gap-2", headingElement: "h3", headingClasses: "react4j-section-title react4j-section-title-level-2 fs-6 fw-semibold m-0 p-0" }),
    // level 3 and deeper: the detail group, a rule on the start side
    levelLook({ element: "div", group: true, rootClasses: "react4j-section border-start border-2 ps-3", bodyClasses: "react4j-section-body", headerSpacing: "mb-1",
      contentGap: "gap-1", headingElement: "h4", headingClasses: "react4j-section-title react4j-section-title-level-3 fs-6 text-body-secondary m-0 p-0" })
];

/**
 * The one place a role is mapped. The switch has a case per `SectionRole` and the function returns for every one of them, so a role added to the type does not
 * compile until it has a look here; an unknown name (a node from a newer server) renders as GROUP.
 */
function deriveLook(base: SectionLook, role: SectionRole): SectionLook
{
    const dataRole = role.toLowerCase();
    switch (role) {
        case "GROUP":
            return base;
        case "DETAIL":
            return { ...base, dataRole };
        case "ASIDE":
            return { ...base, contentClasses: base.contentClasses + " text-body-secondary small", dataRole };
        case "SUMMARY":
            // the tiles are the surfaces: at level 1 (the card) there is no outer surface and no body padding, so they line up with the sections around
            return {
                ...base,
                rootClasses: base === SECTION_LOOKS[0] ? "react4j-section" : base.rootClasses,
                bodyClasses: base === SECTION_LOOKS[0] ? "react4j-section-body" : base.bodyClasses,
                contentClasses: "react4j-section-content row row-cols-2 row-cols-md-4 g-3",
                itemClasses: "col react4j-section-item",
                dataRole
            };
        case "WARNING":
            return calloutLook(base, "alert-warning", dataRole);
        case "NOTE":
            return calloutLook(base, "alert-info", dataRole);
    }
}

/** the boundary of the level is replaced by an alert (which brings its own padding); the title is one bold lead sentence, not a heading */
function calloutLook(base: SectionLook, alertClass: string, dataRole: string): SectionLook
{
    return { ...base, rootClasses: "react4j-section alert " + alertClass + " mb-0", bodyClasses: "react4j-section-body", headingElement: "p",
        headingClasses: "react4j-section-lead fw-bold m-0", dataRole };
}

// every (role, level) pair, derived once, so that the same pair is always the same look
const LOOKS: Record<SectionRole, SectionLook[]> = SECTION_ROLES.reduce((looks, role) => {
    looks[role] = SECTION_LOOKS.map(base => deriveLook(base, role));
    return looks;
}, {} as Record<SectionRole, SectionLook[]>);

/**
 * The extra class of one item of a section's content. A SUMMARY strip is a grid of two tiles per line on a phone (`row-cols-2`), so an odd number of tiles leaves
 * the last one alone in a half-width slot: that one gets `col-12` (K9 fix round 3), which a phone shows as a full-width tile, and which the wider grid
 * (`row-cols-md-4`, defined after it in every Bootstrap sheet) overrides again, so the desktop layout and every even count are exactly as they were. The static
 * renderer (`SectionRenderer`, section.html) applies the same rule.
 */
export function lastSummaryItemClass(role: string | null | undefined, count: number, index: number): string
{
    return role === "SUMMARY" && count % 2 === 1 && index === count - 1 ? " col-12" : "";
}

export function lookOf(level: number, role?: string | null): SectionLook
{
    const known = SECTION_ROLES.find(candidate => candidate === role) || "GROUP";
    return LOOKS[known][Math.min(Math.max(level, 1), SECTION_LOOKS.length) - 1];
}

/**
 * One structural block of information: at level 1 a bordered card, at level 2 an inset panel, at level 3 and deeper a detail group with a start rule, each with
 * inner padding, an optional header (title, subtitle, actions) and content blocks spaced by one gap that tightens with the level, each in a block element of
 * its own so that two texts never merge. A role modifies that look (a strip of tiles, a muted aside, a warning or note callout). The markup is a contract shared
 * with the server's static HTML renderer (section.html); layout comes from Bootstrap utilities only, the react4j-section* classes are unstyled structural hooks.
 *
 * The level (1 plus the number of enclosing sections), the role and the heading id are computed by the server and read here, never derived: this client has no
 * notion of nesting. The level is written as data-level (the true depth, also below level 3) and, with the role, selects the look through `lookOf`.
 */
export class Section extends React.Component<Props, {}>
{
    public static TYPE: string = "SECTION";

    public render(): JSX.Element
    {
        const { title, subtitle, headingId } = this.props.node;
        const level = this.props.node.level && this.props.node.level > 0 ? this.props.node.level : 1;
        const look = lookOf(level, this.props.node.role);
        const Root = look.element;
        const Heading = look.headingElement;
        const actions = this.props.node.actions || [];
        const content = this.props.node.content || [];
        const hasHeader = !!title || !!subtitle || actions.length > 0;
        const labelledBy = title && headingId ? headingId : undefined;
        return (
            <Root className={look.rootClasses} data-level={level} data-role={look.dataRole} role={look.group ? "group" : undefined} aria-labelledby={labelledBy}>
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
                    <div className={look.contentClasses}>
                        {content.map((child, index) => <div className={look.itemClasses + lastSummaryItemClass(this.props.node.role, content.length, index)} key={index}>{Renderer.render(child)}</div>)}
                    </div>
                </div>
            </Root>
        );
    }
}
