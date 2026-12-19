package org.omnaest.react4j.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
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
 * plan-409 S3, the browser seam of "volatile UI state per page attachment": real Chromium, the real {@code react4j-core-ui} bundle, the real server.
 * The fixture is {@link VolatileStateFixtureScreen} (a dialog held by a {@code VolatileUIState} value, a navigational field, round trips that leave
 * the dialog open, a push node).
 * <ul>
 * <li>AC16: after {@code page.reload()} the dialog is gone and the navigational value is unchanged.</li>
 * <li>AC17: two pages of one browser context (same principal): a dialog opened in A is not open in B, and neither tab's round trips change that.</li>
 * <li>AC19: every UI request of one page load carries the same {@code X-React4J-View}, the push stream names the same id, and a reload carries a
 * different one.</li>
 * </ul>
 * AC18 (the push stream drops and reconnects) needs a short stream lifetime, hence its own application: {@link VolatileUIStateReconnectBrowserIT}.
 * The first test proves the served bundle is the freshly built one, so a green result cannot come from a stale bundle.
 */
@Tag("browser")
@SpringBootTest(classes = VolatileUIStateBrowserIT.TestApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
public class VolatileUIStateBrowserIT extends VolatileStateBrowserSupport
{
    private static final Pattern PAGE_ID_GRAMMAR = Pattern.compile("[A-Za-z0-9_-]{1,128}");

    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIInMemoryRepository
    @EnableReactUIServerPush
    @Import(WebSecurityConfiguration.class)
    public static class TestApplication
    {
    }

    @Test
    public void theServedBundleIsTheFreshOneCarryingThePageIdHeaderAndNotTheOldPushViewHeader() throws Exception
    {
        String servedBundleName = this.servedBundleName();
        String bundle = this.servedBundle(servedBundleName);

        assertTrue(bundle.contains(VIEW_HEADER), "the served bundle " + servedBundleName + " must carry the page id header (plan-409 S2)");
        assertFalse(bundle.contains("PushViewHeader"), "the served bundle " + servedBundleName + " must not carry the removed push-only view header module");
        System.out.println("plan-409 S3: served bundle " + servedBundleName + " (" + bundle.length() + " chars)");
    }

    /** AC16 */
    @Test
    public void aReloadClosesTheDialogAndKeepsTheNavigationalValue()
    {
        Page page = this.context.newPage();
        this.openPage(page);
        button(page, VolatileStateFixtureScreen.SELECT_BUTTON).click();
        awaitText(page, VolatileStateFixtureScreen.selectedText(VolatileStateFixtureScreen.SELECTED_ITEM));
        openDialog(page);

        page.reload();
        this.waitForFixtureScreen(page);

        awaitText(page, VolatileStateFixtureScreen.selectedText(VolatileStateFixtureScreen.SELECTED_ITEM));
        assertNoDialog(page);
        // the page after the reload is a working page, not a blank one: the dialog opens again
        openDialog(page);
    }

    /** AC17 */
    @Test
    public void aDialogOpenedInOneTabIsNotOpenInASecondTabOfTheSameBrowserContext()
    {
        Page tabA = this.context.newPage();
        Page tabB = this.context.newPage();
        this.openPage(tabA);
        openDialog(tabA);

        this.openPage(tabB);
        assertNoDialog(tabB);

        roundTripInsideTheDialog(tabA, 1);
        assertDialogShown(tabA);
        assertNoDialog(tabB);

        // a round trip of B itself re-renders B: it must still show the dialog closed
        pingOutsideTheDialog(tabB, 2);
        assertNoDialog(tabB);
        assertDialogShown(tabA);
    }

    /** AC19 */
    @Test
    public void everyUIRequestOfOnePageLoadCarriesTheSamePageIdAndAReloadCarriesAnother()
    {
        Page page = this.context.newPage();
        List<SeenRequest> firstLoad = recordRequests(page);
        this.openPage(page);
        openDialog(page);
        roundTripInsideTheDialog(page, 1);
        BrowserSettleUtils.awaitCondition(page, "the push stream request of the first load", () -> firstLoad.stream()
                                                                                                            .anyMatch(SeenRequest::isPushStream),
                                          TIMEOUT);
        String firstId = this.assertOnePageId(firstLoad);

        List<SeenRequest> afterReload = recordRequests(page);
        page.reload();
        this.waitForFixtureScreen(page);
        openDialog(page);
        BrowserSettleUtils.awaitCondition(page, "the push stream request of the second load", () -> afterReload.stream()
                                                                                                               .anyMatch(SeenRequest::isPushStream),
                                          TIMEOUT);
        String secondId = this.assertOnePageId(afterReload);

        assertNotEquals(firstId, secondId, "a reload is a new page, so it carries another page id");
    }

    /**
     * The mount {@code GET ui}, the event(s) and the push stream request(s) of a recording all name one page id, and it has the view id grammar.
     *
     * @return that id
     */
    private String assertOnePageId(List<SeenRequest> seen)
    {
        List<SeenRequest> uiRequests = seen.stream()
                                           .filter(request -> !request.isPushStream())
                                           .toList();
        assertTrue(uiRequests.stream()
                             .anyMatch(request -> request.is("GET", "/ui")),
                   "the mount GET ui was recorded: " + seen);
        assertTrue(uiRequests.stream()
                             .anyMatch(request -> request.is("POST", "/ui/event")),
                   "an event was recorded: " + seen);
        assertTrue(seen.stream()
                       .anyMatch(SeenRequest::isPushStream),
                   "the push stream was recorded: " + seen);
        assertFalse(uiRequests.stream()
                              .anyMatch(request -> request.viewHeader() == null),
                    "every UI request carries the page id header: " + seen);
        assertFalse(seen.stream()
                        .anyMatch(request -> request.isPushStream() && request.viewParameter() == null),
                    "the push stream names its view: " + seen);

        Set<String> pageIds = seen.stream()
                                  .map(SeenRequest::pageId)
                                  .collect(Collectors.toSet());
        assertEquals(1, pageIds.size(), "every UI request and the push stream of one page load carry the same page id: " + seen);
        String pageId = pageIds.iterator()
                               .next();
        assertTrue(PAGE_ID_GRAMMAR.matcher(pageId)
                                  .matches(),
                   "the page id has the view id grammar: " + pageId);
        return pageId;
    }
}
