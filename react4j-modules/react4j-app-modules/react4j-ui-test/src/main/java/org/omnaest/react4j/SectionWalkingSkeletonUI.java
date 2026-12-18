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
package org.omnaest.react4j;

import java.util.concurrent.atomic.AtomicInteger;

import org.omnaest.react4j.component.emptystate.EmptyState;
import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.stattile.StatTile;
import org.omnaest.react4j.component.table.Table;
import org.omnaest.react4j.domain.Badge;
import org.omnaest.react4j.domain.Button;
import org.omnaest.react4j.domain.GridContainer;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.ReactUI;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;

/**
 * Walking skeleton of {@code Section} (plan-372 K10a): a setup-like screen, a {@link Page} titled "Create your vault" whose content is stated as structure
 * only, in sections. The caller says which information belongs together; the framework draws the boundary, the padding, the gap and the heading. One
 * section holds short explanatory text, one holds the form (two password fields, an acknowledgement checkbox and a primary button) and has a header action.
 * <p>
 * The SOLE served page when the {@value #PROFILE} Spring profile is active, and only then, losing against {@code treeTableFullWindow} and
 * {@code pageWalkingSkeleton} like the other selecting profiles do: {@code @Profile("sectionWalkingSkeleton & !treeTableFullWindow & !pageWalkingSkeleton")}
 * here is paired with {@code !sectionWalkingSkeleton} on {@link ComponentShowcaseUI}, {@link MockUI}, {@link JLiteUI} and {@link TemplateGalleryUI}, which
 * {@code PageProviderProfileExclusivityTest} pins for every combination (see {@link TreeTableFullWindowUI} for the mechanism).
 * <p>
 * Under the additional profile {@value #FIXTURE_PROFILE} the same provider serves a fixture instead: one section per kind of content block (texts,
 * paragraphs, forms, tables), so that a browser test can measure the gap the section leaves between consecutive blocks of each kind
 * ({@code SectionLayoutChecks}). Under {@value #LEVELS_PROFILE} the same provider serves a dashboard-like screen of three nested levels ({@link #levelsFixture},
 * {@code SectionLevelsChecks}, plan-372 K10b), under {@value #CLAMP_PROFILE} sections nested five deep ({@link #clampFixture}, {@code SectionClampChecks}) and under {@value #ROLES_PROFILE} the dashboard of the roles ({@link #rolesFixture}, {@code SectionRolesChecks}, plan-372 K10c). The
 * fixtures are not further providers, so the exclusivity of providers is untouched.
 */
@Service
@Profile(SectionWalkingSkeletonUI.PROFILE + " & !treeTableFullWindow & !pageWalkingSkeleton")
public class SectionWalkingSkeletonUI implements ReactUIProvider
{
    public static final String                 PROFILE                        = "sectionWalkingSkeleton";
    /**
     * Together with {@link #PROFILE}: serve {@link #fixture} instead of the setup screen.
     */
    public static final String                 FIXTURE_PROFILE                = "sectionGapFixture";
    /**
     * Together with {@link #PROFILE}: serve {@link #levelsFixture} instead of the setup screen, a dashboard-like screen of three nested levels (plan-372 K10b).
     */
    public static final String                 LEVELS_PROFILE                 = "sectionLevelsFixture";
    /**
     * Together with {@link #PROFILE}: serve {@link #clampFixture}, sections nested five deep (plan-372 K10b, the clamp).
     */
    public static final String                 CLAMP_PROFILE                  = "sectionClampFixture";

    /**
     * Together with {@link #PROFILE}: serve {@link #rolesFixture}, the dashboard of the section 17 roles (plan-372 K10c): a summary strip, a warning, a note
     * and a section holding an aside and a detail.
     */
    public static final String                 ROLES_PROFILE                  = "sectionRolesFixture";

    /**
     * Together with {@link #PROFILE}: serve {@link #tonesFixture}, one stat tile per {@link StatTile.Tone}, each with a label, a value, a caption and an icon
     * (plan-372 K1: the colour contrast guard needs every tone on screen, and the roles dashboard shows only four of them, some without a caption).
     */
    public static final String                 TONES_PROFILE                  = "statTileTonesFixture";
    public static final String                 TONES_PAGE_TITLE               = "Tones";

    /**
     * Together with {@link #PROFILE}: serve {@link #emptyStateFixture}, a Pumps section (level 1) whose content is an {@link EmptyState} with an icon, a title,
     * a text and an action button (plan-372 K5).
     */
    public static final String                 EMPTY_STATE_PROFILE            = "emptyStateFixture";
    public static final String                 EMPTY_STATE_PAGE_TITLE         = "Monitoring";
    public static final String                 EMPTY_STATE_SECTION_TITLE      = "Pumps";
    public static final String                 EMPTY_STATE_TITLE              = "No pumps yet";
    public static final String                 EMPTY_STATE_TEXT               = "Add a pump to start monitoring it.";
    public static final String                 EMPTY_STATE_ACTION             = "Add pump";

    /**
     * Together with {@link #PROFILE}: serve {@link #responsiveFixture} (plan-372 K3a and K3b): a grid whose cells span 6 columns from md and 4 from lg, the third
     * cell hidden below md, and a "Partner" description list of six items, one a badge.
     */
    public static final String                 RESPONSIVE_PROFILE             = "responsiveFixture";
    public static final String                 RESPONSIVE_PAGE_TITLE          = "Partners";
    public static final String                 RESPONSIVE_LAYOUT_TITLE        = "Layout";
    public static final java.util.List<String> RESPONSIVE_CELLS               = java.util.List.of("Cell one", "Cell two", "Cell three");
    public static final String                 DESCRIPTION_LIST_SECTION_TITLE = "Partner";
    public static final java.util.List<String> DESCRIPTION_TERMS              = java.util.List.of("Name", "Status", "Contact person", "Email", "Phone", "Address");
    public static final String                 DESCRIPTION_BADGE_TEXT         = "Active";

    /**
     * Together with {@link #PROFILE}: serve {@link #tableFixture}, a Pumps section (level 1) holding a COMPACT table of eight pumps with hover and a row action menu
     * (plan-372 K2), the panel "Pump 3 history" (level 2) with a striped regular table and the group "Last service" (level 3) with a table, so that every level draws
     * a table on its own surface. The table is wide enough to scroll inside its responsive wrapper at 400px.
     */
    public static final String                 TABLE_PROFILE                  = "tableFixture";
    public static final String                 TABLE_PAGE_TITLE               = "Monitoring";
    public static final String                 TABLE_SECTION_TITLE            = "Pumps";
    public static final String                 TABLE_PANEL_TITLE              = "Pump 3 history";
    /** The pump that is selected when the fixture is served; a check that selects another one puts it back. */
    public static final int                    TABLE_INITIAL_PUMP             = 3;
    public static final String                 TABLE_GROUP_TITLE              = "Last service";
    public static final int                    TABLE_PUMP_COUNT               = 8;
    public static final String                 TABLE_ACTIONS_LABEL            = "Actions for pump ";
    public static final java.util.List<String> TABLE_MENU_ITEMS               = java.util.List.of("Edit", "Restart", "Delete");

    /**
     * Together with {@link #PROFILE}: serve {@link #buttonRowFixture}, a narrow sign-in page whose form has two password inputs with a visibility toggle and a
     * button row of two buttons, the second of which marks the first password invalid (plan-372 K4, {@code FormButtonRowChecks}).
     */
    public static final String                 BUTTON_ROW_PROFILE             = "formButtonRowFixture";
    public static final String                 BUTTON_ROW_PAGE_TITLE          = "Sign in";
    public static final String                 BUTTON_ROW_CANCEL              = "Cancel";
    public static final String                 BUTTON_ROW_SUBMIT              = "Sign in";
    public static final String                 BUTTON_ROW_INVALID_TEXT        = "The password is wrong";

