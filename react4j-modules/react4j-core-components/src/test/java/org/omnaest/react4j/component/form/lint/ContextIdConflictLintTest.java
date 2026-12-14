package org.omnaest.react4j.component.form.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * plan-372 e71534a5 (O4), AC4: the helper over hand-written node JSON. The shapes are the ones {@code GET /ui} answers: a node carries
 * {@code uiContextData {contextId, data, internalData}}.
 */
public class ContextIdConflictLintTest
{
    private static String screen(String... uiContextDataNodes)
    {
        StringBuilder children = new StringBuilder();
        for (String uiContextData : uiContextDataNodes)
        {
            children.append(children.length() > 0 ? "," : "")
                    .append("{\"type\":\"FORM\",\"uiContextData\":")
                    .append(uiContextData)
                    .append("}");
        }
        return "{\"root\":{\"body\":{\"elements\":[" + children + "]}}}";
    }

    private static String context(String id, String data)
    {
        return "{\"contextId\":\"" + id + "\",\"data\":" + data + ",\"internalData\":{}}";
    }

    @Test
    public void testASharedIdWithTheSameKeyAndDifferentValuesIsOneFindingNamingIdKeyPathsAndValues()
    {
        List<ContextIdConflict> findings = ContextIdConflictLint.findingsIn(screen(context("cardimpl.formimpl", "{\"name\":\"Alice\"}"),
                                                                                   context("cardimpl.formimpl", "{\"name\":\"Bob\"}")));

        assertEquals(1, findings.size());
        ContextIdConflict finding = findings.get(0);
        assertEquals("cardimpl.formimpl", finding.contextId());
        assertEquals("name", finding.key());
        assertEquals(List.of("$/root/body/elements/0", "$/root/body/elements/1"), finding.nodePaths());
        assertEquals(List.of("\"Alice\"", "\"Bob\""), finding.values());
    }

    @Test
    public void testEqualValuesAreNotAFindingTheAutonomyCoreShape()
    {
        assertEquals(List.of(), ContextIdConflictLint.findingsIn(screen(context("formimpl", "{\"name\":\"same\"}"), context("formimpl", "{\"name\":\"same\"}"),
                                                                        context("formimpl", "{\"name\":\"same\"}"))));
    }

    @Test
    public void testDistinctKeysUnderOneIdAreNotAFindingTheClientMergesThem()
    {
        assertEquals(List.of(), ContextIdConflictLint.findingsIn(screen(context("cardimpl.formimpl", "{\"first\":\"A\"}"), context("cardimpl.formimpl", "{\"second\":\"B\"}"))));
    }

    @Test
    public void testTheSameKeyWithDifferentValuesUnderDifferentIdsIsNotAFinding()
    {
        assertEquals(List.of(), ContextIdConflictLint.findingsIn(screen(context("record-a", "{\"name\":\"Alice\"}"), context("record-b", "{\"name\":\"Bob\"}"))));
    }

    @Test
    public void testOnlyTheConflictingKeyIsReportedAndAThirdNodeAddsItsPath()
    {
        List<ContextIdConflict> findings = ContextIdConflictLint.findingsIn(screen(context("id", "{\"name\":\"A\",\"city\":\"Berlin\"}"),
                                                                                   context("id", "{\"name\":\"B\",\"city\":\"Berlin\"}"), context("id", "{\"name\":\"B\"}")));

        assertEquals(1, findings.size(), "city agrees, name does not: " + findings);
        assertEquals("name", findings.get(0)
                                     .key());
        assertEquals(3, findings.get(0)
                                .nodePaths()
                                .size());
    }

    @Test
    public void testAScreenWithoutAnyContextDataAndNodesWithoutDataAreClean()
    {
        assertEquals(List.of(), ContextIdConflictLint.findingsIn("{\"root\":{\"body\":{\"elements\":[{\"type\":\"TEXT\"},{\"type\":\"FORM\",\"uiContextData\":{\"contextId\":\"x\"}}]}}}"));
    }

    @Test
    public void testMalformedOrBlankJsonIsRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> ContextIdConflictLint.findingsIn((String) null));
        assertThrows(IllegalArgumentException.class, () -> ContextIdConflictLint.findingsIn("  "));
        assertThrows(IllegalArgumentException.class, () -> ContextIdConflictLint.findingsIn("{not json"));
    }
}
