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
 * Plan-372 K10d, AC4: the three-level dashboard of K10b stays within the three levels and reports nothing.
 */
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.LEVELS_PROFILE})
public class SectionLevelsFixtureLintTest extends SectionFixtureLintChecks
{
    @Override
    protected List<SectionStructureFinding> expectedFindings()
    {
        return List.of();
    }
}