    /**
     * Together with {@link #PROFILE}: serve {@link #controlsFixture} (plan-372 section 39, K9 fix round 1, F1): one control of every kind the 44px touch-target floor
     * applies to (buttons, text, password and select inputs, the password toggle, checkbox and switch, a standalone dropdown, the row menu and name link of a stacked
     * table) and a form whose "Delete record" button is gated by an acknowledgement checkbox ({@code TouchTargetChecks}, {@code FormGateChecks}).
     */
    public static final String                 CONTROLS_PROFILE               = "controlSizesFixture";
    public static final String                 CONTROLS_PAGE_TITLE            = "Controls";
    public static final String                 CONTROLS_NAME_LABEL            = "Name";
    public static final String                 CONTROLS_SECRET_LABEL          = "Secret";
    public static final String                 CONTROLS_CITY_LABEL            = "City";
    public static final String                 CONTROLS_NEWS_LABEL            = "Send me the news";
    public static final String                 CONTROLS_SWITCH_LABEL          = "Notifications";
    public static final String                 CONTROLS_ACK_LABEL             = "I understand that the record cannot be restored";
    public static final String                 CONTROLS_CANCEL                = "Cancel";
    public static final String                 CONTROLS_PREVIEW               = "Preview";
    public static final String                 CONTROLS_DELETE                = "Delete record";
    public static final String                 CONTROLS_STANDALONE_BUTTON     = "Add pump";
    public static final String                 CONTROLS_STANDALONE_DROPDOWN   = "More";
    public static final String                 CONTROLS_NOT_ACKNOWLEDGED      = "Tick the box first";
    public static final String                 CONTROLS_DELETED               = "The record was deleted";
    public static final String                 CONTROLS_ACTIONS_LABEL         = "Actions for pump ";
    public static final int                    CONTROLS_PUMP_COUNT            = 3;
    public static final java.util.List<String> CONTROLS_TABLE_TITLES          = java.util.List.of("Pump", "Location", "Status", "Flow", "Pressure", "Last service");

    /**
     * Together with {@link #PROFILE}: serve {@link #sharedContextFixture} (plan-372 e71534a5): four {@code Card>Form} pairs under one page. The first two (the
     * RecycleWater shape) have no context key, so they share the derived id {@code cardimpl.formimpl} and hold DISTINCT field keys; the last two call
     * {@code Form#withContextKey} and hold the SAME field name with different values.
     */
    public static final String                 SHARED_CONTEXT_PROFILE         = "sharedContextFixture";
    public static final String                 SHARED_CONTEXT_PAGE_TITLE      = "Recycling cycles";
    public static final String                 SHARED_FIRST_LABEL             = "Alpha cycle";
    public static final String                 SHARED_FIRST_VALUE             = "Alpha initial";
    public static final String                 SHARED_SECOND_LABEL            = "Beta cycle";
    public static final String                 SHARED_SECOND_VALUE            = "Beta initial";
    public static final String                 KEYED_FIRST_LABEL              = "First record name";
    public static final String                 KEYED_FIRST_VALUE              = "First record";
    public static final String                 KEYED_SECOND_LABEL             = "Second record name";
    public static final String                 KEYED_SECOND_VALUE             = "Second record";

    /**
     * Together with {@link #PROFILE}: serve {@link #contentFitFixture} (plan-372 K9 fix round 3): the blocks whose content must fit inside their container at every
     * width. A SUMMARY strip of three tiles (an odd count: no tile may sit alone in a half-width slot on a phone), a level 1 section holding a
     * {@code DescriptionList} with a very long unbroken term and a long unbroken value that holds a level 2 panel and a level 3 group with a description list each,
     * and a level 1 section with a table stacked below md whose email column is declared full width in a stacked record.
     */
    public static final String                 CONTENT_FIT_PROFILE            = "contentFitFixture";
    public static final String                 CONTENT_FIT_PAGE_TITLE         = "Partner overview";
    public static final java.util.List<String> CONTENT_FIT_TILE_LABELS        = java.util.List.of("Partners", "Active", "Pending");
    public static final String                 CONTENT_FIT_DETAILS_TITLE      = "Partner details";
    public static final String                 CONTENT_FIT_SERVICE_TITLE      = "Service";
    public static final String                 CONTENT_FIT_CONTACT_TITLE      = "Contact";
    /** A term that is one unbroken word (no hyphen, no space: a browser breaks after a hyphen), longer than the term column of a description list at 1280px (about 370px) */
    public static final String                 CONTENT_FIT_LONG_TERM          = "Wartungsintervallbezeichnungsnummerlangtextzusatzkennzeichnung";
    /** A value that is one unbroken word, longer than the width of a phone */
    public static final String                 CONTENT_FIT_LONG_VALUE         = "AnnualReport2026CascadeWaterSolutionsInternationalAccountsPortalIdentifier";
    public static final String                 CONTENT_FIT_TABLE_TITLE        = "Partners";
    public static final java.util.List<String> CONTENT_FIT_TABLE_TITLES       = java.util.List.of("Name", "City", "Status", "Email");
    /** The zero-based index of the email column, the one declared full width in a stacked record */
    public static final int                    CONTENT_FIT_EMAIL_COLUMN       = 3;
    public static final java.util.List<String> CONTENT_FIT_EMAILS             = java.util.List.of("hello@cascade-water.example", "kontakt@grundwasser-nord.example",
                                                                                                  "ufficio@fontana-impianti.example");

    /**
     * Together with {@link #PROFILE}: serve {@link #layoutOptionsFixture} (plan-410 L1, {@code Stack#withWrap} and {@code GridContainer.Cell#withVerticalAlignment}):
     * a card with a wrapping horizontal stack of twelve badges and a control card with the same stack without the option, and two rows of a badge and a button
     * (one with every cell {@code BASELINE}, one without). Cards stand directly in the page, not in a section (a card in a section is what the structure lint reports).
     */
    public static final String                 LAYOUT_OPTIONS_PROFILE         = "layoutOptionsFixture";
    public static final String                 LAYOUT_OPTIONS_PAGE_TITLE      = "Layout options";
    public static final String                 WRAP_CARD_LOCATOR              = "wrap-card";
    public static final String                 PLAIN_ROW_CARD_LOCATOR         = "plain-row-card";
    public static final String                 BASELINE_ROW_LOCATOR           = "baseline-row";
    public static final String                 PLAIN_ALIGN_ROW_LOCATOR        = "plain-align-row";
    public static final int                    WRAP_BADGE_COUNT               = 12;
    public static final String                 ALIGN_BADGE_TEXT               = "Active";
    public static final String                 ALIGN_BUTTON_TEXT              = "Restart";

    /**
     * Together with {@link #PROFILE}: serve {@link #menuAndHeadingFixture} (plan-410 L2, {@code Dropdown#withScrollableMenu} and {@code Heading#withVisualLevel}):
     * a scrolling dropdown of {@value #MENU_ITEM_COUNT} items standing directly in the page, one inside a card, a NAV one inside a card and a control dropdown
     * without the option in a card; and a card of three headings, an h1 that looks like an h4, a plain h4 and a plain h1. The last item of every menu records its
     * text in {@link #lastMenuChoice()} when clicked, so a browser test can show that a click on a scrolled-to item reaches its handler.
     */
    public static final String                 MENU_HEADING_PROFILE           = "menuHeadingFixture";
    public static final String                 MENU_HEADING_PAGE_TITLE        = "Menus and headings";
    public static final int                    MENU_ITEM_COUNT                = 18;
    public static final String                 MENU_STANDALONE_TOGGLE         = "Standalone menu";
    public static final String                 MENU_IN_CARD_TOGGLE            = "Menu in a card";
    public static final String                 MENU_NAV_TOGGLE                = "Navigation menu in a card";
    public static final String                 MENU_PLAIN_TOGGLE              = "Menu without the option";
    public static final String                 MENU_CARD_LOCATOR              = "menu-card";
    public static final String                 MENU_NAV_CARD_LOCATOR          = "menu-nav-card";
    public static final String                 MENU_PLAIN_CARD_LOCATOR        = "menu-plain-card";
    public static final String                 HEADING_CARD_LOCATOR           = "heading-card";
    public static final String                 HEADING_VISUAL_TEXT            = "Looks like an h4";
    public static final String                 HEADING_PLAIN_H4_TEXT          = "Plain h4";
    public static final String                 HEADING_PLAIN_H1_TEXT          = "Plain h1";

