package org.omnaest.react4j.jlite.jtp;

import java.util.ArrayList;
import java.util.List;

import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.domain.Badge;
import org.omnaest.react4j.domain.Button;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.context.document.Document.Field;
import org.omnaest.react4j.domain.context.ui.UIContext;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Master-detail screen for managing business partners: a table of partners on the left, an edit form for the selected partner on the right. Before a
 * partner is selected the right side says what to do. State (selection and the partners) is held server side; the part that depends on it is rebuilt
 * inside a rerendering container.
 */
public class PartnerManagementScreen implements UIComponentFactoryFunction
{
    public static final String TITLE    = "Business partners";
    public static final String SUBTITLE = "Select a partner from the list to edit its details.";

    private static final String NAME_FIELD   = "partnerName";
    private static final String CITY_FIELD   = "partnerCity";
    private static final String EMAIL_FIELD  = "partnerEmail";
    private static final String ACTIVE_FIELD = "partnerActive";

    /** One business partner. */
    public static class Partner
    {
        private final int id;
        private String    name;
        private String    city;
        private String    email;
        private boolean   active;

        public Partner(int id, String name, String city, String email, boolean active)
        {
            this.id = id;
            this.name = name;
            this.city = city;
            this.email = email;
            this.active = active;
        }
    }

    private final List<Partner> partners = new ArrayList<>(List.of(new Partner(1, "Acme Logistics GmbH", "Hamburg", "contact@acme-logistics.example", true),
                                                                   new Partner(2, "Brightwave Energy AG", "Zurich", "office@brightwave.example", true),
                                                                   new Partner(3, "Cobalt Components Ltd", "Manchester", "sales@cobalt-components.example", false),
                                                                   new Partner(4, "Delta Foods SA", "Lyon", "info@deltafoods.example", true),
                                                                   new Partner(5, "Evergreen Consulting", "Vienna", "hello@evergreen.example", true),
                                                                   new Partner(6, "Fjord Marine AS", "Bergen", "post@fjordmarine.example", false),
                                                                   new Partner(7, "Granite Works BV", "Rotterdam", "orders@graniteworks.example", true),
                                                                   new Partner(8, "Helix Biotech Srl", "Milan", "partners@helixbiotech.example", false)));

    /** Id of the selected partner, or null while nothing is selected. */
    private volatile Integer selectedId = null;

