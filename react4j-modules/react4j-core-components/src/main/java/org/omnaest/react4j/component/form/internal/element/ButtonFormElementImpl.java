package org.omnaest.react4j.component.form.internal.element;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.omnaest.react4j.component.form.Form.ButtonFormElement;
import org.omnaest.react4j.component.form.Form.ValidationMessageType;
import org.omnaest.react4j.component.form.internal.renderer.node.element.FormButtonNode;
import org.omnaest.react4j.component.form.internal.renderer.node.element.FormElementNode;
import org.omnaest.react4j.component.form.internal.renderer.node.element.validation.ValidationFeedbackNode;
import org.omnaest.react4j.component.form.internal.renderer.node.element.validation.ValidationMessageNode;
import org.omnaest.react4j.domain.DataEventHandler;
import org.omnaest.react4j.domain.DataEventHandler.MappedData;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.context.Context;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.context.data.DataContext;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.context.document.Document.Field;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.raw.Handler;
import org.omnaest.react4j.domain.raw.Target;
import org.omnaest.react4j.domain.rendering.components.HandlerEmitter;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.service.internal.component.IconMarkup;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.nodes.handler.ServerHandler;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;
import org.omnaest.utils.FunctionUtils;
import org.omnaest.utils.PredicateUtils;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

public class ButtonFormElementImpl extends AbstractFormElementImpl<ButtonFormElement> implements ButtonFormElement
{
    private I18nText         text;
    private StandardIcon     icon;
    private DataEventHandler eventHandler;
    private int              index;
    private boolean          outline  = false;
    private boolean          disabled = false;
    private String           size     = Size.REGULAR.getIdentifier();
    private String           variant  = Variant.PRIMARY.getIdentifier();
    private ColumnSpan       columnSpan;
    private String           disabledUntilChecked;

    public ButtonFormElementImpl(Function<Class<?>, String> identityProvider, LocalizedTextResolverService textResolver, Function<String, I18nText> i18nTextMapper, EventHandlerRegistry eventHandlerRegistry, Supplier<? extends DataContext> parentDataContext, int index)
    {
        super(identityProvider, textResolver, i18nTextMapper, eventHandlerRegistry, parentDataContext);
        this.index = index;
    }

    @Override
    protected FormElementNode renderNode(RenderingProcessor renderingProcessor, FormElementNode node, Location location)
    {
        IconMarkup.requireNameWhenIconOnly("Form button", this.icon != null, this.text != null ? this.text.getDefaultText() : null, null,
                                           "withText(...) on this form button (it has no aria label)");
        Context dataContext = this.getEffectiveContext();
        Location buttonLocation = location.and("button[" + this.index + "]");
        Target target = Target.from(buttonLocation);
        Handler onClick = this.emitOnClickHandler(renderingProcessor, target);
        if (onClick instanceof ServerHandler)
        {
            ((ServerHandler) onClick).setContextId(dataContext.getId(location));
        }
        return node.toBuilder()
                   .type("BUTTON")
                   .button(FormButtonNode.builder()
                                         .text(this.textResolver.apply(this.text, location))
                                         .outline(this.outline)
                                         .size(this.size)
                                         .variant(this.variant)
                                         .onClick(onClick)
                                         .icon(this.icon != null ? this.icon.get() : null)
                                         .disabledUntilChecked(this.disabledUntilChecked)
                                         .build())
                   .disabled(this.disabled)
                   .build();
    }

    @Override
    public ButtonFormElement withText(String text)
    {
        this.text = this.i18nTextMapper.apply(text);
        return this;
    }

    @Override
    public ButtonFormElement withIcon(StandardIcon icon)
    {
        this.icon = icon;
        return this;
    }

    @Override
    public ButtonFormElement onClick(ButtonEventHandler eventHandler)
    {
        return this.onClick((data, messaging, buttonContext) -> FunctionUtils.applyWith(data, buttonContext, eventHandler));
    }

    @Override
    public ButtonFormElement onClick(ButtonEventHandlerWithMessaging eventHandler)
    {
        this.eventHandler = (previousData, previousInternalData) ->
        {
            MessagingImpl messaging = new MessagingImpl(this.i18nTextMapper, this.textResolver);
            Data data = eventHandler.apply(previousData, messaging, this.getEffectiveContext());
            Data internalData = previousInternalData.clone()
                                                    .setFieldValue("validationFeedback", messaging.build()
                                                                                                  .entrySet()
                                                                                                  .stream()
                                                                                                  .collect(Collectors.toMap(entry -> entry.getKey(),
                                                                                                                            entry -> entry.getValue())));
            return MappedData.builder()
                             .data(data)
                             .internalData(internalData)
                             .build();
        };
        return this;
    }

    @Override
    public ButtonFormElement attachTo(Document document)
    {
        this.document = document;
        return this;
    }

    @Override
    public ButtonFormElement withDisabledUntilChecked(String checkboxField)
    {
        if (checkboxField == null || checkboxField.isBlank())
        {
            throw new IllegalArgumentException("withDisabledUntilChecked needs the field name of a checkbox of the same form, but got: " + checkboxField);
        }
        this.disabledUntilChecked = checkboxField;
        return this;
    }

