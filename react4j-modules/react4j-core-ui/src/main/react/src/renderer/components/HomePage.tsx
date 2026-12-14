import React from "react";
import { Node, Renderer } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";

export interface HomePageNode extends Node
{
    navigation: Node;
    body: Node;
    /** The framework's own strings of the frame (server enum FrameworkLabel), by label key: skipLink, toggleNavigation, busy. */
    labels?: { [key: string]: I18nTextValue };
}

/** The English the frame showed before its strings became framework labels; used when the node carries none. */
export const HOME_PAGE_LABEL_FALLBACKS = {
    skipLink: "Skip to main content",
    toggleNavigation: "Toggle navigation"
};

export interface Props
{
    node: HomePageNode;
}


interface State
{
    menuCollapsed: boolean;
}

const MAIN_ID = "react4j-main-content";

export class HomePage extends React.Component<Props, State>
{
    public static TYPE: string = "HOMEPAGE";

    public constructor(props: Props)
    {
        super(props);
        this.state = {
            menuCollapsed: true
        };
    }

    private readonly mainRef = React.createRef<HTMLElement>();

    private toggleMenuCollapsedState(): void
    {
        this.setState({ menuCollapsed: !this.state.menuCollapsed });
    }

    // A fragment link does not move keyboard focus by itself in every browser (and never in jsdom), and the page hash is
    // left alone because the NavigationBar's own anchors use it.
    private focusMain(event: React.MouseEvent<HTMLAnchorElement>): void
    {
        event.preventDefault();
        this.mainRef.current?.focus();
    }

    private renderMain(className: string): JSX.Element
    {
        return (
            <main id={MAIN_ID} ref={this.mainRef} tabIndex={-1} className={className}>
                {Renderer.render(this.props.node.body)}
            </main>
        );
    }

    public render(): JSX.Element
    {
        // Not a nav: the NavigationBar is the page's one navigation landmark, and this wrapper only holds the toggle button.
        const menuIconComponentContent = (
            <div className="navbar navbar-light bg-white">
                <button
                    className="navbar-toggler"
                    type="button"
                    aria-controls={this.state.menuCollapsed ? undefined : "navbarContent"}
                    aria-expanded={this.state.menuCollapsed ? "false" : "true"}
                    aria-label={I18nRenderer.renderLabel(this.props.node.labels?.toggleNavigation, HOME_PAGE_LABEL_FALLBACKS.toggleNavigation)}
                    onClick={() => this.toggleMenuCollapsedState()}
                >
                    <span className="navbar-toggler-icon"></span>
                </button>
            </div>
        );
        const menuIconComponentAnker = (
            <div className="navbar-menu-icon-container">
                {menuIconComponentContent}
            </div>
        );

        const navbar = (
            <div className="body-top">
                {menuIconComponentContent}
                {Renderer.render(this.props.node.navigation)}
            </div>
        );

        if (this.props.node.navigation)
        {
            return (
                <div className={this.state.menuCollapsed ? "body-with-menu-icon" : "body-with-navbar"}>
                    <a href={"#" + MAIN_ID} className="visually-hidden-focusable" onClick={event => this.focusMain(event)}>{I18nRenderer.renderLabel(this.props.node.labels?.skipLink, HOME_PAGE_LABEL_FALLBACKS.skipLink)}</a>
                    {this.state.menuCollapsed && menuIconComponentAnker}
                    {!this.state.menuCollapsed && navbar}
                    {this.renderMain(this.state.menuCollapsed ? "body-full" : "body-bottom")}
                </div>
            );
        }
        else
        {
            return this.renderMain("body-full");
        }
    }
}
