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
package org.omnaest.react4j.component.form;

import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

import org.omnaest.react4j.component.form.upload.UploadChannel;
import org.omnaest.react4j.domain.Icon;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.context.Context;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.context.document.Document.Field;
import org.omnaest.utils.functional.TriFunction;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

public interface Form extends UIComponent<Form>
{
    public Form withResponsiveness(boolean responsive);

    /**
     * Lays this form's controls out on ONE line, as a Bootstrap input group - an input with its button joined to the
     * right of it, sharing a single border, the way a search or message box reads.
     *
     * Field labels are kept for screen readers but hidden visually, because a visible label inside an input group
     * breaks the joined shape. Give every input a placeholder when using this: it is what the input announces as its
     * accessible name once the label is not on screen.
     *
     * Intended for a small form - a message box, a search, a filter. A multi-field form crammed onto one line stops
     * being readable well before it stops fitting.
     *
     * @param inlineControls
     *            {@code true} to lay the controls out on one line
     * @return this
     */
    public Form withInlineControls(boolean inlineControls);

    /**
     * Renders every button element of this form together, in ONE row, at the position of the first button: stacked and full width on a phone, side by
     * side at their natural width and right-aligned from the medium breakpoint (Bootstrap's documented {@code d-grid gap-2 d-md-flex} pattern). The buttons
     * keep the order they were added in and carry no label of their own; the framework never reorders them, so the order a caller declares is the order the
     * user sees (put the primary action last to have it at the right edge). A form without buttons, and a form that never calls this method, render exactly
     * as before.
     *
     * @return this
     */
    public Form withButtonRow();

    public Form withDisabledResponsiveness();

    public Form add(Function<FormElementFactory, FormElement<?>> formElementFactoryConsumer);

    /**
     * Adds an element obtained from this form's {@link FormElementFactory} (or created by one of the {@code addXxx} methods).
     *
     * @param formElement
     * @return this
     * @throws IllegalArgumentException
     *             if the element was not created by the framework, since only those can be rendered
     */
    public Form add(FormElement<?> formElement);

    public Form addInputField(Consumer<InputFormElement> inputField);

    public Form addButton(Consumer<ButtonFormElement> button);

    public Form addRange(Consumer<RangeFormElement> range);

    public Form addDropdown(Consumer<DropDownFormElement> dropdown);

    public Form addCheckbox(Consumer<CheckboxFormElement> checkbox);

    public Form addFileUpload(Consumer<FileUploadFormElement> fileUpload);

    Form attachTo(Document document);

    /**
     * Gives this form an explicit identity: its UI context id is exactly {@code key}, and the form's data (its elements' values, the data a button handler
     * receives) lives in that context.
     * <p>
     * Without this call the id is derived from the component's parent chain, and only a {@code Card} registers itself as a parent, so two forms under one
     * parent path share one id. Two forms with distinct keys are independent even under the same parent. A form rebuilt for another record with another key
     * shows that record's initial data, because the browser holds one context per id. Use a key that is stable for the record and unique on the screen, for
     * example {@code "customer-" + id}; two forms with the same key share one context, and the same field name with different initial values in them is what
     * {@code ContextIdConflictLint} reports. This replaces {@code withUIContext(.. ctx.withId(key))} combined with {@code attachTo(Document)}. A form that
     * never calls this method renders exactly as before.
     *
     * @param key
     *            the context id; not null and not blank
     * @return this
     * @throws IllegalArgumentException
     *             if the key is null or blank
     */
    public Form withContextKey(String key);

    Form onChange(FormOnChangeEventHandler eventHandler);

    public static interface FormElement<FE extends FormElement<?>>
    {
        public FE withLabel(String label);

        public FE withDescription(String description);

        public FE withColumnSpan(ColumnSpan columnSpan);

        public FE withColumnSpan(int columnSpan);

        public static enum ColumnSpan
        {
            ONE_COLUMN, TWO_COLUMNS, THREE_COLUMNS, FOUR_COLUMNS, FIVE_COLUMNS, SIX_COLUMNS, SEVEN_COLUMNS, EIGHT_COLUMNS, NINE_COLUMNS, TEN_COLUMNS, ELEVEN_COLUMNS, TWELVE_COLUMNS
        }
    }

