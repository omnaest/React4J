package org.omnaest.react4j.service.internal.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.domain.provider.PageAttachment;
import org.omnaest.react4j.service.internal.push.ServerPushImpl;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * plan-409 AC9 (the unit half) and the wire contract C2: the page id is the existing {@code X-React4J-View} header, accepted only in the shape of
 * a push view id; the principal is the one the push registry keys by.
 */
public class PageIdResolverTest
{
    private static final String NON_ASCII_LETTER = String.valueOf((char) 233);

    @Test
    public void testTheHeaderIsTheExistingPushViewHeaderOfTheSameSpelling()
    {
        assertEquals("X-React4J-View", PageAttachment.HEADER_NAME, "the wire name is part of the published contract");
        assertEquals(PageAttachment.HEADER_NAME, ServerPushImpl.VIEW_HEADER, "one id per page: the push view and the page attachment read the same header");
    }

    @Test
    public void testAnIdOfTheViewGrammarIsAccepted()
    {
        for (String id : new String[] {"v1", "A", "a-b_C-9", "0", "x".repeat(128)})
        {
            assertEquals(Optional.of(id), PageIdResolver.pageIdOf(requestWithHeader(id)), "id '" + id + "' must be accepted");
        }
    }

    @Test
    public void testABlankAbsentOrMalformedIdIsNoIdAndNeverAnError()
    {
        assertEquals(Optional.empty(), PageIdResolver.pageIdOf(new MockHttpServletRequest()), "no header at all");
        for (String id : new String[] {"", " ", "   ", "v 1", " v1", "v1 ", "v1\n", "a;b", "a/b", "a.b", "a,b", "a%20b", "x".repeat(129), "caf" + NON_ASCII_LETTER})
        {
            assertEquals(Optional.empty(), PageIdResolver.pageIdOf(requestWithHeader(id)), "id '" + id + "' must count as no id");
        }
    }

    @Test
    public void testThePageKeyCombinesThePrincipalNameAndTheIdAndKeepsAnAnonymousRequestAsNull()
    {
        MockHttpServletRequest alice = requestWithHeader("v1");
        alice.setUserPrincipal(() -> "alice");
        assertEquals(new PageKey("alice", "v1"), PageIdResolver.pageKeyOf(alice));

        assertEquals(new PageKey(null, "v1"), PageIdResolver.pageKeyOf(requestWithHeader("v1")), "an anonymous request has the principal null, as in the push registry");
        assertEquals(new PageKey(null, null), PageIdResolver.pageKeyOf(new MockHttpServletRequest()));
    }

    @Test
    public void testThePrincipalIsPartOfThePageIdentity()
    {
        MockHttpServletRequest alice = requestWithHeader("v1");
        alice.setUserPrincipal(() -> "alice");
        MockHttpServletRequest bob = requestWithHeader("v1");
        bob.setUserPrincipal(() -> "bob");

        assertFalse(PageIdResolver.pageKeyOf(alice)
                                  .equals(PageIdResolver.pageKeyOf(bob)),
                    "the same id sent by two principals is two pages");
    }

    private static MockHttpServletRequest requestWithHeader(String id)
    {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(PageAttachment.HEADER_NAME, id);
        return request;
    }
}
