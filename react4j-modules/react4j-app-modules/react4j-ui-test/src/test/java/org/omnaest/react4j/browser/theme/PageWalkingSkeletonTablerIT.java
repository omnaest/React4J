package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.PageWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 B1: the {@link PageWalkingSkeletonUI} screen under the TABLER preset ({@link TablerThemeTestConfiguration}) in light mode. Writes
 * {@code docs/theme-screenshots/page/page-tabler-light-desktop.png}.
 *
 * @see PageWalkingSkeletonChecks
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({PageWalkingSkeletonUI.PROFILE, TablerThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class PageWalkingSkeletonTablerIT extends PageWalkingSkeletonChecks
{
    @Override
    protected String expectedThemeSheet()
    {
        return "react4j-tabler.css";
    }

    @Override
    protected String expectedColorMode()
    {
        return "light";
    }

    @Override
    protected String desktopScreenshotName()
    {
        return "page-tabler-light-desktop.png";
    }
}
