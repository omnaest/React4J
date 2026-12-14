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
 * Plan-372 K2: the table fixture (a level 1 Pumps section with a table of row actions, holding a level 2 panel and a level 3 group, each with a table) is clean for the
 * section structure lint.
 */
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.TABLE_PROFILE})
public class TableFixtureLintTest extends SectionFixtureLintChecks
{
    @Override
    protected List<SectionStructureFinding> expectedFindings()
    {
        return List.of();
    }
}
