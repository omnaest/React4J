package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.TemplateGalleryUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K3c: the {@code master-detail} template ({@link MasterDetailTemplateChecks}) under the TABLER preset in dark mode. Writes the screenshots to {@code docs/templates/master-detail}.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = {TemplateGalleryUI.TEMPLATE_PROPERTY + "=master-detail",
        MasterDetailTemplateChecks.ROOT_KEPT_PROPERTY})
@ActiveProfiles({TemplateGalleryUI.PROFILE, TablerDarkThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class MasterDetailTemplateTablerDarkIT extends MasterDetailTemplateChecks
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
        return "master-detail-tabler-dark";
    }
}