    public static interface FormFieldElement<FE extends FormFieldElement<?>> extends FormElement<FE>
    {
        public FE attachToField(Document.Field field);
    }

    public static interface InputFormElement extends FormFieldElement<InputFormElement>
    {
        public InputFormElement withPlaceholder(String placeholder);

        public InputFormElement withType(InputType inputType);

        /**
         * Adds a button beside this input that shows and hides the typed password, for an input of type {@link InputType#PASSWORD}. The toggle is a button
         * with an icon whose accessible name is a framework label ("Show password" / "Hide password", translated like every framework text); pressing it
         * switches the input between password and text display in the browser only, so nothing is sent to the server by it.
         *
         * @return this
         * @throws IllegalStateException
         *             when the form is rendered and this input is not of type {@link InputType#PASSWORD}
         */
        public InputFormElement withVisibilityToggle();

        /**
         * Optional handler invoked (via the normal {@code /ui/event} round-trip) when the user presses Enter while focused on this input. Registered
         * under this input's OWN {@link org.omnaest.react4j.domain.raw.Target}, distinct from any sibling button's target, so it
         * cannot double-fire alongside a button click.
         *
         * @param eventHandler
         * @return
         */
        public InputFormElement onEnter(ButtonFormElement.ButtonEventHandler eventHandler);

        public static enum InputType
        {
            TEXT, PASSWORD
        }

    }

    public static interface DropDownFormElement extends FormFieldElement<DropDownFormElement>
    {
        /**
         * Enables the multiselect support. Note that with this flag enabled the {@link Data#getFieldValue(String)} will return a {@link Value#asStringList()}
         * object instead of a simple {@link Value#asString()}.
         * 
         * @param enabled
         * @return
         */
        public DropDownFormElement withMultiselectSupport(boolean enabled);

        /**
         * Similar to {@link #withMultiselectSupport(boolean)} with true as parameter
         * 
         * @return
         */
        public DropDownFormElement withMultiselectSupport();

        public DropDownFormElement withOptions(Consumer<DropDownOptions> options);

        public static interface DropDownOptions
        {
            public DropDownOptions addOption(String key, String label);

            public DropDownOptions addOption(String key, String label, boolean disabled);

            public DropDownOptions addDisabledOption(String key, String label);

            public DropDownOptions addOptions(Map<String, String> options);
        }

    }

    public static interface RangeFormElement extends FormFieldElement<RangeFormElement>
    {
        @Override
        public RangeFormElement withLabel(String label);

        public RangeFormElement withInitialValue(int initialValue);

        public RangeFormElement withMin(int min);

        public RangeFormElement withMax(int max);

        public RangeFormElement withStep(int step);

        public RangeFormElement withDisabled(boolean disabled);

    }

    public static interface ButtonFormElement extends FormElement<ButtonFormElement>
    {
        public ButtonFormElement attachTo(Document document);

        public ButtonFormElement withText(String text);

        /**
         * Shows an icon before the button's text. The icon is decorative ({@code aria-hidden}). A form button has no aria label, so an icon needs the
         * visible text beside it: an icon with no text is rejected when the form renders ({@link IllegalStateException} naming
         * {@code withText}).
         *
         * @param icon
         *            the icon, or {@code null} for none
         * @return this
         */
        public ButtonFormElement withIcon(Icon.StandardIcon icon);

        public ButtonFormElement withVariant(Variant variant);

        public ButtonFormElement withSize(Size size);

        public ButtonFormElement withOutline(boolean outline);

        public ButtonFormElement withOutline();

        public ButtonFormElement onClick(ButtonEventHandler eventHandler);

        public ButtonFormElement onClick(ButtonEventHandlerWithMessaging eventHandler);

        public ButtonFormElement saveOnClick();

        /**
         * Keeps this button disabled until the checkbox of THIS form on the given field is ticked, for an irreversible action the user must acknowledge first.
         * The browser enables the button as soon as the box is ticked and disables it again when the box is unticked, with no round trip to the server. The
         * disabled state is the native {@code disabled} attribute, so the button cannot be pressed, and while it is disabled the button is described by the
         * checkbox's label, so a screen reader announces why. A server side check of the acknowledgement in the button's {@code onClick} stays the second line
         * of defence: the gate is a convenience of the client and not a guarantee. A button that never calls this method renders exactly as before.
         *
         * @param checkboxField
         *            the field name of a {@link CheckboxFormElement} of the same form, not null and not blank
         * @return this
         * @throws IllegalArgumentException
         *             if the field name is null or blank
         * @throws IllegalStateException
         *             when the form is rendered and holds no checkbox on that field
         */
        public ButtonFormElement withDisabledUntilChecked(String checkboxField);

