import React from "react";
import { Node, Renderer } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";

export interface PageNode extends Node
{
    title?: I18nTextValue | null;
    subtitle?: I18nTextValue | null;
    width?: string | null;
    actions?: Node[] | null;
    content?: Node[] | null;
}

export interface Props
{
    node: PageNode;
}

/**
 * A contained, padded, centred content column with an optional header (title, subtitle, actions).
 * The markup is a contract shared with the server's static HTML renderer (plan-372 section 8b); layout comes from
 * Bootstrap utilities, the react4j-page* classes are structural hooks, and only the width classes are defined in custom.css.
 */
export class Page extends React.Component<Props, {}>
{
    public static TYPE: string = "PAGE";

    private static WIDTHS: string[] = ["narrow", "default", "wide", "full"];

    private widthClass(): string
    {
        const width = (this.props.node.width || "").toLowerCase();
        return "react4j-page-width-" + (Page.WIDTHS.indexOf(width) >= 0 ? width : "default");
    }

    public render(): JSX.Element
    {
        const { title, subtitle } = this.props.node;
        const actions = this.props.node.actions || [];
        const content = this.props.node.content || [];
        const hasHeader = !!title || !!subtitle || actions.length > 0;
        return (
            <div className={"react4j-page " + this.widthClass() + " w-100 mx-auto px-3 px-md-4 py-4"}>
                {hasHeader && (
                    <header className="react4j-page-header d-flex flex-wrap align-items-end justify-content-between gap-3 mb-4">
                        <div className="react4j-page-heading">
                            {title && <h1 className="react4j-page-title fs-3 m-0 p-0">{I18nRenderer.render(title)}</h1>}
                            {subtitle && <p className="react4j-page-subtitle text-body-secondary mt-1 mb-0">{I18nRenderer.render(subtitle)}</p>}
                        </div>
                        {actions.length > 0 && (
                            <div className="react4j-page-actions d-flex flex-wrap gap-2">
                                {actions.map((action, index) => <React.Fragment key={index}>{Renderer.render(action)}</React.Fragment>)}
                            </div>
                        )}
                    </header>
                )}
                <div className="react4j-page-content vstack gap-4">
                    {content.map((child, index) => <React.Fragment key={index}>{Renderer.render(child)}</React.Fragment>)}
                </div>
            </div>
        );
    }
}
