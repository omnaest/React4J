package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * plan-372 K6: the icon slot checks ({@link PictogramSlotsChecks}) under the modern preset in dark colour mode.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles(DarkThemeTestConfiguration.PROFILE)
public class ModernDarkPictogramSlotsIT extends PictogramSlotsChecks
{
    @Override
    protected String screenshotName()
    {
        return "modern-dark";
    }
}