    /**
     * Together with {@link #PROFILE}: serve {@link #cardScrollFixture} (plan-410 L1, {@code Card#withHorizontalScroll}): four cards holding a 2000 pixel wide container
     * much wider than any card, the default card, one with {@code withHorizontalScroll(false)}, a full-height one and a full-height one that also switched the
     * scroll off. A separate page because the content that overflows a card on purpose also overflows the page.
     */
    public static final String                 CARD_SCROLL_PROFILE            = "cardScrollFixture";
    public static final String                 CARD_SCROLL_PAGE_TITLE         = "Card scrolling";
    public static final String                 SCROLL_CARD_LOCATOR            = "scroll-card";
    public static final String                 NO_SCROLL_CARD_LOCATOR         = "no-scroll-card";
    public static final String                 FULL_HEIGHT_CARD_LOCATOR       = "full-height-card";
    public static final String                 FULL_HEIGHT_NO_SCROLL_LOCATOR  = "full-height-no-scroll-card";
    /** A container of a fixed width: wider than any card, and no sheet shrinks or breaks it (a Tabler badge shrinks, a button wraps, plain text breaks). */
    public static final int                    WIDE_CONTENT_PIXELS            = 2000;

    public static final int                    CLAMP_DEPTH                    = 5;
    public static final String                 ROLES_PAGE_TITLE               = "Operations";
    public static final java.util.List<String> ROLES_TILE_LABELS              = java.util.List.of("Online", "Alerts", "Flow", "Uptime");
    public static final java.util.List<String> ROLES_TILE_VALUES              = java.util.List.of("8", "2", "4.2 m3/h", "99.8 %");
    public static final String                 ROLES_ONLINE_CAPTION           = "+1 since yesterday";
    public static final String                 ROLES_WARNING_LEAD             = "2 pumps report low pressure.";
    public static final String                 ROLES_WARNING_DETAIL           = "Pump 3 and pump 7 are below 2.1 bar. Check the supply valves.";
    public static final String                 ROLES_NOTE_LEAD                = "Maintenance window on Sunday.";
    public static final String                 ROLES_NOTE_DETAIL              = "All pumps stop between 02:00 and 04:00.";
    public static final String                 ROLES_PUMPS_TITLE              = "Pumps";
    public static final String                 ROLES_ASIDE_TITLE              = "About pressure";
    public static final String                 ROLES_ASIDE_TEXT               = "Pressure is measured at the outlet of each pump.";
    public static final String                 ROLES_DETAIL_TITLE             = "Pump 3";
    public static final String                 ROLES_DETAIL_TEXT              = "Pressure 1.9 bar, serviced 2 November 2026.";
    public static final String                 LEVELS_PAGE_TITLE              = "Pump operations";
    public static final String                 LEVEL_1_TITLE                  = "Pumps";
    public static final String                 LEVEL_2_TITLE                  = "Pump 3 history";
    public static final String                 LEVEL_3_TITLE                  = "Last service";
    public static final String                 LEVEL_1_ACTION                 = "Add pump";
    public static final java.util.List<String> LEVEL_1_BLOCKS                 = java.util.List.of("Eight pumps are online and two need attention.");
    public static final java.util.List<String> LEVEL_2_BLOCKS                 = java.util.List.of("Pump 3 was serviced twice this year.");
    public static final java.util.List<String> LEVEL_3_BLOCKS                 = java.util.List.of("Date: 2 November 2026", "Technician: A. Meyer", "Result: seal replaced");

    public static final String                 TITLE                          = "Create your vault";
    public static final String                 SUBTITLE                       = "Choose a master password for this device.";
    public static final String                 ABOUT_TITLE                    = "About your vault";
    public static final String                 ABOUT_FIRST                    = "Your vault keeps documents and credentials on this device only.";
    public static final String                 ABOUT_SECOND                   = "Everything in it is encrypted with your master password, which this app never stores.";
    public static final String                 PASSWORD_TITLE                 = "Master password";
    public static final String                 PASSWORD_SUBTITLE              = "Use at least 12 characters.";
    public static final String                 ACTION_NAME                    = "How it works";
    public static final String                 PASSWORD_LABEL                 = "Master password";
    public static final String                 CONFIRMATION_LABEL             = "Confirm password";
    public static final String                 ACKNOWLEDGEMENT_LABEL          = "I understand that the password cannot be recovered";
    public static final String                 SUBMIT_BUTTON                  = "Create vault";

    /**
     * The texts of the unstructured control group of the fixture
     */
    public static final java.util.List<String> CONTROL_TEXTS                  = java.util.List.of("Control text one.", "Control text two.", "Control text three.");

    private static final String                PASSWORD_FIELD                 = "masterPassword";
    private static final String                CONFIRMATION_FIELD             = "masterPasswordConfirmation";
    private static final String                ACKNOWLEDGED_FIELD             = "acknowledged";

    private final Environment                  environment;

    /** The server state of {@link #tableFixture}: the number of the selected pump. */
    private final AtomicInteger                selectedPump;

    @Autowired
    public SectionWalkingSkeletonUI(Environment environment)
    {
        this.environment = environment;
        this.selectedPump = new AtomicInteger(TABLE_INITIAL_PUMP);
    }

    @Override
    public void accept(ReactUI reactUI)
    {
        if (this.environment.acceptsProfiles(Profiles.of(FIXTURE_PROFILE)))
        {
            reactUI.addNewComponent(this::fixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(LEVELS_PROFILE)))
        {
            reactUI.addNewComponent(this::levelsFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(CLAMP_PROFILE)))
        {
            reactUI.addNewComponent(this::clampFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(ROLES_PROFILE)))
        {
            reactUI.addNewComponent(this::rolesFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(TONES_PROFILE)))
        {
            reactUI.addNewComponent(this::tonesFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(BUTTON_ROW_PROFILE)))
        {
            reactUI.addNewComponent(this::buttonRowFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(EMPTY_STATE_PROFILE)))
        {
            reactUI.addNewComponent(this::emptyStateFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(RESPONSIVE_PROFILE)))
        {
            reactUI.addNewComponent(this::responsiveFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(TABLE_PROFILE)))
        {
            reactUI.addNewComponent(this::tableFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(CONTROLS_PROFILE)))
        {
            reactUI.addNewComponent(this::controlsFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(SHARED_CONTEXT_PROFILE)))
        {
            reactUI.addNewComponent(this::sharedContextFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(LAYOUT_OPTIONS_PROFILE)))
        {
            reactUI.addNewComponent(this::layoutOptionsFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(MENU_HEADING_PROFILE)))
        {
            reactUI.addNewComponent(this::menuAndHeadingFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(CARD_SCROLL_PROFILE)))
        {
            reactUI.addNewComponent(this::cardScrollFixture);
        }
        else if (this.environment.acceptsProfiles(Profiles.of(CONTENT_FIT_PROFILE)))
        {
            reactUI.addNewComponent(this::contentFitFixture);
        }
        else
        {
            reactUI.addNewComponent(this::setupScreen);
        }
    }

