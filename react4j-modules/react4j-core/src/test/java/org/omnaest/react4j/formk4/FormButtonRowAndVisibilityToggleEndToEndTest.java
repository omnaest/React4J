package org.omnaest.react4j.formk4;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.component.form.Form;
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
 * plan-372 K4, acceptance criteria 1 and 4, through the real {@code GET /ui}: the password visibility toggle's labels are framework labels, so they follow
 * the request locale with a test {@link TranslationProvider} answering German for {@code de} (the A2 pattern), and the form's {@code buttonRow} and the
 * input's {@code visibilityToggle} reach the client only when asked for. The test application lives in a package {@code @EnableReactUI} does not scan.
 */
@SpringBootTest(classes = FormButtonRowAndVisibilityToggleEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class FormButtonRowAndVisibilityToggleEndToEndTest
{
    private static final ObjectMapper        OBJECT_MAPPER = new ObjectMapper();

    private static final Map<String, String> GERMAN        = Map.of("Show password", "Passwort anzeigen", "Hide password", "Passwort verbergen");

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
                    return Optional.of((key, text) -> Optional.ofNullable(GERMAN.get(text)));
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

    private void createScreen(boolean buttonRowAndToggle)
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory ->
        {
            Form form = factory.newForm()
                               .withUIContext((f, uiContext, initialData) ->
                               {
                                   f.addInputField(input -> configure(input.attachToField(uiContext.getFirstDocument()
                                                                                                   .getField("secret"))
                                                                           .withLabel("Secret")
                                                                           .withType(Form.InputFormElement.InputType.PASSWORD),
                                                                      buttonRowAndToggle));
                                   f.addButton(button -> button.withText("Cancel"));
                                   f.addButton(button -> button.withText("Save"));
                               });
            return buttonRowAndToggle ? form.withButtonRow() : form;
        }));
    }

    private static Form.InputFormElement configure(Form.InputFormElement input, boolean toggle)
    {
        return toggle ? input.withVisibilityToggle() : input;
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
    public void testTheToggleLabelsAreGermanForAGermanRequestAndEnglishAfterwards() throws Exception
    {
        this.createScreen(true);

        JsonNode germanInput = this.findByType(this.root("de"), "FORM")
                                   .get("elements")
                                   .get(0)
                                   .get("input");
        assertEquals("Passwort anzeigen", this.text(germanInput.get("showLabel")));
        assertEquals("Passwort verbergen", this.text(germanInput.get("hideLabel")));

        JsonNode englishInput = this.findByType(this.root("en"), "FORM")
                                    .get("elements")
                                    .get(0)
                                    .get("input");
        assertEquals("Show password", this.text(englishInput.get("showLabel")), "English after German: a label is never served under the wrong locale");
        assertEquals("Hide password", this.text(englishInput.get("hideLabel")));
        assertTrue(englishInput.get("visibilityToggle")
                               .booleanValue());
    }

    @Test
    public void testTheFormCarriesButtonRowTrueAndItsButtonsInDeclarationOrder() throws Exception
    {
        this.createScreen(true);

        JsonNode form = this.findByType(this.root("en"), "FORM");

        assertTrue(form.get("buttonRow")
                       .booleanValue());
        assertEquals("Cancel", this.text(form.get("elements")
                                             .get(1)
                                             .get("button")
                                             .get("text")));
        assertEquals("Save", this.text(form.get("elements")
                                           .get(2)
                                           .get("button")
                                           .get("text")));
    }

    @Test
    public void testAFormThatNeverAskedHasNoneOfTheNewKeysOnTheWire() throws Exception
    {
        this.createScreen(false);

        JsonNode form = this.findByType(this.root("de"), "FORM");

        assertNotNull(form);
        assertFalse(form.has("buttonRow"));
        JsonNode input = form.get("elements")
                             .get(0)
                             .get("input");
        assertFalse(input.has("visibilityToggle"));
        assertFalse(input.has("showLabel"));
        assertFalse(input.has("hideLabel"));
    }
}
