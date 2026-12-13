package org.omnaest.react4j;

import java.lang.reflect.Modifier;

import org.omnaest.react4j.domain.Alert;
import org.omnaest.react4j.domain.ReactUI;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Harness of the J-lite agent trial (plan-372, section 10): serves exactly one screen class, named from outside, and nothing else. It is the SOLE served
 * page when the {@value #PROFILE} Spring profile is active and no older selecting profile is, and it never knows what the screen looks like.
 * <p>
 * The screen is the class named by the property {@value #SCREEN_PROPERTY}: a fully qualified class name, loaded by name from the class loader of the
 * running application (so a class under {@code src/test} works when the application runs under failsafe). The class must implement
 * {@link UIComponentFactoryFunction} and have a public no-argument constructor. When the property is missing, or the class cannot be loaded, is of the
 * wrong type or cannot be instantiated, this provider serves a page that says so in an alert, naming the problem and the class; it never fails the start
 * and it never falls back to the showcase, so a wrong setup cannot be mistaken for a screen.
 * <p>
 * <b>Precedence.</b> It follows {@link TemplateGalleryUI} and {@link MockUI}: the profile is a selection of its own that yields to every other selecting
 * profile, so {@code @Profile("jlite & !treeTableFullWindow & !pageWalkingSkeleton & !templates & !mockUI")} here, paired with one {@code !jlite} on
 * {@link ComponentShowcaseUI} (the only provider that claims the default path without a selecting profile). The four older providers need no negation of
 * it, because each of them wins over it. For every combination of the five selecting profiles exactly one provider claims the default context path
 * (pinned by {@code PageProviderProfileExclusivityTest}).
 */
@Service
@Profile(JLiteUI.PROFILE + " & !treeTableFullWindow & !pageWalkingSkeleton & !" + SectionWalkingSkeletonUI.PROFILE + " & !templates & !" + MockUI.PROFILE)
public class JLiteUI implements ReactUIProvider
{
    private static final Logger LOG                = LoggerFactory.getLogger(JLiteUI.class);

    public static final String  PROFILE            = "jlite";
    public static final String  SCREEN_PROPERTY    = "react4j.jlite.screen";

    public static final String  ERROR_TITLE        = "J-lite harness: no screen to show";
    public static final String  MISSING_PROPERTY   = "No screen class is configured: the property " + SCREEN_PROPERTY
                                                     + " is missing or empty. Set it to the fully qualified name of a class that implements UIComponentFactoryFunction.";
    public static final String  CLASS_NOT_FOUND    = "The screen class cannot be loaded (class not found on the classpath): ";
    public static final String  WRONG_TYPE         = "The screen class does not implement UIComponentFactoryFunction: ";
    public static final String  NOT_INSTANTIABLE   = "The screen class needs to be a public, non-abstract class with a public no-argument constructor: ";
    public static final String  CONSTRUCTOR_FAILED = "The constructor of the screen class threw an exception: ";

    /**
     * What a screen class name resolved to: exactly one of the screen and the problem is set
     */
    record Resolution(UIComponentFactoryFunction screen, String problem) {
        boolean isResolved()
        {
            return this.screen != null;
        }
    }

    private final String screenClassName;

    public JLiteUI(@Value("${" + SCREEN_PROPERTY + ":}") String screenClassName)
    {
        this.screenClassName = screenClassName == null ? "" : screenClassName.trim();
    }

    @Override
    public void accept(ReactUI reactUI)
    {
        Resolution resolution = resolve(this.screenClassName, this.classLoader());
        if (resolution.isResolved())
        {
            LOG.info("J-lite serves the screen {}", this.screenClassName);
            reactUI.addNewComponent(resolution.screen());
        }
        else
        {
            LOG.error("J-lite has no screen to serve: {}", resolution.problem());
            reactUI.addNewComponent(factory -> this.errorPage(factory, resolution.problem()));
        }
    }

    /**
     * Loads the named class with the given class loader and creates its one instance
     */
    static Resolution resolve(String className, ClassLoader classLoader)
    {
        if (className == null || className.isBlank())
        {
            return new Resolution(null, MISSING_PROPERTY);
        }
        Class<?> type;
        try
        {
            type = Class.forName(className, true, classLoader);
        }
        catch (ClassNotFoundException | LinkageError e)
        {
            return new Resolution(null, CLASS_NOT_FOUND + className + " (" + e + ")");
        }
        if (!UIComponentFactoryFunction.class.isAssignableFrom(type))
        {
            return new Resolution(null, WRONG_TYPE + className);
        }
        if (!Modifier.isPublic(type.getModifiers()) || Modifier.isAbstract(type.getModifiers()))
        {
            return new Resolution(null, NOT_INSTANTIABLE + className);
        }
        try
        {
            return new Resolution((UIComponentFactoryFunction) type.getConstructor()
                                                                   .newInstance(),
                                  null);
        }
        catch (NoSuchMethodException e)
        {
            return new Resolution(null, NOT_INSTANTIABLE + className);
        }
        catch (ReflectiveOperationException | RuntimeException e)
        {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            return new Resolution(null, CONSTRUCTOR_FAILED + className + " (" + cause + ")");
        }
    }

    private ClassLoader classLoader()
    {
        ClassLoader contextClassLoader = Thread.currentThread()
                                               .getContextClassLoader();
        return contextClassLoader != null ? contextClassLoader : JLiteUI.class.getClassLoader();
    }

    private UIComponent<?> errorPage(UIComponentFactory factory, String problem)
    {
        return factory.newPage()
                      .withTitle(ERROR_TITLE)
                      .addContent(factory.newAlert()
                                         .withStyle(Alert.Style.DANGER)
                                         .withContent(factory.newParagraph()
                                                             .addNonTranslatedText(problem)));
    }
}
