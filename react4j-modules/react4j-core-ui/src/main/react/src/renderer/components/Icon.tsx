import React from "react";
import { Node } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";

export interface IconNode extends Node
{
    icon: string;
    ariaLabel?: string;
}

export interface Props
{
    node: IconNode;
}

/**
 * The Bootstrap spacing utility between an icon in a component slot (Button, Dropdown toggle, form button) and the text after it. It is defined
 * in all three served theme sheets. Only the client renders the slots (Button, Dropdown and the form register no static renderer), so the class is written here alone.
 */
export const ICON_SLOT_SPACING_CLASS: string = "me-2";

/**
 * THE one place the markup of an icon is written on the client; every icon (the Icon component and every slot) goes through it, and
 * IconMarkup in react4j-core-components writes the same markup for the standalone icon's static renderer.
 *
 * An icon is DECORATIVE unless it has a label: without one it is hidden from assistive technology (aria-hidden), because text beside it says the
 * same thing. With a (non-blank) label it is an image whose one accessible name is that label, and it is not hidden.
 *
 * A free standing icon is followed by a non-breaking space; an icon in a slot (`inSlot`, or one with a `spacingClass`) has no content, so an icon-only control holds nothing but the glyph.
 * Nothing at all for a missing key.
 */
export function renderIconElement(key: string | undefined | null, ariaLabel?: string | null, spacingClass?: string, inSlot: boolean = false): JSX.Element | null
{
    if (!key)
    {
        return null;
    }
    const className = "fas fa-" + key + (spacingClass ? " " + spacingClass : "");
    const content = inSlot || spacingClass ? null : "\u00a0";
    if (ariaLabel && ariaLabel.trim() !== "")
    {
        return (
            <i className={className} role="img" aria-label={ariaLabel}>
                {content}
            </i>
        );
    }
    return (
        <i className={className} aria-hidden="true">
            {content}
        </i>
    );
}

/**
 * The decorative icon of a component slot. It is spaced from the text only when visible text follows it (`textFollows`): an icon-only control has
 * nothing to be spaced from, and the spacing there would push the glyph off-centre.
 */
export function renderSlotIcon(key: string | undefined | null, textFollows: boolean): JSX.Element | null
{
    return renderIconElement(key, undefined, textFollows ? ICON_SLOT_SPACING_CLASS : undefined, true);
}

/** Whether an i18n text value shows any visible text. */
export function hasVisibleText(value: I18nTextValue | undefined | null): boolean
{
    return !!value && (I18nRenderer.render(value) || "").trim() !== "";
}

export class Icon extends React.Component<Props, {}>
{
    public static TYPE: string = "ICON";

    public render(): JSX.Element
    {
        return <>{renderIconElement(this.props.node.icon, this.props.node.ariaLabel)}</>;
    }
}
