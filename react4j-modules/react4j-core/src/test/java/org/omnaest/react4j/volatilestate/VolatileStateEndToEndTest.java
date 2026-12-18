package org.omnaest.react4j.volatilestate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.domain.provider.PageAttachment;
import org.omnaest.react4j.domain.provider.VolatileUIState;
import org.omnaest.react4j.domain.provider.VolatileValue;
import org.omnaest.react4j.domain.raw.DataWithContext;
import org.omnaest.react4j.domain.raw.EventBody;
import org.omnaest.react4j.domain.raw.Target;
import org.omnaest.react4j.push.ServerPush;
import org.omnaest.react4j.service.ReactUIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * plan-409 S1, acceptance criteria AC1 to AC6 and AC9 through the REAL Spring service graph: a page whose dialog is a {@link VolatileValue} read
 * inside a rerendering container's content function and set by a button handler, and a plain application field {@code selectedItem} that stays
 * navigational. "Under v1" is the {@code X-React4J-View: v1} header on the request.
 * <p>
 * The text is computed per render inside the container's content function: a root consumer runs once, a container's content on every render. The
 * test application has no push stream, so every result here rests on the header alone, never on {@code ServerPush#currentView()}.
 * <p>
 * Every test uses page ids of its own, and tests about the unidentified page use a principal of their own, because the Spring context (and so the
 * store) is shared by the methods of this class.
 */
@SpringBootTest(classes = VolatileStateEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class VolatileStateEndToEndTest
{
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @SpringBootApplication
    @EnableReactUI
    public static class TestApplication
    {
    }

    @Autowired
    private MockMvc                       mockMvc;

    @Autowired
    private ApplicationContext            applicationContext;

    @Autowired
    private ReactUIService                reactUIService;

    @Autowired
    private VolatileUIState               volatileUIState;

    @Autowired
    private PageAttachment                pageAttachment;

    private VolatileValue<Boolean>        dialogOpen;

    /** A plain application field: navigational, shared by every page, untouched by the framework. */
    private final AtomicReference<String> selectedItem    = new AtomicReference<>("none");

    private final Map<String, Target>     targetsByButton = new HashMap<>();

    private Target                        containerTarget;

    @BeforeEach
    public void registerPageWithAVolatileDialogAndANavigationalSelection() throws Exception
    {
        this.dialogOpen = this.volatileUIState.value("dialogOpen", false);
        this.selectedItem.set("none");
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(f -> f.newRerenderingContainer()
                                                                                                                          .withContent(f2 -> f2.newComposite()
                                                                                                                                               .addNewComponent(f3 -> f3.newText()
                                                                                                                                                                        .addNonTranslatedText(this.stateText()))
                                                                                                                                               .addNewComponent(f3 -> f3.newButton()
                                                                                                                                                                        .withName("Open")
                                                                                                                                                                        .onClick(() -> this.dialogOpen.set(true)))
                                                                                                                                               .addNewComponent(f3 -> f3.newButton()
                                                                                                                                                                        .withName("Close")
                                                                                                                                                                        .onClick(() -> this.dialogOpen.set(false)))
                                                                                                                                               .addNewComponent(f3 -> f3.newButton()
                                                                                                                                                                        .withName("Select")
                                                                                                                                                                        .onClick(() -> this.selectedItem.set("item-7")))
                                                                                                                                               .addNewComponent(f3 -> f3.newButton()
                                                                                                                                                                        .withName("Other")
                                                                                                                                                                        .onClick(() ->
                                                                                                                                                                        {
                                                                                                                                                                        }))))));
        // The targets are read once, from a page of their own, so no test's page is touched by the lookup.
        JsonNode ui = OBJECT_MAPPER.readTree(this.getUi("setup-" + UUID.randomUUID(), null));
        this.targetsByButton.clear();
        for (String button : new String[] {"Open", "Close", "Select", "Other"})
        {
            this.targetsByButton.put(button, this.findOnClickTarget(ui, button));
        }
        this.containerTarget = OBJECT_MAPPER.treeToValue(findNodeOfType(ui, "RERENDERINGCONTAINER").get("target"), Target.class);
    }

    private String stateText()
    {
        return "dialog=" + (this.dialogOpen.get() ? "OPEN" : "CLOSED") + "|selected=" + this.selectedItem.get() + "|id=" + this.pageAttachment.getId()
                                                                                                                                              .orElse("-");
    }

    /** AC1, the walking skeleton: a page that opened the dialog shows it, a freshly loaded page does not, and a round trip of that page does not either. */
    @Test
    public void testAFreshlyLoadedPageDoesNotShowTheDialogAnotherPageOpened() throws Exception
    {
        String v1 = newPageId("v1");
        String v2 = newPageId("v2");

        String afterOpen = this.event("Open", v1, null);
        assertTrue(afterOpen.contains("dialog=OPEN"), "control: the page that opened the dialog sees it in the event response: " + afterOpen);

        String freshLoad = this.getUi(v2, null);
        assertTrue(freshLoad.contains("dialog=CLOSED"), "a page loaded fresh under another id starts with the default: " + freshLoad);
        assertFalse(freshLoad.contains("dialog=OPEN"), freshLoad);

        String otherEventOfTheFreshPage = this.event("Other", v2, null);
        assertTrue(otherEventOfTheFreshPage.contains("dialog=CLOSED"), "and so does a round trip of that page: " + otherEventOfTheFreshPage);

        // Without this step the test also passes when the header is ignored altogether: every request is then the one unidentified page, and the
        // GET ui without an id resets it, so the fresh load "sees" the default for the wrong reason.
        String openingPageAfterwards = this.event("Other", v1, null);
        assertTrue(openingPageAfterwards.contains("dialog=OPEN"), "the page that opened the dialog keeps it while another page loads fresh: " + openingPageAfterwards);
    }

    /** AC2: the same page again (a reconnect, a popstate, a re-fetch) keeps its state; nothing but the header says which page it is. */
    @Test
    public void testTheSamePageKeepsTheDialogOnGetPostAndEventAndNoPushStreamIsInvolved() throws Exception
    {
        assertEquals(0, this.applicationContext.getBeanNamesForType(ServerPush.class).length, "precondition: no push stream, so the key can only be the header");
        String v1 = newPageId("v1");
        assertTrue(this.event("Open", v1, null)
                       .contains("dialog=OPEN"));

        String secondGet = this.getUi(v1, null);
        String refetch = this.refetchContainer(v1, null);
        String laterEvent = this.event("Other", v1, null);

        assertTrue(secondGet.contains("dialog=OPEN"), "a second GET ui of the same page (popstate, reconnect): " + secondGet);
        assertTrue(refetch.contains("dialog=OPEN"), "POST ui (the container re-fetch) of the same page: " + refetch);
        assertTrue(laterEvent.contains("dialog=OPEN"), "an event of the same page: " + laterEvent);
    }

    /** AC3: two tabs never share it, and one tab's round trip never changes the other's. */
    @Test
    public void testTwoPagesOfTheSameUserDoNotShareTheDialog() throws Exception
    {
        String v1 = newPageId("v1");
        String v2 = newPageId("v2");
        assertTrue(this.event("Open", v1, null)
                       .contains("dialog=OPEN"));

        assertTrue(this.getUi(v2, null)
                       .contains("dialog=CLOSED"),
                   "the second tab loads");
        assertTrue(this.event("Other", v2, null)
                       .contains("dialog=CLOSED"),
                   "and does a round trip");
        assertTrue(this.event("Other", v1, null)
                       .contains("dialog=OPEN"),
                   "the first tab still has it");

        assertTrue(this.event("Open", v2, null)
                       .contains("dialog=OPEN"),
                   "the second tab opens its own");
        assertTrue(this.event("Close", v1, null)
                       .contains("dialog=CLOSED"),
                   "the first tab closes its own");
        assertTrue(this.event("Other", v2, null)
                       .contains("dialog=OPEN"),
                   "without closing the second tab's");
    }

    /** AC4: a client that sends no id has one page per principal, and a GET ui without an id is its reload. */
    @Test
    public void testAClientWithoutAnIdSharesOnePagePerPrincipalAndAGetUiWithoutAnIdResetsIt() throws Exception
    {
        String principal = "headerless-" + UUID.randomUUID();
        assertTrue(this.event("Open", null, principal)
                       .contains("dialog=OPEN"));

        assertTrue(this.event("Other", null, principal)
                       .contains("dialog=OPEN"),
                   "an event without an id belongs to the same unidentified page");
        assertTrue(this.getUi(null, principal)
                       .contains("dialog=CLOSED"),
                   "a GET ui without an id is a reload of the unidentified page");
        assertTrue(this.event("Other", null, principal)
                       .contains("dialog=CLOSED"),
                   "and the state stays reset afterwards");
    }

    /** AC4, the other side: only the unidentified page is reset by it, and the unidentified pages of two principals are two pages. */
    @Test
    public void testTheResetByAGetUiWithoutAnIdTouchesOnlyTheUnidentifiedPageOfThatPrincipal() throws Exception
    {
        String alice = "alice-" + UUID.randomUUID();
        String bob = "bob-" + UUID.randomUUID();
        String v1 = newPageId("v1");
        this.event("Open", null, alice);
        this.event("Open", null, bob);
        this.event("Open", v1, alice);

        this.getUi(null, alice);

        assertTrue(this.event("Other", null, bob)
                       .contains("dialog=OPEN"),
                   "the unidentified page of another principal");
        assertTrue(this.event("Other", v1, alice)
                       .contains("dialog=OPEN"),
                   "an identified page of the same principal");
        assertTrue(this.event("Other", null, alice)
                       .contains("dialog=CLOSED"),
                   "control: the unidentified page of the principal that reloaded is reset");
    }

    /** AC5: the same page id of another principal is another page. */
    @Test
    public void testTheSamePageIdOfAnotherPrincipalIsAnotherPage() throws Exception
    {
        String v1 = newPageId("v1");
        assertTrue(this.event("Open", v1, "alice")
                       .contains("dialog=OPEN"));

        assertTrue(this.event("Other", v1, "bob")
                       .contains("dialog=CLOSED"),
                   "bob sending alice's page id");
        assertTrue(this.event("Other", v1, null)
                       .contains("dialog=CLOSED"),
                   "an anonymous request sending alice's page id");
        assertTrue(this.event("Other", v1, "alice")
                       .contains("dialog=OPEN"),
                   "alice's page is unchanged");
    }

    /** AC6: the framework resets only what was declared volatile: a plain application field is untouched by a fresh page. */
    @Test
    public void testANavigationalApplicationFieldIsNotTouchedByAFreshPageOrAReloadWithoutAnId() throws Exception
    {
        String v1 = newPageId("v1");
        String v2 = newPageId("v2");
        this.event("Open", v1, null);
        assertTrue(this.event("Select", v1, null)
                       .contains("selected=item-7"));

        String freshPage = this.getUi(v2, null);
        assertTrue(freshPage.contains("selected=item-7"), "a fresh page under another id still shows the navigational value: " + freshPage);
        assertTrue(freshPage.contains("dialog=CLOSED"), "while the volatile one is gone: " + freshPage);

        String reloadWithoutId = this.getUi(null, "nav-" + UUID.randomUUID());
        assertTrue(reloadWithoutId.contains("selected=item-7"), reloadWithoutId);
    }

    /** AC9: a blank, forbidden-character or too long id is no id, with no error: the request belongs to the unidentified page. */
    @Test
    public void testAMalformedPageIdCountsAsNoIdAndIsNeverAnError() throws Exception
    {
        String[] malformed = {"", " ", "has space", "semi;colon", "slash/x", "x".repeat(129), "caf" + (char) 233};
        for (String id : malformed)
        {
            String principal = "malformed-" + UUID.randomUUID();
            assertTrue(this.event("Open", null, principal)
                           .contains("dialog=OPEN"),
                       "setup for '" + id + "'");

            String sameUnidentifiedPage = this.event("Other", id, principal);
            assertTrue(sameUnidentifiedPage.contains("dialog=OPEN") && sameUnidentifiedPage.contains("id=-"),
                       "an event with the id '" + id + "' must belong to the unidentified page: " + sameUnidentifiedPage);

            String reload = this.getUi(id, principal);
            assertTrue(reload.contains("dialog=CLOSED") && reload.contains("id=-"), "a GET ui with the id '" + id + "' is a reload of the unidentified page: " + reload);
        }
    }

    /** AC9, the accepted edge: the longest id of the grammar identifies a page, and the page then reports it. */
    @Test
    public void testAnIdOfExactlyTheLongestAcceptedLengthIdentifiesAPage() throws Exception
    {
        String longest = "L".repeat(128);
        assertTrue(this.event("Open", longest, null)
                       .contains("dialog=OPEN|selected=none|id=" + longest));

        assertTrue(this.getUi(longest, null)
                       .contains("dialog=OPEN"),
                   "still the same page");
        assertTrue(this.getUi(newPageId("v2"), null)
                       .contains("dialog=CLOSED"));
    }

    private static String newPageId(String prefix)
    {
        return prefix + "-" + UUID.randomUUID();
    }

    private String getUi(String viewId, String principal) throws Exception
    {
        return this.perform(get("/ui"), viewId, principal);
    }

    private String event(String button, String viewId, String principal) throws Exception
    {
        EventBody eventBody = new EventBody(this.targetsByButton.get(button), new DataWithContext("test-context", Collections.emptyMap(), Collections.emptyMap()));
        MockHttpServletRequestBuilder request = post("/ui/event").contentType(MediaType.APPLICATION_JSON)
                                                                 .content(OBJECT_MAPPER.writeValueAsString(eventBody));
        return this.perform(request, viewId, principal);
    }

    private String refetchContainer(String viewId, String principal) throws Exception
    {
        ObjectNode body = OBJECT_MAPPER.createObjectNode();
        body.set("target", OBJECT_MAPPER.valueToTree(this.containerTarget));
        MockHttpServletRequestBuilder request = post("/ui").contentType(MediaType.APPLICATION_JSON)
                                                           .content(OBJECT_MAPPER.writeValueAsString(body));
        return this.perform(request, viewId, principal);
    }

    private String perform(MockHttpServletRequestBuilder request, String viewId, String principal) throws Exception
    {
        if (viewId != null)
        {
            request.header(PageAttachment.HEADER_NAME, viewId);
        }
        if (principal != null)
        {
            request.principal(principal(principal));
        }
        return this.mockMvc.perform(request)
                           .andExpect(status().isOk())
                           .andReturn()
                           .getResponse()
                           .getContentAsString();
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
