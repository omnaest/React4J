package org.omnaest.react4j.component.table.internal.renderer;

import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.text.StringEscapeUtils;
import org.omnaest.react4j.component.table.Table.Density;
import org.omnaest.react4j.component.table.internal.TableImpl.CellImpl;
import org.omnaest.react4j.component.table.internal.TableImpl.RowImpl;
import org.omnaest.react4j.component.table.internal.data.TableData;
import org.omnaest.react4j.component.table.internal.renderer.node.TableNode;
import org.omnaest.react4j.component.table.internal.renderer.node.TableNode.CellNode;
import org.omnaest.react4j.component.table.internal.renderer.node.TableNode.OptionsNode;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.rendering.components.LocationSupport;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.rendering.node.NodeRenderer;
import org.omnaest.react4j.domain.rendering.node.NodeRendererRegistry;
import org.omnaest.react4j.domain.rendering.node.NodeRenderingProcessor;
import org.omnaest.react4j.service.internal.component.DropdownImpl;
import org.omnaest.react4j.service.internal.component.IconMarkup;
import org.omnaest.react4j.service.internal.nodes.ButtonNode;
import org.omnaest.react4j.service.internal.nodes.DropdownNode;
import org.omnaest.react4j.service.internal.service.FrameworkLabel;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;
import org.omnaest.utils.MapperUtils;
import org.omnaest.utils.element.bi.BiElement;
import org.omnaest.utils.functional.Provider;
import org.omnaest.utils.template.TemplateUtils;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class TableRendererImpl implements UIComponentRenderer
{
    private final TableData                    data;
    private final LocalizedTextResolverService textResolver;
    private final Provider<String>             idProvider;

    @Override
    public Location getLocation(LocationSupport locationSupport)
    {
        return locationSupport.createLocation(this.idProvider.get());
    }

    @Override
    public Node render(RenderingProcessor renderingProcessor, Location location, Optional<Data> persistenceData)
    {
        return TableNode.builder()
                        .rowActionsLabel(this.data.getRows()
                                                  .stream()
                                                  .anyMatch(row -> row.getActions() != null) ? FrameworkLabel.ROW_ACTIONS.resolve(this.textResolver) : null)
                        .columnTitles(this.textResolver.apply(this.data.getColumnTitles(), location))
                        .rows(this.data.getRows()
                                       .stream()
                                       .map(MapperUtils.withIntCounter())
                                       .map(rowAndIndex -> new TableNode.RowNode().setActions(this.renderActions(renderingProcessor, location, rowAndIndex))
                                                                                  .setSelected(rowAndIndex.getFirst()
                                                                                                          .isSelected() ? Boolean.TRUE : null)
                                                                                  .setCells(rowAndIndex.getFirst()
                                                                                                       .getCells()
                                                                                                       .stream()
                                                                                                       .map(MapperUtils.withIntCounter())
                                                                                                       .map(this.createCellRenderer(renderingProcessor,
                                                                                                                                    location, rowAndIndex))
                                                                                                       .collect(Collectors.toList())))
                                       .collect(Collectors.toList()))
                        .options(OptionsNode.builder()
                                            .responsive(this.data.isResponsive())
                                            .size(this.data.getSize())
                                            .density(this.data.getDensity() != null && this.data.getDensity() != Density.REGULAR ? this.data.getDensity()
                                                                                                                                            .name()
                                                    : null)
                                            .hover(this.data.isHover() ? Boolean.TRUE : null)
                                            .striped(this.data.isStriped() ? Boolean.TRUE : null)
                                            .stackedBelow(this.data.getStackedBelow() != null ? this.data.getStackedBelow()
                                                                                                         .name()
                                                    : null)
                                            .stackedFullWidthColumns(this.data.getStackedFullWidthColumns()
                                                                              .isEmpty() ? null : this.data.getStackedFullWidthColumns())
                                            .build())
                        .build();
    }

    private Node renderActions(RenderingProcessor renderingProcessor, Location location, BiElement<RowImpl, Integer> rowAndIndex)
    {
        DropdownImpl actions = rowAndIndex.getFirst()
                                          .getActions();
        return actions != null ? renderingProcessor.process(actions, this.createActionsLocation(location, rowAndIndex)) : null;
    }

    private Location createActionsLocation(Location location, BiElement<RowImpl, Integer> rowAndIndex)
    {
        return Optional.ofNullable(location)
                       .map(iLocation -> iLocation.and("row" + rowAndIndex.getSecond())
                                                  .and("actions"))
                       .orElse(null);
    }

    private Function<BiElement<CellImpl, Integer>, CellNode> createCellRenderer(RenderingProcessor renderingProcessor, Location location, BiElement<RowImpl, Integer> rowAndIndex)
    {
        return cellAndIndex ->
        {
            Location cellLocation = this.createCellLocation(location, rowAndIndex, cellAndIndex);
            CellImpl cell = cellAndIndex.getFirst();
            return new TableNode.CellNode().setContent(renderingProcessor.process(cell.getContent(), cellLocation)

            );
        };
    }

    private Location createCellLocation(Location location, BiElement<RowImpl, Integer> rowAndIndex, BiElement<CellImpl, Integer> cellAndIndex)
    {
        return Optional.ofNullable(location)
                       .map(iLocation -> iLocation.and("row" + rowAndIndex.getSecond())
                                                  .and("cell" + cellAndIndex.getSecond()))
                       .orElse(null);
    }

    @Override
    public void manageNodeRenderers(NodeRendererRegistry registry)
    {
        registry.register(TableNode.class, NodeRenderType.HTML, new NodeRenderer<TableNode>() {
            @Override
            public String render(TableNode node, NodeRenderingProcessor nodeRenderingProcessor)
            {
                String extraClasses = this.resolveExtraClasses(node);
                boolean hasRowActions = this.hasRowActions(node);
                // A table that asks for nothing keeps table.html, byte for byte: an FTL tag on its first line changes how FreeMarker strips the list
                // indentation below it (plan-320 S13 template trap), so the options live in a second template that only the tables that use them reach.
                boolean hasSelectedRow = node.getRows()
                                             .stream()
                                             .anyMatch(row -> Boolean.TRUE.equals(row.getSelected()));
                String template = extraClasses.isEmpty() && !hasRowActions && !hasSelectedRow ? "/render/templates/html/table.html"
                        : "/render/templates/html/table_with_options.html";
                var builder = TemplateUtils.builder()
                                           .useTemplateClassResource(this.getClass(), template);
                if (hasSelectedRow)
                {
                    builder = builder.add("selectedRows", node.getRows()
                                                              .stream()
                                                              .map(row -> Boolean.TRUE.equals(row.getSelected()))
                                                              .collect(Collectors.toList()));
                }
                if (!extraClasses.isEmpty())
                {
                    builder = builder.add("extraClasses", extraClasses);
                }
                if (hasRowActions)
                {
                    builder = builder.add("rowActionsLabel", Optional.ofNullable(node.getRowActionsLabel())
                                                                     .map(nodeRenderingProcessor::render)
                                                                     .orElse(FrameworkLabel.ROW_ACTIONS.sourceText()))
                                     .add("actionCells", node.getRows()
                                                             .stream()
                                                             .map(row -> row.getActions() instanceof DropdownNode dropdown ? this.renderToggleCell(dropdown) : "")
                                                             .collect(Collectors.toList()));
                }
                String table = builder.add("columns", node.getColumnTitles()
                                                          .stream()
                                                          .map(nodeRenderingProcessor::render)
                                                          .collect(Collectors.toList()))
                                      .add("rows", node.getRows()
                                                       .stream()
                                                       .map(rowNode -> rowNode.getCells()
                                                                              .stream()
                                                                              .map(CellNode::getContent)
                                                                              .map(content -> this.renderCellContent(content, nodeRenderingProcessor, Boolean.TRUE.equals(rowNode.getSelected())))
                                                                              .collect(Collectors.toList()))
                                                       .collect(Collectors.toList()))
                                      .build()
                                      .get(); // The wrapper is added here and not in the template: an FTL tag before the first text of a template changes how FreeMarker strips the
                // indentation of the list lines below it, which would change the whitespace of every existing table (plan-261 policy criterion 2a).
                return this.resolveResponsiveWrapperClass(node)
                           .map(wrapperClass -> "<div class=\"" + wrapperClass + "\">" + table + "</div>")
                           .orElse(table);
            }

            /**
             * The extra classes the options add inside the class attribute: empty for the default options, so the output is unchanged.
             */
            private String resolveExtraClasses(TableNode node)
            {
                OptionsNode options = node.getOptions();
                if (options == null)
                {
                    return "";
                }
                return Stream.of(options.getDensity() != null ? Density.valueOf(options.getDensity())
                                                                       .toCssClass()
                        : "", Boolean.TRUE.equals(options.getHover()) ? "table-hover" : "", Boolean.TRUE.equals(options.getStriped()) ? "table-striped" : "")
                             .filter(token -> !token.isEmpty())
                             .collect(Collectors.joining(" "));
            }

            /**
             * The trailing actions column: a toggle cell per row WITHOUT the menu (the static render has no interaction), present only when a row has actions.
             */
            private boolean hasRowActions(TableNode node)
            {
                return node.getRows()
                           .stream()
                           .anyMatch(row -> row.getActions() != null);
            }
            /**
             * A cell's content, except the name link ({@code Table.Cell#withLink}): a BUTTON node has no static renderer of its own (a static render has no
             * channel back to the server, and registering one would change every button), so the table writes the link control, without a handler, exactly as
             * {@code Button.tsx} renders it.
             */
            private String renderCellContent(Node content, NodeRenderingProcessor nodeRenderingProcessor, boolean selectedRow)
            {
                if (content instanceof ButtonNode button && Boolean.TRUE.equals(button.getInlineLink()))
                {
                    // the link of the selected row takes the body emphasis colour, because the primary link colour does not reach 4.5:1 on the tint of a selected row on the stock sheet
                    return "<button type=\"button\" class=\"btn btn-link p-0 border-0 align-baseline text-start react4j-inline-link" + (selectedRow ? " text-body-emphasis" : "") + "\">"
                           + Optional.ofNullable(button.getName())
                                     .map(nodeRenderingProcessor::render)
                                     .orElse("")
                           + "</button>";
                }
                return nodeRenderingProcessor.render(content);
            }

            private String renderToggleCell(DropdownNode dropdown)
            {
                return "<button type=\"button\" class=\"btn btn-outline-secondary btn-sm\" aria-label=\"" + StringEscapeUtils.escapeHtml4(dropdown.getAriaLabel()) + "\">"
                       + IconMarkup.decorated(dropdown.getIcon(), "react4j-row-actions-glyph") + "</button>";
            }

            /**
             * Table.tsx wraps a responsive table in {@code div.table-responsive<-size>}. The static render emits that wrapper only for a table that has a
             * size: the default options (responsive, no size) have never been wrapped here, and wrapping them would change the output of every existing
             * table (plan-261 policy criterion 2a). That remaining difference is written on {@code Table#withResponsiveness}.
             */
            private Optional<String> resolveResponsiveWrapperClass(TableNode node)
            {
                return Optional.ofNullable(node.getOptions())
                               .filter(OptionsNode::isResponsive)
                               .map(OptionsNode::getSize)
                               .filter(size -> !size.isEmpty())
                               .map(size -> "table-responsive-" + StringEscapeUtils.escapeHtml4(size));
            }

        });
    }

    @Override
    public void manageEventHandler(EventHandlerRegistrationSupport eventHandlerRegistrationSupport)
    {
    }

    @Override
    public Stream<ParentLocationAndComponent> getSubComponents(Location parentLocation)
    {
        Stream<ParentLocationAndComponent> cells = this.data.getRows()
                                                            .stream()
                                                            .map(MapperUtils.withIntCounter())
                                                            .flatMap(rowAndIndex -> rowAndIndex.getFirst()
                                                                                               .getCells()
                                                                                               .stream()
                                                                                               .map(MapperUtils.withIntCounter())
                                                                                               .map(cellAndIndex -> ParentLocationAndComponent.of(this.createCellLocation(parentLocation,
                                                                                                                                                                          rowAndIndex,
                                                                                                                                                                          cellAndIndex),
                                                                                                                                                  cellAndIndex.getFirst()
                                                                                                                                                              .getContent())));
        Stream<ParentLocationAndComponent> actions = this.data.getRows()
                                                              .stream()
                                                              .map(MapperUtils.withIntCounter())
                                                              .filter(rowAndIndex -> rowAndIndex.getFirst()
                                                                                                .getActions() != null)
                                                              .map(rowAndIndex -> ParentLocationAndComponent.of(this.createActionsLocation(parentLocation, rowAndIndex),
                                                                                                                rowAndIndex.getFirst()
                                                                                                                           .getActions()));
        return Stream.concat(cells, actions);
    }
}