    public PartnerManagementScreen()
    {
        super();
    }

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(TITLE)
                      .withSubtitle(SUBTITLE)
                      .addContent(factory.newRerenderingContainer()
                                         .enableStaticNodeRerendering()
                                         .withContent(this::createMasterDetails));
    }

    private UIComponent<?> createMasterDetails(UIComponentFactory factory)
    {
        return factory.newMasterDetails()
                      .withMasterContainer((master, uiContext) -> master.withColumnSpan(7)
                                                                        .withContent(this.createPartnerTable(factory)))
                      .withDetailsContainer((details, uiContext) -> details.withColumnSpan(5)
                                                                           .withContent(this.createDetails(factory)));
    }

    private UIComponent<?> createPartnerTable(UIComponentFactory factory)
    {
        return factory.newCard()
                      .withTitle("Partners (" + this.partners.size() + ")")
                      .withContent(factory.newTable()
                                          .withColumnTitles("Partner", "Status", "Action")
                                          .addRows(this.partners.stream(), (row, partner) ->
                                          {
                                              boolean selected = this.isSelected(partner);
                                              row.addCell(cell -> cell.withContent(factory.newComposite()
                                                                                          .addComponent(factory.newParagraph()
                                                                                                               .addText(partner.name)
                                                                                                               .withBoldStyle(selected))
                                                                                          .addComponent(factory.newParagraph()
                                                                                                               .addText(partner.city))));
                                              row.addCell(cell -> cell.withContent(factory.newBadge()
                                                                                          .withText(partner.active ? "Active" : "Inactive")
                                                                                          .withStyle(partner.active ? Badge.Style.SUCCESS : Badge.Style.SECONDARY)));
                                              row.addCell(cell -> cell.withContent(factory.newButton()
                                                                                          .withName("Edit")
                                                                                          .withAriaLabel("Edit " + partner.name + (selected ? " (currently editing)" : ""))
                                                                                          .withStyle(selected ? Button.Style.PRIMARY : Button.Style.SECONDARY)
                                                                                          .onClick(() -> this.selectedId = partner.id)));
                                          }));
    }

    private UIComponent<?> createDetails(UIComponentFactory factory)
    {
        Partner selected = this.getSelected();
        if (selected == null)
        {
            return factory.newCard()
                          .withTitle("No partner selected")
                          .withContent(factory.newParagraph()
                                              .addText("Choose \"Edit\" on a partner in the list to change its name, city, email and status."));
        }
        return factory.newCard()
                      .withTitle("Edit partner")
                      .withSubTitle(selected.name)
                      .withContent(factory.newForm()
                                          .withUIContext((form, uiContext, initialData) -> this.fillForm(form, uiContext, initialData, selected)));
    }

    private void fillForm(Form form, UIContext uiContext, Data initialData, Partner partner)
    {
        // one client-side form state per partner: the client keeps the first data it saw for a context id, so switching partners needs a new id
        uiContext.withId("partner-form-" + partner.id);
        Document document = uiContext.getFirstDocument();
        form.attachTo(document);
        Field nameField = document.getField(NAME_FIELD);
        Field cityField = document.getField(CITY_FIELD);
        Field emailField = document.getField(EMAIL_FIELD);
        Field activeField = document.getField(ACTIVE_FIELD);

        initialData.setFieldValue(nameField, partner.name);
        initialData.setFieldValue(cityField, partner.city);
        initialData.setFieldValue(emailField, partner.email);
        initialData.setFieldValue(activeField, partner.active);

        form.addInputField(input -> input.attachToField(nameField)
                                         .withLabel("Name"));
        form.addInputField(input -> input.attachToField(cityField)
                                         .withLabel("City"));
        form.addInputField(input -> input.attachToField(emailField)
                                         .withLabel("Email")
                                         .withDescription("Used for all correspondence with this partner."));
        form.addCheckbox(checkbox -> checkbox.attachToField(activeField)
                                             .withLabel("Active")
                                             .withDescription("Inactive partners are kept but receive no new orders.")
                                             .withType(Form.CheckboxFormElement.CheckboxType.SWITCH)
                                             .withInitialValue(partner.active));
        form.addButton(button -> button.attachTo(document)
                                       .withText("Save")
                                       .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                       .onClick((data, messaging, context) ->
                                       {
                                           String name = data.getFieldValue(nameField)
                                                             .map(Value::asString)
                                                             .map(String::trim)
                                                             .orElse("");
                                           String city = data.getFieldValue(cityField)
                                                             .map(Value::asString)
                                                             .map(String::trim)
                                                             .orElse("");
                                           String email = data.getFieldValue(emailField)
                                                              .map(Value::asString)
                                                              .map(String::trim)
                                                              .orElse("");
                                           boolean active = data.getFieldValue(activeField)
                                                                .map(Value::asBoolean)
                                                                .orElse(false);

                                           boolean valid = true;
                                           if (name.isEmpty())
                                           {
                                               messaging.addValidationMessage(nameField, Form.ValidationMessageType.INVALID, "Enter the partner's name.");
                                               valid = false;
                                           }
                                           if (!email.contains("@"))
                                           {
                                               messaging.addValidationMessage(emailField, Form.ValidationMessageType.INVALID, "Enter a valid email address, for example name@company.example.");
                                               valid = false;
                                           }
                                           if (valid)
                                           {
                                               partner.name = name;
                                               partner.city = city;
                                               partner.email = email;
                                               partner.active = active;
                                               messaging.addValidationMessage(nameField, Form.ValidationMessageType.VALID, "Saved.");
                                           }
                                           return data;
                                       }));
        form.addButton(button -> button.attachTo(document)
                                       .withText("Cancel")
                                       .withVariant(Form.ButtonFormElement.Variant.SECONDARY)
                                       .withOutline()
                                       .onClick((data, context) ->
                                       {
                                           this.selectedId = null;
                                           return data;
                                       }));
    }

    private boolean isSelected(Partner partner)
    {
        Integer id = this.selectedId;
        return id != null && id == partner.id;
    }

    private Partner getSelected()
    {
        Integer id = this.selectedId;
        return id == null ? null
                : this.partners.stream()
                               .filter(partner -> partner.id == id)
                               .findFirst()
                               .orElse(null);
    }
}
