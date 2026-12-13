package org.omnaest.react4j.jlite.jzr;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.table.Table;
import org.omnaest.react4j.domain.Alert;
import org.omnaest.react4j.domain.Badge;
import org.omnaest.react4j.domain.Button;
import org.omnaest.react4j.domain.Card;
import org.omnaest.react4j.domain.Composite;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.context.document.Document.Field;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Business partner management: a list of partners on one side, an edit form for the picked partner on the other. Before a partner is picked the form side
 * explains what to do.
 */
public class PartnerManagementScreen implements UIComponentFactoryFunction
{
    private static final String NAME_FIELD   = "partnerName";
    private static final String CITY_FIELD   = "partnerCity";
    private static final String EMAIL_FIELD  = "partnerEmail";
    private static final String ACTIVE_FIELD = "partnerActive";

    /** A business partner. Mutable, because the form edits it in place. */
    static class Partner
    {
        final String id;
        String       name;
        String       city;
        String       email;
        boolean      active;

        Partner(String id, String name, String city, String email, boolean active)
        {
            this.id = id;
            this.name = name;
            this.city = city;
            this.email = email;
            this.active = active;
        }
    }

    private final List<Partner> partners = new ArrayList<>(List.of(new Partner("p1", "Alder Logistik GmbH", "Hamburg", "kontakt@alder-logistik.example", true),
                                                                   new Partner("p2", "Brenner & Sohn KG", "Munich", "office@brenner-sohn.example", true),
                                                                   new Partner("p3", "Citadel Software AG", "Zurich", "sales@citadel-software.example", false),
                                                                   new Partner("p4", "Delta Maschinenbau", "Stuttgart", "info@delta-maschinenbau.example", true),
                                                                   new Partner("p5", "Eichhorn Consulting", "Vienna", "hello@eichhorn-consulting.example", false),
                                                                   new Partner("p6", "Fjord Trading ApS", "Copenhagen", "post@fjord-trading.example", true),
                                                                   new Partner("p7", "Gerber Verpackungen", "Cologne", "service@gerber-verpackungen.example", true),
                                                                   new Partner("p8", "Hansa Energie eG", "Bremen", "kunden@hansa-energie.example", false)));

