package org.omnaest.react4j.sectionlint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.omnaest.react4j.component.form.lint.ContextIdConflictLint;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Plan-372 e71534a5 (O4), the dogfood check: the shared-context fixture is clean for {@link ContextIdConflictLint}. Its first two forms DO share the derived id
 * {@code cardimpl.formimpl}, but with distinct keys (which the client merges, so it is no conflict); the last two have distinct ids.
 */
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.SHARED_CONTEXT_PROFILE})
public class SharedContextFixtureLintTest
{
    @Autowired
    private MockMvc mockMvc;

    @Test
    public void testTheFixtureHoldsASharedIdAndIsStillClean() throws Exception
    {
        String body = this.mockMvc.perform(get("/ui"))
                                  .andExpect(status().isOk())
                                  .andReturn()
                                  .getResponse()
                                  .getContentAsString();

        assertTrue(body.contains("\"contextId\":\"cardimpl.formimpl\""), "the denominator: the fixture really carries the shared id");
        assertTrue(body.contains("\"contextId\":\"record-1\"") && body.contains("\"contextId\":\"record-2\""), "and the two keyed ids");
        assertEquals(0, ContextIdConflictLint.findingsIn(body)
                                             .size());
    }
}
