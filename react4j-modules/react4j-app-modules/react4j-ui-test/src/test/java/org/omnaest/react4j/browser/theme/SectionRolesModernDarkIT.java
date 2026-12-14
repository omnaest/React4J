package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K10c: the roles ({@link SectionRolesChecks}) under the MODERN preset in dark mode. Writes {@code docs/sections/roles-modern-dark-1280.png} and {@code -400.png}.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.ROLES_PROFILE, DarkThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class SectionRolesModernDarkIT extends SectionRolesChecks
{
    @Override
    protected String expectedThemeSheet()
    {
        return "react4j-modern.css";
    }

    @Override
    protected String expectedColorMode()
    {
        return "dark";
    }

    @Override
    protected String screenshotStem()
    {
        return "roles-modern-dark";
    }
}
