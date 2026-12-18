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
import org.omnaest.react4j.component.master.MasterDetails;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.stattile.StatTile;
import org.omnaest.react4j.component.table.Table;
import org.omnaest.react4j.domain.Badge;
import org.omnaest.react4j.domain.GridContainer.Breakpoint;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Screen template {@code master-detail}: a list of records with one selected, and the selected record's details and edit form beside it. A {@code WIDE}
 * {@link Page} that opens, in this order, with a {@code SUMMARY} section of stat tiles (the number of records in total and per status), then, only while
 * records need attention (here: pending ones), the key message: a {@code WARNING} section (someone must act; use {@code NOTE} when nobody must) whose title is one
 * bold sentence with the count and the entries, followed by one sentence of explanation; with nothing pending there is no message. Then one
 * {@code MasterDetails}: the master pane is a level 1 {@code Section} with a compact table (the name is a link that selects the
 * record, the key attributes city, status and email stand inline in their own columns, the selected row is bold and tinted, every row has an action menu with
 * Edit and Delete, and below the md breakpoint the table becomes stacked records that keep every field); the details pane is a level 1 {@code Section} of
 * role {@code DETAIL} titled with the record's name, holding a description list of the attributes and an edit form whose buttons sit in a button row (Cancel,
 * then Save last: the one filled primary action). The screen opens with the first record selected, so the details and the form are visible at once; only when
 * nothing can be selected (the selected record was deleted) does the details pane show an empty state. On a phone one pane shows at a time and the list is the
 * first one: tapping a name shows its details, and the back action above them returns to the list with the keyboard focus on the record that was selected.
 * <p>
 * <b>How to use it.</b> Copy this one file into your application and change the package. Everything it needs is the React4J API: there is no Spring
 * annotation, no injection and no CSS. Serve it by returning it from {@code ReactUI#addNewComponent(...)}, for example
 * {@code reactUI.addNewComponent(new MasterDetailTemplate())}; to look at it in this workspace, start the {@code react4j-ui-test} application with the Spring
 * profile {@code templates} and the property {@code react4j.template=master-detail}.
 * <p>
 * <b>How to adapt it.</b>
 * <ul>
 * <li>Records: the eight partners are in-memory sample data created per screen ({@link Screen}); replace {@link Partner} and {@link Screen#partners} by your
 * own model and repository. The server state of the screen is the selected id; the part of the screen that depends on it is built inside a rerendering
 * container, so a click rebuilds it.</li>
 * <li>Texts: the constants at the top. The back action's text is yours ("All partners"): it is content, not framework chrome.</li>
 * <li>Form key: the form calls {@code withContextKey(...)} with the record id and a revision, so that selecting another record shows that record's data and a
 * saved or cancelled form starts again from the stored values. Use a key that is stable for the record and unique on the screen.</li>
 * <li>Spans: the list is wider than the details (7 and 5 of 12 from md); a list of many columns may take 8 and 4.</li>
 * <li>Delete here only removes the record and shows a note. A real application asks first: see the {@code crud-list} template for the confirmation.</li>
 * </ul>
 */
@Template(name = "master-detail", intent = "Master-detail screen: a list of records with one selected, its details and an edit form beside it, and one pane at a time with a back action on a phone.")
public class MasterDetailTemplate implements UIComponentFactoryFunction
{
    public static final String TITLE                = "Partners";
    public static final String MASTER_TITLE         = "Partners (%d)";
    public static final String EMPTY_TITLE          = "Select a partner to see and edit it";
    public static final String EMPTY_SECTION_TITLE  = "Partner";
    public static final String BACK_TEXT            = "All partners";
    public static final String SAVE_LABEL           = "Save";
    public static final String CANCEL_LABEL         = "Cancel";
    public static final String EDIT_LABEL           = "Edit";
    public static final String DELETE_LABEL         = "Delete";
    public static final String ACTIONS_LABEL        = "Actions for ";
    public static final String DELETED_NOTE_TITLE   = "Partner deleted";
    public static final String TILE_TOTAL_LABEL     = "Partners";
    public static final String TILE_PENDING_CAPTION = "Need a decision";
    /** The key message: one bold sentence with the count and the entries, as the title of a WARNING section; "%d" is the count and the last "%s" the names. */
    public static final String PENDING_ONE          = "1 partner is pending: %s.";
    public static final String PENDING_MANY         = "%d partners are pending: %s.";
    public static final String PENDING_ADVICE       = "Open each one and set its status to Active or Inactive.";

    public static final String NAME_FIELD           = "name";
    public static final String CITY_FIELD           = "city";
    public static final String EMAIL_FIELD          = "email";
    public static final String STATUS_FIELD         = "status";

    public static final String NAME_LABEL           = "Name";
    public static final String CITY_LABEL           = "City";
    public static final String EMAIL_LABEL          = "Email";
    public static final String STATUS_LABEL         = "Status";

    /** The zero-based index of the email column in the list table (Name, City, Status, Email); it is declared full width in a stacked record. */
    public static final int    EMAIL_COLUMN         = 3;

    public static final String CONTACT_LABEL        = "Contact person";
    public static final String NAME_REQUIRED        = "Enter the name of the partner.";

    public static final int    MASTER_SPAN          = 7;
    public static final int    DETAILS_SPAN         = 5;

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        Screen screen = new Screen();
        // The whole page is built inside one rerendering container: the summary counts and the key message follow the partners' statuses, which a save or a delete
        // changes, so they are rebuilt from the same server state as the list and the details.
        return factory.newRerenderingContainer()
                      .enableStaticNodeRerendering()
                      .withContent(screen::page);
    }

    /**
     * The status of a partner: its label and the {@link Badge} style that shows it (a label always accompanies the colour).
     */
    public static enum Status
    {
        ACTIVE("Active", Badge.Style.SUCCESS), PENDING("Pending", Badge.Style.WARNING), INACTIVE("Inactive", Badge.Style.SECONDARY);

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
    public static class Partner
    {
        private final int id;
        private String    name;
        private String    city;
        private String    email;
        private String    contact;
        private Status    status;
        private int       revision;

        public Partner(int id, String name, String city, Status status, String email, String contact)
        {
            this.id = id;
            this.name = name;
            this.city = city;
            this.status = status;
            this.email = email;
            this.contact = contact;
        }
    }

    /**
     * The server state of one screen: the partners and the selected one. It is created in {@link #apply} and so belongs to one
     * served root.
     */
    private static class Screen
    {
        private final List<Partner> partners   = new ArrayList<>(List.of(new Partner(1, "Aqua Systems GmbH", "Hamburg", Status.ACTIVE, "office@aqua-systems.example", "Lena Fischer"),
                                                                         new Partner(2, "Brandt Pumpen", "Munich", Status.ACTIVE, "info@brandt-pumpen.example", "Jonas Brandt"),
                                                                         new Partner(3, "Cascade Water Ltd", "Bristol", Status.PENDING, "hello@cascade-water.example", "Priya Nair"),
                                                                         new Partner(4, "Delta Flow", "Rotterdam", Status.ACTIVE, "sales@delta-flow.example", "Bram de Vries"),
                                                                         new Partner(5, "Eco Valve SA", "Lyon", Status.INACTIVE, "contact@eco-valve.example", "Claire Moreau"),
                                                                         new Partner(6, "Fontana Impianti", "Turin", Status.ACTIVE, "ufficio@fontana-impianti.example", "Marco Rossi"),
                                                                         new Partner(7, "Grundwasser Nord", "Kiel", Status.PENDING, "kontakt@grundwasser-nord.example", "Tina Schulz"),
                                                                         new Partner(8, "Hydro Partners", "Vienna", Status.ACTIVE, "team@hydro-partners.example", "Paul Weber")));
        /** The screen opens with the first partner selected, so its details and form are visible at once (an empty details pane is for when nothing can be selected). */
        private Integer             selectedId = 1;
        /** Whether a phone shows the details (true after a selection) or the list (after "back"); the selection itself survives "back". */
        private boolean             detailsActive;
        private String              deletedName;

        private Partner selected()
        {
            return this.partners.stream()
                                .filter(partner -> this.selectedId != null && partner.id == this.selectedId)
                                .findFirst()
                                .orElse(null);
        }

        private void select(int id)
        {
            this.selectedId = id;
            this.detailsActive = true;
            this.deletedName = null;
        }

        private void delete(int id)
        {
            this.partners.stream()
                         .filter(partner -> partner.id == id)
                         .findFirst()
                         .ifPresent(partner ->
                         {
                             this.partners.remove(partner);
                             this.deletedName = partner.name;
                             if (this.selectedId != null && this.selectedId == id)
                             {
                                 this.selectedId = null;
                                 this.detailsActive = false;
                             }
                         });
        }

        private Page page(UIComponentFactory factory)
        {
            List<Partner> pending = this.partners.stream()
                                                 .filter(partner -> partner.status == Status.PENDING)
                                                 .toList();
            Page page = factory.newPage()
                               .withWidth(Page.Width.WIDE)
                               .withTitle(TITLE)
                               .addSection(summary -> this.summary(factory, summary, pending.size()));
            if (!pending.isEmpty())
            {
                // The key message comes directly after the summary and opens with one bold sentence: the title of a WARNING section, because someone must act.
                // With nothing pending there is no message.
                page.addSection(warning -> warning.withRole(Section.Role.WARNING)
                                                  .withTitle(this.pendingSentence(pending))
                                                  .addContent(factory.newParagraph()
                                                                     .addNonTranslatedText(PENDING_ADVICE)));
            }
            return page.addContent(this.masterDetails(factory));
        }

        // ---- summary first: the number of partners per status

        private void summary(UIComponentFactory factory, Section summary, int pending)
        {
            summary.withRole(Section.Role.SUMMARY);
            summary.addContent(factory.newStatTile()
                                      .withLabel(TILE_TOTAL_LABEL)
                                      .withValue(String.valueOf(this.partners.size())));
            summary.addContent(factory.newStatTile()
                                      .withLabel(Status.ACTIVE.label)
                                      .withValue(String.valueOf(this.count(Status.ACTIVE))));
            // the tone is given where it carries meaning: only the tile that asks for action
            summary.addContent(factory.newStatTile()
                                      .withLabel(Status.PENDING.label)
                                      .withValue(String.valueOf(pending))
                                      .withCaption(pending > 0 ? TILE_PENDING_CAPTION : null)
                                      .withIcon(pending > 0 ? StandardIcon.WARNING : StandardIcon.CHECK)
                                      .withTone(pending > 0 ? StatTile.Tone.WARNING : StatTile.Tone.NEUTRAL));
            summary.addContent(factory.newStatTile()
                                      .withLabel(Status.INACTIVE.label)
                                      .withValue(String.valueOf(this.count(Status.INACTIVE))));
        }

        private long count(Status status)
        {
            return this.partners.stream()
                                .filter(partner -> partner.status == status)
                                .count();
        }

        /** One short sentence with the count and the entries: "2 partners are pending: Cascade Water Ltd and Grundwasser Nord." */
        private String pendingSentence(List<Partner> pending)
        {
            List<String> names = pending.stream()
                                        .map(partner -> partner.name)
                                        .toList();
            String list = names.size() == 1 ? names.get(0) : String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
            return names.size() == 1 ? String.format(PENDING_ONE, list) : String.format(PENDING_MANY, names.size(), list);
        }

        private UIComponent<?> masterDetails(UIComponentFactory factory)
        {
            Partner selected = this.selected();
            return factory.newMasterDetails()
                          .withActivePane(selected != null && this.detailsActive ? MasterDetails.Pane.DETAILS : MasterDetails.Pane.MASTER)
                          .withBackAction(BACK_TEXT, () -> this.detailsActive = false)
                          .withMasterContainer((master, uiContext) -> master.withColumnSpan(MASTER_SPAN)
                                                                            .withContent(this.masterSection(factory, selected)))
                          .withDetailsContainer((details, uiContext) -> details.withColumnSpan(DETAILS_SPAN)
                                                                               .withContent(selected != null ? this.detailSection(factory, selected) : this.emptySection(factory)));
        }

        private Section masterSection(UIComponentFactory factory, Partner selected)
        {
            Section section = factory.newSection()
                                     .withTitle(String.format(MASTER_TITLE, this.partners.size()));
            if (this.deletedName != null)
            {
                section.addSection(note -> note.withRole(Section.Role.NOTE)
                                               .withTitle(DELETED_NOTE_TITLE)
                                               .addContent(factory.newParagraph()
                                                                  .addNonTranslatedText(this.deletedName + " was removed from the list.")));
            }
            Table table = factory.newTable()
                                 .withColumnTitles(NAME_LABEL, CITY_LABEL, STATUS_LABEL, EMAIL_LABEL)
                                 .withDensity(Table.Density.COMPACT)
                                 .withHover(true)
                                 .withStackedBelow(Breakpoint.MD)
                                 // the email column (index 3) takes the whole width of a stacked record: a half-width slot wrapped an address in the middle of a word
                                 .withStackedFullWidthColumns(EMAIL_COLUMN);
            for (Partner partner : this.partners)
            {
                table.addRow(row -> row.withSelected(selected != null && selected.id == partner.id)
                                       .addCell(cell -> cell.withLink(partner.name, () -> this.select(partner.id)))
                                       .addCellContent(inner -> inner.newText()
                                                                     .addNonTranslatedText(partner.city))
                                       .addCellContent(inner -> this.statusBadge(inner, partner.status))
                                       .addCellContent(inner -> inner.newText()
                                                                     .addNonTranslatedText(partner.email))
                                       .withActions(ACTIONS_LABEL + partner.name, menu -> menu.addItem(item -> item.withText(EDIT_LABEL)
                                                                                                                   .onClick(() -> this.select(partner.id)))
                                                                                              .addItem(item -> item.withText(DELETE_LABEL)
                                                                                                                   .onClick(() -> this.delete(partner.id)))));
            }
            return section.addContent(table);
        }

        private Badge statusBadge(UIComponentFactory factory, Status status)
        {
            return factory.newBadge()
                          .withText(status.label)
                          .withStyle(status.style);
        }

        private Section detailSection(UIComponentFactory factory, Partner partner)
        {
            return factory.newSection()
                          .withRole(Section.Role.DETAIL)
                          .withTitle(partner.name)
                          .addContent(factory.newDescriptionList()
                                             .addItem(NAME_LABEL, partner.name)
                                             .addItem(STATUS_LABEL, this.statusBadge(factory, partner.status))
                                             .addItem(CITY_LABEL, partner.city)
                                             .addItem(EMAIL_LABEL, partner.email)
                                             .addItem(CONTACT_LABEL, partner.contact))
                          .addContent(this.form(factory, partner));
        }

        private Form form(UIComponentFactory factory, Partner partner)
        {
            String key = "partner-" + partner.id + "-r" + partner.revision;
            // The browser sends the data of every context it holds with each event, and the server merges it by FIELD NAME into the form it renders next. A field named
            // the same for every partner would therefore carry the previous partner's typed values into the next form (and into a Cancel that starts again), so the field
            // names carry the form key too: one record revision, one set of fields. This is a workaround for kanban ab00fd37 (parked: a form with an explicit context
            // key should be excluded from that merge); drop the suffix when that card is fixed.
            String suffix = "-" + key;
            return factory.newForm()
                          .withContextKey(key)
                          .withButtonRow()
                          .withUIContext((form, uiContext, initialData) ->
                          {
                              var name = uiContext.getFirstDocument()
                                                  .getField(NAME_FIELD + suffix);
                              var city = uiContext.getFirstDocument()
                                                  .getField(CITY_FIELD + suffix);
                              var email = uiContext.getFirstDocument()
                                                   .getField(EMAIL_FIELD + suffix);
                              var status = uiContext.getFirstDocument()
                                                    .getField(STATUS_FIELD + suffix);
                              initialData.setFieldValue(name, partner.name);
                              initialData.setFieldValue(city, partner.city);
                              initialData.setFieldValue(email, partner.email);
                              initialData.setFieldValue(status, partner.status.name());

                              form.addInputField(input -> input.attachToField(name)
                                                               .withLabel(NAME_LABEL));
                              form.addInputField(input -> input.attachToField(city)
                                                               .withLabel(CITY_LABEL));
                              form.addInputField(input -> input.attachToField(email)
                                                               .withLabel(EMAIL_LABEL));
                              form.addDropdown(dropdown -> dropdown.attachToField(status)
                                                                   .withLabel(STATUS_LABEL)
                                                                   .withOptions(options ->
                                                                   {
                                                                       for (Status option : Status.values())
                                                                       {
                                                                           options.addOption(option.name(), option.label);
                                                                       }
                                                                   }));
                              form.addButton(button -> button.withText(CANCEL_LABEL)
                                                             .withVariant(Form.ButtonFormElement.Variant.LINK)
                                                             .onClick((data, messaging, context) ->
                                                             {
                                                                 partner.revision++;
                                                                 return data;
                                                             }));
                              form.addButton(button -> button.withText(SAVE_LABEL)
                                                             .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                                             .onClick((data, messaging, context) ->
                                                             {
                                                                 String newName = data.getFieldValue(name)
                                                                                      .map(Value::asString)
                                                                                      .map(String::trim)
                                                                                      .orElse("");
                                                                 if (newName.isEmpty())
                                                                 {
                                                                     messaging.addValidationMessage(name, Form.ValidationMessageType.INVALID, NAME_REQUIRED);
                                                                     return data;
                                                                 }
                                                                 partner.name = newName;
                                                                 partner.city = data.getFieldValue(city)
                                                                                    .map(Value::asString)
                                                                                    .orElse(partner.city);
                                                                 partner.email = data.getFieldValue(email)
                                                                                     .map(Value::asString)
                                                                                     .orElse(partner.email);
                                                                 partner.status = data.getFieldValue(status)
                                                                                      .map(Value::asString)
                                                                                      .map(Status::valueOf)
                                                                                      .orElse(partner.status);
                                                                 partner.revision++;
                                                                 return data;
                                                             }));
                          });
        }

        private Section emptySection(UIComponentFactory factory)
        {
            return factory.newSection()
                          .withRole(Section.Role.DETAIL)
                          .withTitle(EMPTY_SECTION_TITLE)
                          .addContent(factory.newEmptyState()
                                             .withIcon(StandardIcon.USER)
                                             .withTitle(EMPTY_TITLE));
        }
    }
}
