package org.omnaest.react4j.jlite.sample;

import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Self-test screen of the J-lite harness (plan-372, section 10): a page with a title and nothing else. It exists so that the harness tests have a screen
 * class to name; it is not an example of how a screen is built.
 */
public class SampleScreen implements UIComponentFactoryFunction
{
    public static final String TITLE = "J-lite harness sample";

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withTitle(TITLE);
    }
}
