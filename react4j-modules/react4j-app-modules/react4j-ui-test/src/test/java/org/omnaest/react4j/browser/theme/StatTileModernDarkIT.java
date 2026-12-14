package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K1: the stat tile ({@link StatTileChecks}) under the react4j-modern.css sheet, served mode dark.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.TONES_PROFILE, DarkThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class StatTileModernDarkIT extends StatTileChecks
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
}