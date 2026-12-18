package org.omnaest.react4j.sectionlint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.section.lint.SectionLintRule;
import org.omnaest.react4j.component.section.lint.SectionStructureFinding;
import org.omnaest.react4j.component.section.lint.SectionStructureLint;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Plan-372 K10d, AC4 (the dogfood check): a Section fixture profile of {@code SectionWalkingSkeletonUI} lints clean through {@link SectionStructureLint}, over
 * the body of the real {@code GET /ui} it serves, unless the fixture was built to exercise a lint case, in which case it reports exactly that case. Each
 * concrete subclass serves one profile (a context of its own, because the default root is created once per context) and states what it expects.
 * <p>
 * No browser: MockMvc over the application's real Spring context. The security filter chain is not part of what is measured, so the concrete classes switch
 * the filters off.
 */
public abstract class SectionFixtureLintChecks
{
    /**
     * The path of the page of every fixture inside the body of {@code GET /ui}: the document root, the homepage body, the one element, which is the page
     */
    protected static final String PAGE_PATH = "$/root/body/elements/0";

    @Autowired
    private MockMvc               mockMvc;

    /**
     * What the fixture is built to report: nothing, for a fixture that follows the structure the lint wants.
     */
    protected abstract List<SectionStructureFinding> expectedFindings();

    @Test
    public void testTheFixtureReportsExactlyTheLintCasesItWasBuiltFor() throws Exception
    {
        String body = this.renderUI();

        assertEquals(this.expectedFindings(), SectionStructureLint.findingsIn(body));
    }

    /**
     * The denominator: the document the helper read really holds sections, so an empty list means "clean", not "nothing was looked at"
     */
    @Test
    public void testTheDocumentTheHelperReadHoldsSections() throws Exception
    {
        String body = this.renderUI();

        assertTrue(body.contains("\"type\":\"" + this.denominatorNodeType() + "\""),
                   "the served fixture holds no " + this.denominatorNodeType() + ", so a clean result would prove nothing");
    }

    /**
     * The node type the denominator test looks for: a section, unless the fixture is built without sections on purpose (it then names the node it is about)
     */
    protected String denominatorNodeType()
    {
        return "SECTION";
    }

    protected static SectionStructureFinding finding(SectionLintRule rule, String pathBelowThePage)
    {
        return SectionStructureFinding.of(rule, PAGE_PATH + pathBelowThePage);
    }

    private String renderUI() throws Exception
    {
        return this.mockMvc.perform(get("/ui"))
                           .andExpect(status().isOk())
                           .andReturn()
                           .getResponse()
                           .getContentAsString();
    }
}
