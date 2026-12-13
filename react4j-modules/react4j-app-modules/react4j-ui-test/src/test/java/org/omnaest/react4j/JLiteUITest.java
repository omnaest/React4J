package org.omnaest.react4j;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Plan-372 J-lite harness: the way {@link JLiteUI} turns the configured class name into a screen, and every way it can fail to. A failure is a problem
 * text naming the class and the cause, never an exception and never a missing answer, because the provider shows that text on the page.
 */
public class JLiteUITest
{
    private static final ClassLoader CLASS_LOADER = JLiteUITest.class.getClassLoader();

    public static class ValidScreen implements UIComponentFactoryFunction
    {
        @Override
        public UIComponent<?> apply(UIComponentFactory factory)
        {
            return factory.newPage();
        }
    }

    public static class NotAScreen
    {
    }

    public static abstract class AbstractScreen implements UIComponentFactoryFunction
    {
    }

    public static class ScreenWithoutDefaultConstructor extends ValidScreen
    {
        public ScreenWithoutDefaultConstructor(String argument)
        {
        }
    }

    public static class ScreenWithThrowingConstructor extends ValidScreen
    {
        public ScreenWithThrowingConstructor()
        {
            throw new IllegalStateException("boom");
        }
    }

    static class PackagePrivateScreen extends ValidScreen
    {
    }

    @Test
    public void testAClassImplementingTheFunctionWithAPublicDefaultConstructorIsServed()
    {
        JLiteUI.Resolution resolution = JLiteUI.resolve(ValidScreen.class.getName(), CLASS_LOADER);

        assertTrue(resolution.isResolved());
        assertNull(resolution.problem());
        assertNotNull(resolution.screen());
        assertSame(ValidScreen.class, resolution.screen()
                                                .getClass());
    }

    @Test
    public void testAMissingOrBlankNameIsAProblemNamingThePropertyAndNeverAScreen()
    {
        for (String missing : new String[] {null, "", "   "})
        {
            JLiteUI.Resolution resolution = JLiteUI.resolve(missing, CLASS_LOADER);

            assertFalse(resolution.isResolved());
            assertNull(resolution.screen());
            assertEquals(JLiteUI.MISSING_PROPERTY, resolution.problem());
            assertTrue(resolution.problem()
                                 .contains(JLiteUI.SCREEN_PROPERTY));
        }
    }

    @Test
    public void testAnUnknownClassIsAProblemNamingTheClass()
    {
        JLiteUI.Resolution resolution = JLiteUI.resolve("org.omnaest.react4j.jlite.nobody.NoSuchScreen", CLASS_LOADER);

        assertFalse(resolution.isResolved());
        assertTrue(resolution.problem()
                             .startsWith(JLiteUI.CLASS_NOT_FOUND + "org.omnaest.react4j.jlite.nobody.NoSuchScreen"),
                   resolution.problem());
    }

    @Test
    public void testAClassOfTheWrongTypeIsAProblemNamingTheClass()
    {
        JLiteUI.Resolution resolution = JLiteUI.resolve(NotAScreen.class.getName(), CLASS_LOADER);

        assertFalse(resolution.isResolved());
        assertEquals(JLiteUI.WRONG_TYPE + NotAScreen.class.getName(), resolution.problem());
    }

    @Test
    public void testAnAbstractClassAClassWithoutAPublicDefaultConstructorAndANonPublicClassAreNotInstantiable()
    {
        for (Class<?> unusable : new Class<?>[] {AbstractScreen.class, ScreenWithoutDefaultConstructor.class, PackagePrivateScreen.class})
        {
            JLiteUI.Resolution resolution = JLiteUI.resolve(unusable.getName(), CLASS_LOADER);

            assertFalse(resolution.isResolved(), unusable.getName());
            assertEquals(JLiteUI.NOT_INSTANTIABLE + unusable.getName(), resolution.problem());
        }
    }

    @Test
    public void testAConstructorThatThrowsIsAProblemNamingTheClassAndTheCause()
    {
        JLiteUI.Resolution resolution = JLiteUI.resolve(ScreenWithThrowingConstructor.class.getName(), CLASS_LOADER);

        assertFalse(resolution.isResolved());
        assertTrue(resolution.problem()
                             .startsWith(JLiteUI.CONSTRUCTOR_FAILED + ScreenWithThrowingConstructor.class.getName()),
                   resolution.problem());
        assertTrue(resolution.problem()
                             .contains("boom"),
                   resolution.problem());
    }
}
