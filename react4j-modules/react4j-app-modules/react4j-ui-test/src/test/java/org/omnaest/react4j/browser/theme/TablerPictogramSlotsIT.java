package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * plan-372 K6: the icon slot checks ({@link PictogramSlotsChecks}) under the Tabler preset, light.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TablerThemeTestConfiguration.PROFILE)
public class TablerPictogramSlotsIT extends PictogramSlotsChecks
{
    @Override
    protected String screenshotName()
    {
        return "tabler-light";
    }
}
