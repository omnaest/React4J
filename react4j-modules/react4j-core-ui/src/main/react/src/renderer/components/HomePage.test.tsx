jest.mock("axios", () => ({
    __esModule: true,
    default: {
        post: jest.fn(),
        get: jest.fn()
    }
}));

import React from "react";
import { render, fireEvent, screen } from "@testing-library/react";
import { HomePage, HomePageNode } from "./HomePage";
import { NavigationBar } from "./NavigationBar";
import { Text } from "./Text";

const SKIP_LINK_TEXT = "Skip to main content";

function bodyNode()
{
    return { target: [], type: Text.TYPE, texts: [{ DEFAULT: "page body text" }] };
}

function navigationNode()
{
    return { target: [], type: NavigationBar.TYPE, entries: [{ text: { DEFAULT: "First entry" }, linkedId: "target-a" }] };
}

function homePage(withNavigation: boolean): HomePageNode
{
    return {
        target: [],
        type: HomePage.TYPE,
        navigation: withNavigation ? navigationNode() : undefined,
        body: bodyNode()
    } as unknown as HomePageNode;
}

function toggle(): HTMLElement
{
    return screen.getByRole("button", { name: "Toggle navigation" });
}

function expand(): void
{
    fireEvent.click(toggle());
}

// ---- AC1: main landmark -------------------------------------------------------------------------------------------

test("collapsed with navigation: exactly one main element, carrying body-full, holding the body as direct children", () => {
    const { container } = render(<HomePage node={homePage(true)} />);

    const mains = container.querySelectorAll("main");
    expect(mains.length).toBe(1);
    expect(mains[0]).toHaveClass("body-full");
    expect(mains[0].textContent).toBe("page body text");
    expect(container.querySelectorAll(".body-full").length).toBe(1);
});

test("expanded with navigation: exactly one main element, carrying body-bottom", () => {
    const { container } = render(<HomePage node={homePage(true)} />);
    expand();

    const mains = container.querySelectorAll("main");
    expect(mains.length).toBe(1);
    expect(mains[0]).toHaveClass("body-bottom");
    expect(mains[0].textContent).toBe("page body text");
    expect(container.querySelectorAll(".body-bottom").length).toBe(1);
});

test("without navigation: exactly one main element, carrying body-full", () => {
    const { container } = render(<HomePage node={homePage(false)} />);

    const mains = container.querySelectorAll("main");
    expect(mains.length).toBe(1);
    expect(mains[0]).toHaveClass("body-full");
    expect(mains[0].textContent).toBe("page body text");
});

// ---- AC2: skip link -----------------------------------------------------------------------------------------------

function firstFocusable(container: HTMLElement): Element | null
{
    return container.querySelector("a[href], button, input, select, textarea, [tabindex]:not([tabindex='-1'])");
}

test.each([
    ["collapsed", false],
    ["expanded", true]
])("%s with navigation: the first focusable element is the skip link, which targets the main", (_name, expanded) =>
{
    const { container } = render(<HomePage node={homePage(true)} />);
    if (expanded)
    {
        expand();
    }

    const first = firstFocusable(container);
    expect(first).not.toBeNull();
    expect(first!.tagName).toBe("A");
    expect(first).toHaveClass("visually-hidden-focusable");
    expect(first!.textContent).toBe(SKIP_LINK_TEXT);

    const main = container.querySelector("main")!;
    expect(main.id).not.toBe("");
    expect(first).toHaveAttribute("href", "#" + main.id);
    expect(main).toHaveAttribute("tabindex", "-1");
});

test.each([
    ["collapsed", false],
    ["expanded", true]
])("%s with navigation: activating the skip link leaves keyboard focus on the main", (_name, expanded) =>
{
    const { container } = render(<HomePage node={homePage(true)} />);
    if (expanded)
    {
        expand();
    }

    fireEvent.click(screen.getByText(SKIP_LINK_TEXT));

    expect(document.activeElement).toBe(container.querySelector("main"));
});

test("without navigation there is no skip link", () => {
    render(<HomePage node={homePage(false)} />);

    expect(screen.queryByText(SKIP_LINK_TEXT)).toBeNull();
});

// ---- AC3: toggle button -------------------------------------------------------------------------------------------

test("collapsed: the toggle has no Bootstrap-4 data attributes, aria-expanded false and no aria-controls", () => {
    render(<HomePage node={homePage(true)} />);

    expect(toggle()).not.toHaveAttribute("data-toggle");
    expect(toggle()).not.toHaveAttribute("data-target");
    expect(toggle()).toHaveAttribute("aria-expanded", "false");
    expect(toggle()).not.toHaveAttribute("aria-controls");
});

test("expanded: the toggle has no data attributes, aria-expanded true and aria-controls naming a rendered element", () => {
    const { container } = render(<HomePage node={homePage(true)} />);
    expand();

    expect(toggle()).not.toHaveAttribute("data-toggle");
    expect(toggle()).not.toHaveAttribute("data-target");
    expect(toggle()).toHaveAttribute("aria-expanded", "true");
    expect(toggle()).toHaveAttribute("aria-controls", "navbarContent");
    expect(container.querySelector("#navbarContent")).not.toBeNull();
});

// ---- AC4: one navigation landmark ---------------------------------------------------------------------------------

test("expanded: exactly one nav element exists, the NavigationBar's; the toggle wrapper keeps its classes", () => {
    const { container } = render(<HomePage node={homePage(true)} />);
    expand();

    const navs = container.querySelectorAll("nav");
    expect(navs.length).toBe(1);
    expect(navs[0].id).toBe("navbarContent");
    const wrapper = toggle().parentElement!;
    expect(wrapper).toHaveClass("navbar", "navbar-light", "bg-white");
});

test("collapsed: the toggle wrapper inside the menu icon container is not a nav and keeps its classes", () => {
    const { container } = render(<HomePage node={homePage(true)} />);

    expect(container.querySelectorAll("nav").length).toBe(0);
    const wrapper = toggle().parentElement!;
    expect(wrapper.parentElement).toHaveClass("navbar-menu-icon-container");
    expect(wrapper).toHaveClass("navbar", "navbar-light", "bg-white");
});
