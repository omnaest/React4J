package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K3a and K3b: the responsive cells and the description list ({@link ResponsiveLayoutChecks}) under the bootstrap.min.css sheet, served mode , and dark through the attribute data-bs-theme.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.RESPONSIVE_PROFILE, DisabledThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class ResponsiveLayoutStockIT extends ResponsiveLayoutChecks
{
    @Override
    protected String expectedThemeSheet()
    {
        return "bootstrap.min.css";
    }

    @Override
    protected String expectedColorMode()
    {
        return null;
    }

    @Override
    protected String screenshotStem()
    {
        return null;
    }

    @Override
    protected java.util.List<String> extraColorModes()
    {
        return java.util.List.of("dark");
    }
}
