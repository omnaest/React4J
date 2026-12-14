jest.mock("axios", () => ({
    __esModule: true,
    default: {
        post: jest.fn(),
        get: jest.fn()
    }
}));

import React from "react";
import { render, fireEvent, screen, act } from "@testing-library/react";
import { HomePage, HomePageNode } from "./HomePage";
import { BusyIndicator } from "./BusyIndicator";
import { DiagramViewer, DiagramViewerNode } from "./DiagramViewer";
import { Text } from "./Text";

/**
 * plan-372 A2, criterion 2a: with no translation (and with no label on the node at all) the framework's own strings render
 * exactly as they did before they became framework labels. These expectations were captured BEFORE the labels existed, from
 * the unchanged components; they hold the COMPLETE markup of the root frame, the busy indicator and the DiagramViewer, so a
 * label that changed anything but its text, or a fallback that drifted from today's English, fails here.
 */

const SVG = "<svg viewBox=\"0 0 100 100\"><circle cx=\"50\" cy=\"50\" r=\"10\"></circle></svg>";

function homePageNode(): HomePageNode {
    return {
        target: [],
        type: HomePage.TYPE,
        navigation: { target: [], type: Text.TYPE, texts: [{ DEFAULT: "nav" }] },
        body: { target: [], type: Text.TYPE, texts: [{ DEFAULT: "body" }] }
    } as unknown as HomePageNode;
}

function diagramNode(interactive: boolean): DiagramViewerNode {
    return { target: [], type: DiagramViewer.TYPE, svg: SVG, maxHeight: "400px", width: "100%", interactive };
}

export const COLLAPSED_FRAME =
    "<div class=\"body-with-menu-icon\"><a href=\"#react4j-main-content\" class=\"visually-hidden-focusable\">Skip to main content</a>" +
    "<div class=\"navbar-menu-icon-container\"><div class=\"navbar navbar-light bg-white\"><button class=\"navbar-toggler\" type=\"button\" aria-expanded=\"false\" aria-label=\"Toggle navigation\">" +
    "<span class=\"navbar-toggler-icon\"></span></button></div></div>" +
    "<main id=\"react4j-main-content\" tabindex=\"-1\" class=\"body-full\"><span data-location=\"\">body</span></main></div>";

export const EXPANDED_FRAME =
    "<div class=\"body-with-navbar\"><a href=\"#react4j-main-content\" class=\"visually-hidden-focusable\">Skip to main content</a>" +
    "<div class=\"body-top\"><div class=\"navbar navbar-light bg-white\"><button class=\"navbar-toggler\" type=\"button\" aria-controls=\"navbarContent\" aria-expanded=\"true\" aria-label=\"Toggle navigation\">" +
    "<span class=\"navbar-toggler-icon\"></span></button></div><span data-location=\"\">nav</span></div>" +
    "<main id=\"react4j-main-content\" tabindex=\"-1\" class=\"body-bottom\"><span data-location=\"\">body</span></main></div>";

export const BUSY =
    "<div class=\"react4j-busy-indicator\" role=\"status\" aria-live=\"polite\" data-testid=\"react4j-busy-indicator\">" +
    "<div class=\"react4j-busy-indicator-bar\"></div><span class=\"visually-hidden\">Working</span></div>";

export const INTERACTIVE_DIAGRAM =
    "<div class=\"diagram-viewer\" style=\"width: 100%; max-height: 400px;\"><div class=\"diagram-viewer-controls\" role=\"group\" aria-label=\"Diagram zoom controls\">" +
    "<select class=\"form-select form-select-sm\" aria-label=\"Zoom ratio\"><option value=\"0.5\">50%</option><option value=\"whole\">Whole diagram</option>" +
    "<option value=\"1\">Fit (100%)</option><option value=\"1.5\">150%</option><option value=\"2\">200%</option><option value=\"4\">400%</option></select>" +
    "<button type=\"button\" aria-label=\"Zoom in\">+</button><button type=\"button\" aria-label=\"Zoom out\">-</button><button type=\"button\" aria-label=\"Reset zoom\">Reset</button></div>" +
    "<div class=\"diagram-viewer-viewport\"><div class=\"diagram-viewer-svg-host diagram-viewer-svg-host--cover\" tabindex=\"0\" role=\"region\" aria-label=\"Scrollable diagram\">" +
    "<div class=\"diagram-viewer-canvas\" style=\"--diagram-viewer-aspect: 100 / 100;\"><svg viewBox=\"0 0 100 100\" preserveAspectRatio=\"xMidYMid meet\"><circle cx=\"50\" cy=\"50\" r=\"10\"></circle></svg></div></div></div></div>";

export const STATIC_DIAGRAM =
    "<div class=\"diagram-viewer\" style=\"width: 100%; max-height: 400px;\"><div class=\"diagram-viewer-viewport\"><div class=\"diagram-viewer-svg-host\">" +
    "<div class=\"diagram-viewer-canvas\" style=\"--diagram-viewer-aspect: 100 / 100;\"><svg viewBox=\"0 0 100 100\" preserveAspectRatio=\"xMidYMid meet\"><circle cx=\"50\" cy=\"50\" r=\"10\"></circle></svg></div></div></div></div>";

