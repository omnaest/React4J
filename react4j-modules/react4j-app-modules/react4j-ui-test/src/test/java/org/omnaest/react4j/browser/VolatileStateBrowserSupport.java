package org.omnaest.react4j.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.omnaest.react4j.domain.provider.VolatileUIState;
import org.omnaest.react4j.service.ReactUIService;
import org.omnaest.react4j.test.BrowserSettleUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Request;

/**
 * Shared base of the plan-409 browser ITs: one Playwright browser and one browser context (so every page of a test has the same cookies, hence the
 * same principal) per test, the {@link VolatileStateFixtureScreen} registered as the default root, and the helpers that look at what the browser shows
 * and at the UI requests it sent. The subclasses own the Spring application (the push settings differ).
 */
abstract class VolatileStateBrowserSupport
{
    protected static final Duration TIMEOUT          = Duration.ofSeconds(15);
    protected static final String   VIEW_HEADER      = "X-React4J-View";
    protected static final String   PUSH_STREAM_PATH = "/ui/push";
    private static final Pattern    MAIN_BUNDLE      = Pattern.compile("static/js/main\\.[0-9a-f]+\\.js");
    private static final Pattern    VIEW_QUERY       = Pattern.compile("(?:^|&)view=([^&]*)");

    @LocalServerPort
    private int                     port;

    @Autowired
    protected ReactUIService        reactUIService;

    @Autowired
    protected VolatileUIState       volatileUIState;

    private Playwright              playwright;
    private Browser                 browser;
    protected BrowserContext        context;

    /** One UI-related request as the browser sent it: the page id header of a UI request, the {@code view} parameter of a push stream request. */
    protected record SeenRequest(String method, String path, String viewHeader, String viewParameter) {
        boolean isPushStream()
        {
            return this.path.endsWith(PUSH_STREAM_PATH);
        }

        boolean is(String method, String pathSuffix)
        {
            return this.method.equals(method) && this.path.endsWith(pathSuffix);
        }

        /** The page id this request names, wherever it carries it. */
        String pageId()
        {
            return this.isPushStream() ? this.viewParameter : this.viewHeader;
        }
    }

