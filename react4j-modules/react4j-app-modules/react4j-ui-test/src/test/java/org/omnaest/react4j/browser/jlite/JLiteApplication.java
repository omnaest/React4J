package org.omnaest.react4j.browser.jlite;

import java.io.IOException;

import org.omnaest.react4j.JLiteUI;
import org.omnaest.react4j.MockApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;

/**
 * The application under the {@value JLiteUI#PROFILE} profile, started inside the test JVM on a free port and serving the named screen class, closed again
 * by {@link #close()}. Unlike {@code @SpringBootTest} it takes the class name at run time, which is what the screenshot test needs: the list of screens is
 * not known when the code is written.
 * <p>
 * Everything is passed as command line arguments, which win over {@code application.yml} (its port 3001 included). A plain application context, unlike a
 * {@code @SpringBootTest} one, does not leave the test classes out of the component scan, so a filter does that here: no candidate component whose class
 * file lies below a {@code test-classes} directory is registered. A screen class is not a component and is loaded by name, so it is unaffected.
 */
final class JLiteApplication implements AutoCloseable
{
    /**
     * The property that keeps the served root, the value of the template ITs' {@code TemplateScreenChecks.ROOT_KEPT_PROPERTY}
     */
    static final String                          ROOT_KEPT_PROPERTY = "ui.cache.duration=86400";

    private final ConfigurableApplicationContext context;

    private JLiteApplication(ConfigurableApplicationContext context)
    {
        this.context = context;
    }

    /**
     * @param screenClassName
     *            the value of the screen property, or {@code null} to leave the property unset
     */
    static JLiteApplication start(String screenClassName)
    {
        return run(screenClassName == null
                ? new String[] {"--spring.profiles.active=" + JLiteUI.PROFILE, "--server.port=0"}
                : new String[] {"--spring.profiles.active=" + JLiteUI.PROFILE, "--server.port=0", "--" + JLiteUI.SCREEN_PROPERTY + "=" + screenClassName});
    }

    /**
     * The application in one of the four looks (plan-372 K9-O) and with the served root kept: {@code ui.cache.duration} is set to a day, because the served root
     * is a cache element that the server builds again after 10 seconds by default, which re-runs the screen's {@code apply} and resets the state a check holds
     * across seconds (the template ITs do the same, see {@code TemplateScreenChecks.ROOT_KEPT_PROPERTY}). {@link #start(String)} is unchanged and stays what
     * the screenshot test uses.
     */
    static JLiteApplication start(String screenClassName, JLiteLook look)
    {
        String profiles = look.profile() == null ? JLiteUI.PROFILE : JLiteUI.PROFILE + "," + look.profile();
        String[] arguments = {"--spring.profiles.active=" + profiles, "--server.port=0", "--" + JLiteUI.SCREEN_PROPERTY + "=" + screenClassName,
                "--" + ROOT_KEPT_PROPERTY};
        return look.configuration() == null ? run(arguments) : run(arguments, look.configuration());
    }

    /**
     * The same application under other Spring profiles than {@value JLiteUI#PROFILE}, for the checks of what the other providers serve (plan-372 K9-H: that
     * the neutral title of the J-lite harness stays with it)
     *
     * @param profile
     *            the one active profile, or {@code null} for none, which is the default profile of the application
     */
    static JLiteApplication startUnderProfile(String profile)
    {
        return run(profile == null ? new String[] {"--server.port=0"} : new String[] {"--spring.profiles.active=" + profile, "--server.port=0"});
    }

    /**
     * @param extraSources
     *            classes registered explicitly, which the filter of the component scan does not touch (the test-only theme configurations)
     */
    private static JLiteApplication run(String[] arguments, Class<?>... extraSources)
    {
        SpringApplicationBuilder builder = new SpringApplicationBuilder(MockApplication.class).initializers(applicationContext -> applicationContext.getBeanFactory()
                                                                                                                                                    .registerSingleton("jliteTestClassesExcludeFilter",
                                                                                                                                                                       new TestClassesExcludeFilter()));
        if (extraSources.length > 0)
        {
            builder.sources(extraSources);
        }
        return new JLiteApplication(builder.run(arguments));
    }

    String baseUrl()
    {
        return "http://localhost:" + this.context.getEnvironment()
                                                 .getRequiredProperty("local.server.port");
    }

    @Override
    public void close()
    {
        this.context.close();
    }

    private static class TestClassesExcludeFilter extends TypeExcludeFilter
    {
        @Override
        public boolean match(MetadataReader metadataReader, MetadataReaderFactory metadataReaderFactory) throws IOException
        {
            return metadataReader.getResource()
                                 .getURL()
                                 .getPath()
                                 .contains("/test-classes/");
        }

        @Override
        public boolean equals(Object other)
        {
            return other != null && other.getClass() == this.getClass();
        }

        @Override
        public int hashCode()
        {
            return TestClassesExcludeFilter.class.hashCode();
        }
    }
}
