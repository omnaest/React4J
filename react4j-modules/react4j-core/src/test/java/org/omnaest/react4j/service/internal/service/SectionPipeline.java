package org.omnaest.react4j.service.internal.service;

import java.util.List;

import org.mockito.Mockito;
import org.omnaest.react4j.component.form.internal.factory.FormFactory;
import org.omnaest.react4j.component.table.internal.factory.TableFactory;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.CustomUIComponentFactoryManager;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Test support: renders a root component through the REAL pipeline ({@code RenderingProcessorImpl} for the node tree, {@code NodeHierarchyStaticRenderer} for
 * the static markup), the way {@link SectionRenderingTest} does, so that the section structure lint tests read the output of the production path.
 */
final class SectionPipeline
{
    private SectionPipeline()
    {
        // helper only
    }

    /**
     * Writes an {@code Optional} as its content or null, as the production mapper does (the jdk8 module is not on this module's test classpath).
     */
    @SuppressWarnings("rawtypes")
    static ObjectMapper newMapper()
    {
        com.fasterxml.jackson.databind.module.SimpleModule module = new com.fasterxml.jackson.databind.module.SimpleModule();
        module.addSerializer(java.util.Optional.class, new com.fasterxml.jackson.databind.JsonSerializer<java.util.Optional>() {
            @Override
            public void serialize(java.util.Optional value, com.fasterxml.jackson.core.JsonGenerator generator, com.fasterxml.jackson.databind.SerializerProvider serializers) throws java.io.IOException
            {
                if (value.isPresent())
                {
                    generator.writeObject(value.get());
                }
                else
                {
                    generator.writeNull();
                }
            }
        });
        return new ObjectMapper().registerModule(module)
                                 .configure(com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
    }

    private static ReactUIServiceImpl newUiService()
    {
        return new ReactUIServiceImpl() {
            {
                this.eventHandlerRegistry = Mockito.mock(EventHandlerRegistry.class);
                this.nodeHierarchyStaticRenderer = new NodeHierarchyStaticRenderer();
                this.uiComponentFactoryService = new UIComponentFactoryServiceImpl() {
                    {
                        this.contextFactory = new org.omnaest.react4j.service.internal.service.internal.ContextFactoryImpl();
                        this.customUIComponentFactoryManager = new CustomUIComponentFactoryManager() {
                            {
                                this.uiComponentFactories = List.of(new FormFactory(), new TableFactory());
                            }
                        };
                        this.textResolver = (text, location) -> new I18nTextValue(MapUtils.builder()
                                                                                          .put(LocalizedTextResolverService.DEFAULT_LOCALE_KEY,
                                                                                               text == null ? "" : text.getDefaultText())
                                                                                          .build());
                    }
                };
            }
        };
    }

    private static ReactUIServiceImpl serviceWith(UIComponentFactoryFunction root)
    {
        ReactUIServiceImpl uiService = newUiService();
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(root));
        return uiService;
    }

    /**
     * The node tree of the root, as the {@code /ui} response serialises it
     */
    static String json(UIComponentFactoryFunction root)
    {
        try
        {
            return newMapper().writeValueAsString(serviceWith(root).resolveDefaultNodeHierarchy()
                                                                   .getRoot());
        }
        catch (com.fasterxml.jackson.core.JsonProcessingException e)
        {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The static HTML of the root, untouched
     */
    static String html(UIComponentFactoryFunction root)
    {
        return serviceWith(root).renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);
    }
}
