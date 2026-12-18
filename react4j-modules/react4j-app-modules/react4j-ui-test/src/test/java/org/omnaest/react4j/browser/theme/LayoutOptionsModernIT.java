package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-410 L1: the wrapping stack and the cell baseline alignment ({@link LayoutOptionsChecks}) under the react4j-modern.css sheet, served mode light.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.LAYOUT_OPTIONS_PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class LayoutOptionsModernIT extends LayoutOptionsChecks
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
    protected String screenshotStem()
    {
        return "layout-modern-light";
    }
}
