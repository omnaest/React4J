
import React from "react";
import { Node } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";
import { DropdownItemNode, renderDropdownItem } from "./DropdownItem";
import { hasVisibleText, renderSlotIcon } from "./Icon";
import { DropdownButton as BSDropdownButton, NavDropdown as BSNavDropdown } from "react-bootstrap";

export interface DropdownNode extends Node {
    presentation: string;
    title: I18nTextValue;
    style: string;
    drop?: string;
    items: DropdownItemNode[];
    /** The Font Awesome key of the icon shown before the title on the toggle; absent when the toggle has none. */
    icon?: string;
    /** The accessible name of the toggle; absent when the toggle is named by its title. */
    ariaLabel?: string;
}

export interface Props {
    node: DropdownNode;
}

/**
 * The content of the toggle: the title, preceded by the decorative icon when there is one.
 *
 * With an aria label the visible part is hidden from assistive technology and the label is added as visually hidden text, so the toggle's
 * accessible name is exactly the label. react-bootstrap's DropdownButton and NavDropdown pass unknown props to the wrapping element and not to the
 * toggle, so an `aria-label` attribute cannot reach the toggle through them; hidden text can, on both presentations, and `visually-hidden` is
 * defined in all three theme sheets.
 */
function renderToggleContent(node: DropdownNode): React.ReactNode {
    const label = node.ariaLabel && node.ariaLabel.trim() !== "" ? node.ariaLabel : undefined;
    if (!label) {
        return node.icon ? (
            <>
                {renderSlotIcon(node.icon, hasVisibleText(node.title))}
                {I18nRenderer.render(node.title)}
            </>
        ) : (
            I18nRenderer.render(node.title)
        );
    }
    return (
        <>
            <span aria-hidden="true">
                {renderSlotIcon(node.icon, hasVisibleText(node.title))}
                {I18nRenderer.render(node.title)}
            </span>
            <span className="visually-hidden">{label}</span>
        </>
    );
}

export class Dropdown extends React.Component<Props, {}> {
    public static TYPE: string = "DROPDOWN";

    public render(): JSX.Element {
        const node = this.props.node;

        if (node.presentation === "NAV") {
            return (
                <BSNavDropdown
                    title={renderToggleContent(node)}
                    drop={node.drop ? (node.drop as "up" | "down" | "start" | "end") : undefined}
                >
                    {node.items.map(renderDropdownItem)}
                </BSNavDropdown>
            );
        }

        return (
            <BSDropdownButton
                title={renderToggleContent(node)}
                variant={node.style || "primary"}
                drop={node.drop ? (node.drop as "up" | "down" | "start" | "end") : undefined}
            >
                {node.items.map(renderDropdownItem)}
            </BSDropdownButton>
        );
    }
}
