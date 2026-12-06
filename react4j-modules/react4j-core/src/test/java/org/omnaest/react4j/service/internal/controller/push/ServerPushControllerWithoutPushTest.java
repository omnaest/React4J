package org.omnaest.react4j.service.internal.controller.push;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.push.ServerPush;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * plan-363 S1 AE0(a), the other way in: an application whose OWN component scan reaches the controller's package (this test application sits in
 * it), without {@code @EnableReactUIServerPush}. The controller then exists, so the context must still start, and the endpoint must still answer
 * 404 with no push bean.
 */
@SpringBootTest(classes = ServerPushControllerWithoutPushTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class ServerPushControllerWithoutPushTest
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

    @Test
    public void testAScannedControllerWithoutServerPushAnswers404AndThereIsNoPushBean() throws Exception
    {
        assertEquals(1, this.applicationContext.getBeanNamesForType(ServerPushController.class).length,
                     "precondition: this application's own scan registered the controller");

        this.mockMvc.perform(get("/ui/push").param("view", "x"))
                    .andExpect(status().isNotFound());
        assertEquals(List.of(), List.of(this.applicationContext.getBeanNamesForType(ServerPush.class)));
    }
}
