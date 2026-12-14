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
package org.omnaest.react4j.component.form.internal;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;

import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.form.internal.data.FormData;
import org.omnaest.react4j.component.form.internal.element.ButtonFormElementImpl;
import org.omnaest.react4j.component.form.internal.element.CheckboxFormElementImpl;
import org.omnaest.react4j.component.form.internal.element.DropdownFormElementImpl;
import org.omnaest.react4j.component.form.internal.element.FileUploadFormElementImpl;
import org.omnaest.react4j.component.form.internal.element.InputFormElementImpl;
import org.omnaest.react4j.component.form.internal.element.RangeFormElementImpl;
import org.omnaest.react4j.component.form.internal.element.RenderableFormElement;
import org.omnaest.react4j.component.form.internal.renderer.FormRendererImpl;
import org.omnaest.react4j.domain.DataEventHandler.MappedData;
import org.omnaest.react4j.domain.context.Context;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.context.data.DataContext;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.component.AbstractUIComponent;
import org.omnaest.react4j.service.internal.component.ComponentContext;
import org.omnaest.react4j.service.internal.component.uicontext.UIContextManager;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;
import org.omnaest.react4j.service.internal.upload.UploadChannelRegistry;
import org.omnaest.utils.element.cached.CachedElement;

public class FormImpl extends AbstractUIComponent<Form> implements Form
{
    private FormData.FormDataBuilder data;
    private String                   contextKey;

    public FormImpl(ComponentContext context)
    {
        this(context, FormData.builder());
    }

    public FormImpl(ComponentContext context, FormData.FormDataBuilder data)
    {
        super(context);
        this.data = data;
    }

    @Override
    public UIComponentRenderer asRenderer()
    {
        return new FormRendererImpl(this.data.build(), this::getId, this.getEventHandlerRegistry());
    }

    @Override
    public Form add(Function<FormElementFactory, FormElement<?>> formElementFactoryConsumer)
    {
        LocalizedTextResolverService textResolver = FormImpl.this.getTextResolver();
        Function<String, I18nText> i18nTextMapper = FormImpl.this.i18nTextMapper();
        EventHandlerRegistry eventHandlerRegistry = this.getEventHandlerRegistry();
        UploadChannelRegistry uploadChannelRegistry = this.getUploadChannelRegistry();
        UIContextManager uiContextManager = this.uiContextManager;
        CachedElement<? extends DataContext> dataContext = this.dataContextProvider;
        int numberOfFormElements = this.data.build()
                                            .getElements()
                                            .size();
        FormElement<?> formElement = formElementFactoryConsumer.apply(new FormElementFactory() {
            private AtomicInteger buttonCounter = new AtomicInteger(numberOfFormElements);

            @Override
            public InputFormElement newInputField()
            {
                return new InputFormElementImpl(FormImpl.this::newComponentId, textResolver, i18nTextMapper, eventHandlerRegistry, dataContext);
            }

            @Override
            public ButtonFormElement newButton()
            {
                return new ButtonFormElementImpl(FormImpl.this::newComponentId, textResolver, i18nTextMapper, eventHandlerRegistry, dataContext,
                                                 this.buttonCounter.incrementAndGet());
            }

            @Override
            public RangeFormElement newRange()
            {
                return new RangeFormElementImpl(FormImpl.this::newComponentId, textResolver, i18nTextMapper, eventHandlerRegistry, dataContext,
                                                uiContextManager);
            }

            @Override
            public DropDownFormElement newDropdown()
            {
                return new DropdownFormElementImpl(FormImpl.this::newComponentId, textResolver, i18nTextMapper, eventHandlerRegistry, dataContext);
            }

            @Override
            public CheckboxFormElement newCheckbox()
            {
                return new CheckboxFormElementImpl(FormImpl.this::newComponentId, textResolver, i18nTextMapper, eventHandlerRegistry, dataContext,
                                                   uiContextManager);
            }

            @Override
            public FileUploadFormElement newFileUpload()
            {
                return new FileUploadFormElementImpl(FormImpl.this::newComponentId, textResolver, i18nTextMapper, eventHandlerRegistry, dataContext,
                                                     uploadChannelRegistry);
            }

        });
        return this.add(formElement);
    }

