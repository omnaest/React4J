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
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Screen template {@code settings}: preferences in groups. A {@code DEFAULT} {@link Page} "Settings" holds one level 1 {@link Section} per group (Profile,
 * Notifications, Security and Delete account), and each section holds exactly one {@link Form} with its own context key, so two forms on one page never share
 * a context id. Every form has a button row in which Cancel (a link: it discards what was typed and shows the stored values again) comes first and the
 * primary Save comes last; saving one group stores only that group's values and answers with a message on the form. On/off settings are switches
 * ({@code CheckboxType.SWITCH}), choices are drop downs, help is a description under the field.
 * <p>
 * The one irreversible setting, deleting the account, lives in a group of its own and asks for an acknowledgement first. Because it is one group of a larger
 * page, a nested {@code Section.Role.WARNING} section opens the group, before its form: its title is the one bold lead sentence that names the consequence, its
 * content explains it. Then the checkbox has to be ticked, and the danger button stays disabled until it is
 * ({@code Form.ButtonFormElement#withDisabledUntilChecked}, a convenience of the browser; the click handler checks the box again and answers an unticked event
 * that reaches the server with a message on the checkbox, so keep both; the same rule as the delete dialog of {@link CrudListTemplate}).
 * <p>
 * <b>How to use it.</b> Copy this one file into your application and change the package. Everything it needs is the React4J API: there is no Spring
 * annotation, no injection and no CSS. Serve it by returning it from {@code ReactUI#addNewComponent(...)}, for example
 * {@code reactUI.addNewComponent(new SettingsTemplate())}; to look at it in this workspace, start the {@code react4j-ui-test} application with the Spring
 * profile {@code templates} and the property {@code react4j.template=settings}.
 * <p>
 * <b>How to adapt it.</b>
 * <ul>
 * <li>Values: the settings are plain fields of {@link Screen}, created per screen; replace them with your own settings object and its repository. Each group
 * reads from and writes to its own fields only.</li>
 * <li>Texts: the constants at the top.</li>
 * <li><b>One form per group, one key per form.</b> Every form calls {@code withContextKey}; the key carries a revision that Cancel raises, so a cancelled form
 * starts again from the stored values. The field names carry the key too: the browser sends the data of every context it holds with each event and the server
 * merges it by field name into the form it renders next, so equal field names in two forms would carry typed values from the one into the other (kanban
 * ab00fd37, parked: a form with an explicit context key should be excluded from that merge). Until that is fixed, keep the key in the field names.</li>
 * <li><b>One container for the whole screen,</b> because Cancel and Delete change server state and an event refreshes only the rerendering container around the
 * control that raised it.</li>
 * </ul>
 */
@Template(name = "settings", intent = "Settings in groups: one section per group, each with its own form, switches for on/off options, Cancel as a link and Save last, and an acknowledged delete.")
public class SettingsTemplate implements UIComponentFactoryFunction
{
    public static final String  TITLE                  = "Settings";
    public static final String  SUBTITLE               = "Manage your profile, your notifications and your security.";

    public static final String  SAVE_LABEL             = "Save";
    public static final String  CANCEL_LABEL           = "Cancel";

    public static final String  PROFILE_TITLE          = "Profile";
    public static final String  PROFILE_SUBTITLE       = "How you appear to the people you work with.";
    public static final String  NAME_LABEL             = "Display name";
    public static final String  EMAIL_LABEL            = "Email address";
    public static final String  EMAIL_HINT             = "Alerts and the weekly summary are sent here.";
    public static final String  LANGUAGE_LABEL         = "Language";
    public static final String  NAME_REQUIRED          = "Enter a display name.";
    public static final String  EMAIL_INVALID          = "Enter an email address such as name@example.com.";
    public static final String  PROFILE_SAVED          = "Profile saved.";

    public static final String  NOTIFICATIONS_TITLE    = "Notifications";
    public static final String  NOTIFICATIONS_SUBTITLE = "Choose what you are told about, and how.";
    public static final String  ALERTS_LABEL           = "Email me when a pump fails";
    public static final String  ALERTS_HINT            = "Sent within a minute of the fault.";
    public static final String  SUMMARY_LABEL          = "Weekly summary";
    public static final String  SUMMARY_HINT           = "One email on Monday morning.";
    public static final String  PUSH_LABEL             = "Browser notifications";
    public static final String  PUSH_HINT              = "Shown while this application is open.";
    public static final String  NOTIFICATIONS_SAVED    = "Notification settings saved.";

    public static final String  SECURITY_TITLE         = "Security";
    public static final String  SECURITY_SUBTITLE      = "Protect your account.";
    public static final String  TWO_FACTOR_LABEL       = "Two-factor authentication";
    public static final String  TWO_FACTOR_HINT        = "Ask for a code from your authenticator app at every sign-in.";
    public static final String  TIMEOUT_LABEL          = "Sign out after";
    public static final String  SECURITY_SAVED         = "Security settings saved.";

    public static final String  DELETE_TITLE           = "Delete account";
    public static final String  DELETE_SUBTITLE        = "Remove your account for good.";
    public static final String  DELETE_LEAD            = "This cannot be undone.";
    public static final String  DELETE_CONSEQUENCE     = "Your profile, your notification settings and your sign-in will be removed.";
    public static final String  ACKNOWLEDGEMENT_LABEL  = "I understand that this cannot be undone";
    public static final String  ACKNOWLEDGEMENT_NEEDED = "Tick the box to confirm that you understand.";
    public static final String  DELETE_LABEL           = "Delete account";
    public static final String  DELETED_TITLE          = "Account deleted";
    public static final String  DELETED_TEXT           = "Your account was removed. This is a template: nothing was really deleted, and reloading the page starts it again.";

    private static final String NAME_FIELD             = "name";
    private static final String EMAIL_FIELD            = "email";
    private static final String LANGUAGE_FIELD         = "language";
    private static final String ALERTS_FIELD           = "alerts";
    private static final String SUMMARY_FIELD          = "summary";
    private static final String PUSH_FIELD             = "push";
    private static final String TWO_FACTOR_FIELD       = "two-factor";
    private static final String TIMEOUT_FIELD          = "timeout";
    private static final String ACKNOWLEDGED_FIELD     = "acknowledged";

    private static final String PROFILE_KEY            = "settings-profile";
    private static final String NOTIFICATIONS_KEY      = "settings-notifications";
    private static final String SECURITY_KEY           = "settings-security";
    private static final String DELETE_KEY             = "settings-delete";

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        Screen screen = new Screen();
        return factory.newRerenderingContainer()
                      .enableStaticNodeRerendering()
                      .withContent(screen::page);
    }

    /**
     * The server state of one screen: the stored value of every setting, and per group a revision that Cancel raises. It is created in {@link #apply} and so
     * belongs to one served root; each group reads and writes only its own fields.
     */
    private static class Screen
    {
        private String  name      = "Alex Morgan";
        private String  email     = "alex.morgan@example.com";
        private String  language  = "EN";
        private boolean alerts    = true;
        private boolean summary   = false;
        private boolean push      = true;
        private boolean twoFactor = false;
        private String  timeout   = "30";

        private int     profileRevision;
        private int     notificationsRevision;
        private int     securityRevision;
        private int     deleteRevision;
        private boolean deleted;

        private Page page(UIComponentFactory factory)
        {
            Page page = factory.newPage()
                               .withWidth(Page.Width.DEFAULT)
                               .withTitle(TITLE)
                               .withSubtitle(SUBTITLE);
            if (this.deleted)
            {
                return page.addSection(note -> note.withRole(Section.Role.NOTE)
                                                   .withTitle(DELETED_TITLE)
                                                   .addContent(factory.newParagraph()
                                                                      .addNonTranslatedText(DELETED_TEXT)));
            }
            return page.addSection(section -> section.withTitle(PROFILE_TITLE)
                                                     .withSubtitle(PROFILE_SUBTITLE)
                                                     .addContent(this.profileForm(factory)))
                       .addSection(section -> section.withTitle(NOTIFICATIONS_TITLE)
                                                     .withSubtitle(NOTIFICATIONS_SUBTITLE)
                                                     .addContent(this.notificationsForm(factory)))
                       .addSection(section -> section.withTitle(SECURITY_TITLE)
                                                     .withSubtitle(SECURITY_SUBTITLE)
                                                     .addContent(this.securityForm(factory)))
                       .addSection(section -> section.withTitle(DELETE_TITLE)
                                                     .withSubtitle(DELETE_SUBTITLE)
                                                     // the irreversible consequence opens the group, before its form
                                                     .addSection(warning -> warning.withRole(Section.Role.WARNING)
                                                                                   .withTitle(DELETE_LEAD)
                                                                                   .addContent(factory.newParagraph()
                                                                                                      .addNonTranslatedText(DELETE_CONSEQUENCE)))
                                                     .addContent(this.deleteForm(factory)));
        }

        // ---- the groups

        private Form profileForm(UIComponentFactory factory)
        {
            String key = PROFILE_KEY + "-r" + this.profileRevision;
            return factory.newForm()
                          .withContextKey(key)
                          .withButtonRow()
                          .withUIContext((form, uiContext, initialData) ->
                          {
                              Document document = uiContext.getFirstDocument();
                              var name = document.getField(NAME_FIELD + "-" + key);
                              var email = document.getField(EMAIL_FIELD + "-" + key);
                              var language = document.getField(LANGUAGE_FIELD + "-" + key);
                              initialData.setFieldValue(name, this.name);
                              initialData.setFieldValue(email, this.email);
                              initialData.setFieldValue(language, this.language);

                              form.addInputField(input -> input.attachToField(name)
                                                               .withLabel(NAME_LABEL));
                              form.addInputField(input -> input.attachToField(email)
                                                               .withLabel(EMAIL_LABEL)
                                                               .withDescription(EMAIL_HINT));
                              form.addDropdown(dropdown -> dropdown.attachToField(language)
                                                                   .withLabel(LANGUAGE_LABEL)
                                                                   .withOptions(options -> options.addOption("EN", "English")
                                                                                                  .addOption("DE", "Deutsch")
                                                                                                  .addOption("FR", "Francais")));
                              this.addButtons(form, () -> this.profileRevision++, (data, messaging) ->
                              {
                                  String newName = text(data, name);
                                  if (newName.isEmpty())
                                  {
                                      messaging.addValidationMessage(name, Form.ValidationMessageType.INVALID, NAME_REQUIRED);
                                      return;
                                  }
                                  String newEmail = text(data, email);
                                  if (!newEmail.contains("@"))
                                  {
                                      messaging.addValidationMessage(email, Form.ValidationMessageType.INVALID, EMAIL_INVALID);
                                      return;
                                  }
                                  this.name = newName;
                                  this.email = newEmail;
                                  this.language = data.getFieldValue(language)
                                                      .map(Value::asString)
                                                      .orElse(this.language);
                                  messaging.addValidationMessage(name, Form.ValidationMessageType.VALID, PROFILE_SAVED);
                              });
                          });
        }

        private Form notificationsForm(UIComponentFactory factory)
        {
            String key = NOTIFICATIONS_KEY + "-r" + this.notificationsRevision;
            return factory.newForm()
                          .withContextKey(key)
                          .withButtonRow()
                          .withUIContext((form, uiContext, initialData) ->
                          {
                              Document document = uiContext.getFirstDocument();
                              var alerts = document.getField(ALERTS_FIELD + "-" + key);
                              var summary = document.getField(SUMMARY_FIELD + "-" + key);
                              var push = document.getField(PUSH_FIELD + "-" + key);
                              initialData.setFieldValue(alerts, this.alerts);
                              initialData.setFieldValue(summary, this.summary);
                              initialData.setFieldValue(push, this.push);

                              form.addCheckbox(checkbox -> checkbox.attachToField(alerts)
                                                                   .withType(Form.CheckboxFormElement.CheckboxType.SWITCH)
                                                                   .withLabel(ALERTS_LABEL)
                                                                   .withDescription(ALERTS_HINT));
                              form.addCheckbox(checkbox -> checkbox.attachToField(summary)
                                                                   .withType(Form.CheckboxFormElement.CheckboxType.SWITCH)
                                                                   .withLabel(SUMMARY_LABEL)
                                                                   .withDescription(SUMMARY_HINT));
                              form.addCheckbox(checkbox -> checkbox.attachToField(push)
                                                                   .withType(Form.CheckboxFormElement.CheckboxType.SWITCH)
                                                                   .withLabel(PUSH_LABEL)
                                                                   .withDescription(PUSH_HINT));
                              this.addButtons(form, () -> this.notificationsRevision++, (data, messaging) ->
                              {
                                  this.alerts = flag(data, alerts);
                                  this.summary = flag(data, summary);
                                  this.push = flag(data, push);
                                  messaging.addValidationMessage(alerts, Form.ValidationMessageType.VALID, NOTIFICATIONS_SAVED);
                              });
                          });
        }

        private Form securityForm(UIComponentFactory factory)
        {
            String key = SECURITY_KEY + "-r" + this.securityRevision;
            return factory.newForm()
                          .withContextKey(key)
                          .withButtonRow()
                          .withUIContext((form, uiContext, initialData) ->
                          {
                              Document document = uiContext.getFirstDocument();
                              var twoFactor = document.getField(TWO_FACTOR_FIELD + "-" + key);
                              var timeout = document.getField(TIMEOUT_FIELD + "-" + key);
                              initialData.setFieldValue(twoFactor, this.twoFactor);
                              initialData.setFieldValue(timeout, this.timeout);

                              form.addCheckbox(checkbox -> checkbox.attachToField(twoFactor)
                                                                   .withType(Form.CheckboxFormElement.CheckboxType.SWITCH)
                                                                   .withLabel(TWO_FACTOR_LABEL)
                                                                   .withDescription(TWO_FACTOR_HINT));
                              form.addDropdown(dropdown -> dropdown.attachToField(timeout)
                                                                   .withLabel(TIMEOUT_LABEL)
                                                                   .withOptions(options -> options.addOption("15", "15 minutes")
                                                                                                  .addOption("30", "30 minutes")
                                                                                                  .addOption("60", "1 hour")));
                              this.addButtons(form, () -> this.securityRevision++, (data, messaging) ->
                              {
                                  this.twoFactor = flag(data, twoFactor);
                                  this.timeout = data.getFieldValue(timeout)
                                                     .map(Value::asString)
                                                     .orElse(this.timeout);
                                  messaging.addValidationMessage(twoFactor, Form.ValidationMessageType.VALID, SECURITY_SAVED);
                              });
                          });
        }

        // ---- the irreversible setting: after its warning section, an acknowledgement and a danger button that is disabled until the box is ticked

        private Form deleteForm(UIComponentFactory factory)
        {
            String key = DELETE_KEY + "-r" + this.deleteRevision;
            return factory.newForm()
                          .withContextKey(key)
                          .withButtonRow()
                          .withUIContext((f, uiContext, initialData) ->
                          {
                              var acknowledged = uiContext.getFirstDocument()
                                                          .getField(ACKNOWLEDGED_FIELD + "-" + key);
                              f.addCheckbox(checkbox -> checkbox.attachToField(acknowledged)
                                                                .withLabel(ACKNOWLEDGEMENT_LABEL));
                              f.addButton(button -> button.withText(CANCEL_LABEL)
                                                          .withVariant(Form.ButtonFormElement.Variant.LINK)
                                                          .onClick((data, context) ->
                                                          {
                                                              this.deleteRevision++;
                                                              return data;
                                                          }));
                              f.addButton(button -> button.withText(DELETE_LABEL)
                                                          .withVariant(Form.ButtonFormElement.Variant.DANGER)
                                                          .withDisabledUntilChecked(acknowledged)
                                                          .onClick((data, messaging, context) ->
                                                          {
                                                              // the button is disabled until the box is ticked (a convenience of the browser); only this check on the
                                                              // server is a guarantee, so it stays
                                                              if (!flag(data, acknowledged))
                                                              {
                                                                  messaging.addValidationMessage(acknowledged, Form.ValidationMessageType.INVALID, ACKNOWLEDGEMENT_NEEDED);
                                                                  return data;
                                                              }
                                                              this.deleted = true;
                                                              return data;
                                                          }));
                          });
        }

        // ---- the button row shared by the saving groups: Cancel as a link first, the primary Save last

        private void addButtons(Form form, Runnable cancel, SaveHandler save)
        {
            form.addButton(button -> button.withText(CANCEL_LABEL)
                                           .withVariant(Form.ButtonFormElement.Variant.LINK)
                                           .onClick((data, context) ->
                                           {
                                               cancel.run();
                                               return data;
                                           }));
            form.addButton(button -> button.withText(SAVE_LABEL)
                                           .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                           .onClick((data, messaging, context) ->
                                           {
                                               save.save(data, messaging);
                                               return data;
                                           }));
        }

        private static String text(Data data, Document.Field field)
        {
            return data.getFieldValue(field)
                       .map(Value::asString)
                       .map(String::trim)
                       .orElse("");
        }

        private static boolean flag(Data data, Document.Field field)
        {
            return data.getFieldValue(field)
                       .map(Value::asBoolean)
                       .orElse(false);
        }
    }

    /**
     * What Save does for one group: store the group's values or answer with a message
     */
    private static interface SaveHandler
    {
        public void save(Data data, Form.ButtonFormElement.Messaging messaging);
    }
}
