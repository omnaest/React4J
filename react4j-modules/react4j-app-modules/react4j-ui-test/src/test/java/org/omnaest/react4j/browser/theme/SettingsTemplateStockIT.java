package org.omnaest.react4j.browser.theme;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.TemplateGalleryUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K7a2: the {@code settings} template ({@link SettingsTemplateChecks}) under stock Bootstrap (the theme disabled), light mode, checking its dark mode through data-bs-theme. Writes no screenshots.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = {TemplateGalleryUI.TEMPLATE_PROPERTY + "=settings",
        TemplateScreenChecks.ROOT_KEPT_PROPERTY})
@ActiveProfiles({TemplateGalleryUI.PROFILE, DisabledThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class SettingsTemplateStockIT extends SettingsTemplateChecks
{
    @Override
    protected String expectedThemeSheet()
    {
        return "bootstrap.min.css";
    }

    @Override
    protected String expectedColorMode()
    {
        return "light";
    }

    @Override
    protected List<String> extraColorModes()
    {
        return List.of("dark");
    }
}
