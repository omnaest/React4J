package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.PageWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 B1: the {@link PageWalkingSkeletonUI} screen under the MODERN preset in DARK mode ({@link DarkThemeTestConfiguration}). Writes
 * {@code docs/theme-screenshots/page/page-modern-dark-desktop.png}.
 *
 * @see PageWalkingSkeletonChecks
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({PageWalkingSkeletonUI.PROFILE, DarkThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class PageWalkingSkeletonModernDarkIT extends PageWalkingSkeletonChecks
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
    protected String desktopScreenshotName()
    {
        return "page-modern-dark-desktop.png";
    }
}
