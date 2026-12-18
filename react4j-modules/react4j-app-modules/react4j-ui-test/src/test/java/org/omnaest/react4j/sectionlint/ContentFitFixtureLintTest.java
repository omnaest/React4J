package org.omnaest.react4j.sectionlint;

import java.util.List;

import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.omnaest.react4j.component.section.lint.SectionStructureFinding;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K9 fix round 3: the content-fit fixture (a summary of three tiles first, a level 1 section holding description lists at levels 1 to 3 and a section with a
 * stacked table) is clean for the section structure lint.
 */
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.CONTENT_FIT_PROFILE})
public class ContentFitFixtureLintTest extends SectionFixtureLintChecks
{
    @Override
    protected List<SectionStructureFinding> expectedFindings()
    {
        return List.of();
    }
}
