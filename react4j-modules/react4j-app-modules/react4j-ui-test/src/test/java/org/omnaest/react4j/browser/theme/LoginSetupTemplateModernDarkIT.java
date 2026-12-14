package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.TemplateGalleryUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 D1: the {@code login-setup} template under the MODERN preset in DARK mode ({@link DarkThemeTestConfiguration}). Writes the screenshots named below to {@code docs/templates/login-setup}.
 *
 * @see LoginSetupTemplateChecks
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = TemplateGalleryUI.TEMPLATE_PROPERTY + "=login-setup")
@ActiveProfiles({TemplateGalleryUI.PROFILE, DarkThemeTestConfiguration.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class LoginSetupTemplateModernDarkIT extends LoginSetupTemplateChecks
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

    @Override
    protected String desktopScreenshotName()
    {
        return "login-setup-modern-dark-desktop.png";
    }

    @Override
    protected String phoneScreenshotName()
    {
        return "login-setup-modern-dark-phone.png";
    }
}
