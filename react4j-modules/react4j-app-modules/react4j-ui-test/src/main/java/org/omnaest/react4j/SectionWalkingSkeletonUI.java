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

import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.domain.Button;
import org.omnaest.react4j.domain.ReactUI;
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
 * ({@code SectionLayoutChecks}). The fixture is not a second provider, so the exclusivity of providers is untouched.
 */
@Service
@Profile(SectionWalkingSkeletonUI.PROFILE + " & !treeTableFullWindow & !pageWalkingSkeleton")
public class SectionWalkingSkeletonUI implements ReactUIProvider
{
    public static final String                 PROFILE               = "sectionWalkingSkeleton";
    /**
     * Together with {@link #PROFILE}: serve {@link #fixture} instead of the setup screen.
     */
    public static final String                 FIXTURE_PROFILE       = "sectionGapFixture";

    public static final String                 TITLE                 = "Create your vault";
    public static final String                 SUBTITLE              = "Choose a master password for this device.";
    public static final String                 ABOUT_TITLE           = "About your vault";
    public static final String                 ABOUT_FIRST           = "Your vault keeps documents and credentials on this device only.";
    public static final String                 ABOUT_SECOND          = "Everything in it is encrypted with your master password, which this app never stores.";
    public static final String                 PASSWORD_TITLE        = "Master password";
    public static final String                 PASSWORD_SUBTITLE     = "Use at least 12 characters.";
    public static final String                 ACTION_NAME           = "How it works";
    public static final String                 PASSWORD_LABEL        = "Master password";
    public static final String                 CONFIRMATION_LABEL    = "Confirm password";
    public static final String                 ACKNOWLEDGEMENT_LABEL = "I understand that the password cannot be recovered";
    public static final String                 SUBMIT_BUTTON         = "Create vault";

    /**
     * The texts of the unstructured control group of the fixture
     */
    public static final java.util.List<String> CONTROL_TEXTS         = java.util.List.of("Control text one.", "Control text two.", "Control text three.");

    private static final String                PASSWORD_FIELD        = "masterPassword";
    private static final String                CONFIRMATION_FIELD    = "masterPasswordConfirmation";
    private static final String                ACKNOWLEDGED_FIELD    = "acknowledged";

    private final Environment                  environment;

    @Autowired
    public SectionWalkingSkeletonUI(Environment environment)
    {
        this.environment = environment;
    }

    @Override
    public void accept(ReactUI reactUI)
    {
        if (this.environment.acceptsProfiles(Profiles.of(FIXTURE_PROFILE)))
        {
            reactUI.addNewComponent(this::fixture);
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

    private org.omnaest.react4j.component.table.Table table(UIComponentFactory factory)
    {
        return factory.newTable()
                      .withColumnTitles("Item", "Count")
                      .addRowTextContent(java.util.List.of("Alpha", "12"))
                      .addRowTextContent(java.util.List.of("Beta", "7"));
    }
}
