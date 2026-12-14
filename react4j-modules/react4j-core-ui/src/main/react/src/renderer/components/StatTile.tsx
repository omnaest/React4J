import React from "react";
import { Node } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";
import { renderIconElement } from "./Icon";

/**
 * The names of the server's `StatTile.Tone`. The node carries the name, and carries none for NEUTRAL.
 */
export type StatTileTone = "NEUTRAL" | "SUCCESS" | "WARNING" | "DANGER" | "INFO";

export const STAT_TILE_TONES: StatTileTone[] = ["NEUTRAL", "SUCCESS", "WARNING", "DANGER", "INFO"];

export interface StatTileNode extends Node
{
    label?: I18nTextValue | null;
    value?: I18nTextValue | null;
    caption?: I18nTextValue | null;
    icon?: string | null;
    tone?: string | null;
}

export interface Props
{
    node: StatTileNode;
}

/**
 * The text colour class of a tone: the ONE total mapping of this client (`StatTileRenderer.toneClass` in react4j-core-components holds the same table for the
 * static renderer, and both are pinned). NEUTRAL, an absent tone and a name this client does not know (a newer server) are the neutral colour; the other members
 * are the `-emphasis` utilities, which read on all three served stylesheets (the badge measurements of plan-372 Q16). It colours the caption and the icon only.
 */
export function toneClassOf(tone: string | null | undefined): string
{
    switch (tone as StatTileTone)
    {
        case "SUCCESS":
            return "text-success-emphasis";
        case "WARNING":
            return "text-warning-emphasis";
        case "DANGER":
            return "text-danger-emphasis";
        case "INFO":
            return "text-info-emphasis";
        case "NEUTRAL":
        default:
            return "text-body-secondary";
    }
}

/**
 * A stat tile (plan-372 K1): the markup of the server's `stat_tile.html`. Every part is optional and absent from the node when unset; the client derives
 * nothing. The icon is decorative (aria-hidden) and carries the tone class, through the same `renderIconElement` every other icon uses.
 */
export class StatTile extends React.Component<Props, {}>
{
    public static TYPE: string = "STATTILE";

    public render(): JSX.Element
    {
        const node = this.props.node;
        const toneClass = toneClassOf(node.tone);
        const hasTopRow = !!node.label || !!node.icon;
        return (
            <div className="react4j-stat-tile card h-100">
                <div className="card-body p-3 vstack gap-1">
                    {hasTopRow && (
                        <div className="react4j-stat-tile-top d-flex justify-content-between align-items-start gap-2">
                            {node.label && <p className="react4j-stat-tile-label text-body-secondary small m-0">{I18nRenderer.render(node.label)}</p>}
                            {node.icon && renderIconElement(node.icon, null, toneClass)}
                        </div>
                    )}
                    {node.value && <p className="react4j-stat-tile-value fs-3 fw-semibold lh-sm m-0">{I18nRenderer.render(node.value)}</p>}
                    {node.caption && <p className={"react4j-stat-tile-caption small m-0 " + toneClass}>{I18nRenderer.render(node.caption)}</p>}
                </div>
            </div>
        );
    }
}
