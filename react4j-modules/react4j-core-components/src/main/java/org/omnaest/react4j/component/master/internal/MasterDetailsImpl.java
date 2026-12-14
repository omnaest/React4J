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
package org.omnaest.react4j.component.master.internal;

import java.util.List;
import java.util.Optional;

import org.omnaest.react4j.component.master.MasterDetails;
import org.omnaest.react4j.domain.Button;
import org.omnaest.react4j.domain.EventHandler;
import org.omnaest.react4j.domain.GridContainer;
import org.omnaest.react4j.domain.GridContainer.Breakpoint;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.Stack;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.rendering.RenderableUIComponent;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.support.ComponentAndUIContextConsumer;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.component.AbstractUIComponentWithSubComponents;
import org.omnaest.react4j.service.internal.component.ButtonImpl;
import org.omnaest.react4j.service.internal.component.ComponentContext;

import lombok.Builder;
import lombok.Data;

public class MasterDetailsImpl extends AbstractUIComponentWithSubComponents<MasterDetails> implements MasterDetails
{
    private MasterDetailsData.MasterDetailsDataBuilder data;

    public MasterDetailsImpl(ComponentContext context)
    {
        this(context, MasterDetailsData.builder());
    }

    public MasterDetailsImpl(ComponentContext context, MasterDetailsData.MasterDetailsDataBuilder data)
    {
        super(context);
        this.data = data;
    }

    @SuppressWarnings("rawtypes")
    private static class AbstractContainerImpl<RT> implements Container<RT>, UIComponentProvider<UIComponent<?>>
    {
        private UIComponent<?> content;
        private int            columnSpan = 6;

        public int getColumnSpan()
        {
            return this.columnSpan;
        }

        @Override
        public UIComponent get()
        {
            return this.content;
        }

        @SuppressWarnings("unchecked")
        @Override
        public RT withContent(UIComponent<?> content)
        {
            this.content = content;
            return (RT) this;
        }

        @SuppressWarnings("unchecked")
        @Override
        public RT withColumnSpan(int columnSpan)
        {
            this.columnSpan = columnSpan;
            return (RT) this;
        }

    }

    private static class DetailsContainerImpl extends AbstractContainerImpl<DetailsContainer> implements DetailsContainer
    {
    }

    private static class MasterContainerImpl extends AbstractContainerImpl<MasterContainer> implements MasterContainer
    {
    }

    @Data
    @Builder(toBuilder = true)
    public static class MasterDetailsData
    {
        private ComponentAndUIContextConsumer<MasterContainer>  masterComponentFunction;
        private ComponentAndUIContextConsumer<DetailsContainer> detailsComponentFunction;
        private Pane                                            activePane;
        private String                                          backText;
        private EventHandler                                    backHandler;
    }

    @SuppressWarnings("unchecked")
    @Override
    public UIComponentRenderer asRenderer()
    {
        return ((RenderableUIComponent<GridContainer>) this.createGridContainer()).asRenderer();
    }

    private GridContainer createGridContainer()
    {
        return this.context.getUiComponentFactory()
                           .newGridContainer()
                           .withUIContext((container, uiContext) ->
                           {
                               MasterDetailsData effectiveData = this.data.build();

                               MasterContainerImpl masterContainerImpl = new MasterContainerImpl();
                               Optional.of(effectiveData)
                                       .map(MasterDetailsData::getMasterComponentFunction)
                                       .ifPresent(componentFunction -> componentFunction.accept(masterContainerImpl, uiContext));

                               DetailsContainerImpl detailsContainerImpl = new DetailsContainerImpl();
                               Optional.of(effectiveData)
                                       .map(MasterDetailsData::getDetailsComponentFunction)
                                       .ifPresent(componentFunction -> componentFunction.accept(detailsContainerImpl, uiContext));

                               Pane activePane = effectiveData.getActivePane();
                               container.addRow(row -> row.addCell(cell -> cell.withColumnSpan(masterContainerImpl.getColumnSpan())
                                                                               .withHiddenBelow(activePane == Pane.DETAILS ? Breakpoint.MD : null)
                                                                               .withContent(() -> masterContainerImpl.get()))
                                                          .addCell(cell -> cell.withColumnSpan(detailsContainerImpl.getColumnSpan())
                                                                               .withHiddenBelow(activePane == Pane.MASTER ? Breakpoint.MD : null)
                                                                               .withContent(() -> this.withBackAction(effectiveData, detailsContainerImpl.get()))));
                           });
    }