    private volatile String     selectedId;
    private volatile String     savedMessage;
    private volatile String     errorMessage;

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle("Business partners")
                      .withSubtitle("Pick a partner from the list to edit its details.")
                      .addContent(factory.newRerenderingContainer()
                                         .enableStaticNodeRerendering()
                                         .withContent(this::createMasterDetails));
    }

    private UIComponent<?> createMasterDetails(UIComponentFactory factory)
    {
        return factory.newMasterDetails()
                      .withMasterContainer((master, uiContext) -> master.withColumnSpan(8)
                                                                        .withContent(this.createPartnerList(factory)))
                      .withDetailsContainer((details, uiContext) -> details.withColumnSpan(4)
                                                                           .withContent(this.createDetails(factory)));
    }

    // ---------------------------------------------------------------- list

    private UIComponent<?> createPartnerList(UIComponentFactory factory)
    {
        Table table = factory.newTable()
                             .withSize(Table.TableSize.SMALL)
                             .withColumnTitles("Partner", "City", "Email", "Status");
        for (Partner partner : this.partners)
        {
            boolean selected = partner.id.equals(this.selectedId);
            table.addRow(row -> row.addCellContent(f -> f.newButton()
                                                         .withName(partner.name)
                                                         .withAriaLabel("Edit " + partner.name)
                                                         .withStyle(selected ? Button.Style.PRIMARY : Button.Style.LINK)
                                                         .onClick(() ->
                                                         {
                                                             this.selectedId = partner.id;
                                                             this.savedMessage = null;
                                                             this.errorMessage = null;
                                                         }))
                                   .addCellContent(f -> f.newParagraph()
                                                         .addNonTranslatedText(partner.city))
                                   .addCellContent(f -> f.newParagraph()
                                                         .addNonTranslatedText(partner.email))
                                   .addCellContent(f -> f.newBadge()
                                                         .withText(partner.active ? "Active" : "Inactive")
                                                         .withStyle(partner.active ? Badge.Style.SUCCESS : Badge.Style.SECONDARY)));
        }
        return factory.newCard()
                      .withTitle("Partners (" + this.partners.size() + ")")
                      .withContent(table);
    }

    // ---------------------------------------------------------------- details

    private UIComponent<?> createDetails(UIComponentFactory factory)
    {
        Optional<Partner> selected = this.partners.stream()
                                                  .filter(partner -> partner.id.equals(this.selectedId))
                                                  .findFirst();
        if (selected.isEmpty())
        {
            return factory.newAlert()
                          .withStyle(Alert.Style.INFO)
                          .withContent(factory.newParagraph()
                                              .addText("No partner selected. Pick a partner from the list to edit its details here."));
        }
        Partner partner = selected.get();
        Card card = factory.newCard()
                           .withTitle("Edit " + partner.name)
                           .withContent(factory.newForm()
                                          .withUIContext((form, uiContext, initialData) ->
                                          {
                                              Document document = uiContext.withId(partner.id)
                                                                           .getFirstDocument();
                                              this.fillForm(form, document, initialData, partner);
                                          }));
        Composite result = factory.newComposite();
        if (this.savedMessage != null)
        {
            result.addComponent(factory.newAlert()
                                       .withStyle(Alert.Style.SUCCESS)
                                       .withContent(factory.newParagraph()
                                                           .addNonTranslatedText(this.savedMessage)));
        }
        if (this.errorMessage != null)
        {
            result.addComponent(factory.newAlert()
                                       .withStyle(Alert.Style.DANGER)
                                       .withContent(factory.newParagraph()
                                                           .addNonTranslatedText(this.errorMessage)));
        }
        return result.addComponent(card);
    }

    private void fillForm(Form form, Document document, org.omnaest.react4j.domain.context.data.Data initialData, Partner partner)
    {
        Field nameField = document.getField(NAME_FIELD);
        Field cityField = document.getField(CITY_FIELD);
        Field emailField = document.getField(EMAIL_FIELD);
        Field activeField = document.getField(ACTIVE_FIELD);

        initialData.setFieldValue(nameField, partner.name);
        initialData.setFieldValue(cityField, partner.city);
        initialData.setFieldValue(emailField, partner.email);
        initialData.setFieldValue(activeField, partner.active);

        form.withResponsiveness(true);
        form.addInputField(input -> input.attachToField(nameField)
                                         .withLabel("Name")
                                         .withColumnSpan(12));
        form.addInputField(input -> input.attachToField(cityField)
                                         .withLabel("City")
                                         .withColumnSpan(12));
        form.addInputField(input -> input.attachToField(emailField)
                                         .withLabel("Email")
                                         .withDescription("Used for all correspondence with this partner.")
                                         .withColumnSpan(12));
        form.addCheckbox(checkbox -> checkbox.attachToField(activeField)
                                             .withLabel("Active")
                                             .withType(Form.CheckboxFormElement.CheckboxType.SWITCH)
                                             .withInitialValue(partner.active)
                                             .withColumnSpan(12));
        form.addButton(button -> button.withText("Save")
                                       .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                       .withColumnSpan(6)
                                       .onClick((data, messaging, context) ->
                                       {
                                           String name = data.getFieldValue(nameField)
                                                             .map(Value::asString)
                                                             .map(String::trim)
                                                             .orElse("");
                                           String email = data.getFieldValue(emailField)
                                                              .map(Value::asString)
                                                              .map(String::trim)
                                                              .orElse("");
                                           this.savedMessage = null;
                                           boolean valid = true;
                                           this.errorMessage = null;
                                           if (name.isEmpty())
                                           {
                                               this.errorMessage = "Not saved: please enter a name.";
                                               valid = false;
                                           }
                                           else if (!email.isEmpty() && !email.contains("@"))
                                           {
                                               this.errorMessage = "Not saved: please enter a valid email address.";
                                               valid = false;
                                           }
                                           if (valid)
                                           {
                                               partner.name = name;
                                               partner.city = data.getFieldValue(cityField)
                                                                  .map(Value::asString)
                                                                  .map(String::trim)
                                                                  .orElse("");
                                               partner.email = email;
                                               partner.active = data.getFieldValue(activeField)
                                                                    .map(Value::asBoolean)
                                                                    .orElse(false);
                                               this.savedMessage = "Saved changes to " + partner.name + ".";
                                           }
                                           return data;
                                       }));
        form.addButton(button -> button.withText("Close")
                                       .withVariant(Form.ButtonFormElement.Variant.SECONDARY)
                                       .withOutline()
                                       .withColumnSpan(6)
                                       .onClick((data, context) ->
                                       {
                                           this.selectedId = null;
                                           this.errorMessage = null;
                                           this.savedMessage = null;
                                           return data;
                                       }));
    }
}
