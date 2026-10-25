import { checkCase, ParityCase, Output, reasonProblem, reconcile } from "./rendererFieldParityChecks";

/**
 * AC4(i) of the renderer field-parity guard: the predicate functions can reach every verdict, on synthetic input.
 */

function output(html: string, invalidNodes: string[] = []): Output {
    const container = document.createElement("div");
    container.innerHTML = html;
    return { container, invalidNodes };
}

function selectorCase(selector: string): ParityCase {
    return { key: "XNode#field", classification: "BOTH", selector, text: null, with: {}, without: {} };
}

function textCase(text: string): ParityCase {
    return { key: "XNode#field", classification: "BOTH", selector: null, text, with: {}, without: {} };
}

describe("checkCase", () => {
    test("passes a selector case that matches with the field and not without", () => {
        expect(checkCase(selectorCase("a[title='t']"), output("<a title='t'>x</a>"), output("<a>x</a>"))).toBeNull();
    });

    test("flags a selector case whose selector does not match with the field", () => {
        expect(checkCase(selectorCase("a[title='t']"), output("<a>x</a>"), output("<a>x</a>"))).toContain("NOT rendered with the field");
    });

    test("flags a selector case whose selector matches even without the field", () => {
        expect(checkCase(selectorCase("a"), output("<a>x</a>"), output("<a>x</a>"))).toContain("IS rendered even without the field");
    });

    test("passes a text case whose literal occurs with the field and not without", () => {
        expect(checkCase(textCase("zqtext"), output("<p>zqtext</p>"), output("<p>other</p>"))).toBeNull();
    });

    test("flags a text case whose literal is missing with the field, and one present without it", () => {
        expect(checkCase(textCase("zqtext"), output("<p>other</p>"), output("<p>other</p>"))).toContain("NOT rendered with the field");
        expect(checkCase(textCase("zqtext"), output("<p>zqtext</p>"), output("<p>zqtext</p>"))).toContain("IS rendered even without the field");
    });

    test("flags an invalid node in either variant even when the evidence would otherwise hold", () => {
        const withInvalid = output("<a title='t'>x</a>", ["Invalid node FOO"]);
        expect(checkCase(selectorCase("a[title='t']"), withInvalid, output("<a>x</a>"))).toContain("invalid node WITH");
        expect(checkCase(selectorCase("a[title='t']"), output("<a title='t'>x</a>"), output("<a>x</a>", ["Invalid node FOO"]))).toContain("invalid node WITHOUT");
    });

    test("flags a case that sets both or neither of selector and text", () => {
        const both: ParityCase = { ...selectorCase("a"), text: "x" };
        const neither: ParityCase = { ...selectorCase("a"), selector: null };
        expect(checkCase(both, output("<a>x</a>"), output(""))).toContain("malformed");
        expect(checkCase(neither, output("<a>x</a>"), output(""))).toContain("malformed");
    });
});

describe("reasonProblem", () => {
    test("accepts a reason naming a card id", () => {
        expect(reasonProblem("React ignores the field, see fb604efe")).toBeNull();
    });

    test("rejects a blank reason and one without a card id", () => {
        expect(reasonProblem("   ")).toContain("blank");
        expect(reasonProblem("React ignores the field")).toContain("card id");
    });
});

describe("reconcile", () => {
    const REASON = "known, fb604efe";

    test("reports nothing when passing cases are off the map and failing cases are on it", () => {
        expect(reconcile({ "A#a": null, "B#b": "boom" }, { "B#b": REASON })).toEqual([]);
    });

    test("reports a failing case that is not on the map", () => {
        const problems = reconcile({ "A#a": "boom" }, {});
        expect(problems).toEqual([expect.objectContaining({ kind: "case", key: "A#a" })]);
        expect(problems[0].message).toContain("not a known divergence");
    });

    test("reports a stale map entry whose case now passes", () => {
        const problems = reconcile({ "A#a": null }, { "A#a": REASON });
        expect(problems).toEqual([expect.objectContaining({ kind: "case", key: "A#a" })]);
        expect(problems[0].message).toContain("stale");
    });

    test("reports a map key that is not a golden case", () => {
        const problems = reconcile({ "A#a": null }, { "Z#z": REASON });
        expect(problems).toEqual([expect.objectContaining({ kind: "map", key: "Z#z", message: expect.stringContaining("not a golden case") })]);
    });

    test("reports a blank reason and a reason without a card id", () => {
        const problems = reconcile({ "A#a": "boom", "B#b": "boom" }, { "A#a": "", "B#b": "no card here" });
        expect(problems.map(p => p.key).sort()).toEqual(["A#a", "B#b"]);
        expect(problems.every(p => p.kind === "map")).toBe(true);
    });
});
