/*******************************************************************************
 * Copyright 2021 Danny Kunz
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You may obtain a copy
 * of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.  See the
 * License for the specific language governing permissions and limitations under
 * the License.
 ******************************************************************************/
package org.omnaest.react4j.template;

import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Screen template {@code login-setup}: the FIRST screen of an application that guards something behind a master password, shown once, before the
 * password exists. A narrow, centred {@link Page} with a title and a neutral sentence of explanation, a {@code Section.Role.WARNING} section that states the
 * irreversible consequence (a bold lead sentence, then why it cannot be undone and what to do) BEFORE the form, a form with the master password, a confirmation of it, a
 * hint on each of the two fields and the acknowledgement, and one primary button, the form in a level-1 {@code Section} of its own (the card that bounds an auth
 * screen). Both password inputs carry a
 * show/hide toggle ({@code withVisibilityToggle()}) and the buttons sit in a button row ({@code withButtonRow()}: full width on a phone, right-aligned from the
 * medium breakpoint). It is the starting point for the secure-vault case, where an input and a button glued to the
 * top left corner of an empty window were what an unstyled page gave.
 * <p>
 * <b>How to use it.</b> Copy this one file into your application and change the package. Everything it needs is the React4J API: there is no Spring
 * annotation, no injection and no CSS. Serve it by returning it from {@code ReactUI#addNewComponent(...)}, for example
 * {@code reactUI.addNewComponent(new LoginSetupTemplate())}; to look at it in this workspace, start the {@code react4j-ui-test} application with the Spring
 * profile {@code templates} and the property {@code react4j.template=login-setup}.
 * <p>
 * <b>How to adapt it.</b>
 * <ul>
 * <li>Texts: change the constants {@link #TITLE}, {@link #SUBTITLE}, the labels, {@link #HELP_TEXT} and {@link #CONFIRMATION_HELP_TEXT}. Keep one label per input:
 * it is the input's accessible name; put a hint on every field whose expected input is not obvious, a confirmation field included.</li>
 * <li><b>The warning.</b> {@link #WARNING_LEAD} (one bold sentence) and {@link #WARNING_TEXT} state the consequence that cannot be undone, then WHY it cannot
 * (the vault is encrypted with this password alone: no reset, no recovery key) and what to do, in a
 * {@code Section.Role.WARNING} section that comes before the form. Keep the consequence out of the subtitle, the help text and the checkbox label alone: a
 * reader who stops after the title must still meet it before the control that commits it.</li>
 * <li>Behaviour: the click handler of the button is where the vault is created. It receives the form data, in which the fields are named
 * {@value #PASSWORD_FIELD} and {@value #CONFIRMATION_FIELD}; this sample returns the data unchanged and checks only the acknowledgement (below), so
 * compare the two values before you accept the password.</li>
 * <li><b>The acknowledgement.</b> Creating the vault cannot be undone, so the form carries a checkbox ({@link #ACKNOWLEDGEMENT_LABEL}) and the button is
 * disabled until it is ticked ({@code Form.ButtonFormElement#withDisabledUntilChecked}). The check in the click handler stays: an unticked click that
 * reaches the server answers with a validation message on the checkbox, because the disabled button is a convenience of the browser and not a guarantee.
 * Keep both.</li>
 * <li>Width: keep {@link Page.Width#NARROW}. A form of this size reads badly across a wide column.</li>
 * <li><b>The login variant</b> (the screen shown on every later start, once the password exists) drops the confirmation: delete the
 * {@link #CONFIRMATION_LABEL} input and change {@link #TITLE}, {@link #SUBTITLE} and {@link #SUBMIT_LABEL} to the words of unlocking (for example
 * "Unlock your vault" and "Unlock"). Unlocking commits nothing irreversible, so the warning section and the acknowledgement go too (and the gate on the
 * button with it). Everything else, including the help text on the first field, can stay.</li>
 * </ul>
 */
@Template(name = "login-setup", intent = "First-time setup screen that asks for a new master password and its confirmation (the login variant drops the confirmation).")
public class LoginSetupTemplate implements UIComponentFactoryFunction
{
    public static final String TITLE                  = "Set up your vault";
    public static final String SUBTITLE               = "Choose a master password to protect your vault.";
    public static final String WARNING_LEAD           = "A forgotten master password cannot be recovered.";
    public static final String WARNING_TEXT           = "Your vault is encrypted with this password alone: there is no reset and no recovery key. Write it down and keep it somewhere safe before you continue.";
    public static final String PASSWORD_LABEL         = "Master password";
    public static final String HELP_TEXT              = "Use at least 12 characters. Nobody, including you, can reset it later.";
    public static final String CONFIRMATION_LABEL     = "Confirm password";
    public static final String CONFIRMATION_HELP_TEXT = "Type it again, exactly as above.";
    public static final String SUBMIT_LABEL           = "Create vault";
    public static final String ACKNOWLEDGEMENT_LABEL  = "I understand the master password cannot be recovered";
    public static final String ACKNOWLEDGEMENT_NEEDED = "Tick the box to confirm that you understand.";

    public static final String PASSWORD_FIELD         = "masterPassword";
    public static final String CONFIRMATION_FIELD     = "masterPasswordConfirmation";
    public static final String ACKNOWLEDGED_FIELD     = "acknowledged";

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.NARROW)
                      .withTitle(TITLE)
                      .withSubtitle(SUBTITLE)
                      // the irreversible consequence is the key message of this screen: a WARNING section with a bold lead, BEFORE the form, never only the subtitle
                      .addSection(warning -> warning.withRole(Section.Role.WARNING)
                                                    .withTitle(WARNING_LEAD)
                                                    .addContent(factory.newParagraph()
                                                                       .addNonTranslatedText(WARNING_TEXT)))
                      .addSection(section -> section.addContent(factory.newForm()
                                                                       .withButtonRow()
                                                                       .withUIContext((form, uiContext, initialData) -> this.fillForm(form, uiContext.getFirstDocument()))));
    }

    private void fillForm(Form form, Document document)
    {
        form.addInputField(input -> input.attachToField(document.getField(PASSWORD_FIELD))
                                         .withLabel(PASSWORD_LABEL)
                                         .withDescription(HELP_TEXT)
                                         .withType(Form.InputFormElement.InputType.PASSWORD)
                                         .withVisibilityToggle());
        form.addInputField(input -> input.attachToField(document.getField(CONFIRMATION_FIELD))
                                         .withLabel(CONFIRMATION_LABEL)
                                         .withDescription(CONFIRMATION_HELP_TEXT)
                                         .withType(Form.InputFormElement.InputType.PASSWORD)
                                         .withVisibilityToggle());
        Document.Field acknowledged = document.getField(ACKNOWLEDGED_FIELD);
        form.addCheckbox(checkbox -> checkbox.attachToField(acknowledged)
                                             .withLabel(ACKNOWLEDGEMENT_LABEL));
        form.addButton(button -> button.withText(SUBMIT_LABEL)
                                       .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                       .withDisabledUntilChecked(acknowledged)
                                       .onClick((data, messaging, context) ->
                                       {
                                           // Creating the vault is irreversible: the button is disabled until the acknowledgement is ticked (withDisabledUntilChecked,
                                           // a convenience of the browser) and the click handler checks the box again, because only a check on the server is a guarantee.
                                           boolean ticked = data.getFieldValue(acknowledged)
                                                                .map(Value::asBoolean)
                                                                .orElse(false);
                                           if (!ticked)
                                           {
                                               messaging.addValidationMessage(acknowledged, Form.ValidationMessageType.INVALID, ACKNOWLEDGEMENT_NEEDED);
                                               return data;
                                           }
                                           // the acknowledgement is given: create the vault here (this sample creates nothing and checks no password)
                                           return data;
                                       }));
    }
}
