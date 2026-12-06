package org.omnaest.react4j.service.internal.push;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.push.ServerPush;
import org.omnaest.react4j.service.ReactUIService;
import org.omnaest.react4j.service.internal.controller.push.ServerPushController;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * plan-363 S1 AE0(a) and AE5: an application with {@code @EnableReactUI} and WITHOUT {@code @EnableReactUIServerPush} has no push endpoint and
 * no push bean, and rendering a push component there fails naming the annotation.
 */
@SpringBootTest(classes = ServerPushNotEnabledTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class ServerPushNotEnabledTest
{
    @SpringBootApplication
    @EnableReactUI
    public static class TestApplication
    {
    }

    @Autowired
    private MockMvc            mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private ReactUIService     reactUIService;

    @Test
    public void testThereIsNoPushEndpoint() throws Exception
    {
        this.mockMvc.perform(get("/ui/push").param("view", "x"))
                    .andExpect(status().isNotFound());
        this.mockMvc.perform(get("/en/ui/push").param("view", "x"))
                    .andExpect(status().isNotFound());
    }

    /**
     * No {@link ServerPush} and no registry. A {@link ServerPushController} bean is NOT asserted absent, deliberately: on this module's test
     * classpath {@code @EnableReactUI}'s scan of {@code org.omnaest.react4j.service} registers the nested {@code @SpringBootApplication} test
     * classes of {@code service.internal.controller}, whose own scans reach {@code controller.push}, so the controller exists in every test
     * context here. Without a registry it answers 404 ({@link #testThereIsNoPushEndpoint()}, {@code ServerPushControllerWithoutPushTest}).
     */
    @Test
    public void testThereIsNoPushBean()
    {
        assertEquals(List.of(), List.of(this.applicationContext.getBeanNamesForType(ServerPush.class)));
        assertEquals(List.of(), List.of(this.applicationContext.getBeanNamesForType(ViewStreamRegistry.class)));
    }

    @Test
    public void testRenderingAStreamingTextFailsNamingTheAnnotation()
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newStreamingText()
                                                                                                   .withName("reply")));

        assertFailureNamesTheAnnotation(assertThrows(Exception.class, () -> this.mockMvc.perform(get("/ui"))));
    }

    @Test
    public void testRenderingAPushRerenderingContainerFailsNamingTheAnnotation()
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newPushRerenderingContainer()
                                                                                                   .withName("transcript")
                                                                                                   .withRefreshedContent(() -> factory.newText()
                                                                                                                                      .addText("x"))));

        assertFailureNamesTheAnnotation(assertThrows(Exception.class, () -> this.mockMvc.perform(get("/ui"))));
    }

    static void assertFailureNamesTheAnnotation(Throwable failure)
    {
        StringBuilder messages = new StringBuilder();
        for (Throwable cause = failure; cause != null; cause = cause.getCause())
        {
            messages.append(cause.getClass()
                                 .getName())
                    .append(": ")
                    .append(cause.getMessage())
                    .append("\n");
        }
        assertTrue(messages.toString()
                           .contains("@EnableReactUIServerPush"),
                   messages.toString());
    }
}
