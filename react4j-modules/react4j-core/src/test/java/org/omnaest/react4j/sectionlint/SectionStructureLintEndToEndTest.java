package org.omnaest.react4j.sectionlint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.component.section.lint.SectionLintRule;
import org.omnaest.react4j.component.section.lint.SectionStructureFinding;
import org.omnaest.react4j.component.section.lint.SectionStructureLint;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.service.ReactUIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Plan-372 K10d, AC3: the test helper over the REAL {@code GET /ui} body (MockMvc over the real Spring service graph, as {@code PageEventSeamEndToEndTest}
 * does). A seeded bad screen yields the three findings at the paths of their nodes, a clean screen none.
 * <p>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan (it scans {@code org.omnaest.react4j.service} and
 * {@code .component}): a nested {@code @SpringBootApplication} beneath those would be registered into every test context of this module.
 */
@SpringBootTest(classes = SectionStructureLintEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class SectionStructureLintEndToEndTest
{
    @Autowired
    private MockMvc        mockMvc;

    @Autowired
    private ReactUIService reactUIService;

    @SpringBootApplication
    @EnableReactUI
    public static class TestApplication
    {
    }

    @Test
    public void testTheHelperFindsTheThreeRulesOnASeededBadScreenAtTheirNodePaths() throws Exception
    {
        List<SectionStructureFinding> findings = SectionStructureLint.findingsIn(this.renderUI(SectionLintTrees.BAD_TREE));

        assertEquals(List.of(SectionStructureFinding.of(SectionLintRule.SUMMARY_NOT_FIRST, "$/root/body/elements/0/content/1"),
                             SectionStructureFinding.of(SectionLintRule.CARD_IN_SECTION, "$/root/body/elements/0/content/2/content/0"),
                             SectionStructureFinding.of(SectionLintRule.DEEPER_THAN_LEVEL_3, "$/root/body/elements/0/content/3/content/0/content/0/content/0")),
                     findings);
    }

    @Test
    public void testTheHelperFindsNothingOnACleanScreen() throws Exception
    {
        assertEquals(List.of(), SectionStructureLint.findingsIn(this.renderUI(SectionLintTrees.CLEAN_TREE)));
    }

    private String renderUI(UIComponentFactoryFunction root) throws Exception
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(root));
        return this.mockMvc.perform(get("/ui"))
                           .andExpect(status().isOk())
                           .andReturn()
                           .getResponse()
                           .getContentAsString();
    }
}