    @Override
    public Form add(FormElement<?> formElement)
    {
        if (!(formElement instanceof RenderableFormElement))
        {
            throw new IllegalArgumentException("A form can only render form elements created by the framework (through its FormElementFactory or the Form.addXxx methods), but got: "
                                               + (formElement != null ? formElement.getClass()
                                                                                   .getName()
                                                       : "null"));
        }
        this.data.addElement((RenderableFormElement) formElement);
        return this;
    }

    @Override
    public Form addInputField(Consumer<InputFormElement> formElementConsumer)
    {
        return this.add(factory ->
        {
            InputFormElement formElement = factory.newInputField();
            formElementConsumer.accept(formElement);
            return formElement;
        });
    }

    @Override
    public Form addButton(Consumer<ButtonFormElement> formElementConsumer)
    {
        return this.add(factory ->
        {
            ButtonFormElement formElement = factory.newButton();
            formElementConsumer.accept(formElement);
            return formElement;
        });
    }

    @Override
    public Form addRange(Consumer<RangeFormElement> formElementConsumer)
    {
        return this.add(factory ->
        {
            RangeFormElement range = factory.newRange();
            formElementConsumer.accept(range);
            return range;
        });
    }

    @Override
    public Form addDropdown(Consumer<DropDownFormElement> formElementConsumer)
    {
        return this.add(factory ->
        {
            DropDownFormElement dropDown = factory.newDropdown();
            formElementConsumer.accept(dropDown);
            return dropDown;
        });
    }

    @Override
    public Form addCheckbox(Consumer<CheckboxFormElement> checkboxConsumer)
    {
        return this.add(factory ->
        {
            CheckboxFormElement checkbox = factory.newCheckbox();
            checkboxConsumer.accept(checkbox);
            return checkbox;
        });
    }

    @Override
    public Form addFileUpload(Consumer<FileUploadFormElement> fileUploadConsumer)
    {
        return this.add(factory ->
        {
            FileUploadFormElement fileUpload = factory.newFileUpload();
            fileUploadConsumer.accept(fileUpload);
            return fileUpload;
        });
    }

    @Override
    public UIComponentProvider<Form> asTemplateProvider()
    {
        return () ->
        {
            FormImpl template = new FormImpl(this.context, this.data.build()
                                                                    .toBuilder());
            return this.contextKey != null ? template.withContextKey(this.contextKey) : template;
        };
    }

    @Override
    public Form withContextKey(String key)
    {
        if (key == null || key.isBlank())
        {
            throw new IllegalArgumentException("Form.withContextKey requires a non-blank key, but got: " + (key == null ? "null" : "a blank text"));
        }
        this.contextKey = key;
        // the UI context carries the initial data and the ids of fields attached to a document; the data context gives every other element its id
        this.uiContextManager.getOrCreateUIContext()
                             .withId(key);
        this.dataContextProvider.get()
                                .withId(key);
        return this;
    }

    @Override
    public Form withInlineControls(boolean inlineControls)
    {
        this.data.inlineControls(inlineControls);
        return this;
    }

    @Override
    public Form withButtonRow()
    {
        this.data.buttonRow(true);
        return this;
    }

    @Override
    public Form withResponsiveness(boolean responsive)
    {
        this.data.responsive(responsive);
        return this;
    }

    @Override
    public Form withDisabledResponsiveness()
    {
        return this.withResponsiveness(false);
    }

    @Override
    public Form onChange(FormOnChangeEventHandler eventHandler)
    {
        this.data.eventHandler((previousData, previousInternalData) ->
        {
            Data data = eventHandler.apply(previousData, this.getEffectiveContext());
            Data internalData = previousInternalData.clone();
            return MappedData.builder()
                             .data(data)
                             .internalData(internalData)
                             .build();
        });
        return this;
    }

    @Override
    public Form attachTo(Document document)
    {
        this.data.document(document);
        return this;
    }

    protected Context getEffectiveContext()
    {
        return Optional.ofNullable(this.data.build()
                                            .getDocument())
                       .map(Document::getContext)
                       .orElseGet(this.dataContextProvider);
    }
}
