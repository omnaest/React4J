package org.omnaest.react4j.volatilestatedetached;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;
import java.util.Iterator;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.domain.provider.PageAttachment;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * plan-409 S1, AC8: with no UI request bound to the thread a volatile value reads its default and cannot be changed. The case that matters is the
 * static index page pre-render inside {@code GET /}: its HTML is cached for a few seconds and served to EVERY visitor, so a read there that saw
 * the unidentified page of some user would publish that user's state.
 * <p>
 * This class owns its Spring context and the only {@code GET /} of it: the index page is cached per context, so the request that is asserted on
 * has to be the first one, rendered after the value was set.
 */
@SpringBootTest(classes = VolatileStateDetachedEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class VolatileStateDetachedEndToEndTest
{
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @SpringBootApplication
    @EnableReactUI
    public static class TestApplication
    {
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

    private Target                 openTarget;

    private Target                 otherTarget;

    @BeforeEach
    public void registerPageWithAVolatileDialog() throws Exception
    {
        this.dialogOpen = this.volatileUIState.value("dialogOpen", false);
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(f -> f.newRerenderingContainer()
                                                                                                                          .withContent(f2 -> f2.newComposite()
                                                                                                                                               .addNewComponent(f3 -> f3.newText()
                                                                                                                                                                        .addNonTranslatedText("dialog="
                                                                                                                                                                                              + (this.dialogOpen.get()
                                                                                                                                                                                                      ? "OPEN"
                                                                                                                                                                                                      : "CLOSED")
                                                                                                                                                                                              + "|id="
                                                                                                                                                                                              + this.pageAttachment.getId()
                                                                                                                                                                                                                   .orElse("-")))
                                                                                                                                               .addNewComponent(f3 -> f3.newButton()
                                                                                                                                                                        .withName("Open")
                                                                                                                                                                        .onClick(() -> this.dialogOpen.set(true)))
                                                                                                                                               .addNewComponent(f3 -> f3.newButton()
                                                                                                                                                                        .withName("Other")
                                                                                                                                                                        .onClick(() ->
                                                                                                                                                                        {
                                                                                                                                                                        }))))));
        JsonNode ui = OBJECT_MAPPER.readTree(this.mockMvc.perform(get("/ui").header(PageAttachment.HEADER_NAME, "setup-page"))
                                                         .andExpect(status().isOk())
                                                         .andReturn()
                                                         .getResponse()
                                                         .getContentAsString());
        this.openTarget = this.findOnClickTarget(ui, "Open");
        this.otherTarget = this.findOnClickTarget(ui, "Other");
    }

    /** AC8: the static pre-render of the index page renders the default although the unidentified page holds a value, and does not reset that page. */
    @Test
    public void testTheStaticIndexPagePreRenderReadsTheDefaultAlthoughTheUnidentifiedPageHoldsAValue() throws Exception
    {
        assertTrue(this.event(this.openTarget)
                       .contains("dialog=OPEN"),
                   "setup: the page of a client without an id (and without a principal) holds the open dialog");

        String indexHtml = this.mockMvc.perform(get("/").accept(MediaType.TEXT_HTML))
                                       .andExpect(status().isOk())
                                       .andReturn()
                                       .getResponse()
                                       .getContentAsString();

        assertTrue(indexHtml.contains("dialog=CLOSED|id=-"), "precondition: the pre-render ran the content function (without a page): " + excerpt(indexHtml));
        assertFalse(indexHtml.contains("dialog=OPEN"), "the cached index page is served to everyone and must not carry a user's volatile state");
        assertTrue(this.event(this.otherTarget)
                       .contains("dialog=OPEN"),
                   "control: the unidentified page held the open dialog all along, and the index page did not reset it");
    }

    /** AC8: outside any request a value reads its default, cannot be set or reset, and the attachment is detached. */
    @Test
    public void testOutsideAnyRequestAValueReadsItsDefaultAndCannotBeChanged() throws Exception
    {
        assertTrue(this.event(this.openTarget)
                       .contains("dialog=OPEN"),
                   "setup: the unidentified page holds the open dialog");
        RequestAttributes boundBySpringTest = RequestContextHolder.getRequestAttributes();
        RequestContextHolder.resetRequestAttributes();
        try
        {
            assertEquals(Boolean.FALSE, this.dialogOpen.get(), "no request: the default, not the value of any page");

            IllegalStateException onSet = assertThrows(IllegalStateException.class, () -> this.dialogOpen.set(true));
            assertTrue(onSet.getMessage()
                            .contains("dialogOpen")
                       && onSet.getMessage()
                               .contains("no UI request"),
                       "the message names the value and says why: " + onSet.getMessage());
            assertThrows(IllegalStateException.class, () -> this.dialogOpen.reset());

            assertEquals(Optional.empty(), this.pageAttachment.getId());
            assertFalse(this.pageAttachment.isIdentified());
            assertFalse(this.pageAttachment.isFresh());
        }
        finally
        {
            RequestContextHolder.setRequestAttributes(boundBySpringTest);
        }
    }

    /**
     * AC8: a request is bound is not enough, it has to be a UI request: the Spring test runner binds a mock request to the test thread, and a
     * handler registered at an earlier render, or a content function of a static page, can run on a thread that has such a request.
     */
    @Test
    public void testARequestThatIsBoundButIsNotAUIRequestIsDetachedToo() throws Exception
    {
        assertTrue(this.event(this.openTarget)
                       .contains("dialog=OPEN"),
                   "setup: the unidentified page holds the open dialog");
        assertNotNull(RequestContextHolder.getRequestAttributes(), "precondition (module CLAUDE.md, traps): the Spring test runner binds a request to the test thread");

        assertEquals(Boolean.FALSE, this.dialogOpen.get());
        assertThrows(IllegalStateException.class, () -> this.dialogOpen.set(true));
        assertFalse(this.pageAttachment.isFresh());
        assertEquals(Optional.empty(), this.pageAttachment.getId());
    }

    private String event(Target target) throws Exception
    {
        EventBody eventBody = new EventBody(target, new DataWithContext("test-context", Collections.emptyMap(), Collections.emptyMap()));
        return this.mockMvc.perform(post("/ui/event").contentType(MediaType.APPLICATION_JSON)
                                                     .content(OBJECT_MAPPER.writeValueAsString(eventBody)))
                           .andExpect(status().isOk())
                           .andReturn()
                           .getResponse()
                           .getContentAsString();
    }

    private static String excerpt(String html)
    {
        int at = html.indexOf("dialog=");
        return at < 0 ? "(no 'dialog=' in " + html.length() + " characters)" : html.substring(Math.max(0, at - 40), Math.min(html.length(), at + 60));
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
}
