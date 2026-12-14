
import React from "react";
import { RenderingSupport } from "../Renderer";
import { RenderingSupportContext } from "../support/RenderingSupportContext";
import { Handler, HandlerFactory } from "../handler/Handler";
import { I18nRenderer, I18nTextValue } from "./I18nText";
import { Dropdown as BSDropdown } from "react-bootstrap";
import Anchor from "@restart/ui/Anchor";

/**
 * The element of an ordinary dropdown item: react-bootstrap's own default (the restart-ui Anchor, which is a link or, without a real href, an element with role=button),
 * without the ria-selected that react-bootstrap writes on it for the active state. ria-selected is not allowed on role=button, which axe reports as
 * aria-allowed-attr (critical, defect 8fbafc2a) on every open dropdown menu. The active state stays visible (the item's ctive class is react-bootstrap's, from the
 * same prop) and is announced with ria-current, a global attribute that every role allows.
 */
const DropdownItemElement = React.forwardRef<HTMLAnchorElement, any>(function DropdownItemElement(props, ref) {
    const { "aria-selected": selected, ...rest } = props;
    const active = selected === true || selected === "true";
    return <Anchor ref={ref} {...rest} aria-current={active ? "true" : undefined} />;
});

export interface DropdownItemNode {
    kind: string;
    text: I18nTextValue;
    link?: string;
    active: boolean;
    disabled: boolean;
    onClick?: Handler;
}

// renderDropdownItem is a plain function invoked directly from Dropdown.tsx/SplitButton.tsx's
// render (not mounted via JSX as its own component), so it cannot use `static contextType` or hooks.
// It reads the ambient RenderingSupportContext via a Consumer render-prop instead, which works
// regardless of how the returned element is invoked, because Context resolution is positional
// (nearest Provider ancestor in the mounted tree), not based on which function created the element.
export function renderDropdownItem(item: DropdownItemNode, index: number): JSX.Element {
    switch (item.kind) {
        case "DIVIDER":
            return <BSDropdown.Divider key={index} />;
        case "HEADER":
            return <BSDropdown.Header key={index}>{I18nRenderer.render(item.text)}</BSDropdown.Header>;
        default:
            return (
                <RenderingSupportContext.Consumer key={index}>
                    {(renderingSupport: RenderingSupport | undefined) => (
                        <BSDropdown.Item
                            as={DropdownItemElement}
                            href={item.link || undefined}
                            active={item.active}
                            disabled={item.disabled}
                            onClick={item.onClick ? HandlerFactory.onClick(item.onClick as Handler, renderingSupport?.uiContextAccessor, renderingSupport?.nodeContextAccessor) : undefined}
                        >
                            {I18nRenderer.render(item.text)}
                        </BSDropdown.Item>
                    )}
                </RenderingSupportContext.Consumer>
            );
    }
}
