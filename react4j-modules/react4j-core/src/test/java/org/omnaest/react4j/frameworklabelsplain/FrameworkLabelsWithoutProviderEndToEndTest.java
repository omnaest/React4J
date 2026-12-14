package org.omnaest.react4j.frameworklabelsplain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/**
 * plan-372 A2, acceptance criterion 1, the other half: with no translation provider of the application (only the built-in offline file provider, which has no
 * German file here) the labels are today's English for a German request too, and the node carries them under the same keys.
 */
@SpringBootTest(classes = FrameworkLabelsWithoutProviderEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class FrameworkLabelsWithoutProviderEndToEndTest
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

    private JsonNode labels(String acceptLanguage) throws Exception
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newParagraph()
                                                                                                   .addText("body")));
        String json = this.mockMvc.perform(get("/ui").header("Accept-Language", acceptLanguage))
                                  .andExpect(status().isOk())
                                  .andReturn()
                                  .getResponse()
                                  .getContentAsString();
        return OBJECT_MAPPER.readTree(json)
                            .get("root")
                            .get("labels");
    }

    @Test
    public void testTheLabelsAreTodaysEnglishForEnglishAndForGermanWithoutAProvider() throws Exception
    {
        for (String language : new String[] {"en", "de"})
        {
            JsonNode labels = this.labels(language);
            assertEquals("Skip to main content", labels.get("skipLink")
                                                       .get("DEFAULT")
                                                       .asText(),
                         language);
            assertEquals("Toggle navigation", labels.get("toggleNavigation")
                                                    .get("DEFAULT")
                                                    .asText(),
                         language);
            assertEquals("Working", labels.get("busy")
                                          .get("DEFAULT")
                                          .asText(),
                         language);
        }
    }
}