        /**
         * Same as {@link #withDisabledUntilChecked(String)}, naming the checkbox by the {@link Field} it is attached to.
         *
         * @param checkboxField
         *            the field of a {@link CheckboxFormElement} of the same form, not null
         * @return this
         */
        public ButtonFormElement withDisabledUntilChecked(Field checkboxField);

        @Getter
        @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
        public static enum Variant
        {
            REGULAR(""), PRIMARY("primary"), SECONDARY("secondary"), SUCCESS("success"), DANGER("danger"), WARNING("warning"), INFO("info"), LIGHT("light"), DARK("dark"), LINK("link");

            private final String identifier;
        }

        @Getter
        @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
        public static enum Size
        {
            REGULAR(""), SMALL("sm"), LARGE("lg");

            private final String identifier;
        }

        public static interface ButtonEventHandler extends BiFunction<Data, Context, Data>
        {
        }

        public static interface ButtonEventHandlerWithMessaging extends TriFunction<Data, Messaging, Context, Data>
        {
        }

        public static interface Messaging
        {
            public Messaging addValidationMessage(String field, String text);

            public Messaging addValidationMessage(Field field, String text);

            public Messaging addValidationMessage(String field, ValidationMessageType validationMessageType, String text);

            public Messaging addValidationMessage(Field field, ValidationMessageType validationMessageType, String text);
        }

    }

    public static interface CheckboxFormElement extends FormFieldElement<CheckboxFormElement>
    {
        @Override
        public CheckboxFormElement withLabel(String label);

        public CheckboxFormElement withInitialValue(boolean initialValue);

        public CheckboxFormElement withDisabled(boolean disabled);

        public CheckboxFormElement withType(CheckboxType checkboxType);

        public static enum CheckboxType
        {
            REGULAR, SWITCH
        }

    }

    public static interface FileUploadFormElement extends FormFieldElement<FileUploadFormElement>
    {
        /**
         * Assigns the sink that receives the uploaded bytes. See {@link UploadChannel} for the size/content-type policy and the requirement to hold a
         * stable channel reference across renders.
         *
         * @param uploadChannel
         * @return
         */
        public FileUploadFormElement withUploadChannel(UploadChannel uploadChannel);

        /**
         * UX hinting only (the {@code accept} attribute on the underlying HTML file input) - never a security control. Content-type enforcement is done
         * server-side via {@link UploadChannel#acceptedContentTypes()}.
         *
         * @param accept
         * @return
         */
        public FileUploadFormElement withAccept(String accept);

        /**
         * Optional handler invoked (via the normal {@code /ui/event} round-trip) once the upload has completed and its receipt has been written into the
         * bound field.
         *
         * @param eventHandler
         * @return
         */
        public FileUploadFormElement onUpload(ButtonFormElement.ButtonEventHandler eventHandler);

        /**
         * Opts this element into the unbuffered upload transport: the request body is delivered to the {@link UploadChannel} without the servlet container
         * ever writing it to a temporary file or buffering it in a request-size-proportional heap allocation. See {@code FileUploadController}'s javadoc for
         * the mechanism and for why the default (multipart) transport does not have this property.
         * <p>
         * Default is {@code false} - opt-in only, so an element that does not call this behaves exactly as before this capability existed.
         *
         * @return
         */
        public FileUploadFormElement withUnbufferedTransport();

    }

    public static enum ValidationMessageType
    {
        VALID, INVALID
    }

    public static interface FormElementFactory
    {
        public InputFormElement newInputField();

        public ButtonFormElement newButton();

        public RangeFormElement newRange();

        public DropDownFormElement newDropdown();

        public CheckboxFormElement newCheckbox();

        public FileUploadFormElement newFileUpload();
    }

    public static interface FormOnChangeEventHandler extends BiFunction<Data, Context, Data>
    {
    }
}