describe("english default markup, pinned before the framework labels", () => {
    test("root frame, collapsed", () => {
        const { container } = render(<HomePage node={homePageNode()} />);

        expect(container.innerHTML).toBe(COLLAPSED_FRAME);
    });

    test("root frame, expanded", () => {
        const { container } = render(<HomePage node={homePageNode()} />);
        fireEvent.click(screen.getByRole("button", { name: "Toggle navigation" }));

        expect(container.innerHTML).toBe(EXPANDED_FRAME);
    });

    test("busy indicator", () => {
        jest.useFakeTimers();
        try {
            const { container } = render(<BusyIndicator inFlightCount={1} appearAfterMillis={0} />);
            act(() => {
                jest.advanceTimersByTime(10);
            });

            expect(container.innerHTML).toBe(BUSY);
        } finally {
            jest.runOnlyPendingTimers();
            jest.useRealTimers();
        }
    });

    test("interactive diagram viewer", () => {
        const { container } = render(<DiagramViewer node={diagramNode(true)} />);

        expect(container.innerHTML).toBe(INTERACTIVE_DIAGRAM);
    });

    test("non-interactive diagram viewer", () => {
        const { container } = render(<DiagramViewer node={diagramNode(false)} />);

        expect(container.innerHTML).toBe(STATIC_DIAGRAM);
    });
});

// ---- plan-372 A2, criterion AC2: the labels the node carries are what is rendered --------------------------------------

const GERMAN: { [english: string]: [string, string] } = {
    skipLink: ["Skip to main content", "Zum Hauptinhalt springen"],
    toggleNavigation: ["Toggle navigation", "Navigation umschalten"],
    busy: ["Working", "Arbeitet"],
    diagramZoomControls: ["Diagram zoom controls", "Diagramm-Zoomsteuerung"],
    diagramZoomRatio: ["Zoom ratio", "Zoomstufe"],
    diagramZoomIn: ["Zoom in", "Vergroessern"],
    diagramZoomOut: ["Zoom out", "Verkleinern"],
    diagramResetZoom: ["Reset zoom", "Zoom zuruecksetzen"],
    diagramReset: ["Reset", "Zuruecksetzen"],
    diagramScrollable: ["Scrollable diagram", "Scrollbares Diagramm"],
    diagramWhole: ["Whole diagram", "Ganzes Diagramm"],
    diagramFit: ["Fit (100%)", "Einpassen (100%)"],
    diagramCustom: ["Custom", "Benutzerdefiniert"]
};

function germanLabels(keys: string[]): { [key: string]: { DEFAULT: string } } {
    const labels: { [key: string]: { DEFAULT: string } } = {};
    keys.forEach((key) => { labels[key] = { DEFAULT: GERMAN[key][1] }; });
    return labels;
}

function translate(markup: string, keys: string[]): string {
    // quoted occurrences only, so that an English word inside another attribute value is never touched
    return keys.reduce((html, key) => html.split(">" + GERMAN[key][0] + "<").join(">" + GERMAN[key][1] + "<")
                                          .split("\"" + GERMAN[key][0] + "\"").join("\"" + GERMAN[key][1] + "\""), markup);
}

describe("framework labels carried by the node", () => {
    test("root frame: the skip link text and the toggle aria-label are the node's labels, and nothing else changes", () => {
        const keys = ["skipLink", "toggleNavigation"];
        const node = { ...homePageNode(), labels: germanLabels(keys) } as HomePageNode;
        const { container } = render(<HomePage node={node} />);

        expect(container.innerHTML).toBe(translate(COLLAPSED_FRAME, keys));
        expect(screen.getByRole("button", { name: "Navigation umschalten" })).toBeTruthy();
        expect(screen.getByText("Zum Hauptinhalt springen")).toBeTruthy();
    });

    test("root frame, expanded: the translated toggle is still the one that collapses it", () => {
        const keys = ["skipLink", "toggleNavigation"];
        const node = { ...homePageNode(), labels: germanLabels(keys) } as HomePageNode;
        const { container } = render(<HomePage node={node} />);
        fireEvent.click(screen.getByRole("button", { name: "Navigation umschalten" }));

        expect(container.innerHTML).toBe(translate(EXPANDED_FRAME, keys));
    });

    test("root frame: a label that is missing or empty falls back to today's English, per label", () => {
        const node = { ...homePageNode(), labels: { skipLink: { DEFAULT: "" }, busy: { DEFAULT: "Arbeitet" } } } as unknown as HomePageNode;
        const { container } = render(<HomePage node={node} />);

        expect(container.innerHTML).toBe(COLLAPSED_FRAME);
    });

    test("busy indicator: the label prop is the announced text, and none means 'Working'", () => {
        jest.useFakeTimers();
        try {
            const { container } = render(<BusyIndicator inFlightCount={1} appearAfterMillis={0} label="Arbeitet" />);
            act(() => {
                jest.advanceTimersByTime(10);
            });

            expect(container.innerHTML).toBe(translate(BUSY, ["busy"]));
        } finally {
            jest.runOnlyPendingTimers();
            jest.useRealTimers();
        }
    });

    test("interactive diagram viewer: every control name and the two worded ratio options are the node's labels", () => {
        const keys = Object.keys(GERMAN).filter((key) => key.startsWith("diagram") && key !== "diagramCustom");
        const node = { ...diagramNode(true), labels: germanLabels(keys) };
        const { container } = render(<DiagramViewer node={node} />);

        expect(container.innerHTML).toBe(translate(INTERACTIVE_DIAGRAM, keys));
    });

    test("interactive diagram viewer: the Custom option shows the node's label once a zoom matches no fixed ratio", () => {
        const node = { ...diagramNode(true), labels: germanLabels(["diagramCustom", "diagramZoomIn"]) };
        render(<DiagramViewer node={node} />);

        fireEvent.click(screen.getByRole("button", { name: "Vergroessern" }));

        expect(screen.getByRole("option", { name: "Benutzerdefiniert" })).toBeTruthy();
        expect(screen.queryByRole("option", { name: "Custom" })).toBeNull();
    });

    test("interactive diagram viewer: without labels on the node every name is today's English", () => {
        const { container } = render(<DiagramViewer node={diagramNode(true)} />);

        expect(container.innerHTML).toBe(INTERACTIVE_DIAGRAM);
    });
});