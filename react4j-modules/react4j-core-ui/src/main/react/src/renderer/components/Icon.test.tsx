// plan-372 K6: the one client icon element and the three slots that use it (Button, Dropdown toggle, form button).
// The static renderer writes the same markup (IconMarkup in react4j-core-components, pinned by IconMarkupTest and IconStaticRenderTest).
import React from "react";
import { render, cleanup } from "@testing-library/react";
import { Provider } from "react-redux";
import { createStore } from "redux";
import { rootReducer } from "../../reducer/Reducer";
import { Icon, IconNode, renderIconElement, ICON_SLOT_SPACING_CLASS } from "./Icon";
import { Button, ButtonNode } from "./Button";
import { Dropdown, DropdownNode } from "./Dropdown";
import { Form, FormElement, FormNode } from "./form/Form";

jest.mock("../../backend/Backend", () => ({
    Backend: { uploadFile: jest.fn(), uploadFileRaw: jest.fn(), sendEvent: jest.fn(() => Promise.resolve()), getUI: jest.fn(), getUISubNode: jest.fn(), fetchData: jest.fn() },
    BackendUri: { URI_UI: "ui", URI_UI_HANDLER: "ui/event", URI_UI_DATA_SOURCE: "ui/data/query", URI_UPLOAD: "ui/upload", resolve: jest.fn((uri: string) => uri) }
}));

afterEach(cleanup);

function iconNode(icon: string | undefined, ariaLabel?: string): IconNode {
    return { target: [], type: Icon.TYPE, icon: icon as string, ariaLabel };
}

describe("a free standing icon", () => {
    test("is hidden from assistive technology unless it has a label (decorative by default)", () => {
        const { container } = render(<Icon node={iconNode("dna")} />);
        const element = container.querySelector("i") as HTMLElement;
        expect(element.outerHTML).toBe('<i class="fas fa-dna" aria-hidden="true">&nbsp;</i>');
        expect(element.hasAttribute("aria-label")).toBe(false);
    });

    test("a blank label is still decorative", () => {
        const { container } = render(<Icon node={iconNode("dna", "   ")} />);
        expect((container.querySelector("i") as HTMLElement).getAttribute("aria-hidden")).toBe("true");
    });

    test("a label makes it an image named by exactly that label, and it is no longer hidden", () => {
        const { container } = render(<Icon node={iconNode("dna", "Genome data")} />);
        const element = container.querySelector("i") as HTMLElement;
        expect(element.outerHTML).toBe('<i class="fas fa-dna" role="img" aria-label="Genome data">&nbsp;</i>');
        expect(element.hasAttribute("aria-hidden")).toBe(false);
    });

    test("no icon key renders nothing at all", () => {
        expect(render(<Icon node={iconNode(undefined)} />).container.innerHTML).toBe("");
        expect(renderIconElement("", "label")).toBeNull();
    });

    test("an icon of a slot takes the spacing utility instead of a trailing space", () => {
        const { container } = render(<>{renderIconElement("plus", undefined, ICON_SLOT_SPACING_CLASS)}</>);
        expect(container.innerHTML).toBe('<i class="fas fa-plus me-2" aria-hidden="true"></i>');
    });
});

describe("the Button icon slot", () => {
    function buttonNode(extra: Partial<ButtonNode>): ButtonNode {
        return { target: [], type: Button.TYPE, name: { DEFAULT: "Add" }, style: "primary", ...extra };
    }

    test("shows a decorative icon before the text, spaced by the utility", () => {
        const { container } = render(<Button node={buttonNode({ icon: "plus" })} />);
        expect(container.querySelector("button")?.innerHTML).toBe('<i class="fas fa-plus me-2" aria-hidden="true"></i>Add');
    });

    test("an icon-only button is named by its aria label and by nothing else", () => {
        const { container } = render(<Button node={buttonNode({ icon: "ellipsis-v", ariaLabel: "More actions", name: { DEFAULT: "" } })} />);
        const button = container.querySelector("button") as HTMLElement;
        expect(button.getAttribute("aria-label")).toBe("More actions");
        expect(button.textContent).toBe("");
        expect(button.querySelector("i")?.getAttribute("aria-hidden")).toBe("true");
    });

    test("an icon-only button carries no spacing class, so the glyph sits centred; with text it keeps it", () => {
        const iconOnly = render(<Button node={buttonNode({ icon: "trash-alt", ariaLabel: "Delete entry", name: { DEFAULT: "" } })} />).container;
        expect(iconOnly.querySelector("button")?.innerHTML).toBe('<i class="fas fa-trash-alt" aria-hidden="true"></i>');
        expect(iconOnly.querySelector("i")?.classList.contains(ICON_SLOT_SPACING_CLASS)).toBe(false);
        const blank = render(<Button node={buttonNode({ icon: "trash-alt", ariaLabel: "Delete entry", name: { DEFAULT: "   " } })} />).container;
        expect(blank.querySelector("i")?.classList.contains(ICON_SLOT_SPACING_CLASS)).toBe(false);
        const withText = render(<Button node={buttonNode({ icon: "trash-alt" })} />).container;
        expect(withText.querySelector("i")?.classList.contains(ICON_SLOT_SPACING_CLASS)).toBe(true);
    });

    test("a button without an icon is unchanged", () => {
        const { container } = render(<Button node={buttonNode({})} />);
        expect(container.querySelector("button")?.innerHTML).toBe("Add");
        expect(container.querySelector("i")).toBeNull();
    });
});

