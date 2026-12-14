package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.TemplateGalleryUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 D1: the {@code login-setup} template under the TABLER preset ({@link TablerThemeTestConfiguration}) in light mode. Writes the screenshots named below to {@code docs/templates/login-setup}.
 *
 * @see LoginSetupTemplateChecks
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = TemplateGalleryUI.TEMPLATE_PROPERTY + "=login-setup")
@ActiveProfiles({TemplateGalleryUI.PROFILE, TablerThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class LoginSetupTemplateTablerIT extends LoginSetupTemplateChecks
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
        return "login-setup-tabler-light-desktop.png";
    }

    @Override
    protected String phoneScreenshotName()
    {
        return "login-setup-tabler-light-phone.png";
    }
}
