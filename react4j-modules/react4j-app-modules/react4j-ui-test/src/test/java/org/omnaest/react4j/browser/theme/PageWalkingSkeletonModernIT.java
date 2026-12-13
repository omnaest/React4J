package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.PageWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 B1: the {@link PageWalkingSkeletonUI} screen under the default MODERN preset in light mode, desktop and phone width. Writes
 * {@code docs/theme-screenshots/page/page-modern-light-desktop.png} and {@code page-modern-light-phone.png}.
 *
 * @see PageWalkingSkeletonChecks
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({PageWalkingSkeletonUI.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class PageWalkingSkeletonModernIT extends PageWalkingSkeletonChecks
{
    @Override
    protected String expectedThemeSheet()
    {
        return "react4j-modern.css";
    }

    @Override
    protected String expectedColorMode()
    {
        return "light";
    }

    @Override
    protected String desktopScreenshotName()
    {
        return "page-modern-light-desktop.png";
    }

    @Override
    protected String phoneScreenshotName()
    {
        return "page-modern-light-phone.png";
    }
}
