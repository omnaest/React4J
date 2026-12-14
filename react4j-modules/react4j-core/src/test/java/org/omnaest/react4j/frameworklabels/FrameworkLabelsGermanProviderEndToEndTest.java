package org.omnaest.react4j.frameworklabels;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.service.ReactUIService;
import org.omnaest.react4j.service.i18n.TranslationProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * plan-372 A2, acceptance criterion 1: the framework labels of the root frame and of a DiagramViewer reach the client through the real {@code GET /ui}
 * and follow the request locale, with a test {@link TranslationProvider} (a bean of this application, as an application would add one) answering German for
 * {@code de}. The same root answers German, English, German again in turn, which is also the evidence that the {@code /ui} root cache (which holds the
 * component tree and not the rendered nodes) never serves a label under the wrong locale.
 * <p>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan; the case without a provider is
 * {@code FrameworkLabelsWithoutProviderEndToEndTest} in a package of its own as well, because the provider is a bean of the whole context.
 */
@SpringBootTest(classes = FrameworkLabelsGermanProviderEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class FrameworkLabelsGermanProviderEndToEndTest
{
    private static final ObjectMapper        OBJECT_MAPPER  = new ObjectMapper();

    private static final Map<String, String> GERMAN         = Map.of("Skip to main content", "Zum Hauptinhalt springen", "Toggle navigation",
                                                                     "Navigation umschalten", "Working", "Arbeitet", "Zoom in", "Vergroessern");

    /** The keys the provider was asked about, to show that they never depend on the screen. */
    private static final List<String>        REQUESTED_KEYS = new CopyOnWriteArrayList<>();

    @Autowired
    private MockMvc                          mockMvc;

    @Autowired
    private ReactUIService                   reactUIService;

    @SpringBootApplication
    @EnableReactUI
    public static class TestApplication
    {
        @Bean
        public TranslationProvider germanTestTranslationProvider()
        {
            return new TranslationProvider() {
                @Override
                public Optional<Translator> getTranslator(Locale sourceLocale, Locale targetLocale)
                {
                    if (targetLocale == null || !"de".equals(targetLocale.getLanguage()) || !"en".equals(sourceLocale.getLanguage()))
                    {
                        return Optional.empty();
                    }
                    return Optional.of((key, text) ->
                    {
                        REQUESTED_KEYS.add(key);
                        return Optional.ofNullable(GERMAN.get(text));
                    });
                }

                @Override
                public boolean isSlow()
                {
                    return false;
                }
            };
        }
    }

    private JsonNode root(String acceptLanguage) throws Exception
    {
        String json = this.mockMvc.perform(get("/ui").header("Accept-Language", acceptLanguage))
                                  .andExpect(status().isOk())
                                  .andReturn()
                                  .getResponse()
                                  .getContentAsString();
        return OBJECT_MAPPER.readTree(json)
                            .get("root");
    }

    private void createScreen()
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newNavigationBar()
                                                                                                   .addEntry(entry -> entry.withText("Home")))
                                                                .addNewComponent(factory -> factory.newDiagramViewer()
                                                                                                   .withSvg("<svg viewBox=\"0 0 10 10\"></svg>")));
    }

    private JsonNode findByType(JsonNode node, String type)
    {
        if (node.isObject() && node.has("type") && type.equals(node.get("type")
                                                                   .asText()))
        {
            return node;
        }
        for (JsonNode child : node)
        {
            JsonNode found = this.findByType(child, type);
            if (found != null)
            {
                return found;
            }
        }
        return null;
    }

    private String text(JsonNode value)
    {
        return value.get("DEFAULT")
                    .asText();
    }

    @Test
    public void testTheRootFrameAndTheDiagramViewerCarryTheGermanLabelsForAGermanRequest() throws Exception
    {
        this.createScreen();

        JsonNode root = this.root("de");

        JsonNode labels = root.get("labels");
        assertEquals("Zum Hauptinhalt springen", this.text(labels.get("skipLink")));
        assertEquals("Navigation umschalten", this.text(labels.get("toggleNavigation")));
        assertEquals("Arbeitet", this.text(labels.get("busy")));
        JsonNode diagramLabels = this.findByType(root, "DIAGRAMVIEWER")
                                     .get("labels");
        assertEquals("Vergroessern", this.text(diagramLabels.get("diagramZoomIn")));
        assertEquals("Reset zoom", this.text(diagramLabels.get("diagramResetZoom")), "a label the provider cannot translate stays English");
    }

    @Test
    public void testTheSameRootAnswersEnglishForEnglishAndGermanAgainForGerman() throws Exception
    {
        this.createScreen();

        assertEquals("Zum Hauptinhalt springen", this.text(this.root("de")
                                                               .get("labels")
                                                               .get("skipLink")));
        assertEquals("Skip to main content", this.text(this.root("en")
                                                           .get("labels")
                                                           .get("skipLink")),
                     "English after German: a label is never served under the wrong locale");
        assertEquals("Zum Hauptinhalt springen", this.text(this.root("de")
                                                               .get("labels")
                                                               .get("skipLink")));
    }

    @Test
    public void testTheTranslationKeyIsTheFixedFrameworkKeyWhateverTheScreen() throws Exception
    {
        this.createScreen();
        REQUESTED_KEYS.clear();

        this.root("de");

        assertTrue(REQUESTED_KEYS.stream()
                                 .anyMatch(key -> key.startsWith("react4j.label.SKIP_LINK.")),
                   () -> "keys asked of the provider: " + REQUESTED_KEYS);
        assertTrue(REQUESTED_KEYS.stream()
                                 .anyMatch(key -> key.startsWith("react4j.label.DIAGRAM_ZOOM_IN.")),
                   () -> "keys asked of the provider: " + REQUESTED_KEYS);
        assertFalse(REQUESTED_KEYS.stream()
                                  .anyMatch(key -> key.contains("diagramviewer")),
                    () -> "no screen position in a framework key: " + REQUESTED_KEYS);
    }
}
