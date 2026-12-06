package org.omnaest.react4j.push;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.EnableReactUIServerPush;
import org.omnaest.react4j.domain.raw.DataWithContext;
import org.omnaest.react4j.domain.raw.EventBody;
import org.omnaest.react4j.domain.raw.Target;
import org.omnaest.react4j.push.SseStreams.Frame;
import org.omnaest.react4j.service.ReactUIService;
import org.omnaest.react4j.service.internal.push.ServerPushImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * plan-363 S1 walking skeleton and AE4/AE8 server half, through the REAL Spring service graph: {@code GET ui/push} opens a view's stream,
 * {@code POST ui/event} with the {@code X-React4J-View} header runs a button handler that resolves {@link ServerPush#currentView()} and pushes,
 * and the frames are read from the stream. MockMvc async (no embedded servlet container on this module's classpath); the real-HTTP version is
 * plan-363 S3.
 */
@SpringBootTest(classes = ServerPushEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class ServerPushEndToEndTest
{
    private static final ObjectMapper                        OBJECT_MAPPER          = new ObjectMapper();
    private static final Duration                            TIMEOUT                = Duration.ofSeconds(5);
    private static final AtomicReference<Optional<PushView>> CAPTURED_VIEW          = new AtomicReference<>();
    private static final List<Optional<PushView>>            RESOLVED_DURING_RENDER = new CopyOnWriteArrayList<>();
    private static final AtomicReference<Consumer<PushView>> PUSH_IN_HANDLER        = new AtomicReference<>(view ->
                                                                                    {
                                                                                    });

    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIServerPush
    public static class TestApplication
    {
    }

    @Autowired
    private MockMvc        mockMvc;

    @Autowired
    private ReactUIService reactUIService;

    @Autowired
    private ServerPush     serverPush;

    @BeforeEach
    public void registerPageWithAStreamingTextAndAButtonWhoseHandlerResolvesTheView()
    {
        CAPTURED_VIEW.set(null);
        PUSH_IN_HANDLER.set(view ->
        {
        });
        ServerPush push = this.serverPush;
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(f -> f.newStreamingText()
                                                                                                                          .withName("reply")
                                                                                                                          .withText("<b>x</b>"))
                                                                                                   .addNewComponent(f -> f.newPushRerenderingContainer()
                                                                                                                          .withName("transcript")
                                                                                                                          .withRefreshedContent(() ->
                                                                                                                          {
                                                                                                                              RESOLVED_DURING_RENDER.add(push.currentView());
                                                                                                                              return f.newText()
                                                                                                                                      .addText("transcript");
                                                                                                                          }))
                                                                                                   .addNewComponent(f -> f.newButton()
                                                                                                                          .withName("Ask")
                                                                                                                          .onClick(() ->
                                                                                                                          {
                                                                                                                              Optional<PushView> view = push.currentView();
                                                                                                                              CAPTURED_VIEW.set(view);
                                                                                                                              view.ifPresent(PUSH_IN_HANDLER.get());
                                                                                                                          }))));
    }

    @Test
    public void testWalkingSkeletonTwoAppendsPushedFromTheHandlerArriveInOrderWithAnIncreasingSequence() throws Exception
    {
        String viewId = newViewId();
        MvcResult stream = this.openStream(viewId, null);
        PUSH_IN_HANDLER.set(view -> view.appendText("reply", "al")
                                        .appendText("reply", "pha"));

        this.clickAsk(viewId, null);

        List<Frame> pushFrames = SseStreams.awaitFrames(stream, frames -> pushCount(frames) >= 2, TIMEOUT)
                                           .stream()
                                           .filter(frame -> "push".equals(frame.event()))
                                           .toList();
        assertEquals(2, pushFrames.size(), SseStreams.contentOf(stream));
        JsonNode first = OBJECT_MAPPER.readTree(pushFrames.get(0)
                                                          .data());
        JsonNode second = OBJECT_MAPPER.readTree(pushFrames.get(1)
                                                           .data());
        assertEquals("appendText", first.get("kind")
                                        .textValue());
        assertEquals("reply", first.get("name")
                                   .textValue());
        assertEquals("al", first.get("text")
                                .textValue());
        assertEquals("pha", second.get("text")
                                  .textValue());
        assertTrue(second.get("seq")
                         .longValue() > first.get("seq")
                                             .longValue(),
                   "seq increases: " + first + " " + second);
    }

    @Test
    public void testTheOpeningFrameIsTheFirstFrameAndIsWrittenBeforeTheControllerReturns() throws Exception
    {
        String viewId = newViewId();

        MvcResult stream = this.openStream(viewId, null);

        // read at once, without waiting: the opening frame was written on the request thread before the emitter was returned
        List<Frame> frames = SseStreams.framesOf(stream);
        assertFalse(frames.isEmpty(), "no frame right after the request returned");
        assertEquals("open", frames.get(0)
                                   .event());
        assertEquals(viewId, OBJECT_MAPPER.readTree(frames.get(0)
                                                          .data())
                                          .get("view")
                                          .textValue());
        assertTrue(stream.getResponse()
                         .getContentType()
                         .startsWith(MediaType.TEXT_EVENT_STREAM_VALUE));
    }

    @Test
    public void testTheViewHandleIsUsableFromAnotherThreadAfterTheHandlerReturned() throws Exception
    {
        String viewId = newViewId();
        MvcResult stream = this.openStream(viewId, null);

        this.clickAsk(viewId, null);
        PushView view = CAPTURED_VIEW.get()
                                     .orElseThrow();
        Thread pusher = Thread.ofPlatform()
                              .start(() -> view.setText("reply", "later"));
        pusher.join(TIMEOUT.toMillis());

        List<Frame> frames = SseStreams.awaitFrames(stream, all -> pushCount(all) >= 1, TIMEOUT);
        JsonNode frame = OBJECT_MAPPER.readTree(lastPush(frames).data());
        assertEquals("setText", frame.get("kind")
                                     .textValue());
        assertEquals("later", frame.get("text")
                                   .textValue());
        assertTrue(view.isOpen());
    }

    @Test
    public void testWithoutTheViewHeaderTheCurrentViewIsEmpty() throws Exception
    {
        this.openStream(newViewId(), null);

        this.clickAsk(null, null);

        assertEquals(Optional.empty(), CAPTURED_VIEW.get());
    }

    @Test
    public void testAnUnknownViewIdResolvesEmpty() throws Exception
    {
        this.clickAsk(newViewId(), null);

        assertEquals(Optional.empty(), CAPTURED_VIEW.get());
    }

    @Test
    public void testAViewOpenedByAnotherPrincipalResolvesEmptyAndByItsOwnPrincipalResolves() throws Exception
    {
        String viewId = newViewId();
        this.openStream(viewId, "alice");

        this.clickAsk(viewId, "bob");
        assertEquals(Optional.empty(), CAPTURED_VIEW.get(), "bob must not reach alice's view");

        this.clickAsk(viewId, null);
        assertEquals(Optional.empty(), CAPTURED_VIEW.get(), "an anonymous request must not reach alice's view");

        this.clickAsk(viewId, "alice");
        assertTrue(CAPTURED_VIEW.get()
                                .isPresent(),
                   "control: alice resolves her own view");
    }

    @Test
    public void testAPushResolvedForViewANeverReachesViewBOfTheSamePrincipal() throws Exception
    {
        String viewA = newViewId();
        String viewB = newViewId();
        MvcResult streamA = this.openStream(viewA, "alice");
        MvcResult streamB = this.openStream(viewB, "alice");
        PUSH_IN_HANDLER.set(view -> view.appendText("reply", "onlyForA"));

        this.clickAsk(viewA, "alice");

        assertEquals(1, pushCount(SseStreams.awaitFrames(streamA, frames -> pushCount(frames) >= 1, TIMEOUT)), "control: A received it");
        assertEquals(List.of(), SseStreams.pushFramesOf(streamB), "B received: " + SseStreams.contentOf(streamB));
    }

    @Test
    public void testCurrentViewOutsideAUIEventIsEmpty()
    {
        assertEquals(Optional.empty(), this.serverPush.currentView());
    }

    @Test
    public void testCurrentViewDuringARenderIsEmptyEvenWithTheHeaderOfAnOpenView() throws Exception
    {
        String viewId = newViewId();
        this.openStream(viewId, null);
        RESOLVED_DURING_RENDER.clear();

        this.mockMvc.perform(get("/ui").header(ServerPushImpl.VIEW_HEADER, viewId))
                    .andExpect(status().isOk());

        assertFalse(RESOLVED_DURING_RENDER.isEmpty(), "precondition: the content provider ran during GET ui");
        assertTrue(RESOLVED_DURING_RENDER.stream()
                                         .allMatch(Optional::isEmpty),
                   "only a UI event resolves a view: " + RESOLVED_DURING_RENDER);
    }

    @Test
    public void testTheLanguageTagVariantsOfTheStreamAndTheEventResolveTheSameWay() throws Exception
    {
        String viewId = newViewId();
        MvcResult stream = this.mockMvc.perform(get("/en/ui/push").param("view", viewId))
                                       .andExpect(request().asyncStarted())
                                       .andReturn();
        PUSH_IN_HANDLER.set(view -> view.rerender("transcript"));

        this.mockMvc.perform(post("/en/ui/event").contentType(MediaType.APPLICATION_JSON)
                                                 .header(ServerPushImpl.VIEW_HEADER, viewId)
                                                 .content(this.askEventJson()))
                    .andExpect(status().isOk());

        assertTrue(CAPTURED_VIEW.get()
                                .isPresent());
        JsonNode frame = OBJECT_MAPPER.readTree(lastPush(SseStreams.awaitFrames(stream, frames -> pushCount(frames) >= 1, TIMEOUT)).data());
        assertEquals("rerender", frame.get("kind")
                                      .textValue());
        assertFalse(frame.has("text"), "a rerender carries no text: " + frame);
    }

    @Test
    public void testStreamRequestsAreRefusedWithAPlainStatusBeforeAnyStreamExists() throws Exception
    {
        this.mockMvc.perform(get("/ui/push"))
                    .andExpect(status().isBadRequest());
        this.mockMvc.perform(get("/ui/push").param("view", "not a valid id"))
                    .andExpect(status().isBadRequest());

        String viewId = newViewId();
        this.openStream(viewId, "alice");
        this.mockMvc.perform(get("/ui/push").param("view", viewId)
                                            .principal(principal("bob")))
                    .andExpect(status().isConflict());
    }

    @Test
    public void testStreamingTextIsSerializedWithItsNameAndItsTextAsAJsonString() throws Exception
    {
        String json = this.mockMvc.perform(get("/ui"))
                                  .andExpect(status().isOk())
                                  .andReturn()
                                  .getResponse()
                                  .getContentAsString();

        List<JsonNode> streamingTexts = new ArrayList<>();
        collectByType(OBJECT_MAPPER.readTree(json), "STREAMINGTEXT", streamingTexts);
        assertEquals(1, streamingTexts.size(), json);
        assertEquals("reply", streamingTexts.get(0)
                                            .get("name")
                                            .textValue());
        assertTrue(streamingTexts.get(0)
                                 .get("text")
                                 .isTextual(),
                   "text, never markup or structure");
        assertEquals("<b>x</b>", streamingTexts.get(0)
                                               .get("text")
                                               .textValue());
    }

    @Test
    public void testPushedTextIsCarriedAsJsonText() throws Exception
    {
        String viewId = newViewId();
        MvcResult stream = this.openStream(viewId, null);
        PUSH_IN_HANDLER.set(view -> view.appendText("reply", "<b>x</b>"));

        this.clickAsk(viewId, null);

        JsonNode frame = OBJECT_MAPPER.readTree(lastPush(SseStreams.awaitFrames(stream, frames -> pushCount(frames) >= 1, TIMEOUT)).data());
        assertEquals("<b>x</b>", frame.get("text")
                                      .textValue());
    }

    private MvcResult openStream(String viewId, String principal) throws Exception
    {
        MockHttpServletRequestBuilder request = get("/ui/push").param("view", viewId);
        if (principal != null)
        {
            request.principal(principal(principal));
        }
        return this.mockMvc.perform(request)
                           .andExpect(request().asyncStarted())
                           .andReturn();
    }

    private void clickAsk(String viewId, String principal) throws Exception
    {
        MockHttpServletRequestBuilder request = post("/ui/event").contentType(MediaType.APPLICATION_JSON)
                                                                 .content(this.askEventJson());
        if (viewId != null)
        {
            request.header(ServerPushImpl.VIEW_HEADER, viewId);
        }
        if (principal != null)
        {
            request.principal(principal(principal));
        }
        this.mockMvc.perform(request)
                    .andExpect(status().isOk());
        assertNotNull(CAPTURED_VIEW.get(), "the handler of the button did not run");
    }

    private String askEventJson() throws Exception
    {
        String json = this.mockMvc.perform(get("/ui"))
                                  .andExpect(status().isOk())
                                  .andReturn()
                                  .getResponse()
                                  .getContentAsString();
        List<JsonNode> onClickTargets = new ArrayList<>();
        collectOnClickTargets(OBJECT_MAPPER.readTree(json), onClickTargets);
        assertEquals(1, onClickTargets.size(), json);
        Target target = OBJECT_MAPPER.treeToValue(onClickTargets.get(0), Target.class);
        return OBJECT_MAPPER.writeValueAsString(new EventBody(target, new DataWithContext("test-context", Collections.emptyMap(), Collections.emptyMap())));
    }

    private static Principal principal(String name)
    {
        return () -> name;
    }

    private static String newViewId()
    {
        return UUID.randomUUID()
                   .toString();
    }

    private static long pushCount(List<Frame> frames)
    {
        return frames.stream()
                     .filter(frame -> "push".equals(frame.event()))
                     .count();
    }

    private static Frame lastPush(List<Frame> frames)
    {
        List<Frame> pushes = frames.stream()
                                   .filter(frame -> "push".equals(frame.event()))
                                   .toList();
        assertFalse(pushes.isEmpty(), "no push frame in " + frames);
        return pushes.get(pushes.size() - 1);
    }

    private static void collectOnClickTargets(JsonNode node, List<JsonNode> collector)
    {
        if (node.isObject())
        {
            if (node.has("onClick") && node.get("onClick")
                                           .isObject())
            {
                collector.add(node.get("onClick")
                                  .get("target"));
            }
            Iterator<String> fieldNames = node.fieldNames();
            while (fieldNames.hasNext())
            {
                collectOnClickTargets(node.get(fieldNames.next()), collector);
            }
        }
        else if (node.isArray())
        {
            node.forEach(child -> collectOnClickTargets(child, collector));
        }
    }

    static void collectByType(JsonNode node, String type, List<JsonNode> collector)
    {
        if (node.isObject())
        {
            if (node.has("type") && type.equals(node.get("type")
                                                    .asText()))
            {
                collector.add(node);
            }
            node.fields()
                .forEachRemaining(entry -> collectByType(entry.getValue(), type, collector));
        }
        else if (node.isArray())
        {
            node.forEach(child -> collectByType(child, type, collector));
        }
    }
}
