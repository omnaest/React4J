package org.omnaest.react4j.jlite.jkq;

import java.util.List;

import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.domain.Alert;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * First-run setup screen of a personal, local-only password vault: explains what the vault is, warns that the master password cannot be recovered and
 * asks for the password twice, plus an explicit acknowledgement, before anything else is possible.
 */
public class VaultSetupScreen implements UIComponentFactoryFunction
{
    private static final int MIN_LENGTH = 12;

    public VaultSetupScreen()
    {
    }

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.NARROW)
                      .withTitle("Set up your vault")
                      .withSubtitle("Choose one master password to protect everything you store here.")
                      .addContent(factory.newParagraph()
                                         .addText("This vault keeps your passwords and documents encrypted on this computer only. Nothing is sent to a server or synced "
                                                 + "to a cloud. One master password unlocks it, and you will be asked for it every time you open the vault."))
                      .addContent(factory.newAlert()
                                         .withStyle(Alert.Style.WARNING)
                                         .withContent(List.of(factory.newParagraph()
                                                                     .withBoldStyle()
                                                                     .addText("This password cannot be recovered."),
                                                              factory.newParagraph()
                                                                     .addText("There is no reset link and no recovery key, and nobody can unlock the vault for you. "
                                                                             + "If you forget it, the contents are lost for good. Write it down and keep it somewhere safe."))))
                      .addContent(factory.newForm()
                                         .withUIContext((form, uiContext, initialData) -> this.fillForm(form, uiContext.getFirstDocument())));
    }

    private void fillForm(Form form, Document document)
    {
        Document.Field password = document.getField("masterPassword");
        Document.Field confirmation = document.getField("masterPasswordConfirmation");
        Document.Field acknowledged = document.getField("acknowledged");

        form.addInputField(input -> input.attachToField(password)
                                         .withLabel("Master password")
                                         .withDescription("At least " + MIN_LENGTH + " characters. A few unrelated words make a strong, memorable password.")
                                         .withType(Form.InputFormElement.InputType.PASSWORD));
        form.addInputField(input -> input.attachToField(confirmation)
                                         .withLabel("Confirm master password")
                                         .withDescription("Type the same password again.")
                                         .withType(Form.InputFormElement.InputType.PASSWORD));
        form.addCheckbox(checkbox -> checkbox.attachToField(acknowledged)
                                             .withLabel("I understand that a forgotten master password cannot be recovered.")
                                             .withInitialValue(false));
        form.addButton(button -> button.withText("Create vault")
                                       .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                       .onClick((data, messaging, context) ->
                                       {
                                           String first = data.getFieldValue(password)
                                                              .map(Value::asString)
                                                              .orElse("");
                                           String second = data.getFieldValue(confirmation)
                                                               .map(Value::asString)
                                                               .orElse("");
                                           boolean understood = data.getFieldValue(acknowledged)
                                                                    .map(Value::asBoolean)
                                                                    .orElse(false);
                                           boolean valid = true;
                                           if (first.length() < MIN_LENGTH)
                                           {
                                               messaging.addValidationMessage(password, "The master password needs at least " + MIN_LENGTH + " characters.");
                                               valid = false;
                                           }
                                           if (!first.equals(second))
                                           {
                                               messaging.addValidationMessage(confirmation, "The two passwords do not match.");
                                               valid = false;
                                           }
                                           if (!understood)
                                           {
                                               messaging.addValidationMessage(acknowledged, "Please confirm that you understand this before continuing.");
                                               valid = false;
                                           }
                                           if (valid)
                                           {
                                               messaging.addValidationMessage(confirmation, Form.ValidationMessageType.VALID, "Passwords match. Creating your vault.");
                                           }
                                           return data;
                                       }));
    }
}
