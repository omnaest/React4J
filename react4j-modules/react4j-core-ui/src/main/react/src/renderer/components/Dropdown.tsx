
import React from "react";
import { Node } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";
import { DropdownItemNode, renderDropdownItem } from "./DropdownItem";
import { hasVisibleText, renderSlotIcon } from "./Icon";
import { Dropdown as BSDropdown, DropdownButton as BSDropdownButton, NavDropdown as BSNavDropdown } from "react-bootstrap";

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
    /** Internal: the dropdown is the action menu of a table row (Table.Row#withActions); absent for every other dropdown. */
    rowActions?: boolean;
    /** plan-410 L2: the opened menu scrolls inside a maximum height (see Dropdown.withScrollableMenu); absent unless true. */
    scrollableMenu?: boolean | null;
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

/**
 * The menu of a table row is positioned with popper's fixed strategy: the row sits in .table-responsive (overflow-x: auto, which makes overflow-y auto as well),
 * which clips an absolutely positioned menu, while a fixed one is not clipped by an overflow ancestor (the same reason as in NavigationBar.tsx; react4j-core-ui/CLAUDE.md,
 * defect class "overlay clipped"). react-bootstrap's DropdownButton does not pass a popper config on, so the parts are composed here.
 *
 * Two more entries, each measured rather than assumed (1280x900, a table row of the fixture):
 * - `settle`: popper measured the toggle once, when the menu mounted, and the menu then sat where that first measurement put it, nowhere near the toggle
 *   (toggle at y 469, menu at y 732; after a resize event the same page put it right under the toggle). The modifier re-measures two frames after the
 *   menu opened, when the layout is final. Without it the menu of a lower row opened detached from its row at desktop width.
 * - `adaptive: false`: popper then anchors the fixed menu with `top` and `left` in viewport coordinates and never measures the `html` element for a
 *   `bottom` or `right` anchor, which a fixed element does not need.
 */
const SETTLE_MODIFIER = {
    name: "react4jSettle",
    enabled: true,
    phase: "main" as const,
    fn: () => undefined,
    effect: ({ instance }: { instance: { forceUpdate: () => void } }) => {
        let second = 0;
        const first = requestAnimationFrame(() => {
            second = requestAnimationFrame(() => instance.forceUpdate());
        });
        return () => {
            cancelAnimationFrame(first);
            cancelAnimationFrame(second);
        };
    },
};

const FIXED_POPPER_CONFIG = { strategy: "fixed" as const, modifiers: [SETTLE_MODIFIER, { name: "computeStyles", options: { adaptive: false } }] };

/** The framework-owned hook class that custom.css gives the scrolling menu rule (plan-410 L2). It sits on the dropdown ROOT, whose .dropdown-menu child the rule targets. */
export const SCROLLABLE_MENU_CLASS = "react4j-dropdown-scroll-menu";

export class Dropdown extends React.Component<Props, {}> {
    public static TYPE: string = "DROPDOWN";

    public render(): JSX.Element {
        const node = this.props.node;
        // plan-410 L2: undefined, not an empty string, so a dropdown that never asked adds no class and no attribute at all
        const menuClass = node.scrollableMenu === true ? SCROLLABLE_MENU_CLASS : undefined;

        if (node.rowActions) {
            return (
                <BSDropdown align="end">
                    <BSDropdown.Toggle variant="outline-secondary" size="sm">{renderToggleContent(node)}</BSDropdown.Toggle>
                    <BSDropdown.Menu popperConfig={FIXED_POPPER_CONFIG}>{node.items.map(renderDropdownItem)}</BSDropdown.Menu>
                </BSDropdown>
            );
        }

        if (node.presentation === "NAV") {
            return (
                <BSNavDropdown
                    title={renderToggleContent(node)}
                    className={menuClass}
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
                className={menuClass}
                drop={node.drop ? (node.drop as "up" | "down" | "start" | "end") : undefined}
            >
                {node.items.map(renderDropdownItem)}
            </BSDropdownButton>
        );
    }
}
