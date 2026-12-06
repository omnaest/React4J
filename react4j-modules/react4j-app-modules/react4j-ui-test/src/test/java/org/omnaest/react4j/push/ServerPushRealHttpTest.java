package org.omnaest.react4j.push;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.omnaest.react4j.push.RealHttpReactUIClient.NO_CREDENTIALS;
import static org.omnaest.react4j.push.RealHttpReactUIClient.json;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.EnableReactUIServerPush;
import org.omnaest.react4j.data.annotations.EnableReactUIInMemoryRepository;
import org.omnaest.react4j.push.RealHttpSseStream.Frame;
import org.omnaest.react4j.security.WebSecurityConfiguration;
import org.omnaest.react4j.service.ReactUIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * plan-363 S3, the walking skeleton over real HTTP (moved here from S1, whose module has no embedded container): a push-enabled app on a real
 * Tomcat, its push stream read by the JDK HttpClient, and a real {@code POST /ui/event} whose handler captures {@code currentView()} and pushes
 * two {@code appendText} chunks. Both frames must arrive on the stream, in order and numbered, while the opening frame is read before the event is
 * sent (a blocking client sees the stream as connected only once the server wrote its first frame).
 * <p>
 * Its own nested application with {@link EnableReactUIServerPush} written out, as a real consumer would: {@code MockApplication} would also have
 * push (its scan root {@code org.omnaest.react4j} reaches the push configuration, plan-363 decision log), but only by that accident.
 */
@SpringBootTest(classes = ServerPushRealHttpTest.TestApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
public class ServerPushRealHttpTest
{
    private static final Duration                     TIMEOUT      = Duration.ofSeconds(10);

    @LocalServerPort
    private int                                       port;

    @Autowired
    private ReactUIService                            reactUIService;

    @Autowired
    private ServerPush                                serverPush;

    private final AtomicReference<Optional<PushView>> resolvedView = new AtomicReference<>();

    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIInMemoryRepository
    @EnableReactUIServerPush
    @Import(WebSecurityConfiguration.class)
    public static class TestApplication
    {
    }

    @BeforeEach
    public void registerPage()
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(childFactory -> childFactory.newStreamingText()
                                                                                                                                                .withName("reply")
                                                                                                                                                .withText("waiting"))
                                                                                                   .addNewComponent(childFactory -> childFactory.newButton()
                                                                                                                                                .withName("Ask")
                                                                                                                                                .onClick(this::pushTwoChunks))));
    }

    private void pushTwoChunks()
    {
        Optional<PushView> view = this.serverPush.currentView();
        this.resolvedView.set(view);
        view.ifPresent(pushView -> pushView.appendText("reply", "al")
                                           .appendText("reply", "pha"));
    }

    @Test
    public void bothAppendTextPushesOfTheEventHandlerArriveInOrderThroughRealTomcat() throws Exception
    {
        RealHttpReactUIClient client = new RealHttpReactUIClient(this.port);
        JsonNode askTarget = client.onlyOnClickTarget(NO_CREDENTIALS);
        String viewId = "real-http-" + UUID.randomUUID();

        try (RealHttpSseStream stream = client.openStream(viewId, NO_CREDENTIALS))
        {
            assertEquals(200, stream.statusCode());
            assertTrue(stream.contentType()
                             .startsWith("text/event-stream"),
                       stream.contentType());
            Frame open = stream.awaitFrame(TIMEOUT);
            assertEquals("open", open.event());
            assertEquals(viewId, json(open.data()).path("view")
                                                  .asText());

            assertEquals(200, client.postEvent(askTarget, viewId, NO_CREDENTIALS));
            assertNotNull(this.resolvedView.get(), "the button handler must have run");
            assertTrue(this.resolvedView.get()
                                        .isPresent(),
                       "the event carrying the header of an open view must resolve that view");

            JsonNode first = pushData(stream.awaitFrame(TIMEOUT));
            JsonNode second = pushData(stream.awaitFrame(TIMEOUT));
            assertEquals("appendText", first.path("kind")
                                            .asText());
            assertEquals("reply", first.path("name")
                                       .asText());
            assertEquals("al", first.path("text")
                                    .asText());
            assertEquals(1, first.path("seq")
                                 .asInt());
            assertEquals("appendText", second.path("kind")
                                             .asText());
            assertEquals("reply", second.path("name")
                                        .asText());
            assertEquals("pha", second.path("text")
                                      .asText());
            assertEquals(2, second.path("seq")
                                  .asInt());
        }
    }

    private static JsonNode pushData(Frame frame) throws Exception
    {
        assertEquals("push", frame.event(), "expected a push frame, got " + frame);
        return json(frame.data());
    }
}
