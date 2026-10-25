// Renderer.tsx transitively imports Button.tsx -> Handler.ts -> the real Backend.ts, which imports real axios.
// Mock axios via an explicit factory (see Renderer.locationAttribute.test.tsx).
jest.mock("axios", () => ({
    __esModule: true,
    default: {
        post: jest.fn(),
        get: jest.fn()
    }
}));

import React from "react";
import { render } from "@testing-library/react";
import { Renderer, Node } from "../renderer/Renderer";
import golden from "./renderer-field-parity-cases.json";
import { checkCase, Output, ParityCase, reconcile } from "./rendererFieldParityChecks";

/**
 * Renderer field-parity guard, React half (plan-320 S28b, kanban fb604efe).
 *
 * The Java half (react4j-core RendererFieldParityGuardTest) proves each case on the real static HTML renderer and wrote
 * the real GET /ui response of every case, with and without the field, to renderer-field-parity-cases.json. This test
 * renders the same JSON through the real Renderer and requires the same evidence: present with the field, absent without.
 *
 * WHEN A CASE FAILS: the React component does not honour the field the static renderer honours. Fix the component, or,
 * if the divergence is to be tracked rather than fixed now, add the case key to KNOWN_DIVERGENCES below with a reason
 * naming a kanban card. A map entry whose case passes again fails the test (stale): delete it.
 */

/** Case key -> why React diverges from the static renderer, naming the tracking card. */
const KNOWN_DIVERGENCES: Record<string, string> = {
};

const cases: ParityCase[] = (golden as { cases: ParityCase[] }).cases;

/** Renders the subtrees that hold a case's node (navigation and body of the response's root) through the real Renderer. */
function renderVariant(response: any): Output {
    const invalidNodes: string[] = [];
    const originalLog = console.log;
    console.log = (...args: any[]) => {
        if (typeof args[0] === "string" && args[0].startsWith("Invalid node")) {
            invalidNodes.push(args[0]);
        }
    };
    try {
        const root = response.root;
        const { container, unmount } = render(
            <>
                {Renderer.render(root.navigation as Node)}
                {Renderer.render(root.body as Node)}
            </>
        );
        // detach a snapshot so the evidence outlives the unmount
        const snapshot = document.createElement("div");
        snapshot.innerHTML = container.innerHTML;
        unmount();
        return { container: snapshot, invalidNodes };
    } finally {
        console.log = originalLog;
    }
}

const failures: Record<string, string | null> = {};

beforeAll(() => {
    for (const parityCase of cases) {
        try {
            failures[parityCase.key] = checkCase(parityCase, renderVariant(parityCase.with), renderVariant(parityCase.without));
        } catch (error) {
            failures[parityCase.key] = `rendering threw: ${error}`;
        }
    }
});

test("the golden is non-empty and every case was evaluated (denominator)", () => {
    expect(cases.length).toBeGreaterThan(0);
    expect(Object.keys(failures).length).toBe(cases.length);
    console.info(`renderer field parity: evaluated ${Object.keys(failures).length} of ${cases.length} golden cases`);
});

test("the golden's case keys are unique", () => {
    expect(new Set(cases.map(c => c.key)).size).toBe(cases.length);
});

describe("each golden case renders its field evidence with the field and not without", () => {
    test.each(cases.map(c => c.key))("%s", key => {
        const problems = reconcile(failures, KNOWN_DIVERGENCES).filter(p => p.kind === "case" && p.key === key);
        expect(problems.map(p => p.message)).toEqual([]);
    });
});

test("the known-divergence map names only golden cases and gives each a reason naming a card", () => {
    const problems = reconcile(failures, KNOWN_DIVERGENCES).filter(p => p.kind === "map");
    expect(problems.map(p => `${p.key}: ${p.message}`)).toEqual([]);
});
