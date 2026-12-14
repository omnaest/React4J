import React from "react";
import { render } from "@testing-library/react";
import { Text, TextNode } from "./Text";

function node(texts: string[], style?: string | null): TextNode
{
    return { target: [], type: Text.TYPE, texts: texts.map(text => ({ DEFAULT: text })), style: style } as unknown as TextNode;
}

test("a TEXT node without style renders exactly one plain classless span holding the texts (plan-372 R5-T: its own flex item)", () => {
    const { container } = render(<Text node={node(["alpha", "beta"])} />);

    expect(container.childNodes).toHaveLength(1);
    const span = container.firstChild as HTMLElement;
    expect(span.tagName).toBe("SPAN");
    expect(span.hasAttribute("class")).toBe(false);
    expect(span.textContent).toBe("alphabeta");
});

test("a null style behaves like no style", () => {
    const { container } = render(<Text node={node(["alpha"], null)} />);

    expect(container.innerHTML).toBe("<span>alpha</span>");
});

test("an unknown style value falls back to the plain span, without a class", () => {
    const { container } = render(<Text node={node(["alpha"], "SOMETHING_NEW")} />);

    expect(container.innerHTML).toBe("<span>alpha</span>");
});

test("style LEAD renders one span with the lead class and the hook class, SMALL one with the small class", () => {
    expect(render(<Text node={node(["alpha"], "LEAD")} />).container.innerHTML).toBe('<span class="lead react4j-text-lead">alpha</span>');
    expect(render(<Text node={node(["beta"], "SMALL")} />).container.innerHTML).toBe('<span class="small">beta</span>');
});

test("style MUTED renders exactly one span with class text-body-secondary containing the texts", () => {
    const { container } = render(<Text node={node(["alpha", "beta"], "MUTED")} />);

    expect(container.childNodes).toHaveLength(1);
    const span = container.firstChild as HTMLElement;
    expect(span.tagName).toBe("SPAN");
    expect(span.className).toBe("text-body-secondary");
    expect(span.textContent).toBe("alphabeta");
});
