package org.omnaest.react4j.jlite.textflex;

import org.omnaest.react4j.domain.Stack;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Fixtures of plan-372 R5-T: an unstyled {@code Text} must be a flex item of its own. The three shapes below are the real consumer shapes found in
 * NodeStudioPoC, rebuilt without NodeStudio: a horizontal {@code Stack} with gap 2 holding a {@code Composite} (which renders no element of its own) of
 * two Texts, of a Spinner and a Text, and of a Text and a nested Composite with a Button. The fourth card keeps two Texts in normal flow, which must
 * not move. Each card carries an aria label that the browser test uses to find it.
 */
public class TextFlexScreen implements UIComponentFactoryFunction
{
    public static final String TWO_TEXTS    = "fixture two texts";
    public static final String SPINNER_TEXT = "fixture spinner and text";
    public static final String TEXT_BUTTON  = "fixture text and button";
    public static final String NORMAL_FLOW  = "fixture normal flow";

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        return factory.newComposite()
                      .addComponent(factory.newCard()
                                           .withAriaLabel(NORMAL_FLOW)
                                           .withContent(factory.newComposite()
                                                               .addComponent(factory.newText()
                                                                                    .addNonTranslatedText("alpha"))
                                                               .addComponent(factory.newText()
                                                                                    .addNonTranslatedText("beta"))))
                      .addComponent(factory.newCard()
                                           .withAriaLabel(TWO_TEXTS)
                                           .withContent(this.horizontalStack(factory,
                                                                             factory.newComposite()
                                                                                    .addComponent(factory.newText()
                                                                                                         .addNonTranslatedText("one"))
                                                                                    .addComponent(factory.newText()
                                                                                                         .addNonTranslatedText("IN2")))))
                      .addComponent(factory.newCard()
                                           .withAriaLabel(SPINNER_TEXT)
                                           .withContent(this.horizontalStack(factory,
                                                                             factory.newComposite()
                                                                                    .addComponent(factory.newSpinner())
                                                                                    .addComponent(factory.newText()
                                                                                                         .addNonTranslatedText("Loading")))))
                      .addComponent(factory.newCard()
                                           .withAriaLabel(TEXT_BUTTON)
                                           .withContent(this.horizontalStack(factory,
                                                                             factory.newComposite()
                                                                                    .addComponent(factory.newText()
                                                                                                         .addNonTranslatedText("Save as"))
                                                                                    .addComponent(factory.newComposite()
                                                                                                         .addComponent(factory.newButton()
                                                                                                                              .withName("Go"))))));
    }

    private UIComponent<?> horizontalStack(UIComponentFactory factory, UIComponent<?> content)
    {
        return factory.newStack()
                      .withDirection(Stack.Direction.HORIZONTAL)
                      .withGap(2)
                      .withContent(content);
    }
}