describe("the Dropdown toggle icon slot", () => {
    function dropdownNode(extra: Partial<DropdownNode>): DropdownNode {
        return { target: [], type: Dropdown.TYPE, presentation: "BUTTON", title: { DEFAULT: "Actions" }, style: "secondary", items: [], ...extra };
    }

    test("an icon precedes the title and is decorative", () => {
        const { container } = render(<Dropdown node={dropdownNode({ icon: "cog" })} />);
        expect(container.querySelector("button.dropdown-toggle")?.innerHTML).toBe('<i class="fas fa-cog me-2" aria-hidden="true"></i>Actions');
    });

    test("an icon-only toggle with an aria label exposes the label as its whole text content for assistive technology", () => {
        const { container } = render(<Dropdown node={dropdownNode({ icon: "ellipsis-v", ariaLabel: "Row actions", title: { DEFAULT: "" } })} />);
        const toggle = container.querySelector("button.dropdown-toggle") as HTMLElement;
        // everything visible is hidden from assistive technology and the label is the visually hidden text
        const exposed = Array.from(toggle.childNodes)
            .filter((child) => !(child as HTMLElement).hasAttribute || (child as HTMLElement).getAttribute("aria-hidden") !== "true")
            .map((child) => child.textContent)
            .join("");
        expect(exposed).toBe("Row actions");
        expect(toggle.querySelector("span.visually-hidden")?.textContent).toBe("Row actions");
    });

    test("an icon-only toggle carries no spacing class on either presentation; with a title it keeps it", () => {
        for (const presentation of ["BUTTON", "NAV"]) {
            const iconOnly = render(<Dropdown node={dropdownNode({ presentation, icon: "ellipsis-v", ariaLabel: "Row actions", title: { DEFAULT: "" } })} />).container;
            const icon = iconOnly.querySelector(".dropdown-toggle i.fa-ellipsis-v") as HTMLElement;
            expect(icon).not.toBeNull();
            expect(icon.classList.contains(ICON_SLOT_SPACING_CLASS)).toBe(false);
            cleanup();
            const withTitle = render(<Dropdown node={dropdownNode({ presentation, icon: "cog" })} />).container;
            expect((withTitle.querySelector(".dropdown-toggle i.fa-cog") as HTMLElement).classList.contains(ICON_SLOT_SPACING_CLASS)).toBe(true);
            cleanup();
        }
    });

    test("the NAV presentation carries the icon too", () => {
        const { container } = render(<Dropdown node={dropdownNode({ presentation: "NAV", icon: "user" })} />);
        expect(container.querySelector("a.dropdown-toggle i.fa-user")).not.toBeNull();
    });

    test("a toggle without icon and label is unchanged", () => {
        const { container } = render(<Dropdown node={dropdownNode({})} />);
        expect(container.querySelector("button.dropdown-toggle")?.innerHTML).toBe("Actions");
    });
});

describe("the form button icon slot", () => {
    function renderFormButton(button: object): HTMLElement {
        const element = {
            contextId: "ctx1", disabled: false, readonly: false, required: false, field: null, type: "BUTTON",
            label: { DEFAULT: "" }, description: { DEFAULT: "" }, button: { text: { DEFAULT: "Save" }, size: "", ...button }
        } as unknown as FormElement;
        const node = { target: [], type: Form.TYPE, contextId: "ctx1", inlineControls: false, elements: [element] } as unknown as FormNode;
        const store = createStore(rootReducer, { uiContexts: { ctx1: { contextId: "ctx1", data: {}, internalData: {}, updateCounter: 0 } }, nodes: {} } as any);
        return render(<Provider store={store}><Form node={node} /></Provider>).container;
    }

    test("shows a decorative icon before the text", () => {
        const container = renderFormButton({ icon: "check" });
        expect(container.querySelector("button")?.innerHTML).toBe('<i class="fas fa-check me-2" aria-hidden="true"></i>Save');
    });

    test("a button without an icon is unchanged", () => {
        expect(renderFormButton({}).querySelector("button")?.innerHTML).toBe("Save");
    });
});
