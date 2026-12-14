package org.omnaest.react4j.formcontextkey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.form.lint.ContextIdConflict;
import org.omnaest.react4j.component.form.lint.ContextIdConflictLint;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.data.Value;
import org.omnaest.react4j.service.ReactUIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * plan-372 e71534a5, O3 acceptance criterion 3, through the real {@code GET /ui} and {@code POST /ui/event}: {@code Form#withContextKey}.
 * <p>
 * The screen is the RecycleWater shape, two {@code Card>Form} pairs under one parent path whose forms use the SAME field name with different initial values.
 * Without a key both would be {@code cardimpl.formimpl}; with one each the forms are independent. The test application lives in a package {@code @EnableReactUI}
 * does not scan.
 */
@SpringBootTest(classes = FormContextKeyEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class FormContextKeyEndToEndTest
{
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Autowired
    private MockMvc                   mockMvc;

    @Autowired
    private ReactUIService            reactUIService;

    @SpringBootApplication
    @EnableReactUI
    public static class TestApplication
    {
    }

    private final AtomicReference<String> receivedByA = new AtomicReference<>();
    private final AtomicReference<String> receivedByB = new AtomicReference<>();

    /**
     * Two cards, each holding one form with one input on the field "name" and one button whose handler records the value of "name" it received
     */
    private void createScreen(String keyA, String keyB, String initialA, String initialB, boolean keyBeforeUIContextInA)
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addComponent(factory.newCard()
                                                                                                                        .withContent(this.form(factory, keyA, initialA, this.receivedByA,
                                                                                                                                               keyBeforeUIContextInA)))
                                                                                                   .addComponent(factory.newCard()
                                                                                                                        .withContent(this.form(factory, keyB, initialB, this.receivedByB,
                                                                                                                                               !keyBeforeUIContextInA)))));
    }

    private UIComponent<?> form(UIComponentFactory factory, String key, String initial, AtomicReference<String> received, boolean keyFirst)
    {
        Form form = factory.newForm();
        if (key != null && keyFirst)
        {
            form.withContextKey(key);
        }
        form.withUIContext((f, uiContext, initialData) ->
        {
            var field = uiContext.getFirstDocument()
                                 .getField("name");
            initialData.setFieldValue(field, initial);
            f.addInputField(input -> input.attachToField(field)
                                          .withLabel("Name"));
            f.addButton(button -> button.withText("Save")
                                        .onClick((data, messaging, context) ->
                                        {
                                            received.set(data.getFieldValue(field)
                                                             .map(Value::asString)
                                                             .orElse("nothing"));
                                            return data;
                                        }));
        });
        if (key != null && !keyFirst)
        {
            form.withContextKey(key);
        }
        return form;
    }

    private JsonNode ui() throws Exception
    {
        String json = this.mockMvc.perform(get("/ui"))
                                  .andExpect(status().isOk())
                                  .andReturn()
                                  .getResponse()
                                  .getContentAsString();
        return OBJECT_MAPPER.readTree(json);
    }

    private List<JsonNode> forms(JsonNode node)
    {
        List<JsonNode> forms = new ArrayList<>();
        this.collectForms(node, forms);
        return forms;
    }

    private void collectForms(JsonNode node, List<JsonNode> forms)
    {
        if (node.isObject() && "FORM".equals(node.path("type")
                                                 .asText()))
        {
            forms.add(node);
            return;
        }
        node.forEach(child -> this.collectForms(child, forms));
    }

    /**
     * Every {@code contextId} value anywhere below a node: the form's own {@code uiContextData} and the one of each element
     */
    private Set<String> contextIdsBelow(JsonNode node)
    {
        Set<String> ids = new TreeSet<>();
        this.collectContextIds(node, ids);
        return ids;
    }

    private void collectContextIds(JsonNode node, Set<String> ids)
    {
        if (node.isObject() && node.has("contextId") && node.get("contextId")
                                                            .isTextual())
        {
            ids.add(node.get("contextId")
                        .asText());
        }
        node.forEach(child -> this.collectContextIds(child, ids));
    }

    private JsonNode firstWithKey(JsonNode node, String key)
    {
        if (node.isObject() && node.has(key))
        {
            return node;
        }
        for (JsonNode child : node)
        {
            JsonNode found = this.firstWithKey(child, key);
            if (found != null)
            {
                return found;
            }
        }
        return null;
    }

    private String initialNameOf(JsonNode form)
    {
        JsonNode data = form.get("uiContextData")
                            .get("data");
        assertEquals(1, data.size(), "the form's initial data holds exactly the one field: " + data);
        return data.elements()
                   .next()
                   .asText();
    }

    private String nameKeyOf(JsonNode form)
    {
        return form.get("uiContextData")
                   .get("data")
                   .fieldNames()
                   .next();
    }

    /**
     * Posts the click of the form's button, with the originating context and the page's other contexts as the browser sends them
     */
    private void click(JsonNode form, String originatingContextId, String originatingValue, String otherContextId, String otherValue) throws Exception
    {
        String nameKey = this.nameKeyOf(form);
        ObjectNode body = OBJECT_MAPPER.createObjectNode();
        body.set("target", this.firstWithKey(form.get("elements"), "onClick")
                               .get("onClick")
                               .get("target"));
        body.set("dataWithContext", this.contextBody(originatingContextId, nameKey, originatingValue));
        ArrayNode all = body.putArray("dataWithContexts");
        all.add(this.contextBody(originatingContextId, nameKey, originatingValue));
        all.add(this.contextBody(otherContextId, nameKey, otherValue));
        this.mockMvc.perform(post("/ui/event").contentType(MediaType.APPLICATION_JSON)
                                              .content(OBJECT_MAPPER.writeValueAsString(body)))
                    .andExpect(status().isOk());
    }

    private ObjectNode contextBody(String contextId, String key, String value)
    {
        ObjectNode context = OBJECT_MAPPER.createObjectNode();
        context.put("contextId", contextId);
        context.putObject("data")
               .put(key, value);
        context.putObject("internalData");
        return context;
    }

    @Test
    public void testEachFormCarriesItsKeyAsTheIdOfItsInitialDataAndOfEveryElementWhateverTheCallOrder() throws Exception
    {
        this.createScreen("record-a", "record-b", "Alice", "Bob", true);

        List<JsonNode> forms = this.forms(this.ui());

        assertEquals(2, forms.size());
        assertEquals(Set.of("record-a"), this.contextIdsBelow(forms.get(0)), "form A: the context data and every element carry the key (key set before withUIContext)");
        assertEquals(Set.of("record-b"), this.contextIdsBelow(forms.get(1)), "form B: the same when the key is set after withUIContext");
        assertEquals("Alice", this.initialNameOf(forms.get(0)));
        assertEquals("Bob", this.initialNameOf(forms.get(1)));
    }

    @Test
    public void testTwoFormsWithDistinctKeysUnderOneParentPathAreIndependentThroughASubmit() throws Exception
    {
        this.createScreen("record-a", "record-b", "Alice", "Bob", true);
        List<JsonNode> forms = this.forms(this.ui());

        this.click(forms.get(0), "record-a", "Alice edited", "record-b", "Bob elsewhere");
        assertEquals("Alice edited", this.receivedByA.get(), "form A's handler sees its own context's value, not the other form's");
        assertEquals(null, this.receivedByB.get(), "and form B's handler did not fire");

        this.click(forms.get(1), "record-b", "Bob edited", "record-a", "Alice elsewhere");
        assertEquals("Bob edited", this.receivedByB.get(), "form B's handler sees its own context's value");
        assertEquals("Alice edited", this.receivedByA.get(), "form A's value is untouched by the second submit");
    }

    @Test
    public void testSwitchingTheKeyShowsTheNewRecordsInitialData() throws Exception
    {
        this.createScreen("record-1", "other", "First", "Other", true);
        JsonNode before = this.forms(this.ui())
                              .get(0);
        assertEquals(Set.of("record-1"), this.contextIdsBelow(before));
        assertEquals("First", this.initialNameOf(before));

        this.createScreen("record-2", "other", "Second", "Other", true);
        JsonNode after = this.forms(this.ui())
                             .get(0);

        assertEquals(Set.of("record-2"), this.contextIdsBelow(after), "the new record has a new context id, so the browser holds no context for it yet");
        assertEquals("Second", this.initialNameOf(after));
    }

    @Test
    public void testAFormWithoutAKeyKeepsTheDerivedIdAndTwoOfThemAreReportedByTheLint() throws Exception
    {
        this.createScreen(null, null, "Alice", "Bob", true);

        JsonNode ui = this.ui();
        List<JsonNode> forms = this.forms(ui);

        assertEquals(Set.of("cardimpl.formimpl"), this.contextIdsBelow(forms.get(0)), "the derived id is unchanged, AutonomyCore asserts such an id");
        assertEquals(Set.of("cardimpl.formimpl"), this.contextIdsBelow(forms.get(1)));
        List<ContextIdConflict> findings = ContextIdConflictLint.findingsIn(OBJECT_MAPPER.writeValueAsString(ui));
        assertEquals(1, findings.size(), "the same id and the same field with different values: " + findings);
        assertEquals("cardimpl.formimpl", findings.get(0)
                                                  .contextId());
    }

    @Test
    public void testTheLintFindsNothingOnTheKeyedScreenAndTheKeyedOutputOnlyDiffersInTheIds() throws Exception
    {
        this.createScreen("record-a", "record-b", "Alice", "Bob", true);

        assertEquals(List.of(), ContextIdConflictLint.findingsIn(OBJECT_MAPPER.writeValueAsString(this.ui())));
    }
}
