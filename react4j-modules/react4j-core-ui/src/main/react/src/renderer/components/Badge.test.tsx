// plan-372 R4-F, kanban 2340d202: a Badge pairs its background with the text colour that reads on it (Bootstrap 5.3's subtle pairing). Bare bg-* left
// the text white on every style, which is unreadable on LIGHT (and weak on WARNING and INFO), and the solid text-bg-* helper is white on Tabler's green,
// yellow and cyan. The contrast itself is measured in a real browser (BadgeContrastChecks in react4j-ui-test); this pins the markup contract that
// measurement relies on, and BadgeStaticRenderTest in react4j-core pins the same classes for the static render.
import React from "react";
import { render, cleanup } from "@testing-library/react";
import { Badge, BadgeNode } from "./Badge";

afterEach(cleanup);

const STYLES = ["primary", "secondary", "success", "danger", "warning", "info", "light", "dark"];

function badge(style: string): HTMLElement {
    const node = { target: [], type: Badge.TYPE, text: { DEFAULT: "New" }, style } as unknown as BadgeNode;
    return render(<Badge node={node} />).container.querySelector(".badge") as HTMLElement;
}

describe.each(STYLES)("a %s badge", (style) => {
    test("carries the subtle background, emphasis text and subtle border of its style and no solid bg class", () => {
        const element = badge(style);
        const expected = style === "dark" ? ["badge", "text-bg-dark"] : ["badge", "bg-" + style + "-subtle", "border", "border-" + style + "-subtle", "text-" + style + "-emphasis"];
        expect(Array.from(element.classList).sort()).toEqual(expected.sort());
        expect(element.classList.contains("bg-" + style)).toBe(false);
        expect(element.textContent).toBe("New");
    });
});
