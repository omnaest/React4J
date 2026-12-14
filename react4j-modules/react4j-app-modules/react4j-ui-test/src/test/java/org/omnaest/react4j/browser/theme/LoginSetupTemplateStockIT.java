package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.TemplateGalleryUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 K7a1: the {@code login-setup} template on the stock Bootstrap sheet (theme disabled), light mode. Writes no screenshots.
 *
 * @see LoginSetupTemplateChecks
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = TemplateGalleryUI.TEMPLATE_PROPERTY + "=login-setup")
@ActiveProfiles({TemplateGalleryUI.PROFILE, DisabledThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class LoginSetupTemplateStockIT extends LoginSetupTemplateChecks
{
    @Override
    protected String expectedThemeSheet()
    {
        return "bootstrap.min.css";
    }

    @Override
    protected String expectedColorMode()
    {
        return null;
    }

    @Override
    protected String desktopScreenshotName()
    {
        return null;
    }
}
