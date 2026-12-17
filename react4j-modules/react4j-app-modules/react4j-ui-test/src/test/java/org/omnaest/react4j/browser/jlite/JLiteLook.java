package org.omnaest.react4j.browser.jlite;

import org.omnaest.react4j.browser.theme.DarkThemeTestConfiguration;
import org.omnaest.react4j.browser.theme.TablerDarkThemeTestConfiguration;
import org.omnaest.react4j.browser.theme.TablerThemeTestConfiguration;

/**
 * Plan-372 K9-O: the four looks a J-lite screen is checked in: the preset (MODERN, the default, or TABLER) in light or dark colour mode.
 * <p>
 * It selects them the way the template ITs do: through the Spring profile of the test-only theme configuration of the {@code browser.theme} package
 * ({@code theme-dark}, {@code theme-tabler}, {@code theme-tabler-dark}), whose configuration class is handed to the application explicitly because the
 * application of {@link JLiteApplication} keeps every class below {@code test-classes} out of the component scan. MODERN in light mode is the default look
 * of the application and needs neither.
 */
enum JLiteLook
{
    MODERN_LIGHT("modern", "light", null, null), MODERN_DARK("modern", "dark", DarkThemeTestConfiguration.PROFILE, DarkThemeTestConfiguration.class), TABLER_LIGHT("tabler", "light",
            TablerThemeTestConfiguration.PROFILE, TablerThemeTestConfiguration.class), TABLER_DARK("tabler", "dark", TablerDarkThemeTestConfiguration.PROFILE, TablerDarkThemeTestConfiguration.class);

    private final String   preset;
    private final String   colorMode;
    private final String   profile;
    private final Class<?> configuration;

    JLiteLook(String preset, String colorMode, String profile, Class<?> configuration)
    {
        this.preset = preset;
        this.colorMode = colorMode;
        this.profile = profile;
        this.configuration = configuration;
    }

    /**
     * {@code modern} or {@code tabler}
     */
    String preset()
    {
        return this.preset;
    }

    /**
     * {@code light} or {@code dark}
     */
    String colorMode()
    {
        return this.colorMode;
    }

    /**
     * The extra Spring profile that selects this look, or {@code null} for the default look
     */
    String profile()
    {
        return this.profile;
    }

    /**
     * The test configuration class that applies the look, or {@code null} for the default look
     */
    Class<?> configuration()
    {
        return this.configuration;
    }

    /**
     * {@code modern-light}, {@code tabler-dark} and so on, the name used in the evidence
     */
    String label()
    {
        return this.preset + "-" + this.colorMode;
    }
}
