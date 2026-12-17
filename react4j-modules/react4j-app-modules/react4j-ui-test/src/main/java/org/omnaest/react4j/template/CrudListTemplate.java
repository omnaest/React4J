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

import java.util.ArrayList;
import java.util.List;

import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.table.Table;
import org.omnaest.react4j.domain.Badge;
import org.omnaest.react4j.domain.Button;
import org.omnaest.react4j.domain.GridContainer.Breakpoint;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.Modal;
import org.omnaest.react4j.domain.Text;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Screen template {@code crud-list}: a list of records that can be created, edited and deleted. A {@code WIDE} {@link Page} "Pumps" whose header action is the
 * primary "New pump" button, holding one level 1 {@code Section} with a compact table: the name is a link that opens the editor, every key attribute (location,
 * status, flow, last service) stands inline in its own column, every row has an action menu with Edit and Delete, and below the md breakpoint the table becomes
 * stacked records that keep every field. Edit and New open a modal form (Cancel as a link, Save as the primary button, last). Delete opens a small modal that
 * names the pump, states the consequence with a bold lead and asks for an acknowledgement before the danger button deletes. With no pumps left the section
 * shows an empty state with the same "New pump" action.
 * <p>
 * <b>How to use it.</b> Copy this one file into your application and change the package. Everything it needs is the React4J API: there is no Spring
 * annotation, no injection and no CSS. Serve it by returning it from {@code ReactUI#addNewComponent(...)}, for example
 * {@code reactUI.addNewComponent(new CrudListTemplate())}; to look at it in this workspace, start the {@code react4j-ui-test} application with the Spring
 * profile {@code templates} and the property {@code react4j.template=crud-list}.
 * <p>
 * <b>How to adapt it.</b>
 * <ul>
 * <li>Records: the eight pumps are in-memory sample data created per screen ({@link Screen}); replace {@link Pump} and {@link Screen#pumps} by your own model
 * and repository. The server state of the screen (the pump being edited, the pump being deleted, the name of the last deleted one) is held in {@link Screen};
 * everything that depends on it is built inside a rerendering container, so a click rebuilds it.</li>
 * <li>Texts: the constants at the top.</li>
 * <li><b>One container for the whole screen.</b> An event refreshes only the rerendering container that encloses the control that raised it, so the screen,
 * its page header with the "New pump" action included, is built inside one container; that is also what lets the subtitle show the live count. Keep every
 * control that changes the state inside it.</li>
 * <li><b>The acknowledgement of an irreversible action.</b> The delete form carries a checkbox, and the Delete button is disabled until it is ticked
 * ({@code Form.ButtonFormElement#withDisabledUntilChecked}). The check in the click handler stays: an unticked click that reaches the server answers with a
 * validation message on the checkbox. Keep it there, on the server, whatever the browser shows.</li>
 * <li>Keep the bold lead of the warning ("This cannot be undone.") and name the record in it: it is the sentence people read before they decide.</li>
 * </ul>
 */
@Template(name = "crud-list", intent = "Create, edit and delete a list of records: a table with name links and a row menu, a modal editor, a delete confirmation with an acknowledgement, and an empty state.")
public class CrudListTemplate implements UIComponentFactoryFunction
{
    public static final String  TITLE                  = "Pumps";
    public static final String  SUBTITLE               = "%d in total, with their status and last service.";
    public static final String  SECTION_TITLE          = "Pumps (%d)";
    public static final String  NEW_LABEL              = "New pump";
    public static final String  EDIT_LABEL             = "Edit";
    public static final String  DELETE_LABEL           = "Delete";
    public static final String  SAVE_LABEL             = "Save";
    public static final String  CANCEL_LABEL           = "Cancel";
    public static final String  ACTIONS_LABEL          = "Actions for ";
    public static final String  EDIT_TITLE             = "Edit %s";
    public static final String  NEW_TITLE              = "New pump";
    public static final String  DELETE_TITLE           = "Delete %s?";
    public static final String  DELETE_LEAD            = "This cannot be undone.";
    public static final String  DELETE_CONSEQUENCE     = " %s and its service history will be removed.";
    public static final String  ACKNOWLEDGEMENT_LABEL  = "I understand that this cannot be undone";
    public static final String  ACKNOWLEDGEMENT_NEEDED = "Tick the box to confirm that you understand.";
    public static final String  DELETED_NOTE_TITLE     = "Pump deleted";
    public static final String  DELETED_NOTE_TEXT      = "%s and its service history were removed.";
    public static final String  EMPTY_TITLE            = "No pumps yet";
    public static final String  EMPTY_TEXT             = "Add a pump to start monitoring it.";

    public static final String  NAME_LABEL             = "Name";
    public static final String  LOCATION_LABEL         = "Location";
    public static final String  STATUS_LABEL           = "Status";
    public static final String  FLOW_LABEL             = "Flow (l/s)";
    public static final String  FLOW_COLUMN_LABEL      = "Flow";
    public static final String  SERVICE_LABEL          = "Last service";
    public static final String  SERVICE_FORMAT_HINT    = "Format: YYYY-MM-DD";
    public static final String  NAME_REQUIRED          = "Enter the name of the pump.";
    public static final String  FLOW_INVALID           = "Enter the flow as a number, for example 12.5.";

    private static final String NAME_FIELD             = "name";
    private static final String LOCATION_FIELD         = "location";
    private static final String STATUS_FIELD           = "status";
    private static final String FLOW_FIELD             = "flow";
    private static final String SERVICE_FIELD          = "service";
    private static final String ACKNOWLEDGED_FIELD     = "acknowledged";

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        Screen screen = new Screen();
        // The WHOLE screen, the page header included, is built inside one rerendering container: an event only refreshes the container that encloses the control
        // which raised it, so a "New pump" button in the page header outside any container would change the server state and show nothing. It also lets the
        // subtitle carry the live count.
        return factory.newRerenderingContainer()
                      .enableStaticNodeRerendering()
                      .withContent(screen::content);
    }

    /**
     * The status of a pump: its label and the {@link Badge} style that shows it (a label always accompanies the colour).
     */
    public static enum Status
    {
        RUNNING("Running", Badge.Style.SUCCESS), MAINTENANCE("Maintenance", Badge.Style.WARNING), FAULT("Fault", Badge.Style.DANGER), STOPPED("Stopped", Badge.Style.SECONDARY);

        private final String      label;
        private final Badge.Style style;

        private Status(String label, Badge.Style style)
        {
            this.label = label;
            this.style = style;
        }
    }

    /**
     * One record of the sample data
     */
    public static class Pump
    {
        private final int id;
        private String    name;
        private String    location;
        private Status    status;
        private String    flow;
        private String    lastService;

        public Pump(int id, String name, String location, Status status, String flow, String lastService)
        {
            this.id = id;
            this.name = name;
            this.location = location;
            this.status = status;
            this.flow = flow;
            this.lastService = lastService;
        }
    }

    /**
     * The server state of one screen. It is created in {@link #apply} and so belongs to one served root.
     */
    private static class Screen
    {
        private final List<Pump> pumps  = new ArrayList<>(List.of(new Pump(1, "Pump 1", "Boiler room", Status.RUNNING, "12.4", "2026-09-14"),
                                                                  new Pump(2, "Pump 2", "Boiler room", Status.RUNNING, "11.8", "2026-10-02"),
                                                                  new Pump(3, "Pump 3", "Cooling loop", Status.MAINTENANCE, "0.0", "2026-11-21"),
                                                                  new Pump(4, "Pump 4", "Cooling loop", Status.RUNNING, "8.2", "2026-08-30"),
                                                                  new Pump(5, "Pump 5", "Well house", Status.FAULT, "0.0", "2026-07-05"),
                                                                  new Pump(6, "Pump 6", "Well house", Status.RUNNING, "15.1", "2026-10-19"),
                                                                  new Pump(7, "Pump 7", "Basement", Status.STOPPED, "0.0", "2026-06-12"),
                                                                  new Pump(8, "Pump 8", "Basement", Status.RUNNING, "6.9", "2026-11-03")));
        private int              nextId = 9;
        /** The pump the editor shows, or null: with {@link #creating} it says whether the editor is open. */
        private Pump             editing;
        private boolean          creating;
        private Pump             deleting;
        private String           deletedName;
        /** Counts every opening of an editor or a delete form, so that each opening is a form of its own (see {@link #editKey}). */
        private int              openings;

        private void openNew()
        {
            this.openings++;
            this.creating = true;
            this.editing = null;
            this.deleting = null;
            this.deletedName = null;
        }

        private void openEdit(Pump pump)
        {
            this.openings++;
            this.creating = false;
            this.editing = pump;
            this.deleting = null;
            this.deletedName = null;
        }

        private void openDelete(Pump pump)
        {
            this.openings++;
            this.creating = false;
            this.editing = null;
            this.deleting = pump;
            this.deletedName = null;
        }

        private void closeDialogs()
        {
            this.creating = false;
            this.editing = null;
            this.deleting = null;
        }

        private UIComponent<?> content(UIComponentFactory factory)
        {
            var composite = factory.newComposite()
                                   .addComponent(this.page(factory));
            if (this.creating || this.editing != null)
            {
                composite.addComponent(this.editModal(factory));
            }
            if (this.deleting != null)
            {
                composite.addComponent(this.deleteModal(factory, this.deleting));
            }
            return composite;
        }

        private Page page(UIComponentFactory factory)
        {
            return factory.newPage()
                          .withWidth(Page.Width.WIDE)
                          .withTitle(TITLE)
                          .withSubtitle(String.format(SUBTITLE, this.pumps.size()))
                          .addAction(factory.newButton()
                                            .withName(NEW_LABEL)
                                            .withIcon(StandardIcon.ADD)
                                            .withStyle(Button.Style.PRIMARY)
                                            .onClick(this::openNew))
                          .addContent(this.listSection(factory));
        }

        private Section listSection(UIComponentFactory factory)
        {
            Section section = factory.newSection()
                                     .withTitle(String.format(SECTION_TITLE, this.pumps.size()));
            if (this.deletedName != null)
            {
                section.addSection(note -> note.withRole(Section.Role.NOTE)
                                               .withTitle(DELETED_NOTE_TITLE)
                                               .addContent(factory.newParagraph()
                                                                  .addNonTranslatedText(String.format(DELETED_NOTE_TEXT, this.deletedName))));
            }
            if (this.pumps.isEmpty())
            {
                return section.addContent(factory.newEmptyState()
                                                 .withIcon(StandardIcon.ADD)
                                                 .withTitle(EMPTY_TITLE)
                                                 .withText(EMPTY_TEXT)
                                                 .withAction(factory.newButton()
                                                                    .withName(NEW_LABEL)
                                                                    .withStyle(Button.Style.PRIMARY)
                                                                    .onClick(this::openNew)));
            }
            Table table = factory.newTable()
                                 .withColumnTitles(NAME_LABEL, LOCATION_LABEL, STATUS_LABEL, FLOW_COLUMN_LABEL, SERVICE_LABEL)
                                 .withDensity(Table.Density.COMPACT)
                                 .withHover(true)
                                 .withStackedBelow(Breakpoint.MD);
            for (Pump pump : this.pumps)
            {
                table.addRow(row -> row.addCell(cell -> cell.withLink(pump.name, () -> this.openEdit(pump)))
                                       .addCellContent(inner -> inner.newText()
                                                                     .addNonTranslatedText(pump.location))
                                       .addCellContent(inner -> inner.newBadge()
                                                                     .withText(pump.status.label)
                                                                     .withStyle(pump.status.style))
                                       .addCellContent(inner -> inner.newText()
                                                                     .addNonTranslatedText(pump.flow + " l/s"))
                                       .addCellContent(inner -> inner.newText()
                                                                     .addNonTranslatedText(pump.lastService))
                                       .withActions(ACTIONS_LABEL + pump.name, menu -> menu.addItem(item -> item.withText(EDIT_LABEL)
                                                                                                                .onClick(() -> this.openEdit(pump)))
                                                                                           .addItem(item -> item.withText(DELETE_LABEL)
                                                                                                                .onClick(() -> this.openDelete(pump)))));
            }
            return section.addContent(table);
        }

        // ---- edit and new

        private Modal editModal(UIComponentFactory factory)
        {
            return factory.newModal()
                          .withTitle(this.creating ? NEW_TITLE : String.format(EDIT_TITLE, this.editing.name))
                          .withVisible(true)
                          .withCentered(true)
                          .onClose(this::closeDialogs)
                          .withContent(this.editForm(factory, this.creating ? null : this.editing));
        }

        private Form editForm(UIComponentFactory factory, Pump existing)
        {
            // One key per opening, and the key in the field names too. The browser sends the data of every context it holds with each event and the server merges it
            // by FIELD NAME into the form it renders next, so the same field names in two forms would carry the typed values of the one into the other (kanban
            // ab00fd37, parked: a form with an explicit context key should be excluded from that merge). Until it is fixed, every opening is a set of fields of its own.
            String key = "pump-" + (existing == null ? "new" : existing.id) + "-o" + this.openings;
            String suffix = "-" + key;
            return factory.newForm()
                          .withContextKey(key)
                          .withButtonRow()
                          .withUIContext((form, uiContext, initialData) ->
                          {
                              Document document = uiContext.getFirstDocument();
                              var name = document.getField(NAME_FIELD + suffix);
                              var location = document.getField(LOCATION_FIELD + suffix);
                              var status = document.getField(STATUS_FIELD + suffix);
                              var flow = document.getField(FLOW_FIELD + suffix);
                              var service = document.getField(SERVICE_FIELD + suffix);
                              if (existing != null)
                              {
                                  initialData.setFieldValue(name, existing.name);
                                  initialData.setFieldValue(location, existing.location);
                                  initialData.setFieldValue(status, existing.status.name());
                                  initialData.setFieldValue(flow, existing.flow);
                                  initialData.setFieldValue(service, existing.lastService);
                              }
                              else
                              {
                                  initialData.setFieldValue(status, Status.RUNNING.name());
                              }

                              form.addInputField(input -> input.attachToField(name)
                                                               .withLabel(NAME_LABEL));
                              form.addInputField(input -> input.attachToField(location)
                                                               .withLabel(LOCATION_LABEL));
                              form.addDropdown(dropdown -> dropdown.attachToField(status)
                                                                   .withLabel(STATUS_LABEL)
                                                                   .withOptions(options ->
                                                                   {
                                                                       for (Status option : Status.values())
                                                                       {
                                                                           options.addOption(option.name(), option.label);
                                                                       }
                                                                   }));
                              form.addInputField(input -> input.attachToField(flow)
                                                               .withLabel(FLOW_LABEL));
                              form.addInputField(input -> input.attachToField(service)
                                                               .withLabel(SERVICE_LABEL)
                                                               .withDescription(SERVICE_FORMAT_HINT));
                              form.addButton(button -> button.withText(CANCEL_LABEL)
                                                             .withVariant(Form.ButtonFormElement.Variant.LINK)
                                                             .onClick((data, context) ->
                                                             {
                                                                 this.closeDialogs();
                                                                 return data;
                                                             }));
                              form.addButton(button -> button.withText(SAVE_LABEL)
                                                             .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                                             .onClick((data, messaging, context) ->
                                                             {
                                                                 String newName = text(data, name);
                                                                 if (newName.isEmpty())
                                                                 {
                                                                     messaging.addValidationMessage(name, Form.ValidationMessageType.INVALID, NAME_REQUIRED);
                                                                     return data;
                                                                 }
                                                                 String newFlow = text(data, flow);
                                                                 if (!isNumber(newFlow))
                                                                 {
                                                                     messaging.addValidationMessage(flow, Form.ValidationMessageType.INVALID, FLOW_INVALID);
                                                                     return data;
                                                                 }
                                                                 Pump target = existing != null ? existing : new Pump(this.nextId++, newName, "", Status.RUNNING, newFlow, "");
                                                                 target.name = newName;
                                                                 target.location = text(data, location);
                                                                 target.status = data.getFieldValue(status)
                                                                                     .map(Value::asString)
                                                                                     .map(Status::valueOf)
                                                                                     .orElse(Status.RUNNING);
                                                                 target.flow = newFlow;
                                                                 target.lastService = text(data, service);
                                                                 if (existing == null)
                                                                 {
                                                                     this.pumps.add(target);
                                                                 }
                                                                 this.closeDialogs();
                                                                 return data;
                                                             }));
                          });
        }

        // ---- delete with an acknowledgement

        private Modal deleteModal(UIComponentFactory factory, Pump pump)
        {
            return factory.newModal()
                          .withTitle(String.format(DELETE_TITLE, pump.name))
                          .withSize(Modal.Size.SMALL)
                          .withVisible(true)
                          .withCentered(true)
                          .onClose(this::closeDialogs)
                          .withContent(factory.newComposite()
                                              .addComponent(factory.newParagraph()
                                                                   .addComponent(factory.newText()
                                                                                        .addNonTranslatedText(DELETE_LEAD)
                                                                                        .withEmphasis(Text.Emphasis.BOLD))
                                                                   .addNonTranslatedText(String.format(DELETE_CONSEQUENCE, pump.name)))
                                              .addComponent(this.deleteForm(factory, pump)));
        }

        private Form deleteForm(UIComponentFactory factory, Pump pump)
        {
            String key = "delete-pump-" + pump.id + "-o" + this.openings;
            return factory.newForm()
                          .withContextKey(key)
                          .withButtonRow()
                          .withUIContext((form, uiContext, initialData) ->
                          {
                              var acknowledged = uiContext.getFirstDocument()
                                                          .getField(ACKNOWLEDGED_FIELD + "-" + key);
                              form.addCheckbox(checkbox -> checkbox.attachToField(acknowledged)
                                                                   .withLabel(ACKNOWLEDGEMENT_LABEL));
                              form.addButton(button -> button.withText(CANCEL_LABEL)
                                                             .withVariant(Form.ButtonFormElement.Variant.LINK)
                                                             .onClick((data, context) ->
                                                             {
                                                                 this.closeDialogs();
                                                                 return data;
                                                             }));
                              form.addButton(button -> button.withText(DELETE_LABEL)
                                                             .withVariant(Form.ButtonFormElement.Variant.DANGER)
                                                             .withDisabledUntilChecked(acknowledged)
                                                             .onClick((data, messaging, context) ->
                                                             {
                                                                 boolean ticked = data.getFieldValue(acknowledged)
                                                                                      .map(Value::asBoolean)
                                                                                      .orElse(false);
                                                                 if (!ticked)
                                                                 {
                                                                     messaging.addValidationMessage(acknowledged, Form.ValidationMessageType.INVALID, ACKNOWLEDGEMENT_NEEDED);
                                                                     return data;
                                                                 }
                                                                 this.pumps.remove(pump);
                                                                 this.deletedName = pump.name;
                                                                 this.closeDialogs();
                                                                 return data;
                                                             }));
                          });
        }

        private static String text(Data data, Document.Field field)
        {
            return data.getFieldValue(field)
                       .map(Value::asString)
                       .map(String::trim)
                       .orElse("");
        }

        private static boolean isNumber(String text)
        {
            try
            {
                Double.parseDouble(text);
                return true;
            }
            catch (NumberFormatException e)
            {
                return false;
            }
        }
    }
}
