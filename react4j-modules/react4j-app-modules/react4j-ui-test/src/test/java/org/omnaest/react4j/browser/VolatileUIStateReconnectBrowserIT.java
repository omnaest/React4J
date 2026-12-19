package org.omnaest.react4j.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.EnableReactUIServerPush;
import org.omnaest.react4j.data.annotations.EnableReactUIInMemoryRepository;
import org.omnaest.react4j.security.WebSecurityConfiguration;
import org.omnaest.react4j.test.BrowserSettleUtils;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

import com.microsoft.playwright.Page;

/**
 * plan-409 S3, AC18: the push stream really drops and reconnects, and the page keeps its volatile state and its id.
 * <p>
 * The way the drop is forced: this application sets {@code react4j.push.max-age=2s}. The server then completes every stream once it is two seconds
 * old (the sweeper of {@code ViewStreamRegistry}), the browser's EventSource reconnects by itself with the very same url
 * ({@code ui/push?view=<id>}), and that shows as a SECOND {@code GET ui/push} request of the page, which the test waits for. No timing assumption is
 * made beyond a generous deadline: the test waits on the observed second stream request, never on a sleep. It cannot pass without a reconnect (the
 * wait would time out) and it cannot pass if the reconnect used another id or the round trips used another id (the set of page ids it collects would
 * hold two).
 * <p>
 * A separate application from {@link VolatileUIStateBrowserIT}, because a two second stream lifetime would let a reconnect fall into the middle of
 * that class's reload tests.
 */
@Tag("browser")
@SpringBootTest(classes = VolatileUIStateReconnectBrowserIT.TestApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = {"react4j.push.max-age=2s",
        "react4j.push.heartbeat-interval=1s"})
public class VolatileUIStateReconnectBrowserIT extends VolatileStateBrowserSupport
{
    /** Longer than the stream lifetime (2 s) plus the browser's reconnect delay (about 3 s) with a wide margin for a loaded machine. */
    private static final Duration RECONNECT_TIMEOUT = Duration.ofSeconds(60);

    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIInMemoryRepository
    @EnableReactUIServerPush
    @Import(WebSecurityConfiguration.class)
    public static class TestApplication
    {
    }

    /** AC18 */
    @Test
    public void aDialogStaysOpenAcrossAPushReconnectAndTheRequestsKeepTheSamePageId()
    {
        Page page = this.context.newPage();
        List<SeenRequest> seen = recordRequests(page);
        this.openPage(page);
        openDialog(page);
        roundTripInsideTheDialog(page, 1);

        BrowserSettleUtils.awaitCondition(page, "the push stream was opened again after the server completed it", () -> pushStreamRequests(seen) >= 2, RECONNECT_TIMEOUT);
        BrowserSettleUtils.waitForIdle(page);

        roundTripInsideTheDialog(page, 2);
        assertDialogShown(page);

        assertTrue(pushStreamRequests(seen) >= 2, "the stream was opened at least twice: " + seen);
        assertEquals(3, seen.stream()
                            .filter(request -> request.is("POST", "/ui/event"))
                            .count(),
                     "open, round trip before the drop, round trip after the reconnect: " + seen);
        Set<String> pageIds = seen.stream()
                                  .map(SeenRequest::pageId)
                                  .collect(Collectors.toSet());
        assertEquals(1, pageIds.size(), "the mount, both streams and every event, before and after the reconnect, carry one page id: " + seen);
    }

    private static long pushStreamRequests(List<SeenRequest> seen)
    {
        return seen.stream()
                   .filter(SeenRequest::isPushStream)
                   .count();
    }
}
