// plan-372 R4-F, kanban 998bb624: the width of a progress bar is (value - min) / (max - min), not value / (max - min).
import React from "react";
import { render, cleanup } from "@testing-library/react";
import { ProgressBar, ProgressBarNode } from "./ProgressBar";

afterEach(cleanup);

function bar(min: number, max: number, value: number): HTMLElement {
    const node = { target: [], type: ProgressBar.TYPE, text: { DEFAULT: "" }, min, max, value } as unknown as ProgressBarNode;
    const container = render(<ProgressBar node={node} />).container;
    return container.querySelector("[role=progressbar]") as HTMLElement;
}

describe("progress bar width", () => {
    test("min=10 max=20 value=15 is 50% wide", () => {
        expect(bar(10, 20, 15).style.width).toBe("50%");
    });

    test("a minimum of zero keeps the old width (value / max)", () => {
        expect(bar(0, 100, 30).style.width).toBe("30%");
        expect(bar(0, 1, 0.25).style.width).toBe("25%");
    });

    test("the value sitting on the minimum is 0% and on the maximum 100%", () => {
        expect(bar(10, 20, 10).style.width).toBe("0%");
        expect(bar(10, 20, 20).style.width).toBe("100%");
    });
});

describe("progress bar aria values", () => {
    test("valuemin, valuenow and valuemax are the raw numbers of the node", () => {
        const element = bar(10, 20, 15);
        expect(element.getAttribute("aria-valuemin")).toBe("10");
        expect(element.getAttribute("aria-valuenow")).toBe("15");
        expect(element.getAttribute("aria-valuemax")).toBe("20");
    });
});
