
import React from "react";
import { Node } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";

export interface BadgeNode extends Node {
    text: I18nTextValue;
    style: string;
}

export interface Props {
    node: BadgeNode;
}

export class Badge extends React.Component<Props, {}> {
    public static TYPE: string = "BADGE";

    public render(): JSX.Element {
        const style = this.props.node.style;
        // The one exception is dark: its subtle pair measures 4.11 on Tabler in light mode, while the solid helper is 15 on every sheet in both modes.
        const classes = style === "dark" ? "badge text-bg-dark" : `badge bg-${style}-subtle text-${style}-emphasis border border-${style}-subtle`;
        return (
            // Bootstrap 5.3's subtle background with its emphasis text colour and subtle border: the one pairing that reaches WCAG AA text contrast
            // (4.5:1) for every style on the modern, the Tabler and the stock sheet in light and dark mode. Bare bg-<style> left the text white
            // (unreadable on light, weak on warning and info), and text-bg-<style> is hard-coded white on Tabler's green, yellow and cyan
            // (plan-372 R4-F, kanban 2340d202). Mirrored by BadgeImpl#toClassTokens for the static render. A plain span, because
            // react-bootstrap's Badge defaults bg to "primary" and would add a bare bg-primary class.
            <span className={classes}>{I18nRenderer.render(this.props.node.text)}</span>
        );
    }
}
