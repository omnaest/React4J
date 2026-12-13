package org.omnaest.react4j.jlite.jmv;

import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.domain.Alert;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.context.document.Document.Field;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * First-run setup screen of a personal, local-only password vault: explains what the vault is for, warns that the master password cannot be recovered
 * and asks for the master password with a confirmation.
 */
public class VaultSetupScreen implements UIComponentFactoryFunction
{
    private static final int MIN_LENGTH = 12;

    public VaultSetupScreen()
    {
        super();
    }

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.NARROW)
                      .withTitle("Set up your vault")
                      .withSubtitle("Choose a master password to protect your passwords and documents.")
                      .addContent(factory.newCard()
                                         .withTitle("What this vault is for")
                                         .withContent(factory.newParagraph()
                                                             .addText("This vault keeps your passwords and documents encrypted on this computer only. "
                                                                     + "Nothing is sent anywhere. One master password unlocks everything, "
                                                                     + "so you will be asked for it each time you open the vault.")))
                      .addContent(factory.newAlert()
                                         .withStyle(Alert.Style.WARNING)
                                         .withContent(factory.newParagraph()
                                                             .addText("Warning: this password cannot be recovered. There is no reset and no recovery "
                                                                     + "e-mail. If you forget it, your vault stays locked for good. "
                                                                     + "Write it down and keep it somewhere safe.")))
                      .addContent(factory.newForm()
                                         .withUIContext((form, uiContext, initialData) -> this.fillForm(form, uiContext.getFirstDocument())));
    }

    private void fillForm(Form form, Document document)
    {
        Field passwordField = document.getField("masterPassword");
        Field confirmationField = document.getField("masterPasswordConfirmation");

        form.addInputField(input -> input.attachToField(passwordField)
                                         .withLabel("Master password")
                                         .withDescription("Use at least " + MIN_LENGTH + " characters. A few unrelated words make a strong password.")
                                         .withType(Form.InputFormElement.InputType.PASSWORD));
        form.addInputField(input -> input.attachToField(confirmationField)
                                         .withLabel("Confirm master password")
                                         .withDescription("Type the same password again.")
                                         .withType(Form.InputFormElement.InputType.PASSWORD));
        form.addButton(button -> button.withText("Create vault")
                                       .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                       .onClick((data, messaging, context) ->
                                       {
                                           String password = data.getFieldValue(passwordField)
                                                                 .map(Value::asString)
                                                                 .orElse("");
                                           String confirmation = data.getFieldValue(confirmationField)
                                                                     .map(Value::asString)
                                                                     .orElse("");
                                           if (password.length() < MIN_LENGTH)
                                           {
                                               messaging.addValidationMessage(passwordField, Form.ValidationMessageType.INVALID,
                                                                              "The password needs at least " + MIN_LENGTH + " characters.");
                                           }
                                           else if (!password.equals(confirmation))
                                           {
                                               messaging.addValidationMessage(confirmationField, Form.ValidationMessageType.INVALID,
                                                                              "The two passwords are not the same.");
                                           }
                                           else
                                           {
                                               messaging.addValidationMessage(confirmationField, Form.ValidationMessageType.VALID,
                                                                              "Passwords match. This is a sample screen: no vault is created.");
                                           }
                                           return data;
                                       }));
    }
}
