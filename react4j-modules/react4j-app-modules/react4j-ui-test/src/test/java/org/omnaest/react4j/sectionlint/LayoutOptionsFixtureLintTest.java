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
 * Plan-410 L1: the layout options fixture (cards, a wrapping stack and grid rows standing directly in the page) is clean for the section structure lint.
 */
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.LAYOUT_OPTIONS_PROFILE})
public class LayoutOptionsFixtureLintTest extends SectionFixtureLintChecks
{
    @Override
    protected String denominatorNodeType()
    {
        return "CARD";
    }

    @Override
    protected List<SectionStructureFinding> expectedFindings()
    {
        return List.of();
    }
}