    /**
     * The details content, with the back button above it when one was asked for and the details are the active pane; otherwise the content itself, so a
     * MasterDetails without the call renders as it always did.
     */
    @SuppressWarnings("rawtypes")
    private UIComponent withBackAction(MasterDetailsData effectiveData, UIComponent details)
    {
        if (effectiveData.getBackText() == null || effectiveData.getActivePane() != Pane.DETAILS)
        {
            return details;
        }
        UIComponentFactory factory = this.context.getUiComponentFactory();
        Button back = factory.newButton()
                             .withName(effectiveData.getBackText())
                             .withStyle(Button.Style.LINK)
                             .withIcon(StandardIcon.CHEVRON_LEFT)
                             .onClick(effectiveData.getBackHandler());
        if (back instanceof ButtonImpl)
        {
            ((ButtonImpl) back).asReturningFocusToSelection();
        }
        // The room below the button belongs to the back cell, so it disappears with it from md: the empty text is the second item of a stack with a gap, which leaves
        // exactly one gap of room below the button. A gap between the back row and the details instead would stay (the row is a flex item even when its only cell is
        // hidden) and push the details below the top of the list at md and above.
        // The button sits in a horizontal stack of its own (hstack, a flex ROW) so that it keeps its natural width: a direct child of the vertical stack (vstack, a flex
        // COLUMN) stretches to the full width of the cell, which drew the link as a full-width bar (plan-372 K7a1).
        Stack naturalWidthBack = factory.newStack()
                                        .withDirection(Stack.Direction.HORIZONTAL)
                                        .withGap(0)
                                        .withContent(List.<UIComponent<?>>of(back));
        Stack backWithRoom = factory.newStack()
                                    .withDirection(Stack.Direction.VERTICAL)
                                    .withGap(3)
                                    .withContent(List.<UIComponent<?>>of(naturalWidthBack, factory.newText()));
        GridContainer backRow = factory.newGridContainer()
                                       .addRow(row -> row.addCell(cell -> cell.withColumnSpan(12)
                                                                              .withHiddenFrom(Breakpoint.MD)
                                                                              .withContent(backWithRoom)));
        return factory.newStack()
                      .withDirection(Stack.Direction.VERTICAL)
                      .withGap(0)
                      .withContent(List.<UIComponent<?>>of(backRow, details));
    }

    @Override
    public UIComponentProvider<MasterDetails> asTemplateProvider()
    {
        return () -> new MasterDetailsImpl(this.context, this.data.build()
                                                                  .toBuilder());
    }

    @Override
    public MasterDetails withMasterContainer(ComponentAndUIContextConsumer<MasterContainer> masterComponentFunction)
    {
        this.data.masterComponentFunction(masterComponentFunction);
        return this;
    }

    @Override
    public MasterDetails withDetailsContainer(ComponentAndUIContextConsumer<DetailsContainer> detailsComponentFunction)
    {
        this.data.detailsComponentFunction(detailsComponentFunction);
        return this;
    }

    @Override
    public MasterDetails withActivePane(Pane pane)
    {
        this.data.activePane(pane);
        return this;
    }

    @Override
    public MasterDetails withBackAction(String text, EventHandler onBack)
    {
        if (text == null || text.isBlank())
        {
            throw new IllegalArgumentException("MasterDetails.withBackAction: the text must not be null or blank");
        }
        if (onBack == null)
        {
            throw new IllegalArgumentException("MasterDetails.withBackAction: the handler must not be null");
        }
        this.data.backText(text)
                 .backHandler(onBack);
        return this;
    }
}