    @Override
    public ButtonFormElement withDisabledUntilChecked(Field checkboxField)
    {
        if (checkboxField == null)
        {
            throw new IllegalArgumentException("withDisabledUntilChecked needs the field of a checkbox of the same form, but got null");
        }
        return this.withDisabledUntilChecked(checkboxField.getFieldName());
    }

    @Override
    public ButtonFormElement saveOnClick()
    {
        return this.onClick((data, messages, dataContext) -> dataContext.asDataContext()
                                                                        .orElseThrow(() -> new IllegalArgumentException("A DataContext must be provided"))
                                                                        .persist(data)
                                                                        .get());
    }

    @RequiredArgsConstructor
    public static class MessagingImpl implements Messaging
    {
        private final Function<String, I18nText>      i18nTextMapper;
        private final LocalizedTextResolverService    textResolver;
        private final Map<String, ValidationMessages> messages = new HashMap<>();

        private static class ValidationMessages
        {
            @Getter
            private final List<ValidationMessageNode> messages = new ArrayList<>();

            public void addMessage(ValidationMessageNode validationMessageNode)
            {
                this.messages.add(validationMessageNode);
            }

            public boolean hasAnyInvalidMessage()
            {
                return this.messages.stream()
                                    .map(ValidationMessageNode::getType)
                                    .filter(PredicateUtils.equalsAnyOf(ValidationMessageNode.ValidationMessageType.INVALID))
                                    .findAny()
                                    .isEmpty();
            }

            public boolean hasAnyMessage()
            {
                return !this.messages.isEmpty();
            }

        }

        @Override
        public Messaging addValidationMessage(String field, String text)
        {
            return this.addValidationMessage(field, ValidationMessageType.INVALID, text);
        }

        @Override
        public Messaging addValidationMessage(Field field, String text)
        {
            return this.addValidationMessage(field.getFieldName(), text);
        }

        @Override
        public Messaging addValidationMessage(Field field, ValidationMessageType validationMessageType, String text)
        {
            return this.addValidationMessage(field.getFieldName(), validationMessageType, text);
        }

        @Override
        public Messaging addValidationMessage(String field, ValidationMessageType validationMessageType, String text)
        {
            this.messages.computeIfAbsent(field, f -> new ValidationMessages())
                         .addMessage(ValidationMessageNode.builder()
                                                          .type(ValidationMessageTypeMapper.mapToNodeType(validationMessageType))
                                                          .text(this.textResolver.apply(this.i18nTextMapper.apply(text), Location.empty()))
                                                          .build());
            return this;
        }

        public Map<String, ValidationFeedbackNode> build()
        {
            return this.messages.entrySet()
                                .stream()
                                .filter(entry -> entry.getValue()
                                                      .hasAnyMessage())
                                .collect(Collectors.toMap(entry -> entry.getKey(), entry ->
                                {
                                    ValidationMessages validationMessages = entry.getValue();
                                    return ValidationFeedbackNode.builder()
                                                                 .valid(validationMessages.hasAnyInvalidMessage())
                                                                 .messages(validationMessages.getMessages())
                                                                 .build();
                                }));
        }

    }

    @Override
    public ButtonFormElement withVariant(Variant variant)
    {
        if (variant != null)
        {
            this.variant = variant.getIdentifier();
        }
        return this;
    }

    @Override
    public ButtonFormElement withSize(Size size)
    {
        if (size != null)
        {
            this.size = size.getIdentifier();
        }
        return this;
    }

    @Override
    public ButtonFormElement withOutline(boolean outline)
    {
        this.outline = outline;
        return this;
    }

    @Override
    public ButtonFormElement withOutline()
    {
        return this.withOutline(true);
    }

    /**
     * plan-78 Cliff C1-A: obtains the {@code onClick} node-DTO {@link Handler} through the
     * {@link RenderingProcessor}'s {@link HandlerEmitter} instead of the previous direct pair -
     * {@code this.eventHandlerRegistry.registerDataEventHandler(...)} then {@code new ServerHandler(target)}.
     * Null-tolerant, mirroring {@code ButtonImpl.emitOnClickHandler(...)}: a {@code null} processor (the
     * {@code render(Location)} compatibility overload, or a raw Mockito mock) falls back to registering
     * directly against the field-held {@link #eventHandlerRegistry}, preserving pre-Slice-2 behavior for
     * callers that supply no real {@link HandlerEmitter}.
     *
     * @param renderingProcessor
     * @param target
     * @return
     */
    private Handler emitOnClickHandler(RenderingProcessor renderingProcessor, Target target)
    {
        HandlerEmitter handlerEmitter = renderingProcessor != null ? renderingProcessor.handlers() : null;
        if (handlerEmitter != null)
        {
            return handlerEmitter.emitDataEventHandler(target, this.eventHandler);
        }
        this.eventHandlerRegistry.registerDataEventHandler(target, this.eventHandler);
        return this.eventHandler != null ? new ServerHandler(target) : null;
    }

}
