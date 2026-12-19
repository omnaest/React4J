import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";

// Explicit factory mock, same reason as in Cell.test.tsx (axios ESM build is not transformable).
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

function text(value: string): Record<string, unknown>
{
    return { target: [], type: "TEXT", texts: [{ DEFAULT: value }] };
}

function cell(value: string, identity?: string): Record<string, unknown>
{
    return { target: [], type: "CELL", colspan: 6, content: text(value), ...(identity ? { identity: identity } : {}) };
}

// The real Renderer is used (no mock of it): the dispatch, the keys and the DOM reconciliation are what is pinned.
function row(cells: Record<string, unknown>[]): JSX.Element
{
    return <>{Renderer.render({ target: [], type: "ROW", cells: cells } as unknown as Node)}</>;
}

function markup(container: HTMLElement): string
{
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

// AC1.1, the default: captured from the Row.tsx of HEAD cda5f59 BEFORE the change (cells without keys).
test("a row of cells without identity renders exactly the markup it always did", () => {
    const { container } = render(row([cell("A"), cell("B")]));
    expect(markup(container)).toBe(
        '<div class="row"><div class="column col-md-6"><span>A</span></div><div class="column col-md-6"><span>B</span></div></div>'
    );
});

test("the identity of a cell is not written into the markup", () => {
    const { container } = render(row([cell("A", "a"), cell("B", "b")]));
    expect(markup(container)).toBe(
        '<div class="row"><div class="column col-md-6"><span>A</span></div><div class="column col-md-6"><span>B</span></div></div>'
    );
});

// AC1.1, the control: without identities the cells are matched by position, so removing the first cell hands the first DOM node to the remaining content and
// destroys the DOM node the second cell had. This is the defect, and the reason the identified case below is meaningful.
test("without identity, removing the first cell replaces the DOM node of the cell that stays (the defect)", () => {
    const view = render(row([cell("A"), cell("B")]));
    const keptBefore = view.container.querySelectorAll("span")[1];
    (keptBefore as unknown as { marker: string }).marker = "stateful";

    view.rerender(row([cell("B")]));

    const keptAfter = view.container.querySelector("span") as HTMLElement;
    expect(keptAfter.textContent).toBe("B");
    expect(keptAfter).not.toBe(keptBefore);
    expect((keptAfter as unknown as { marker?: string }).marker).toBeUndefined();
});

test("with identities, removing the first cell keeps the very DOM node of the cell that stays, and its state", () => {
    const view = render(row([cell("A", "a"), cell("B", "b")]));
    const keptBefore = view.container.querySelectorAll("span")[1] as HTMLElement;
    (keptBefore as unknown as { marker: string }).marker = "stateful";
    keptBefore.scrollTop = 1500;

    view.rerender(row([cell("B", "b")]));

    const keptAfter = view.container.querySelector("span") as HTMLElement;
    expect(keptAfter.textContent).toBe("B");
    expect(keptAfter).toBe(keptBefore);
    expect((keptAfter as unknown as { marker?: string }).marker).toBe("stateful");
    expect(keptAfter.scrollTop).toBe(1500);
    expect(view.container.querySelectorAll(".column").length).toBe(1);
});

test("with identities, re-adding the first cell and reordering both keep the DOM node of the cell that stays", () => {
    const view = render(row([cell("B", "b")]));
    const keptBefore = view.container.querySelector("span") as HTMLElement;

    view.rerender(row([cell("A", "a"), cell("B", "b")]));
    expect(view.container.querySelectorAll("span")[1]).toBe(keptBefore);

    view.rerender(row([cell("B", "b"), cell("A", "a")]));
    expect(view.container.querySelectorAll("span")[0]).toBe(keptBefore);
    expect(view.container.querySelectorAll("span")[1].textContent).toBe("A");
});

test("an identity that looks like an index does not collide with a position", () => {
    const view = render(row([cell("A", "1"), cell("B")]));
    const unidentified = view.container.querySelectorAll("span")[1];
    view.rerender(row([cell("A", "1"), cell("B")]));
    expect(view.container.querySelectorAll("span")[1]).toBe(unidentified);
    expect(markup(view.container)).toContain("<span>A</span>");
    expect(markup(view.container)).toContain("<span>B</span>");
});
