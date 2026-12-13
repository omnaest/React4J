import React from "react";
import { Node, Renderer } from "../Renderer";

export interface HomePageNode extends Node
{
    navigation: Node;
    body: Node;
}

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
                    aria-label="Toggle navigation"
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
                    <a href={"#" + MAIN_ID} className="visually-hidden-focusable" onClick={event => this.focusMain(event)}>Skip to main content</a>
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