    @BeforeEach
    public void openBrowserAndRegisterTheFixtureScreen()
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(new VolatileStateFixtureScreen(this.volatileUIState)));
        this.playwright = Playwright.create();
        this.browser = this.playwright.chromium()
                                      .launch(new BrowserType.LaunchOptions().setHeadless(true));
        this.context = this.browser.newContext();
    }

    @AfterEach
    public void closeBrowser()
    {
        if (this.context != null)
        {
            this.context.close();
        }
        if (this.browser != null)
        {
            this.browser.close();
        }
        if (this.playwright != null)
        {
            this.playwright.close();
        }
    }

    // ---- requests --------------------------------------------------------------------------------------------------------------

    /** Records every UI request of the page (mount, event, re-fetch, data query) and every push stream request, in the order they were made. */
    protected static List<SeenRequest> recordRequests(Page page)
    {
        List<SeenRequest> seen = new CopyOnWriteArrayList<>();
        page.onRequest(request -> record(request, seen));
        return seen;
    }

    private static void record(Request request, List<SeenRequest> seen)
    {
        URI uri = URI.create(request.url());
        String path = uri.getPath();
        if (path.endsWith("/ui") || path.endsWith("/ui/event") || path.endsWith("/ui/data/query") || path.endsWith(PUSH_STREAM_PATH))
        {
            String query = uri.getRawQuery() != null ? uri.getRawQuery() : "";
            Matcher view = VIEW_QUERY.matcher(query);
            seen.add(new SeenRequest(request.method(), path, request.headerValue(VIEW_HEADER), view.find() ? view.group(1) : null));
        }
    }

    // ---- what the browser shows --------------------------------------------------------------------------------------------------

    /** Navigates to the application root and waits until the fixture screen is there and the page settled. */
    protected void openPage(Page page)
    {
        page.navigate(this.baseUrl() + "/");
        this.waitForFixtureScreen(page);
    }

    protected void waitForFixtureScreen(Page page)
    {
        button(page, VolatileStateFixtureScreen.OPEN_BUTTON).waitFor();
        BrowserSettleUtils.waitForIdle(page);
    }

    protected static Locator button(Page page, String name)
    {
        return page.locator("button", new Page.LocatorOptions().setHasText(name));
    }

    protected static void awaitText(Page page, String text)
    {
        BrowserSettleUtils.awaitCondition(page, "the text '" + text + "'", () -> page.getByText(text, new Page.GetByTextOptions().setExact(true))
                                                                                     .count() > 0,
                                          TIMEOUT);
    }

    /** Presses "Open dialog" and waits until the dialog is the one settled shown modal. */
    protected static void openDialog(Page page)
    {
        button(page, VolatileStateFixtureScreen.OPEN_BUTTON).click();
        assertDialogShown(page);
    }

    protected static void assertDialogShown(Page page)
    {
        BrowserSettleUtils.waitForSettledModalContainingText(page, VolatileStateFixtureScreen.DIALOG_TITLE);
    }

    protected static void assertNoDialog(Page page)
    {
        BrowserSettleUtils.waitForNoModalShown(page);
        assertEquals(0, page.getByText(VolatileStateFixtureScreen.DIALOG_TITLE)
                            .count(),
                     "no dialog may be in the page");
    }

    /** Presses the round trip button of the open dialog (it does not close the dialog) and waits until the page shows the new count. */
    protected static void roundTripInsideTheDialog(Page page, int expectedCount)
    {
        button(page, VolatileStateFixtureScreen.ROUND_TRIP_BUTTON).click();
        awaitText(page, VolatileStateFixtureScreen.roundTripsText(expectedCount));
        BrowserSettleUtils.waitForIdle(page);
    }

    /** Presses "Ping" (a round trip with no dialog involved) and waits until the page shows the new count. */
    protected static void pingOutsideTheDialog(Page page, int expectedCount)
    {
        button(page, VolatileStateFixtureScreen.PING_BUTTON).click();
        awaitText(page, VolatileStateFixtureScreen.roundTripsText(expectedCount));
        BrowserSettleUtils.waitForIdle(page);
    }

    // ---- the served bundle -------------------------------------------------------------------------------------------------------

    /** The name of the bundle the served index page references, asserted to be the one of the react4j-core-ui jar on the test classpath. */
    protected String servedBundleName() throws Exception
    {
        String servedBundleName = firstMainBundle(this.httpGet("/"));
        assertEquals(firstMainBundle(classpathResource("public/index.html")), servedBundleName,
                     "the served index.html must be the one of the react4j-core-ui jar on the classpath");
        return servedBundleName;
    }

    protected String servedBundle(String bundleName) throws Exception
    {
        return this.httpGet("/" + bundleName);
    }

    protected String baseUrl()
    {
        return "http://localhost:" + this.port;
    }

    private String httpGet(String path) throws IOException, InterruptedException
    {
        HttpClient client = HttpClient.newBuilder()
                                      .version(HttpClient.Version.HTTP_1_1)
                                      .build();
        var response = client.send(HttpRequest.newBuilder(URI.create(this.baseUrl() + path))
                                              .timeout(TIMEOUT)
                                              .GET()
                                              .build(),
                                   BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), path);
        return response.body();
    }

    private static String classpathResource(String name) throws IOException
    {
        try (InputStream inputStream = VolatileStateBrowserSupport.class.getClassLoader()
                                                                        .getResourceAsStream(name))
        {
            assertNotNull(inputStream, "resource missing on the test classpath: " + name);
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String firstMainBundle(String html)
    {
        Matcher matcher = MAIN_BUNDLE.matcher(html);
        assertTrue(matcher.find(), "no main bundle referenced in: " + html);
        return matcher.group();
    }
}
