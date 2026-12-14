package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K4: the button row and the visibility toggle ({@link FormButtonRowChecks}) under the TABLER preset in dark mode.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.BUTTON_ROW_PROFILE, TablerDarkThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class FormButtonRowTablerDarkIT extends FormButtonRowChecks
{
    @Override
    protected String expectedThemeSheet()
    {
        return "react4j-tabler.css";
    }
}
