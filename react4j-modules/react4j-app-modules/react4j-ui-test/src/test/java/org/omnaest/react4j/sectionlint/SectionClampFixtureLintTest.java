package org.omnaest.react4j.sectionlint;

import java.util.List;

import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.omnaest.react4j.component.section.lint.SectionLintRule;
import org.omnaest.react4j.component.section.lint.SectionStructureFinding;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;
/**
 * Plan-372 K10d, AC4: the clamp fixture nests sections five deep on purpose, so it reports DEEPER_THAN_LEVEL_3 at depth 4 and at depth 5 and nothing else.
 * Each level holds a paragraph (0), a table (1) and the next section (2).
 */
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.CLAMP_PROFILE})
public class SectionClampFixtureLintTest extends SectionFixtureLintChecks
{
    @Override
    protected List<SectionStructureFinding> expectedFindings()
    {
        String depthFour = "/content/0/content/2/content/2/content/2";
        String depthFive = depthFour + "/content/2";
        return List.of(finding(SectionLintRule.DEEPER_THAN_LEVEL_3, depthFour), finding(SectionLintRule.DEEPER_THAN_LEVEL_3, depthFive));
    }
}