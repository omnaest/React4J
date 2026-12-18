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
 * Plan-410 L2: the menu and heading fixture (dropdowns and cards standing directly in the page) is clean for the section structure lint.
 */
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.MENU_HEADING_PROFILE})
public class MenuAndHeadingFixtureLintTest extends SectionFixtureLintChecks
{
    @Override
    protected String denominatorNodeType()
    {
        return "DROPDOWN";
    }

    @Override
    protected List<SectionStructureFinding> expectedFindings()
    {
        return List.of();
    }
}
