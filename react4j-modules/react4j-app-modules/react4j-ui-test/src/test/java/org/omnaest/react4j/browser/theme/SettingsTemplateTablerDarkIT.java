package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.TemplateGalleryUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K7a2: the {@code settings} template ({@link SettingsTemplateChecks}) under the TABLER preset in dark mode. Writes the screenshots to {@code docs/templates/settings}.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = {TemplateGalleryUI.TEMPLATE_PROPERTY + "=settings",
        TemplateScreenChecks.ROOT_KEPT_PROPERTY})
@ActiveProfiles({TemplateGalleryUI.PROFILE, TablerDarkThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class SettingsTemplateTablerDarkIT extends SettingsTemplateChecks
{
    @Override
    protected String expectedThemeSheet()
    {
        return "react4j-tabler.css";
    }

    @Override
    protected String expectedColorMode()
    {
        return "dark";
    }

    @Override
    protected String screenshotStem()
    {
        return "settings-tabler-dark";
    }
}
