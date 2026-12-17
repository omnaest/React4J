package org.omnaest.react4j.component.form.internal.element;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.form.internal.renderer.node.element.FormElementNode;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.context.data.DataContext;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.testsupport.NodeJson;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * The icon slot of {@link ButtonFormElementImpl}: the key reaches the node, the node is unchanged for a button without it, and an icon needs visible
 * text because a form button has no aria label.
 */
public class ButtonFormElementImplTest
{
    private ButtonFormElementImpl newElement()
    {
        return new ButtonFormElementImpl(type -> type.getSimpleName()
                                                     .toLowerCase(),
                                         (text, location) -> null, text -> I18nText.of(null, text, null), mock(EventHandlerRegistry.class),
                                         () -> mock(DataContext.class), 0);
    }

    private FormElementNode render(ButtonFormElementImpl element)
    {
        return element.render(Location.of("form"));
    }

    @Test
    public void testWithIconCarriesTheFontAwesomeKeyOnTheButtonNode()
    {
        ButtonFormElementImpl element = this.newElement();
        element.withText("Save")
               .withIcon(StandardIcon.CHECK);

        assertEquals("check", this.render(element)
                                  .getButton()
                                  .getIcon());
    }

    @Test
    public void testAButtonWithoutAnIconKeepsItsJsonFreeOfTheIconField()
    {
        ButtonFormElementImpl element = this.newElement();
        element.withText("Save");

        FormElementNode node = this.render(element);
        JsonNode json = NodeJson.of(node.getButton());

        assertNull(node.getButton()
                       .getIcon());
        assertFalse(json.has("icon"), json::toString);
        assertTrue(json.has("variant"), "the existing fields stay: " + json);
    }

    @Test
    public void testAButtonThatNeverAskedForTheGateKeepsItsJsonFreeOfTheGateField()
    {
        ButtonFormElementImpl element = this.newElement();
        element.withText("Delete");

        JsonNode json = NodeJson.of(this.render(element)
                                        .getButton());

        assertFalse(json.has("disabledUntilChecked"), json::toString);
        assertTrue(json.has("variant"), "the existing fields stay: " + json);
    }

    @Test
    public void testTheGateNamesTheCheckboxFieldOnTheButtonNodeByNameAndByField()
    {
        ButtonFormElementImpl byName = this.newElement();
        byName.withText("Delete")
              .withDisabledUntilChecked("acknowledged");
        org.omnaest.react4j.domain.context.document.Document.Field field = mock(org.omnaest.react4j.domain.context.document.Document.Field.class);
        when(field.getFieldName()).thenReturn("acknowledged");
        ButtonFormElementImpl byField = this.newElement();
        byField.withText("Delete")
               .withDisabledUntilChecked(field);

        assertEquals("acknowledged", this.render(byName)
                                         .getButton()
                                         .getDisabledUntilChecked());
        assertEquals("acknowledged", this.render(byField)
                                         .getButton()
                                         .getDisabledUntilChecked());
        assertEquals("acknowledged", NodeJson.of(this.render(byName)
                                                     .getButton())
                                             .get("disabledUntilChecked")
                                             .asText());
    }

    @Test
    public void testAGateWithoutAFieldNameIsRefusedWhenItIsDeclared()
    {
        ButtonFormElementImpl element = this.newElement();

        assertThrows(IllegalArgumentException.class, () -> element.withDisabledUntilChecked((String) null));
        assertThrows(IllegalArgumentException.class, () -> element.withDisabledUntilChecked("  "));
        assertThrows(IllegalArgumentException.class, () -> element.withDisabledUntilChecked((org.omnaest.react4j.domain.context.document.Document.Field) null));
    }

    @Test
    public void testAnIconWithoutTextFailsNamingWithText()
    {
        ButtonFormElementImpl element = this.newElement();
        element.withIcon(StandardIcon.CHECK);

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> this.render(element));

        assertTrue(exception.getMessage()
                            .contains("withText"),
                   exception.getMessage());
    }
}
