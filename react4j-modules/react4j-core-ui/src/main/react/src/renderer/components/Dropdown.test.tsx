import React from "react";
import { render, fireEvent, act } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";
import { SCROLLABLE_MENU_CLASS } from "./Dropdown";

// Explicit factory mock, same reason as in Page.test.tsx (axios ESM build is not transformable).
jest.mock("../../backend/Backend", () => ({
    Backend: {
        uploadFile: jest.fn(),
        sendEvent: jest.fn(),
        getUI: jest.fn(),
        getUISubNode: jest.fn(),
        fetchData: jest.fn()
    },
    BackendUri: {
        URI_UI: "ui",
        URI_UI_HANDLER: "ui/event",
        URI_UI_DATA_SOURCE: "ui/data/query",
        URI_UPLOAD: "ui/upload",
        resolve: jest.fn((uri: string) => uri)
    }
}));

const ITEMS = [
    { kind: "LINK", text: { DEFAULT: "Edit" }, active: false, disabled: false },
    { kind: "LINK", text: { DEFAULT: "Current" }, active: true, disabled: false },
    { kind: "DIVIDER" },
    { kind: "LINK", text: { DEFAULT: "Delete" }, active: false, disabled: false }
];

// popper applies its styles after the first update, which runs asynchronously
async function settlePopper() {
    await act(async () => {
        await new Promise(resolve => setTimeout(resolve, 50));
    });
}

function mount(node: Record<string, unknown>) {
    return render(<>{Renderer.render({ target: [], type: "DROPDOWN", presentation: "BUTTON", title: { DEFAULT: "Menu" }, items: ITEMS, ...node } as unknown as Node)}</>);
}

// Pinned BEFORE the row-actions variant was added (plan-372 K2): an ordinary dropdown renders exactly as it did.
test("an ordinary button dropdown renders its toggle as it always did", () => {
    const { container } = mount({ style: "primary" });
    expect(container.querySelector("button.dropdown-toggle")?.className).toBe("dropdown-toggle btn btn-primary");
    expect(container.querySelector(".dropdown")).not.toBeNull();
});

// plan-410 L2, criterion D: pinned BEFORE the scrollable menu option existed. The root of a default dropdown carries no class beyond react-bootstrap's own.
test("a dropdown that never asked for a scrollable menu has the root classes it always had, in both presentations", () => {
    const button = mount({ style: "primary" });
    expect((button.container.firstElementChild as HTMLElement).className).toBe("dropdown");
    button.unmount();
    const nav = mount({ presentation: "NAV" });
    expect((nav.container.firstElementChild as HTMLElement).className).toBe("nav-item dropdown");
    expect(nav.container.querySelector("a.dropdown-toggle")).not.toBeNull();
});

test("an ordinary dropdown has no fixed popper strategy and no small outline toggle", async () => {
    const { container } = mount({});
    fireEvent.click(container.querySelector("button.dropdown-toggle") as Element);
    const menu = container.querySelector(".dropdown-menu") as HTMLElement;
    expect(menu).not.toBeNull();
    await settlePopper();
    expect(menu.style.position).toBe("absolute");
    expect(container.querySelector("button.dropdown-toggle")?.className).not.toContain("btn-sm");
});

test("a row-actions dropdown has a small outline toggle, an end aligned menu and positions the menu fixed", async () => {
    const { container } = mount({ rowActions: true, icon: "ellipsis-v", ariaLabel: "Actions for pump 3", title: undefined });
    const toggle = container.querySelector("button.dropdown-toggle") as HTMLElement;
    expect(toggle.className).toBe("dropdown-toggle btn btn-outline-secondary btn-sm");
    fireEvent.click(toggle);
    const menu = container.querySelector(".dropdown-menu") as HTMLElement;
    expect(menu.className).toContain("dropdown-menu-end");
    await settlePopper();
    expect(menu.style.position).toBe("fixed");
});

// 8fbafc2a: react-bootstrap's item emits aria-selected on an element whose role is button, which axe reports as aria-allowed-attr (critical).
test("an open menu emits no aria-selected on any item (8fbafc2a)", () => {
    const { container } = mount({});
    fireEvent.click(container.querySelector("button.dropdown-toggle") as Element);
    expect(container.querySelectorAll(".dropdown-item").length).toBe(3);
    expect(container.querySelectorAll("[aria-selected]")).toHaveLength(0);
});

test("the active item is still marked, as the current item and with the active class", () => {
    const { container } = mount({});
    fireEvent.click(container.querySelector("button.dropdown-toggle") as Element);
    const active = container.querySelector(".dropdown-item.active") as HTMLElement;
    expect(active.textContent).toBe("Current");
    expect(active.getAttribute("aria-current")).toBe("true");
    expect(container.querySelectorAll(".dropdown-item[aria-current]")).toHaveLength(1);
});
// plan-410 L2, criterion R and the warm-start hypothesis: react-bootstrap's DropdownButton and NavDropdown put a root className on the dropdown root, and the menu is the
// root's DIRECT .dropdown-menu child, which is exactly what the custom.css rule `.react4j-dropdown-scroll-menu > .dropdown-menu` targets.
test.each([
    ["BUTTON", { style: "primary" }, "dropdown"],
    ["NAV", { presentation: "NAV" }, "nav-item dropdown"]
])("a %s dropdown with a scrollable menu carries the hook class on its root, the menu is its direct child, and nothing else changes", (_name, node, defaultClass) => {
    const { container } = mount({ ...node, scrollableMenu: true });
    const root = container.firstElementChild as HTMLElement;
    expect(root.className).toBe(SCROLLABLE_MENU_CLASS + " " + defaultClass);
    fireEvent.click(container.querySelector(".dropdown-toggle") as Element);
    expect(container.querySelector("." + SCROLLABLE_MENU_CLASS + " > .dropdown-menu")).not.toBeNull();
    expect(container.querySelectorAll(".dropdown-item")).toHaveLength(3);
});

test.each([[false], [null], [undefined]])("scrollableMenu %p leaves the root classes exactly as they were", (value) => {
    const button = mount({ style: "primary", scrollableMenu: value });
    expect((button.container.firstElementChild as HTMLElement).className).toBe("dropdown");
    button.unmount();
    const nav = mount({ presentation: "NAV", scrollableMenu: value });
    expect((nav.container.firstElementChild as HTMLElement).className).toBe("nav-item dropdown");
});

test("the hook class is the one custom.css styles", () => {
    // the rule is the only meaning the hook has: a renamed class on one side only would be a silent no-op
    const css = require("fs").readFileSync(require("path").join(__dirname, "../../../public/css/custom.css"), "utf8") as string;
    expect(css).toContain("." + SCROLLABLE_MENU_CLASS + " > .dropdown-menu");
});
