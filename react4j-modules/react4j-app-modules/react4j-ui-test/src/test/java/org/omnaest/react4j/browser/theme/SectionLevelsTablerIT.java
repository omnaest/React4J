package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K10b: the nested levels ({@link SectionLevelsChecks}) under the TABLER preset in light mode. Writes {@code docs/sections/levels-tabler-light-1280.png} and {@code -400.png}.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.LEVELS_PROFILE, TablerThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class SectionLevelsTablerIT extends SectionLevelsChecks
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
    protected String screenshotStem()
    {
        return "levels-tabler-light";
    }

    @Override
    protected boolean strictLevelTwoOverLevelThree()
    {
        return true;
    }
}
