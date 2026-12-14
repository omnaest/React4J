package org.omnaest.react4j.keylessformpin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.service.ReactUIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Plan-372 e71534a5 (the "weak trace" closed by K3c): {@code Form#withContextKey} must leave a form that never calls it byte-identical. The complete node JSON of
 * a keyless form inside a card, as the real {@code GET /ui} answers it (every id, target, handler, field, label and the UI context data), is pinned against a
 * golden, {@code src/test/resources/form/keyless-form-node.json}.
 * <ul>
 * <li>The golden is captured ONLY when the system property {@value #CAPTURE_PROPERTY} names a directory (regenerate only deliberately).</li>
 * <li>The comparison is a permanent negative control away from being vacuous: the same check, run on a copy of the real node whose context id was mutated, must
 * report a difference.</li>
 * </ul>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan (see {@code PageEventSeamEndToEndTest}).
 */
@SpringBootTest(classes = KeylessFormNodePinEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class KeylessFormNodePinEndToEndTest
{
    static final String               CAPTURE_PROPERTY = "keylessform.pin.capture";
    private static final String       GOLDEN           = "/form/keyless-form-node.json";
    private static final ObjectMapper OBJECT_MAPPER    = new ObjectMapper();

    @Autowired
    private MockMvc                   mockMvc;

    @Autowired
    private ReactUIService            reactUIService;

    @SpringBootApplication
    @EnableReactUI
    public static class TestApplication
    {
    }

    @Test
    public void testTheNodeOfAFormThatNeverCallsWithContextKeyEqualsTheGolden() throws Exception
    {
        JsonNode actual = this.keylessFormNode();

        String capture = System.getProperty(CAPTURE_PROPERTY);
        if (capture != null && !capture.isBlank())
        {
            Path directory = Paths.get(capture, "form");
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("keyless-form-node.json"), OBJECT_MAPPER.writerWithDefaultPrettyPrinter()
                                                                                        .writeValueAsString(actual),
                              StandardCharsets.UTF_8);
        }
        else
        {
            assertEquals(this.golden(), actual, "the node of a keyless form changed; regenerate the golden only deliberately with -D" + CAPTURE_PROPERTY);
        }
    }

    @Test
    public void testTheComparisonReportsAMutatedContextIdSoThePinIsNotVacuous() throws Exception
    {
        JsonNode actual = this.keylessFormNode();
        ObjectNode mutated = actual.deepCopy();
        int changed = this.mutateEveryString(mutated, "formimpl", "formimpl-mutated");

        assertFalse(changed == 0, "the form node carries its derived context id (formimpl) in at least one place");
        assertNotEquals(actual, mutated);
        if (System.getProperty(CAPTURE_PROPERTY) == null || System.getProperty(CAPTURE_PROPERTY)
                                                                  .isBlank())
        {
            assertNotEquals(this.golden(), mutated, "a form whose derived id changed must not equal the golden");
        }
    }

    private JsonNode keylessFormNode() throws Exception
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newCard()
                                                                                                   .withContent(factory.newForm()
                                                                                                                       .withUIContext((form, uiContext, initialData) ->
                                                                                                                       {
                                                                                                                           var field = uiContext.getFirstDocument()
                                                                                                                                                .getField("name");
                                                                                                                           initialData.setFieldValue(field, "Alpha");
                                                                                                                           form.addInputField(input -> input.attachToField(field)
                                                                                                                                                            .withLabel("Name"));
                                                                                                                           form.addButton(button -> button.withText("Save")
                                                                                                                                                          .onClick((data, context) -> data));
                                                                                                                       }))));
        String json = this.mockMvc.perform(get("/ui"))
                                  .andExpect(status().isOk())
                                  .andReturn()
                                  .getResponse()
                                  .getContentAsString();
        List<JsonNode> forms = new ArrayList<>();
        this.collectForms(OBJECT_MAPPER.readTree(json), forms);
        assertEquals(1, forms.size(), "exactly one form in the screen");
        return forms.get(0);
    }

    private JsonNode golden() throws IOException
    {
        try (InputStream stream = KeylessFormNodePinEndToEndTest.class.getResourceAsStream(GOLDEN))
        {
            assertFalse(stream == null, "the golden " + GOLDEN + " must exist; capture it with -D" + CAPTURE_PROPERTY + "=<dir>");
            return OBJECT_MAPPER.readTree(stream);
        }
    }

    private int mutateEveryString(JsonNode node, String from, String to)
    {
        int changed = 0;
        if (node.isObject())
        {
            ObjectNode object = (ObjectNode) node;
            List<String> names = new ArrayList<>();
            object.fieldNames()
                  .forEachRemaining(names::add);
            for (String name : names)
            {
                JsonNode child = object.get(name);
                if (child.isTextual() && child.asText()
                                              .contains(from))
                {
                    object.put(name, child.asText()
                                          .replace(from, to));
                    changed++;
                }
                else
                {
                    changed += this.mutateEveryString(child, from, to);
                }
            }
        }
        else if (node.isArray())
        {
            com.fasterxml.jackson.databind.node.ArrayNode array = (com.fasterxml.jackson.databind.node.ArrayNode) node;
            for (int index = 0; index < array.size(); index++)
            {
                JsonNode child = array.get(index);
                if (child.isTextual() && child.asText()
                                              .contains(from))
                {
                    array.set(index, child.asText()
                                          .replace(from, to));
                    changed++;
                }
                else
                {
                    changed += this.mutateEveryString(child, from, to);
                }
            }
        }
        return changed;
    }

    private void collectForms(JsonNode node, List<JsonNode> forms)
    {
        if (node.isObject() && "FORM".equals(node.path("type")
                                                 .asText()))
        {
            forms.add(node);
        }
        node.elements()
            .forEachRemaining(child -> this.collectForms(child, forms));
    }
}
