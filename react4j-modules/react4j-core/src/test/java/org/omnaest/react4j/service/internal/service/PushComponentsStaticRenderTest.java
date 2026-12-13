package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.rerenderer.internal.RerenderingServiceImpl;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * plan-363 S1, the static HTML side of the two push components through the REAL {@link NodeHierarchyStaticRenderer} pipeline: a
 * {@code StreamingText} renders its initial text as escaped text (AE8), a {@code PushRerenderingContainer} renders its content, and either fails
 * naming {@code @EnableReactUIServerPush} when push is not enabled (AE5).
 */
public class PushComponentsStaticRenderTest
{
    private ReactUIServiceImpl newUiService(boolean serverPushEnabled)
    {
        return new ReactUIServiceImpl() {
            {
                this.eventHandlerRegistry = Mockito.mock(EventHandlerRegistry.class);
                // real: the push container registers itself as a rerendering node, as an IntervalRerenderingContainer does
                this.rerenderingNodeProviderRegistry = new RerenderingServiceImpl();
                this.nodeHierarchyStaticRenderer = new NodeHierarchyStaticRenderer();
                this.uiComponentFactoryService = new UIComponentFactoryServiceImpl() {
                    {
                        this.textResolver = (text, location) -> new I18nTextValue(MapUtils.builder()
                                                                                          .put(LocalizedTextResolverService.DEFAULT_LOCALE_KEY,
                                                                                               text.getDefaultText())
                                                                                          .build());
                        this.serverPush = serverPushEnabled ? () -> Optional.empty() : null;
                    }
                };
            }
        };
    }

    @Test
    public void testStreamingTextRendersItsInitialTextEscaped() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService(true);
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newStreamingText()
                                                                                              .withName("reply")
                                                                                              .withText("<b>x</b> & \"y\"")));

        assertEquals("<span>&lt;b&gt;x&lt;/b&gt; &amp; &quot;y&quot;</span>", uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
    }

    @Test
    public void testStreamingTextWithoutInitialTextRendersAnEmptyElement() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService(true);
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newStreamingText()
                                                                                              .withName("reply")));

        assertEquals("<span></span>", uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
    }

    @Test
    public void testPushRerenderingContainerRendersItsContentWithoutAnElementOfItsOwn() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService(true);
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newPushRerenderingContainer()
                                                                                              .withName("transcript")
                                                                                              .withRefreshedContent(() -> factory.newText()
                                                                                                                                 .addText("A & B"))));

        assertEquals("<span>A &amp; B</span>", uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
    }

    @Test
    public void testEitherPushComponentFailsNamingTheAnnotationWhenPushIsNotEnabled()
    {
        ReactUIServiceImpl textService = this.newUiService(false);
        textService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newStreamingText()
                                                                                                .withName("reply")));
        assertMessageContains(assertThrows(Exception.class, () -> textService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML)),
                              "StreamingText requires the server push channel", "@EnableReactUIServerPush");

        ReactUIServiceImpl containerService = this.newUiService(false);
        containerService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newPushRerenderingContainer()
                                                                                                     .withName("transcript")));
        assertMessageContains(assertThrows(Exception.class, () -> containerService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML)),
                              "PushRerenderingContainer requires the server push channel", "@EnableReactUIServerPush");
    }

    @Test
    public void testAPushComponentWithoutANameFails()
    {
        ReactUIServiceImpl uiService = this.newUiService(true);
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newStreamingText()
                                                                                              .withText("x")));

        assertMessageContains(assertThrows(Exception.class, () -> uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML)),
                              "StreamingText requires a name");
    }

    private static void assertMessageContains(Throwable failure, String... expected)
    {
        StringBuilder messages = new StringBuilder();
        for (Throwable cause = failure; cause != null; cause = cause.getCause())
        {
            messages.append(cause.getMessage())
                    .append("\n");
        }
        for (String text : expected)
        {
            assertTrue(messages.toString()
                               .contains(text),
                       "expected '" + text + "' in: " + messages);
        }
    }
}
