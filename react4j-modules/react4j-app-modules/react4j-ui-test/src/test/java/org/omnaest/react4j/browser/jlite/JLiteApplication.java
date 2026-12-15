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

    private static JLiteApplication run(String[] arguments)
    {
        return new JLiteApplication(new SpringApplicationBuilder(MockApplication.class).initializers(applicationContext -> applicationContext.getBeanFactory()
                                                                                                                                             .registerSingleton("jliteTestClassesExcludeFilter",
                                                                                                                                                                new TestClassesExcludeFilter()))
                                                                                       .run(arguments));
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