    private Page setupScreen(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.NARROW)
                      .withTitle(TITLE)
                      .withSubtitle(SUBTITLE)
                      .addSection(section -> section.withTitle(ABOUT_TITLE)
                                                    .addContent(factory.newText()
                                                                       .addText(ABOUT_FIRST))
                                                    .addContent(factory.newText()
                                                                       .addText(ABOUT_SECOND)))
                      .addSection(section -> section.withTitle(PASSWORD_TITLE)
                                                    .withSubtitle(PASSWORD_SUBTITLE)
                                                    .addAction(factory.newButton()
                                                                      .withName(ACTION_NAME)
                                                                      .withStyle(Button.Style.SECONDARY))
                                                    .addContent(this.passwordForm(factory)));
    }

    private Form passwordForm(UIComponentFactory factory)
    {
        return factory.newForm()
                      .withUIContext((form, uiContext, initialData) -> this.fillPasswordForm(form, uiContext.getFirstDocument()));
    }

    private void fillPasswordForm(Form form, Document document)
    {
        form.addInputField(input -> input.attachToField(document.getField(PASSWORD_FIELD))
                                         .withLabel(PASSWORD_LABEL)
                                         .withType(Form.InputFormElement.InputType.PASSWORD));
        form.addInputField(input -> input.attachToField(document.getField(CONFIRMATION_FIELD))
                                         .withLabel(CONFIRMATION_LABEL)
                                         .withType(Form.InputFormElement.InputType.PASSWORD));
        form.addCheckbox(checkbox -> checkbox.attachToField(document.getField(ACKNOWLEDGED_FIELD))
                                             .withLabel(ACKNOWLEDGEMENT_LABEL));
        form.addButton(button -> button.withText(SUBMIT_BUTTON)
                                       .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                       .onClick((data, context) -> data));
    }

    /**
     * One section per kind of content block, three blocks of the kind in each: the measuring fixture of {@code SectionLayoutChecks}.
     */
    private Page fixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle("Section gap fixture")
                      .addSection(section -> section.withTitle("Texts")
                                                    .addContent(factory.newText()
                                                                       .addText("First text block."))
                                                    .addContent(factory.newText()
                                                                       .addText("Second text block."))
                                                    .addContent(factory.newText()
                                                                       .addText("Third text block.")))
                      .addSection(section -> section.withTitle("Paragraphs")
                                                    .addContent(factory.newParagraph()
                                                                       .addText("First paragraph."))
                                                    .addContent(factory.newParagraph()
                                                                       .addText("Second paragraph."))
                                                    .addContent(factory.newParagraph()
                                                                       .addText("Third paragraph.")))
                      .addSection(section -> section.withTitle("Forms")
                                                    .addContent(this.passwordForm(factory))
                                                    .addContent(this.passwordForm(factory))
                                                    .addContent(this.passwordForm(factory)))
                      .addSection(section -> section.withTitle("Tables")
                                                    .addContent(this.table(factory))
                                                    .addContent(this.table(factory))
                                                    .addContent(this.table(factory)))
                      // a table that is NOT a section item itself, but sits inside a card that is: it must keep the look it has anywhere else
                      .addSection(section -> section.withTitle("Nested table")
                                                    .addContent(factory.newCard()
                                                                       .withContent(this.table(factory))))
                      // the deliberately unstructured control: the same kind of blocks in a plain Composite, which renders no element and so draws neither a
                      // boundary, nor padding, nor the section gap. It is what shows that the layout probe can fail.
                      .addContent(factory.newComposite()
                                         .addComponent(factory.newText()
                                                              .addText(CONTROL_TEXTS.get(0)))
                                         .addComponent(factory.newText()
                                                              .addText(CONTROL_TEXTS.get(1)))
                                         .addComponent(factory.newText()
                                                              .addText(CONTROL_TEXTS.get(2))));
    }

    /**
     * A dashboard-like screen of three information levels, stated as structure only: the section "Pumps" (level 1, with a header action, a short paragraph and
     * a small table) holds the panel "Pump 3 history" (level 2, a paragraph and a table), which holds the detail group "Last service" (level 3, key and value
     * texts). The framework draws the boundary of each level.
     */
    private Page levelsFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(LEVELS_PAGE_TITLE)
                      .addSection(pumps -> pumps.withTitle(LEVEL_1_TITLE)
                                                .addAction(factory.newButton()
                                                                  .withName(LEVEL_1_ACTION)
                                                                  .withStyle(Button.Style.PRIMARY))
                                                .addContent(factory.newParagraph()
                                                                   .addText(LEVEL_1_BLOCKS.get(0)))
                                                .addContent(factory.newTable()
                                                                   .withColumnTitles("Pump", "Status")
                                                                   .addRowTextContent(java.util.List.of("Pump 1", "Online"))
                                                                   .addRowTextContent(java.util.List.of("Pump 3", "Needs attention")))
                                                .addSection(history -> history.withTitle(LEVEL_2_TITLE)
                                                                              .addContent(factory.newParagraph()
                                                                                                 .addText(LEVEL_2_BLOCKS.get(0)))
                                                                              .addContent(factory.newTable()
                                                                                                 .withColumnTitles("Date", "Event")
                                                                                                 .addRowTextContent(java.util.List.of("2 March 2026", "Filter changed"))
                                                                                                 .addRowTextContent(java.util.List.of("2 November 2026", "Seal replaced")))
                                                                              .addSection(service -> service.withTitle(LEVEL_3_TITLE)
                                                                                                            .addContent(factory.newText()
                                                                                                                               .addText(LEVEL_3_BLOCKS.get(0)))
                                                                                                            .addContent(factory.newText()
                                                                                                                               .addText(LEVEL_3_BLOCKS.get(1)))
                                                                                                            .addContent(factory.newText()
                                                                                                                               .addText(LEVEL_3_BLOCKS.get(2))))));
    }

    /**
     * Sections nested five deep, each with a title, a paragraph and a table before the next level: the clamp (depth 4 and 5 draw the level 3 look with an h4)
     * and the item-margin rules at every level.
     */
    private Page clampFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle("Section clamp fixture")
                      .addSection(one -> this.fillClampLevel(factory, one, 1));
    }

    private void fillClampLevel(UIComponentFactory factory, Section section, int depth)
    {
        section.withTitle("Level " + depth)
               .addContent(factory.newParagraph()
                                  .addText("Paragraph " + depth))
               .addContent(factory.newTable()
                                  .withColumnTitles("Item", "Count")
                                  .addRowTextContent(java.util.List.of("Alpha " + depth, "12")));
        if (depth < CLAMP_DEPTH)
        {
            section.addSection(next -> this.fillClampLevel(factory, next, depth + 1));
        }
    }

    /**
     * One stat tile per tone in a SUMMARY strip, each complete (label, value, caption, icon), so that every tone's caption and icon can be measured.
     */
    private Page tonesFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(TONES_PAGE_TITLE)
                      .addSection(summary ->
                      {
                          summary.withRole(Section.Role.SUMMARY);
                          for (StatTile.Tone tone : StatTile.Tone.values())
                          {
                              summary.addContent(factory.newStatTile()
                                                        .withLabel("Tone " + tone.name())
                                                        .withValue("42")
                                                        .withCaption("Caption " + tone.name())
                                                        .withIcon(StandardIcon.INFO)
                                                        .withTone(tone));
                          }
                      });
    }

    /**
     * The dashboard of the roles (plan-372 section 17, K10c), stated as structure only: a SUMMARY section of four stat tiles (K1: Online 8 SUCCESS with a trend icon and a
     * caption, Alerts 2 DANGER, Flow 4.2 m3/h INFO, Uptime 99.8 % NEUTRAL), a WARNING with a lead sentence and a detail text, a NOTE, and the section "Pumps" holding an ASIDE and a
     * DETAIL.
     */
    private Page rolesFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(ROLES_PAGE_TITLE)
                      .addSection(summary ->
                      {
                          summary.withRole(Section.Role.SUMMARY);
                          StatTile.Tone[] tones = {StatTile.Tone.SUCCESS, StatTile.Tone.DANGER, StatTile.Tone.INFO, StatTile.Tone.NEUTRAL};
                          for (int index = 0; index < ROLES_TILE_LABELS.size(); index++)
                          {
                              StatTile tile = factory.newStatTile()
                                                     .withLabel(ROLES_TILE_LABELS.get(index))
                                                     .withValue(ROLES_TILE_VALUES.get(index))
                                                     .withTone(tones[index]);
                              if (index == 0)
                              {
                                  tile.withIcon(StandardIcon.TREND_UP)
                                      .withCaption(ROLES_ONLINE_CAPTION);
                              }
                              else if (index == 1)
                              {
                                  tile.withIcon(StandardIcon.WARNING);
                              }
                              summary.addContent(tile);
                          }
                      })
                      .addSection(warning -> warning.withRole(Section.Role.WARNING)
                                                    .withTitle(ROLES_WARNING_LEAD)
                                                    .addContent(factory.newText()
                                                                       .addText(ROLES_WARNING_DETAIL)))
                      .addSection(note -> note.withRole(Section.Role.NOTE)
                                              .withTitle(ROLES_NOTE_LEAD)
                                              .addContent(factory.newText()
                                                                 .addText(ROLES_NOTE_DETAIL)))
                      .addSection(pumps -> pumps.withTitle(ROLES_PUMPS_TITLE)
                                                .addSection(aside -> aside.withRole(Section.Role.ASIDE)
                                                                          .withTitle(ROLES_ASIDE_TITLE)
                                                                          .addContent(factory.newText()
                                                                                             .addText(ROLES_ASIDE_TEXT)))
                                                .addSection(detail -> detail.withRole(Section.Role.DETAIL)
                                                                            .withTitle(ROLES_DETAIL_TITLE)
                                                                            .addContent(factory.newText()
                                                                                               .addText(ROLES_DETAIL_TEXT))));
    }

    /**
     * A narrow sign-in page: one section holding a form with two password inputs (each with a visibility toggle, the first with a help text) and a button row of
     * two buttons, "Cancel" then "Sign in". "Sign in" answers with a validation message on the first password, so the group's feedback can be looked at.
     */
    private Page buttonRowFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.NARROW)
                      .withTitle(BUTTON_ROW_PAGE_TITLE)
                      .addSection(section -> section.addContent(factory.newForm()
                                                                       .withButtonRow()
                                                                       .withUIContext((form, uiContext, initialData) -> this.fillButtonRowForm(form, uiContext.getFirstDocument()))));
    }

    private void fillButtonRowForm(Form form, Document document)
    {
        Document.Field password = document.getField(PASSWORD_FIELD);
        form.addInputField(input -> input.attachToField(password)
                                         .withLabel(PASSWORD_LABEL)
                                         .withDescription(PASSWORD_SUBTITLE)
                                         .withType(Form.InputFormElement.InputType.PASSWORD)
                                         .withVisibilityToggle());
        form.addInputField(input -> input.attachToField(document.getField(CONFIRMATION_FIELD))
                                         .withLabel(CONFIRMATION_LABEL)
                                         .withType(Form.InputFormElement.InputType.PASSWORD)
                                         .withVisibilityToggle());
        form.addButton(button -> button.withText(BUTTON_ROW_CANCEL)
                                       .withVariant(Form.ButtonFormElement.Variant.SECONDARY)
                                       .onClick((data, context) -> data));
        form.addButton(button -> button.withText(BUTTON_ROW_SUBMIT)
                                       .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                       .onClick((data, messaging, context) ->
                                       {
                                           messaging.addValidationMessage(password, Form.ValidationMessageType.INVALID, BUTTON_ROW_INVALID_TEXT);
                                           return data;
                                       }));
    }

    /**
     * One control of every kind the 44px floor applies to, and the gated "Delete record" form (plan-372 section 39). The form: a text input, a password input with its
     * visibility toggle, a select, a checkbox, a switch, the acknowledgement checkbox and a button row of Cancel (link variant), Preview (small, outline) and
     * "Delete record", which is disabled until the acknowledgement is ticked. Its handler still checks the acknowledgement on the server (the second line): without
     * the tick it answers with a validation message on the checkbox, with it the record is "deleted". Then a standalone button, a standalone dropdown and a
     * stacked table whose name is a link and whose rows have a menu.
     */
    private Page controlsFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(CONTROLS_PAGE_TITLE)
                      .addSection(section -> section.withTitle("Record")
                                                    .addContent(factory.newForm()
                                                                       .withButtonRow()
                                                                       .withUIContext((form, uiContext, initialData) -> this.fillControlsForm(form, uiContext.getFirstDocument())))
                                                    .addContent(factory.newButton()
                                                                       .withName(CONTROLS_STANDALONE_BUTTON)
                                                                       .withStyle(Button.Style.SECONDARY))
                                                    .addContent(factory.newDropdown()
                                                                       .withTitle(CONTROLS_STANDALONE_DROPDOWN)
                                                                       .addItem(item -> item.withText("First item"))
                                                                       .addItem(item -> item.withText("Second item"))))
                      .addSection(section -> section.withTitle("Pumps")
                                                    .addContent(this.controlsTable(factory)));
    }

    private void fillControlsForm(Form form, Document document)
    {
        Document.Field acknowledged = document.getField("ack");
        form.addInputField(input -> input.attachToField(document.getField("name"))
                                         .withLabel(CONTROLS_NAME_LABEL));
        form.addInputField(input -> input.attachToField(document.getField("secret"))
                                         .withLabel(CONTROLS_SECRET_LABEL)
                                         .withType(Form.InputFormElement.InputType.PASSWORD)
                                         .withVisibilityToggle());
        form.addDropdown(dropdown -> dropdown.attachToField(document.getField("city"))
                                             .withLabel(CONTROLS_CITY_LABEL)
                                             .withOptions(options -> options.addOption("a", "Aachen")
                                                                            .addOption("b", "Berlin")));
        form.addCheckbox(checkbox -> checkbox.attachToField(document.getField("news"))
                                             .withLabel(CONTROLS_NEWS_LABEL));
        form.addCheckbox(checkbox -> checkbox.attachToField(document.getField("alerts"))
                                             .withLabel(CONTROLS_SWITCH_LABEL)
                                             .withType(Form.CheckboxFormElement.CheckboxType.SWITCH));
        form.addCheckbox(checkbox -> checkbox.attachToField(acknowledged)
                                             .withLabel(CONTROLS_ACK_LABEL));
        form.addButton(button -> button.withText(CONTROLS_CANCEL)
                                       .withVariant(Form.ButtonFormElement.Variant.LINK)
                                       .onClick((data, context) -> data));
        form.addButton(button -> button.withText(CONTROLS_PREVIEW)
                                       .withVariant(Form.ButtonFormElement.Variant.SECONDARY)
                                       .withSize(Form.ButtonFormElement.Size.SMALL)
                                       .withOutline()
                                       .onClick((data, context) -> data));
        form.addButton(button -> button.withText(CONTROLS_DELETE)
                                       .withVariant(Form.ButtonFormElement.Variant.DANGER)
                                       .withDisabledUntilChecked(acknowledged)
                                       .onClick((data, messaging, context) ->
                                       {
                                           boolean ticked = data.getFieldValue(acknowledged)
                                                                .map(org.omnaest.react4j.domain.context.data.Value::asString)
                                                                .map("true"::equals)
                                                                .orElse(false);
                                           messaging.addValidationMessage(acknowledged, ticked ? Form.ValidationMessageType.VALID : Form.ValidationMessageType.INVALID,
                                                                          ticked ? CONTROLS_DELETED : CONTROLS_NOT_ACKNOWLEDGED);
                                           return data;
                                       }));
    }

    private org.omnaest.react4j.component.table.Table controlsTable(UIComponentFactory factory)
    {
        org.omnaest.react4j.component.table.Table pumps = factory.newTable()
                                                                 .withColumnTitles(CONTROLS_TABLE_TITLES.toArray(String[]::new))
                                                                 .withDensity(org.omnaest.react4j.component.table.Table.Density.COMPACT)
                                                                 .withStackedBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD);
        for (int number = 1; number <= CONTROLS_PUMP_COUNT; number++)
        {
            int pump = number;
            pumps.addRow(row -> row.addCell(cell -> cell.withLink("Pump " + pump, () ->
            {
            }))
                                   .addCellContent(f -> f.newText()
                                                         .addText("Hall " + (1 + pump % 3)))
                                   .addCellContent(f -> f.newText()
                                                         .addText(pump == 3 ? "Needs attention" : "Online"))
                                   .addCellContent(f -> f.newText()
                                                         .addText((3 + pump % 4) + "." + pump + " m3/h"))
                                   .addCellContent(f -> f.newText()
                                                         .addText("2." + (pump % 10) + " bar"))
                                   .addCellContent(f -> f.newText()
                                                         .addText("" + pump + " November 2026"))
                                   .withActions(CONTROLS_ACTIONS_LABEL + pump, menu -> menu.addItem(item -> item.withText(TABLE_MENU_ITEMS.get(0)))
                                                                                           .addItem(item -> item.withText(TABLE_MENU_ITEMS.get(1)))
                                                                                           .addDivider()
                                                                                           .addItem(item -> item.withText(TABLE_MENU_ITEMS.get(2)))));
        }
        return pumps;
    }

    /**
     * Four cards under one page, each holding one form with one text input. The first two forms have no context key (so both are {@code cardimpl.formimpl})
     * and use DIFFERENT field names with their own initial values: the client has to keep both. The last two use {@code withContextKey} and the SAME field
     * name with different values: only distinct ids keep them apart.
     */
    private Page sharedContextFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(SHARED_CONTEXT_PAGE_TITLE)
                      .addContent(this.recordCard(factory, "Cycle A", null, "alphaCycle", SHARED_FIRST_LABEL, SHARED_FIRST_VALUE))
                      .addContent(this.recordCard(factory, "Cycle B", null, "betaCycle", SHARED_SECOND_LABEL, SHARED_SECOND_VALUE))
                      .addContent(this.recordCard(factory, "Record one", "record-1", "recordName", KEYED_FIRST_LABEL, KEYED_FIRST_VALUE))
                      .addContent(this.recordCard(factory, "Record two", "record-2", "recordName", KEYED_SECOND_LABEL, KEYED_SECOND_VALUE));
    }

    /**
     * Content that must fit inside its container (plan-372 K9 fix round 3, {@code ContentFitChecks}): a SUMMARY strip of three stat tiles, then the level 1 section
     * "Partner details" holding a description list (a very long unbroken term, a long unbroken value, ordinary items) and, nested, the level 2 panel "Service" and the
     * level 3 group "Contact", each holding a description list of the same kind, and the level 1 section "Partners" with a COMPACT table stacked below md whose
     * email column (index {@value #CONTENT_FIT_EMAIL_COLUMN}) is declared full width in a stacked record.
     */
    private Page contentFitFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(CONTENT_FIT_PAGE_TITLE)
                      .addSection(summary -> summary.withRole(Section.Role.SUMMARY)
                                                    .addContent(factory.newStatTile()
                                                                       .withLabel(CONTENT_FIT_TILE_LABELS.get(0))
                                                                       .withValue("8"))
                                                    .addContent(factory.newStatTile()
                                                                       .withLabel(CONTENT_FIT_TILE_LABELS.get(1))
                                                                       .withValue("5"))
                                                    .addContent(factory.newStatTile()
                                                                       .withLabel(CONTENT_FIT_TILE_LABELS.get(2))
                                                                       .withValue("2")))
                      .addSection(details -> details.withTitle(CONTENT_FIT_DETAILS_TITLE)
                                                    .addContent(this.fitList(factory))
                                                    .addSection(service -> service.withTitle(CONTENT_FIT_SERVICE_TITLE)
                                                                                  .addContent(this.fitList(factory))
                                                                                  .addSection(contact -> contact.withTitle(CONTENT_FIT_CONTACT_TITLE)
                                                                                                                .addContent(this.fitList(factory)))))
                      .addSection(partners -> partners.withTitle(CONTENT_FIT_TABLE_TITLE)
                                                      .addContent(this.fitTable(factory)));
    }

    private UIComponent<?> fitList(UIComponentFactory factory)
    {
        return factory.newDescriptionList()
                      .addItem("Name", "Cascade Water Ltd")
                      .addItem(CONTENT_FIT_LONG_TERM, "yes")
                      .addItem("Portal", CONTENT_FIT_LONG_VALUE)
                      .addItem("Email", CONTENT_FIT_EMAILS.get(0))
                      .addItem("Phone", "+49 30 1234567");
    }

    private UIComponent<?> fitTable(UIComponentFactory factory)
    {
        Table table = factory.newTable()
                             .withColumnTitles(CONTENT_FIT_TABLE_TITLES)
                             .withDensity(Table.Density.COMPACT)
                             .withStackedBelow(GridContainer.Breakpoint.MD)
                             .withStackedFullWidthColumns(CONTENT_FIT_EMAIL_COLUMN);
        String[] names = {"Cascade Water Ltd", "Grundwasser Nord", "Fontana Impianti"};
        String[] cities = {"Bristol", "Kiel", "Turin"};
        for (int index = 0; index < names.length; index++)
        {
            String name = names[index];
            String city = cities[index];
            String email = CONTENT_FIT_EMAILS.get(index);
            table.addRow(row -> row.addCellContent(inner -> inner.newText()
                                                                 .addNonTranslatedText(name))
                                   .addCellContent(inner -> inner.newText()
                                                                 .addNonTranslatedText(city))
                                   .addCellContent(inner -> inner.newBadge()
                                                                 .withText("Active")
                                                                 .withStyle(Badge.Style.SUCCESS))
                                   .addCellContent(inner -> inner.newText()
                                                                 .addNonTranslatedText(email)));
        }
        return table;
    }

    private UIComponent<?> recordCard(UIComponentFactory factory, String title, String contextKey, String fieldName, String label, String initialValue)
    {
        Form form = factory.newForm()
                           .withUIContext((f, uiContext, initialData) ->
                           {
                               Document.Field field = uiContext.getFirstDocument()
                                                               .getField(fieldName);
                               initialData.setFieldValue(field, initialValue);
                               f.addInputField(input -> input.attachToField(field)
                                                             .withLabel(label));
                           });
        return factory.newCard()
                      .withTitle(title)
                      .withContent(contextKey != null ? form.withContextKey(contextKey) : form);
    }

    /**
     * A Pumps section (level 1) with nothing to show: an empty state with an ADD icon, the title "No pumps yet", a text and an "Add pump" button.
     */
    private Page emptyStateFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(EMPTY_STATE_PAGE_TITLE)
                      .addSection(pumps -> pumps.withTitle(EMPTY_STATE_SECTION_TITLE)
                                                .addContent(factory.newEmptyState()
                                                                   .withIcon(StandardIcon.ADD)
                                                                   .withTitle(EMPTY_STATE_TITLE)
                                                                   .withText(EMPTY_STATE_TEXT)
                                                                   .withAction(factory.newButton()
                                                                                      .withName(EMPTY_STATE_ACTION)
                                                                                      .withStyle(Button.Style.PRIMARY))));
    }

    private java.util.List<UIComponent<?>> badges(UIComponentFactory factory, int count)
    {
        java.util.List<UIComponent<?>> badges = new java.util.ArrayList<>();
        for (int index = 1; index <= count; index++)
        {
            badges.add(factory.newBadge()
                              .withText(String.format("Tag %02d", index))
                              .withStyle(Badge.Style.PRIMARY));
        }
        return badges;
    }

    /**
     * A grid row of one badge and one button, each cell with the given alignment (null: the cell is placed as it always was).
     */
    private GridContainer alignedRow(UIComponentFactory factory, String locator, GridContainer.VerticalAlignment alignment)
    {
        return factory.newGridContainer()
                      .withLinkLocator(locator)
                      .addRow(row -> row.addCell(cell -> cell.withColumnSpan(3)
                                                             .withVerticalAlignment(alignment)
                                                             .withContent(factory.newBadge()
                                                                                 .withText(ALIGN_BADGE_TEXT)
                                                                                 .withStyle(Badge.Style.SUCCESS)))
                                        .addCell(cell -> cell.withColumnSpan(3)
                                                             .withVerticalAlignment(alignment)
                                                             .withContent(factory.newButton()
                                                                                 .withName(ALIGN_BUTTON_TEXT)
                                                                                 .withStyle(Button.Style.SECONDARY))));
    }

    /**
     * Layout options (plan-410 L1): the card "Wrapping row" holds a horizontal stack of twelve badges with {@code withWrap(true)}, "Plain row" the same
     * stack without it, and two grid rows hold a badge and a button, the one {@code withVerticalAlignment(BASELINE)} on both cells, the other without.
     */
    private Page layoutOptionsFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(LAYOUT_OPTIONS_PAGE_TITLE)
                      .addContent(factory.newCard()
                                         .withLinkLocator(WRAP_CARD_LOCATOR)
                                         .withTitle("Wrapping row")
                                         .withContent(factory.newStack()
                                                             .withDirection(org.omnaest.react4j.domain.Stack.Direction.HORIZONTAL)
                                                             .withGap(2)
                                                             .withWrap(true)
                                                             .withContent(this.badges(factory, WRAP_BADGE_COUNT))))
                      .addContent(factory.newCard()
                                         .withLinkLocator(PLAIN_ROW_CARD_LOCATOR)
                                         .withTitle("Plain row")
                                         .withContent(factory.newStack()
                                                             .withDirection(org.omnaest.react4j.domain.Stack.Direction.HORIZONTAL)
                                                             .withGap(2)
                                                             .withContent(this.badges(factory, WRAP_BADGE_COUNT))))
                      .addContent(factory.newCard()
                                         .withTitle("Aligned on the text baseline")
                                         .withContent(this.alignedRow(factory, BASELINE_ROW_LOCATOR, GridContainer.VerticalAlignment.BASELINE)))
                      .addContent(factory.newCard()
                                         .withTitle("Placed as before")
                                         .withContent(this.alignedRow(factory, PLAIN_ALIGN_ROW_LOCATOR, null)));
    }

    /** The text of the menu item last clicked in any menu of the fixture, or null. A static field because the test and the application share one JVM. */
    private static final java.util.concurrent.atomic.AtomicReference<String> MENU_CHOICE = new java.util.concurrent.atomic.AtomicReference<>();

    /**
     * @return the text of the menu item last clicked in any menu of the fixture since {@link #forgetMenuChoice()}, or {@code null}
     */
    public static String lastMenuChoice()
    {
        return MENU_CHOICE.get();
    }

    public static void forgetMenuChoice()
    {
        MENU_CHOICE.set(null);
    }

    /**
     * A dropdown of {@value #MENU_ITEM_COUNT} items "Item 01" to "Item 18"; each item records its text for {@link #lastMenuChoice()}.
     */
    private org.omnaest.react4j.domain.Dropdown manyItemsDropdown(UIComponentFactory factory, String title, org.omnaest.react4j.domain.Dropdown.Presentation presentation, boolean scrollableMenu)
    {
        org.omnaest.react4j.domain.Dropdown dropdown = factory.newDropdown()
                                                              .withTitle(title)
                                                              .withPresentation(presentation)
                                                              .withStyle(org.omnaest.react4j.domain.Dropdown.Style.PRIMARY)
                                                              .withScrollableMenu(scrollableMenu);
        for (int index = 1; index <= MENU_ITEM_COUNT; index++)
        {
            String text = String.format("Item %02d", index);
            dropdown.addItem(item -> item.withText(text)
                                         .onClick(() -> MENU_CHOICE.set(text)));
        }
        return dropdown;
    }

    /**
     * Menus and headings (plan-410 L2): see {@link #MENU_HEADING_PROFILE}.
     */
    private Page menuAndHeadingFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(MENU_HEADING_PAGE_TITLE)
                      .addContent(this.manyItemsDropdown(factory, MENU_STANDALONE_TOGGLE, org.omnaest.react4j.domain.Dropdown.Presentation.BUTTON, true))
                      .addContent(factory.newCard()
                                         .withLinkLocator(MENU_CARD_LOCATOR)
                                         .withTitle("Scrolling menu in a card")
                                         .withContent(this.manyItemsDropdown(factory, MENU_IN_CARD_TOGGLE, org.omnaest.react4j.domain.Dropdown.Presentation.BUTTON, true)))
                      .addContent(factory.newCard()
                                         .withLinkLocator(MENU_NAV_CARD_LOCATOR)
                                         .withTitle("Scrolling navigation menu in a card")
                                         .withContent(this.manyItemsDropdown(factory, MENU_NAV_TOGGLE, org.omnaest.react4j.domain.Dropdown.Presentation.NAV, true)))
                      .addContent(factory.newCard()
                                         .withLinkLocator(MENU_PLAIN_CARD_LOCATOR)
                                         .withTitle("Menu as before")
                                         .withContent(this.manyItemsDropdown(factory, MENU_PLAIN_TOGGLE, org.omnaest.react4j.domain.Dropdown.Presentation.BUTTON, false)))
                      .addContent(factory.newCard()
                                         .withLinkLocator(HEADING_CARD_LOCATOR)
                                         .withTitle("Heading looks")
                                         .withContent(factory.newStack()
                                                             .withGap(2)
                                                             .withContent(java.util.List.<UIComponent<?>>of(factory.newHeading()
                                                                                                                   .withText(HEADING_VISUAL_TEXT)
                                                                                                                   .withLevel(org.omnaest.react4j.domain.Heading.Level.H1)
                                                                                                                   .withVisualLevel(org.omnaest.react4j.domain.Heading.Level.H4),
                                                                                                            factory.newHeading()
                                                                                                                   .withText(HEADING_PLAIN_H4_TEXT)
                                                                                                                   .withLevel(org.omnaest.react4j.domain.Heading.Level.H4),
                                                                                                            factory.newHeading()
                                                                                                                   .withText(HEADING_PLAIN_H1_TEXT)
                                                                                                                   .withLevel(org.omnaest.react4j.domain.Heading.Level.H1)))));
    }

    /**
     * Card scrolling (plan-410 L1): four cards, each holding a 2000 pixel wide container that cannot fit any card.
     */
    private Page cardScrollFixture(UIComponentFactory factory)
    {
        java.util.function.Supplier<UIComponent<?>> wide = () -> factory.newSizedContainer()
                                                                        .withWidthInPixel(WIDE_CONTENT_PIXELS)
                                                                        .withContent(factory.newText()
                                                                                            .addText("Content that is " + WIDE_CONTENT_PIXELS + " pixels wide"));
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(CARD_SCROLL_PAGE_TITLE)
                      .addContent(factory.newCard()
                                         .withLinkLocator(SCROLL_CARD_LOCATOR)
                                         .withTitle("Default card")
                                         .withContent(wide.get()))
                      .addContent(factory.newCard()
                                         .withLinkLocator(NO_SCROLL_CARD_LOCATOR)
                                         .withTitle("No sideways scroll")
                                         .withHorizontalScroll(false)
                                         .withContent(wide.get()))
                      .addContent(factory.newCard()
                                         .withLinkLocator(FULL_HEIGHT_CARD_LOCATOR)
                                         .withTitle("Full height")
                                         .withFullHeight(true)
                                         .withContent(wide.get()))
                      .addContent(factory.newCard()
                                         .withLinkLocator(FULL_HEIGHT_NO_SCROLL_LOCATOR)
                                         .withTitle("Full height, no sideways scroll")
                                         .withFullHeight(true)
                                         .withHorizontalScroll(false)
                                         .withContent(wide.get()));
    }

    /**
     * A partner screen (plan-372 K3a and K3b): the level 1 section "Layout" holds a grid of three cells, each {@code withColumnSpan(MD, 6)} and
     * {@code withColumnSpan(LG, 4)} and the third also {@code withHiddenBelow(MD)}; the level 1 section "Partner" holds a {@code DescriptionList} of six items, one
     * of which is a {@link Badge}.
     */
    private Page responsiveFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(RESPONSIVE_PAGE_TITLE)
                      .addSection(layout -> layout.withTitle(RESPONSIVE_LAYOUT_TITLE)
                                                  .addContent(factory.newGridContainer()
                                                                     .addRow(row -> row.addCell(cell -> cell.withColumnSpan(GridContainer.Breakpoint.LG, 4)
                                                                                                            .withColumnSpan(GridContainer.Breakpoint.MD, 6)
                                                                                                            .withContent(factory.newText()
                                                                                                                                .addText(RESPONSIVE_CELLS.get(0))))
                                                                                       .addCell(cell -> cell.withColumnSpan(GridContainer.Breakpoint.LG, 4)
                                                                                                            .withColumnSpan(GridContainer.Breakpoint.MD, 6)
                                                                                                            .withContent(factory.newText()
                                                                                                                                .addText(RESPONSIVE_CELLS.get(1))))
                                                                                       .addCell(cell -> cell.withColumnSpan(GridContainer.Breakpoint.LG, 4)
                                                                                                            .withColumnSpan(GridContainer.Breakpoint.MD, 12)
                                                                                                            .withHiddenBelow(GridContainer.Breakpoint.MD)
                                                                                                            .withContent(factory.newText()
                                                                                                                                .addText(RESPONSIVE_CELLS.get(2)))))))
                      .addSection(partner -> partner.withTitle(DESCRIPTION_LIST_SECTION_TITLE)
                                                    .addContent(factory.newDescriptionList()
                                                                       .addItem(DESCRIPTION_TERMS.get(0), "Pumpwerk GmbH")
                                                                       .addItem(DESCRIPTION_TERMS.get(1), factory.newBadge()
                                                                                                                 .withText(DESCRIPTION_BADGE_TEXT)
                                                                                                                 .withStyle(Badge.Style.SUCCESS))
                                                                       .addItem(DESCRIPTION_TERMS.get(2), "Anna Meyer")
                                                                       .addItem(DESCRIPTION_TERMS.get(3), "anna.meyer@pumpwerk.example")
                                                                       .addItem(DESCRIPTION_TERMS.get(4), "+49 30 1234567")
                                                                       .addItem(DESCRIPTION_TERMS.get(5), "Hauptstrasse 1, 10115 Berlin")));
    }

    /**
     * A monitoring screen: the section "Pumps" holds a compact, hoverable table of eight pumps (six columns, so that it scrolls sideways inside its responsive
     * wrapper on a phone) whose every row has an action menu (Edit, Restart, a divider, Delete) and whose pump name is a link (plan-372 K2b); inside the section the
     * panel "Pump N history" holds a striped regular table and the group "Last service" a plain one.
     * <p>
     * Clicking a pump name selects that pump: the selection is server state ({@link #selectedPump}, pump {@value #TABLE_INITIAL_PUMP} at first), the row of the
     * selected pump is drawn selected and the history panel follows the selection. The whole section is built inside a rerendering container, so a click
     * rebuilds it from that state.
     */
    private Page tableFixture(UIComponentFactory factory)
    {
        return factory.newPage()
                      .withWidth(Page.Width.WIDE)
                      .withTitle(TABLE_PAGE_TITLE)
                      .addContent(f -> f.newRerenderingContainer()
                                        .enableStaticNodeRerendering()
                                        .withContent(this::pumpsSection));
    }

    private UIComponent<?> pumpsSection(UIComponentFactory factory)
    {
        int selected = this.selectedPump.get();
        org.omnaest.react4j.component.table.Table pumps = factory.newTable()
                                                                 .withColumnTitles("Pump", "Location", "Status", "Flow", "Pressure", "Last service")
                                                                 .withDensity(org.omnaest.react4j.component.table.Table.Density.COMPACT)
                                                                 .withHover(true)
                                                                 .withStackedBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD);
        for (int number = 1; number <= TABLE_PUMP_COUNT; number++)
        {
            int pump = number;
            pumps.addRow(row -> row.withSelected(pump == selected)
                                   .addCell(cell -> cell.withLink("Pump " + pump, () -> this.selectedPump.set(pump)))
                                   .addCellContent(f -> f.newText()
                                                         .addText("Hall " + (1 + pump % 3)))
                                   .addCellContent(f -> f.newText()
                                                         .addText(pump == 3 ? "Needs attention" : "Online"))
                                   .addCellContent(f -> f.newText()
                                                         .addText((3 + pump % 4) + "." + pump + " m3/h"))
                                   .addCellContent(f -> f.newText()
                                                         .addText("2." + (pump % 10) + " bar"))
                                   .addCellContent(f -> f.newText()
                                                         .addText("" + pump + " November 2026"))
                                   .withActions(TABLE_ACTIONS_LABEL + pump, menu -> menu.addItem(item -> item.withText(TABLE_MENU_ITEMS.get(0)))
                                                                                        .addItem(item -> item.withText(TABLE_MENU_ITEMS.get(1)))
                                                                                        .addDivider()
                                                                                        .addItem(item -> item.withText(TABLE_MENU_ITEMS.get(2)))));
        }
        return factory.newSection()
                      .withTitle(TABLE_SECTION_TITLE)
                      .addContent(pumps)
                      .addSection(panel -> panel.withTitle(tablePanelTitle(selected))
                                                .addContent(factory.newTable()
                                                                   .withColumnTitles("Date", "Event")
                                                                   .withStriped(true)
                                                                   .addRowTextContent(java.util.List.of("2 March 2026", "Filter changed"))
                                                                   .addRowTextContent(java.util.List.of("2 June 2026", "Pressure checked"))
                                                                   .addRowTextContent(java.util.List.of("2 November 2026", "Seal replaced")))
                                                .addSection(group -> group.withTitle(TABLE_GROUP_TITLE)
                                                                          .addContent(factory.newTable()
                                                                                             .withColumnTitles("Item", "Result")
                                                                                             .addRowTextContent(java.util.List.of("Seal", "Replaced"))
                                                                                             .addRowTextContent(java.util.List.of("Filter", "Clean")))));
    }

    /** The title of the history panel of the given pump, "Pump 3 history" for pump 3 ({@link #TABLE_PANEL_TITLE}). */
    public static String tablePanelTitle(int pump)
    {
        return "Pump " + pump + " history";
    }
    private org.omnaest.react4j.component.table.Table table(UIComponentFactory factory)
    {
        return factory.newTable()
                      .withColumnTitles("Item", "Count")
                      .addRowTextContent(java.util.List.of("Alpha", "12"))
                      .addRowTextContent(java.util.List.of("Beta", "7"));
    }
}
