/**
 * Pure check functions of the renderer field-parity guard (plan-320 S28b, kanban fb604efe).
 *
 * They hold no React and no golden: they judge what a render produced (an {@link Output}) against a case of the golden
 * written by react4j-core's RendererFieldParityGuardTest, and reconcile the per-case verdicts with the test's
 * known-divergence map. Kept apart from the test so that RendererFieldParityChecks.test.ts can show, on synthetic input,
 * that every verdict can be reached (the guard can fail).
 */

export interface ParityCase {
    key: string;
    classification: string;
    selector: string | null;
    text: string | null;
    with: any;
    without: any;
}

/** What rendering one variant of a case through the real Renderer produced. */
export interface Output {
    container: Element;
    /** The arguments of every "Invalid node ..." log Renderer wrote while rendering (empty when every node was known). */
    invalidNodes: string[];
}

export interface Problem {
    kind: "case" | "map";
    key: string;
    message: string;
}

/** True when the case's evidence (its selector, or else its text) is visible in the output. */
function evidenceVisible(parityCase: ParityCase, output: Output): boolean {
    if (parityCase.selector !== null) {
        return output.container.querySelector(parityCase.selector) !== null;
    }
    return (output.container.textContent || "").includes(parityCase.text as string);
}

function describeEvidence(parityCase: ParityCase): string {
    return parityCase.selector !== null ? `selector ${parityCase.selector}` : `text "${parityCase.text}"`;
}

/**
 * The failure of one case on the React side, or null when it holds: the evidence is visible with the field, absent
 * without it, and neither render hit Renderer's "Invalid node" branch.
 */
export function checkCase(parityCase: ParityCase, withField: Output, withoutField: Output): string | null {
    const hasSelector = parityCase.selector !== null;
    const hasText = parityCase.text !== null;
    if (hasSelector === hasText) {
        return "malformed case: exactly one of selector / text must be set";
    }
    if (withField.invalidNodes.length > 0) {
        return `Renderer reported an invalid node WITH the field: ${withField.invalidNodes.join("; ")}`;
    }
    if (withoutField.invalidNodes.length > 0) {
        return `Renderer reported an invalid node WITHOUT the field: ${withoutField.invalidNodes.join("; ")}`;
    }
    if (!evidenceVisible(parityCase, withField)) {
        return `${describeEvidence(parityCase)} is NOT rendered with the field; DOM: ${withField.container.innerHTML}`;
    }
    if (evidenceVisible(parityCase, withoutField)) {
        return `${describeEvidence(parityCase)} IS rendered even without the field; DOM: ${withoutField.container.innerHTML}`;
    }
    return null;
}

const CARD_ID = /\b[0-9a-f]{8}\b/;

/** A divergence reason must be non-blank and name a tracking card (8 hex digits). */
export function reasonProblem(reason: string): string | null {
    if (reason === undefined || reason === null || reason.trim() === "") {
        return "reason is blank";
    }
    if (!CARD_ID.test(reason)) {
        return "reason does not name a tracking card id (8 hex digits)";
    }
    return null;
}

/**
 * Reconciles per-case failures (null = the case holds) with the known-divergence map. Reports: a failing case not on the map,
 * a map entry whose case now passes (stale), a map key that is not a golden case, and a blank or card-less reason.
 */
export function reconcile(
    failures: Record<string, string | null>,
    divergences: Record<string, string>
): Problem[] {
    const problems: Problem[] = [];
    for (const key of Object.keys(divergences)) {
        if (!(key in failures)) {
            problems.push({ kind: "map", key, message: "known-divergence key is not a golden case" });
        }
        const badReason = reasonProblem(divergences[key]);
        if (badReason !== null) {
            problems.push({ kind: "map", key, message: `known-divergence ${badReason}` });
        }
    }
    for (const key of Object.keys(failures)) {
        const failure = failures[key];
        const known = key in divergences;
        if (failure !== null && !known) {
            problems.push({ kind: "case", key, message: `fails on the React side and is not a known divergence: ${failure}` });
        }
        if (failure === null && known) {
            problems.push({ kind: "case", key, message: "is on the known-divergence map but now passes (stale: delete the entry)" });
        }
    }
    return problems;
}
