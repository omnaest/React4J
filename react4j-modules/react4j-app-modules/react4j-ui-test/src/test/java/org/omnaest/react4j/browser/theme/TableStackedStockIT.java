package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K3d: the stacked records of a table below its breakpoint ({@link TableStackedChecks}) under stock Bootstrap (the disabled theme), light and, through data-bs-theme, dark.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.TABLE_PROFILE, DisabledThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class TableStackedStockIT extends TableStackedChecks
{
    @Override
    protected String expectedThemeSheet()
    {
        return "bootstrap.min.css";
    }

    @Override
    protected java.util.List<String> extraColorModes()
    {
        return java.util.List.of("dark");
    }
}
