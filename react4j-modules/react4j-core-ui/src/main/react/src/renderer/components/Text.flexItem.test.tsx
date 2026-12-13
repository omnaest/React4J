import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";

// Explicit factory mock, same reason as in Text.emphasis.test.tsx (axios ESM build is not transformable).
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

/**
 * plan-372 R5-T: an unstyled Text used to be a bare text run, so inside a flex container (Stack) two Texts merged into ONE
 * anonymous flex item and the Stack gap never applied between them. Every Text now owns an element, so it is its own flex item.
 * jsdom has no layout: the structural claim (one element child per Text) is what is asserted here; the 8px measurement is the
 * browser IT's job (TextFlexItemIT in react4j-ui-test).
 */

function text(value: string, extra: { [key: string]: unknown } = {}): Node
{
    return { target: [], type: "TEXT", texts: [{ DEFAULT: value }], ...extra } as unknown as Node;
}

function composite(...elements: Node[]): Node
{
    return { target: [], type: "COMPOSITE", elements } as unknown as Node;
}

function spinner(): Node
{
    return { target: [], type: "SPINNER", style: "primary", spinnerType: "border" } as unknown as Node;
}

function button(name: string): Node
{
    return { target: [], type: "BUTTON", name: { DEFAULT: name }, style: "primary" } as unknown as Node;
}

function hstack(content: Node): Node
{
    return { target: [], type: "STACK", content, direction: "horizontal", gap: 2 } as unknown as Node;
}

function renderStack(content: Node): HTMLElement
{
    const container = render(<>{Renderer.render(hstack(content))}</>).container;
    return container.querySelector(".hstack") as HTMLElement;
}

test("two Text children of a horizontal gap-2 Stack are two flex items of the stack, not one merged text run", () => {
    const stack = renderStack(composite(text("one"), text("IN2")));

    expect(stack.classList.contains("gap-2")).toBe(true);
    expect(Array.from(stack.children).map(child => child.textContent)).toEqual(["one", "IN2"]);
    Array.from(stack.childNodes).forEach(child => expect(child.nodeType).toBe(Node_ELEMENT));
});

test("Stack > Composite{Spinner, Text}: the spinner and the text are separate flex items", () => {
    const stack = renderStack(composite(spinner(), text("Loading")));

    expect(stack.children).toHaveLength(2);
    expect(stack.children[0].classList.contains("spinner-border")).toBe(true);
    expect(stack.children[1].tagName).toBe("SPAN");
    expect(stack.children[1].textContent).toBe("Loading");
    expect(stack.childNodes).toHaveLength(2);
});

test("Stack > Composite{Text, Composite{Button}}: the text and the button are separate flex items", () => {
    const stack = renderStack(composite(text("Save as"), composite(button("Go"))));

    expect(stack.children).toHaveLength(2);
    expect(stack.children[0].tagName).toBe("SPAN");
    expect(stack.children[0].textContent).toBe("Save as");
    expect(stack.children[1].tagName).toBe("BUTTON");
    expect(stack.childNodes).toHaveLength(2);
});

const Node_ELEMENT = 1;
