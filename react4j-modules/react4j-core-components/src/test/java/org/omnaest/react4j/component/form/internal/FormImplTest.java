package org.omnaest.react4j.component.form.internal;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.form.Form.FormElement;
import org.omnaest.react4j.component.form.internal.element.RenderableFormElement;
import org.omnaest.react4j.service.internal.component.ComponentContext;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;

/**
 * plan-320 S26 (kanban card cdeb180d): {@code Form.FormElement} no longer declares the internal {@code render} contract, so the form must refuse, at
 * {@code add}, an element that does not implement it - otherwise the failure would surface later, as a cast in the renderer.
 */
public class FormImplTest
{
    private FormImpl newForm()
    {
        ComponentContext context = mock(ComponentContext.class);
        when(context.getTextResolver()).thenReturn(mock(LocalizedTextResolverService.class));
        return new FormImpl(context);
    }

    @Test
    public void testAddRefusesAFormElementTheFrameworkDidNotCreate()
    {
        FormImpl form = this.newForm();
        FormElement<?> foreignElement = mock(FormElement.class);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> form.add(foreignElement));

        assertTrue(exception.getMessage()
                            .contains(foreignElement.getClass()
                                                    .getName()),
                   "the message must name the refused element's class: " + exception.getMessage());
    }

    @Test
    public void testAddRefusesNullWithAnIllegalArgumentExceptionNotANullPointerException()
    {
        FormImpl form = this.newForm();

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> form.add((FormElement<?>) null));

        assertTrue(exception.getMessage()
                            .endsWith("null"),
                   exception.getMessage());
    }

    @Test
    public void testAddAcceptsEveryKindOfElementTheFrameworkCreatesAndAllOfThemAreRenderable()
    {
        FormImpl form = this.newForm();
        AtomicReference<FormElement<?>> created = new AtomicReference<>();

        assertSame(form, form.add(factory -> this.remember(created, factory.newInputField())));
        assertTrue(created.get() instanceof RenderableFormElement);
        assertSame(form, form.add(factory -> this.remember(created, factory.newButton())));
        assertTrue(created.get() instanceof RenderableFormElement);
        assertSame(form, form.add(factory -> this.remember(created, factory.newRange())));
        assertTrue(created.get() instanceof RenderableFormElement);
        assertSame(form, form.add(factory -> this.remember(created, factory.newDropdown())));
        assertTrue(created.get() instanceof RenderableFormElement);
        assertSame(form, form.add(factory -> this.remember(created, factory.newCheckbox())));
        assertTrue(created.get() instanceof RenderableFormElement);
        assertSame(form, form.add(factory -> this.remember(created, factory.newFileUpload())));
        assertTrue(created.get() instanceof RenderableFormElement);
    }

    @Test
    public void testARefusedElementLeavesTheFormUsable()
    {
        FormImpl form = this.newForm();

        assertThrows(IllegalArgumentException.class, () -> form.add(mock(FormElement.class)));

        assertSame(form, form.add(factory -> factory.newInputField()));
    }

    /**
     * plan-372 e71534a5 (O3): a null or blank key is refused before anything else happens, naming the method
     */
    @Test
    public void testWithContextKeyRefusesANullOrBlankKeyNamingTheMethod()
    {
        FormImpl form = this.newForm();

        for (String invalid : new String[] {null, "", "   "})
        {
            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> form.withContextKey(invalid));

            assertTrue(exception.getMessage()
                                .contains("Form.withContextKey"),
                       "the message names the method: " + exception.getMessage());
        }
    }

    private FormElement<?> remember(AtomicReference<FormElement<?>> created, FormElement<?> element)
    {
        created.set(element);
        return element;
    }
}
