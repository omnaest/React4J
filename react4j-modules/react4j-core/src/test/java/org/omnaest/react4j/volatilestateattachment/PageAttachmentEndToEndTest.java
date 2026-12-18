package org.omnaest.react4j.volatilestateattachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.domain.provider.PageAttachment;
import org.omnaest.react4j.domain.provider.PageAttachmentListener;
import org.omnaest.react4j.domain.provider.VolatileUIState;
import org.omnaest.react4j.domain.provider.VolatileValue;
import org.omnaest.react4j.domain.raw.DataWithContext;
import org.omnaest.react4j.domain.raw.EventBody;
import org.omnaest.react4j.domain.raw.Target;
import org.omnaest.react4j.service.ReactUIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * plan-409 S1, AC7 (fresh versus reconnect, the listener, a handler from an earlier render) and AC11 (which requests register an attachment and
 * which reset the unidentified page), through the REAL Spring service graph.
 * <p>
 * What a request "registered" is observed through what the framework promises about it: the listener is called once per fresh attach, and the next
 * request of the same page is no longer fresh. Every test uses page ids and principals of its own, because the Spring context (and so the registry
 * and the store) is shared by the methods of this class.
 */
@SpringBootTest(classes = PageAttachmentEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class PageAttachmentEndToEndTest
{
    private static final ObjectMapper  OBJECT_MAPPER  = new ObjectMapper();

    /** One entry per call of {@link RecordingListener}: the page id (or "-") and what {@link PageAttachment#isFresh()} said during the call. */
    private static final List<String>  RECORDED       = new CopyOnWriteArrayList<>();

    private static final AtomicInteger THROWING_CALLS = new AtomicInteger();

    /** The listeners are imported, not scanned: Spring Boot's test type filter keeps the nested classes of a test class out of every component scan. */
    @SpringBootApplication
    @EnableReactUI
    @Import({RecordingListener.class, ThrowingListener.class})
    public static class TestApplication
    {
    }

    /** Sets a volatile value for the fresh page, so that the effect shows (or does not) in the render of the very request that attached it. */
    @Component
    @Order(2)
    public static class RecordingListener implements PageAttachmentListener
    {
        private final VolatileValue<String> greeting;

        public RecordingListener(VolatileUIState volatileUIState)
        {
            this.greeting = volatileUIState.value("greeting", "none");
        }

        @Override
        public void onFreshAttach(PageAttachment attachment)
        {
            RECORDED.add(attachment.getId()
                                   .orElse("-")
                         + "|" + attachment.isFresh());
            this.greeting.set("hello-" + attachment.getId()
                                                   .orElse("-"));
        }
    }

    /** Runs first and always fails: the listeners behind it, and the request, must not notice. */
    @Component
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public static class ThrowingListener implements PageAttachmentListener
    {
        @Override
        public void onFreshAttach(PageAttachment attachment)
        {
            THROWING_CALLS.incrementAndGet();
            throw new IllegalStateException("a listener that always fails");
        }
    }

    @Autowired
    private MockMvc                mockMvc;

    @Autowired
    private ReactUIService         reactUIService;

    @Autowired
    private VolatileUIState        volatileUIState;

    @Autowired
    private PageAttachment         pageAttachment;

    private VolatileValue<Boolean> dialogOpen;

    private VolatileValue<String>  greeting;

    private Target                 openTarget;

    private Target                 otherTarget;

    private Target                 containerTarget;

    @BeforeEach
    public void registerPageThatShowsTheAttachment() throws Exception
    {
        this.dialogOpen = this.volatileUIState.value("dialogOpen", false);
        this.greeting = this.volatileUIState.value("greeting", "none");
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(f -> f.newRerenderingContainer()
                                                                                                                          .withContent(f2 -> f2.newComposite()
                                                                                                                                               .addNewComponent(f3 -> f3.newText()
                                                                                                                                                                        .addNonTranslatedText(this.stateText()))
                                                                                                                                               .addNewComponent(f3 -> f3.newButton()
                                                                                                                                                                        .withName("Open")
                                                                                                                                                                        .onClick(() -> this.dialogOpen.set(true)))
                                                                                                                                               .addNewComponent(f3 -> f3.newButton()
                                                                                                                                                                        .withName("Other")
                                                                                                                                                                        .onClick(() ->
                                                                                                                                                                        {
                                                                                                                                                                        }))))));
        JsonNode ui = OBJECT_MAPPER.readTree(this.perform(get("/ui"), "setup-" + UUID.randomUUID(), null));
        this.openTarget = this.findOnClickTarget(ui, "Open");
        this.otherTarget = this.findOnClickTarget(ui, "Other");
        this.containerTarget = OBJECT_MAPPER.treeToValue(findNodeOfType(ui, "RERENDERINGCONTAINER").get("target"), Target.class);
        RECORDED.clear();
        THROWING_CALLS.set(0);
    }

    private String stateText()
    {
        return "fresh=" + this.pageAttachment.isFresh() + "|id=" + this.pageAttachment.getId()
                                                                                      .orElse("-")
               + "|greeting=" + this.greeting.get() + "|dialog=" + (this.dialogOpen.get() ? "OPEN" : "CLOSED") + "|";
    }

    /** AC7: fresh on the first UI request of a page, inside the content function of that request, with one listener call; never again for that page. */
    @Test
    public void testTheFirstUIRequestOfAPageIsFreshOnceAndNoLaterRequestOfThePageIs() throws Exception
    {
        String v1 = "v1-" + UUID.randomUUID();

        String first = this.perform(get("/ui"), v1, null);
        assertTrue(first.contains("fresh=true|id=" + v1 + "|"), "isFresh() is true inside the content function of the attaching request: " + first);
        assertEquals(List.of(v1 + "|true"), this.recordedFor(v1), "one listener call, during which the attachment was fresh");

        String secondGet = this.perform(get("/ui"), v1, null);
        String refetch = this.perform(this.refetchRequest(), v1, null);
        String event = this.perform(this.eventRequest(this.otherTarget), v1, null);
        assertTrue(secondGet.contains("fresh=false|id=" + v1 + "|"), "a second GET ui of the page is a popstate or a reconnect: " + secondGet);
        assertTrue(refetch.contains("fresh=false|id=" + v1 + "|"), "POST ui: " + refetch);
        assertTrue(event.contains("fresh=false|id=" + v1 + "|"), "POST ui/event: " + event);
        assertEquals(1, this.recordedFor(v1)
                            .size(),
                     "no further listener call for the same page: " + this.recordedFor(v1));
    }

    /** AC7: the first request of a page may be an event (the server restarted under an open page); it is the attach. */
    @Test
    public void testAnEventCanBeTheFirstRequestOfAPage() throws Exception
    {
        String v1 = "v1-" + UUID.randomUUID();

        String event = this.perform(this.eventRequest(this.otherTarget), v1, null);
        String laterGet = this.perform(get("/ui"), v1, null);

        assertTrue(event.contains("fresh=true|id=" + v1 + "|"), event);
        assertTrue(laterGet.contains("fresh=false|id=" + v1 + "|"), laterGet);
        assertEquals(1, this.recordedFor(v1)
                            .size());
    }

    /** AC7: a client without ids can only say "reload" by a GET ui without an id, so each of those is fresh, and nothing else without an id is. */
    @Test
    public void testEveryGetUiWithoutAnIdIsFreshAndNoOtherRequestWithoutAnIdIs() throws Exception
    {
        String principal = "noid-" + UUID.randomUUID();

        String firstGet = this.perform(get("/ui"), null, principal);
        String secondGet = this.perform(get("/ui"), null, principal);
        String languageTagGet = this.perform(get("/en/ui"), null, principal);
        assertTrue(firstGet.contains("fresh=true|id=-|"), firstGet);
        assertTrue(secondGet.contains("fresh=true|id=-|"), "every header-less GET ui is a reload: " + secondGet);
        assertTrue(languageTagGet.contains("fresh=true|id=-|"), "also with a language tag: " + languageTagGet);
        assertEquals(List.of("-|true", "-|true", "-|true"), this.recordedFor("-"), "one listener call per reload");

        String event = this.perform(this.eventRequest(this.otherTarget), null, principal);
        String refetch = this.perform(this.refetchRequest(), null, principal);
        assertTrue(event.contains("fresh=false|id=-|"), event);
        assertTrue(refetch.contains("fresh=false|id=-|"), refetch);
        assertEquals(3, this.recordedFor("-")
                            .size(),
                     "neither the event nor the re-fetch attached a page");
    }

    /** AC7: a listener's effect is visible in the render of the request that attached the page, and the unidentified page is reset BEFORE the listeners run. */
    @Test
    public void testAListenerRunsBeforeTheRequestIsHandledSoItsEffectIsInThatRender() throws Exception
    {
        String v1 = "v1-" + UUID.randomUUID();
        assertTrue(this.perform(get("/ui"), v1, null)
                       .contains("greeting=hello-" + v1 + "|"),
                   "an identified page");

        String principal = "reload-" + UUID.randomUUID();
        assertTrue(this.perform(get("/ui"), null, principal)
                       .contains("greeting=hello--|"),
                   "the unidentified page, first load");
        assertTrue(this.perform(get("/ui"), null, principal)
                       .contains("greeting=hello--|"),
                   "and on a reload: the reset came first, so the listener's value was not wiped");
    }

    /** AC7: a listener that throws is skipped, the listeners behind it and the request itself carry on. */
    @Test
    public void testAListenerThatThrowsIsLoggedAndSkippedAndDoesNotFailTheRequest() throws Exception
    {
        String v1 = "v1-" + UUID.randomUUID();

        String response = this.perform(get("/ui"), v1, null);

        assertEquals(1, THROWING_CALLS.get(), "precondition: the failing listener ran, first");
        assertEquals(List.of(v1 + "|true"), this.recordedFor(v1), "the listener behind it still ran");
        assertTrue(response.contains("greeting=hello-" + v1 + "|"), "and the request was handled: " + response);
    }

    /** AC7: a handler registered during an earlier render writes the page of the request that invokes it, not the page it was registered under. */
    @Test
    public void testAHandlerFromAnEarlierRenderWritesThePageOfTheRequestThatInvokesIt() throws Exception
    {
        String v1 = "v1-" + UUID.randomUUID();
        String v2 = "v2-" + UUID.randomUUID();
        this.perform(get("/ui"), v1, null);
        Target openRegisteredDuringV1sRender = this.openTarget;
        this.perform(get("/ui"), v2, null);
        // The handler (and the handle it holds) is used on a third page first: a handle that kept the page of its first use would write there later.
        String firstUse = "v0-" + UUID.randomUUID();
        assertTrue(this.perform(this.eventRequest(openRegisteredDuringV1sRender), firstUse, null)
                       .contains("dialog=OPEN"),
                   "control: the first use opens the dialog of the page that clicked");

        String eventOfV2 = this.perform(this.eventRequest(openRegisteredDuringV1sRender), v2, null);

        assertTrue(eventOfV2.contains("dialog=OPEN"), "the handler opened the dialog of the page that clicked: " + eventOfV2);
        assertTrue(this.perform(get("/ui"), v2, null)
                       .contains("dialog=OPEN"),
                   "page v2 keeps it");
        assertTrue(this.perform(get("/ui"), v1, null)
                       .contains("dialog=CLOSED"),
                   "page v1, whose render registered the handler, is not changed");
    }

    /** AC11: only UI requests register an attachment; the same header on the index page, the language index page, the sitemap and the push stream does not. */
    @Test
    public void testRequestsThatAreNotUIRequestsRegisterNoAttachment() throws Exception
    {
        String index = "index-" + UUID.randomUUID();
        String languageIndex = "langindex-" + UUID.randomUUID();
        String sitemap = "sitemap-" + UUID.randomUUID();
        String push = "push-" + UUID.randomUUID();
        this.performIgnoringTheOutcome(get("/").accept(MediaType.TEXT_HTML), index);
        this.performIgnoringTheOutcome(get("/en").accept(MediaType.TEXT_HTML), languageIndex);
        this.performIgnoringTheOutcome(get("/sitemap.xml"), sitemap);
        this.performIgnoringTheOutcome(get("/ui/push").param("view", push), push);
        assertEquals(List.of(), RECORDED, "none of them called a listener");

        for (String id : new String[] {index, languageIndex, sitemap, push})
        {
            assertTrue(this.perform(get("/ui"), id, null)
                           .contains("fresh=true|id=" + id + "|"),
                       "the first UI request of '" + id + "' is still the attach");
            assertEquals(List.of(id + "|true"), this.recordedFor(id));
        }
    }

    /** AC11: each UI endpoint is the attach of a page that was never seen before, whatever the outcome of the request itself. */
    @Test
    public void testEveryUIEndpointRegistersAnAttachment() throws Exception
    {
        List<String> endpoints = List.of("GET /ui", "GET /en/ui", "POST /ui", "POST /en/ui", "POST /ui/event", "POST /en/ui/event", "POST /ui/data/query", "POST /ui/en/data/query",
                                         "POST /ui/upload", "POST /en/ui/upload", "POST /ui/upload/raw", "POST /en/ui/upload/raw");
        for (String endpoint : endpoints)
        {
            String id = "endpoint-" + UUID.randomUUID();
            this.performIgnoringTheOutcome(this.requestTo(endpoint), id);

            assertEquals(List.of(id + "|true"), this.recordedFor(id), endpoint + " must attach the page");
            assertTrue(this.perform(get("/ui"), id, null)
                           .contains("fresh=false|id=" + id + "|"),
                       "and the page is known to the server afterwards: " + endpoint);
            assertEquals(1, this.recordedFor(id)
                                .size(),
                         endpoint);
        }
    }

    /** AC11: of everything the page sends, only a GET ui without a usable id is a reload of the unidentified page. */
    @Test
    public void testOnlyAGetUiWithoutAnIdResetsTheUnidentifiedPage() throws Exception
    {
        String principal = "reset-" + UUID.randomUUID();
        this.perform(this.eventRequest(this.openTarget), null, principal);
        assertTrue(this.perform(this.eventRequest(this.otherTarget), null, principal)
                       .contains("dialog=OPEN"),
                   "setup: the unidentified page holds the dialog");

        this.perform(this.refetchRequest(), null, principal);
        assertDialogStill("POST ui without an id", principal, "OPEN");
        this.perform(get("/ui"), "with-id-" + UUID.randomUUID(), principal);
        assertDialogStill("GET ui WITH an id (another page)", principal, "OPEN");
        this.performIgnoringTheOutcome(get("/").accept(MediaType.TEXT_HTML), null, principal);
        assertDialogStill("GET / (the index page)", principal, "OPEN");
        this.performIgnoringTheOutcome(get("/ui/push").param("view", "p-" + UUID.randomUUID()), null, principal);
        assertDialogStill("GET ui/push", principal, "OPEN");

        this.perform(get("/en/ui"), null, principal);
        assertDialogStill("GET {languageTag}/ui without an id", principal, "CLOSED");
    }

    private void assertDialogStill(String after, String principal, String expected) throws Exception
    {
        String response = this.perform(this.eventRequest(this.otherTarget), null, principal);
        assertTrue(response.contains("dialog=" + expected), "after " + after + " the unidentified page must show " + expected + ": " + response);
    }

    private List<String> recordedFor(String id)
    {
        return RECORDED.stream()
                       .filter(entry -> entry.startsWith(id + "|"))
                       .toList();
    }

    private MockHttpServletRequestBuilder requestTo(String endpoint) throws Exception
    {
        String path = endpoint.substring(endpoint.indexOf(' ') + 1);
        if (endpoint.startsWith("GET "))
        {
            return get(path);
        }
        if (path.endsWith("/ui"))
        {
            return post(path).contentType(MediaType.APPLICATION_JSON)
                             .content(this.refetchBody());
        }
        if (path.endsWith("/ui/event"))
        {
            return post(path).contentType(MediaType.APPLICATION_JSON)
                             .content(this.eventBody(this.otherTarget));
        }
        if (path.contains("/data/query"))
        {
            return post(path).contentType(MediaType.APPLICATION_JSON)
                             .content("{}");
        }
        return post(path);
    }

    private MockHttpServletRequestBuilder eventRequest(Target target) throws Exception
    {
        return post("/ui/event").contentType(MediaType.APPLICATION_JSON)
                                .content(this.eventBody(target));
    }

    private String eventBody(Target target) throws Exception
    {
        return OBJECT_MAPPER.writeValueAsString(new EventBody(target, new DataWithContext("test-context", Collections.emptyMap(), Collections.emptyMap())));
    }

    private MockHttpServletRequestBuilder refetchRequest() throws Exception
    {
        return post("/ui").contentType(MediaType.APPLICATION_JSON)
                          .content(this.refetchBody());
    }

    private String refetchBody() throws Exception
    {
        ObjectNode body = OBJECT_MAPPER.createObjectNode();
        body.set("target", OBJECT_MAPPER.valueToTree(this.containerTarget));
        return OBJECT_MAPPER.writeValueAsString(body);
    }

    private String perform(MockHttpServletRequestBuilder request, String viewId, String principal) throws Exception
    {
        return this.mockMvc.perform(withIdentity(request, viewId, principal))
                           .andExpect(status().isOk())
                           .andReturn()
                           .getResponse()
                           .getContentAsString();
    }

    /**
     * For requests whose own outcome is not the subject (a refused upload, an index page): the interceptor has run, or not, before the controller
     * decides. A controller that throws surfaces as an exception from MockMvc, which is equally no matter here.
     */
    private void performIgnoringTheOutcome(MockHttpServletRequestBuilder request, String viewId) throws Exception
    {
        this.performIgnoringTheOutcome(request, viewId, null);
    }

    private void performIgnoringTheOutcome(MockHttpServletRequestBuilder request, String viewId, String principal) throws Exception
    {
        try
        {
            this.mockMvc.perform(withIdentity(request, viewId, principal));
        }
        catch (jakarta.servlet.ServletException e)
        {
            // the controller refused the request after the interceptor had run
        }
    }

    private static MockHttpServletRequestBuilder withIdentity(MockHttpServletRequestBuilder request, String viewId, String principal)
    {
        if (viewId != null)
        {
            request.header(PageAttachment.HEADER_NAME, viewId);
        }
        if (principal != null)
        {
            request.principal(principal(principal));
        }
        return request;
    }

    private static Principal principal(String name)
    {
        return () -> name;
    }

    private Target findOnClickTarget(JsonNode node, String buttonName) throws Exception
    {
        if (node.isObject() && "BUTTON".equals(node.path("type")
                                                   .asText())
            && buttonName.equals(node.path("name")
                                     .path("DEFAULT")
                                     .asText())
            && node.path("onClick")
                   .isObject())
        {
            return OBJECT_MAPPER.treeToValue(node.get("onClick")
                                                 .get("target"),
                                             Target.class);
        }
        Iterator<JsonNode> children = node.elements();
        while (children.hasNext())
        {
            Target found = this.findOnClickTarget(children.next(), buttonName);
            if (found != null)
            {
                return found;
            }
        }
        return null;
    }

    private static JsonNode findNodeOfType(JsonNode node, String type)
    {
        if (node.isObject() && type.equals(node.path("type")
                                               .asText()))
        {
            return node;
        }
        Iterator<JsonNode> children = node.elements();
        while (children.hasNext())
        {
            JsonNode found = findNodeOfType(children.next(), type);
            if (found != null)
            {
                return found;
            }
        }
        return null;
    }
}
