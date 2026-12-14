import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../Renderer";
import { STAT_TILE_TONES, toneClassOf } from "./StatTile";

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

// The real Renderer is used (no mock of it): the dispatch is part of what is pinned.
function html(node: Record<string, unknown>): string
{
    const container = render(<>{Renderer.render({ target: [], type: "STATTILE", ...node } as unknown as Node)}</>).container;
    return container.innerHTML.replace(/ data-location="[^"]*"/g, "");
}

const TOP = '<div class="react4j-stat-tile-top d-flex justify-content-between align-items-start gap-2">';

test("a full tile renders the contracted markup, the label above the value and the toned caption and icon", () => {
    expect(
        html({
            label: { DEFAULT: "Online" },
            value: { DEFAULT: "8" },
            caption: { DEFAULT: "+1 since yesterday" },
            icon: "arrow-up",
            tone: "SUCCESS"
        })
    ).toBe(
        '<div class="react4j-stat-tile card h-100"><div class="card-body p-3 vstack gap-1">' +
            TOP +
            '<p class="react4j-stat-tile-label text-body-secondary small m-0">Online</p>' +
            '<i class="fas fa-arrow-up text-success-emphasis" aria-hidden="true"></i></div>' +
            '<p class="react4j-stat-tile-value fs-3 fw-semibold lh-sm m-0">8</p>' +
            '<p class="react4j-stat-tile-caption small m-0 text-success-emphasis">+1 since yesterday</p></div></div>'
    );
});

test("a value-only tile renders only the value, an icon-only tile only the top row", () => {
    expect(html({ value: { DEFAULT: "99.8 %" } })).toBe(
        '<div class="react4j-stat-tile card h-100"><div class="card-body p-3 vstack gap-1">' +
            '<p class="react4j-stat-tile-value fs-3 fw-semibold lh-sm m-0">99.8 %</p></div></div>'
    );
    expect(html({ icon: "exclamation-triangle" })).toBe(
        '<div class="react4j-stat-tile card h-100"><div class="card-body p-3 vstack gap-1">' +
            TOP +
            '<i class="fas fa-exclamation-triangle text-body-secondary" aria-hidden="true"></i></div></div></div>'
    );
});

test("an empty tile renders the surface with no element in it", () => {
    expect(html({})).toBe('<div class="react4j-stat-tile card h-100"><div class="card-body p-3 vstack gap-1"></div></div>');
});

test("the tone mapping is total: every member, an absent tone and an unknown name each give a colour class", () => {
    const expected: { [tone: string]: string } = {
        NEUTRAL: "text-body-secondary",
        SUCCESS: "text-success-emphasis",
        WARNING: "text-warning-emphasis",
        DANGER: "text-danger-emphasis",
        INFO: "text-info-emphasis"
    };
    expect(STAT_TILE_TONES.slice().sort()).toEqual(Object.keys(expected).sort());
    STAT_TILE_TONES.forEach(tone => expect(toneClassOf(tone)).toBe(expected[tone]));
    expect(toneClassOf(undefined)).toBe("text-body-secondary");
    expect(toneClassOf(null)).toBe("text-body-secondary");
    expect(toneClassOf("SOMETHING_NEW")).toBe("text-body-secondary");
});

test("every tone reaches the caption and the icon and nothing else", () => {
    STAT_TILE_TONES.forEach(tone => {
        const out = html({ label: { DEFAULT: "l" }, value: { DEFAULT: "v" }, caption: { DEFAULT: "c" }, icon: "check", tone });
        const cls = toneClassOf(tone);
        expect(out).toContain('small m-0 ' + cls + '">c</p>');
        expect(out).toContain('fa-check ' + cls + '"');
        // the label and the value never carry the tone: the neutral label class is the only colour class on them
        expect(out).toContain('react4j-stat-tile-label text-body-secondary small m-0');
        expect(out).toContain('react4j-stat-tile-value fs-3 fw-semibold lh-sm m-0">v');
    });
});

test("texts are text, not markup", () => {
    expect(html({ value: { DEFAULT: "<b>x</b>" } })).toContain("&lt;b&gt;x&lt;/b&gt;");
});
