package org.omnaest.react4j.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.EnableReactUIServerPush;
import org.omnaest.react4j.data.annotations.EnableReactUIInMemoryRepository;
import org.omnaest.react4j.push.ServerPush;
import org.omnaest.react4j.security.WebSecurityConfiguration;
import org.omnaest.react4j.service.ReactUIService;
import org.omnaest.react4j.test.BrowserSettleUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Response;

/**
 * plan-363 S3, server push in a real browser against the freshly installed react4j-core-ui bundle (testing Principle 12: the first test proves the
 * served bundle carries the push client). Covers AE1 in the section-6 shape (chunks pushed on the event's own request thread while the request is
 * still open), AE3 (a pushed rerender), AE4 (two tabs of one browser context are two views) and AE0(c) (a page without a push node opens no
 * stream although the app has push enabled).
 * <p>
 * AE1's handler streams under the test's control instead of with pauses: it pushes the first chunk, then waits on a gate the test opens only after
 * it has seen that chunk in the DOM, so "an intermediate text before the final one, before the event response" is observed deterministically, never
 * raced against a sleep.
 * <p>
 * Its own nested application (the procedure "build isolated react4j framework mechanism repro fixture react4j ui test"); each test registers its
 * own page as the default root.
 */
@Tag("browser")
@SpringBootTest(classes = ServerPushBrowserIT.TestApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
public class ServerPushBrowserIT
{
    private static final Duration TIMEOUT                = Duration.ofSeconds(15);
    /**
     * Longer than any wait of the test, so a handler parked on the gate can never outwait the test and turn the gated stream back into a race; the
     * test opens the gate in its teardown at the latest.
     */
    private static final Duration GATE_TIMEOUT           = Duration.ofSeconds(60);
    private static final String   STREAMING_TEXT         = "span[style*='pre-wrap']";
    private static final String   INITIAL_TEXT           = "waiting";
    private static final Pattern  MAIN_BUNDLE            = Pattern.compile("static/js/main\\.[0-9a-f]+\\.js");
    private static final String   PUSH_STREAM_URL_MARKER = "/ui/push";

    @LocalServerPort
    private int                   port;

    @Autowired
    private ReactUIService        reactUIService;

    @Autowired
    private ServerPush            serverPush;

    private final CountDownLatch  firstChunkSeen         = new CountDownLatch(1);
    private Playwright            playwright;
    private Browser               browser;
    private BrowserContext        context;

    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIInMemoryRepository
    @EnableReactUIServerPush
    @Import(WebSecurityConfiguration.class)
    public static class TestApplication
    {
    }

    @BeforeEach
    public void openBrowser()
    {
        this.playwright = Playwright.create();
        this.browser = this.playwright.chromium()
                                      .launch(new BrowserType.LaunchOptions().setHeadless(true));
        this.context = this.browser.newContext();
    }

    @AfterEach
    public void closeBrowser()
    {
        // never leave a handler thread parked on the gate
        this.firstChunkSeen.countDown();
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

    @Test
    public void theServedBundleIsTheInstalledOneCarryingThePushClient() throws Exception
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newText()
                                                                                                   .addNonTranslatedText("bundle check")));
        String servedIndex = this.httpGet("/");
        String servedBundleName = firstMainBundle(servedIndex);
        String installedIndex = classpathResource("public/index.html");
        assertEquals(firstMainBundle(installedIndex), servedBundleName, "the served index.html must be the one of the react4j-core-ui jar on the classpath");

        String bundle = this.httpGet("/" + servedBundleName);
        assertTrue(bundle.contains("X-React4J-View"), "the served bundle " + servedBundleName + " must carry the push client's view header");
        assertTrue(bundle.contains("/push?view="), "the served bundle " + servedBundleName + " must carry the push stream URL");
        assertTrue(bundle.contains("latestRefetch"), "the served bundle " + servedBundleName + " must carry the S2b latest-re-fetch-wins counter");
        System.out.println("plan-363 S3: served bundle " + servedBundleName);
    }

    @Test
    public void appendTextChunksPushedOnTheRequestThreadShowAnIntermediateTextBeforeTheFinalOne()
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(childFactory -> childFactory.newStreamingText()
                                                                                                                                                .withName("reply")
                                                                                                                                                .withText(INITIAL_TEXT))
                                                                                                   .addNewComponent(childFactory -> childFactory.newButton()
                                                                                                                                                .withName("Stream")
                                                                                                                                                .onClick(this::streamTwoChunksUnderTheTestsControl))));
        Page page = this.context.newPage();
        List<Request> pushStreamRequests = recordPushStreamRequests(page);
        AtomicBoolean eventAnswered = new AtomicBoolean(false);
        page.onResponse(response ->
        {
            if (response.url()
                        .endsWith("/ui/event"))
            {
                eventAnswered.set(true);
            }
        });
        this.openPushPage(page);
        Locator reply = page.locator(STREAMING_TEXT);
        assertEquals(INITIAL_TEXT, reply.textContent());

        page.locator("button", new Page.LocatorOptions().setHasText("Stream"))
            .click();

        BrowserSettleUtils.awaitCondition(page, "the first chunk 'al' alone", () -> "al".equals(reply.textContent()), TIMEOUT);
        assertFalse(eventAnswered.get(), "the intermediate text must show while the event request is still open");
        this.firstChunkSeen.countDown();

        BrowserSettleUtils.awaitCondition(page, "the final text 'alpha'", () -> "alpha".equals(reply.textContent()), TIMEOUT);
        BrowserSettleUtils.awaitCondition(page, "the event response", eventAnswered::get, TIMEOUT);
        BrowserSettleUtils.waitForIdle(page);
        assertEquals("alpha", reply.textContent());
        // positive control for the absence check of the push-free page below: this instrument does see the push stream
        assertEquals(1, pushStreamRequests.size());
    }

    private void streamTwoChunksUnderTheTestsControl()
    {
        this.serverPush.currentView()
                       .ifPresent(view ->
                       {
                           view.appendText("reply", "al");
                           try
                           {
                               this.firstChunkSeen.await(GATE_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
                           }
                           catch (InterruptedException e)
                           {
                               Thread.currentThread()
                                     .interrupt();
                           }
                           view.appendText("reply", "pha");
                       });
    }

    @Test
    public void aPushedRerenderRefreshesTheNamedContainerWithServerStateChangedAfterLoad()
    {
        AtomicInteger counter = new AtomicInteger(0);
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(childFactory -> childFactory.newPushRerenderingContainer()
                                                                                                                                                .withName("counter")
                                                                                                                                                .withRefreshedContent(() -> childFactory.newText()
                                                                                                                                                                                        .addNonTranslatedText("count "
                                                                                                                                                                                                              + counter.get())))
                                                                                                   .addNewComponent(childFactory -> childFactory.newButton()
                                                                                                                                                .withName("Increment")
                                                                                                                                                .onClick(() -> this.incrementAndRerender(counter)))));
        Page page = this.context.newPage();
        this.openPushPage(page);
        BrowserSettleUtils.awaitCondition(page, "the initial server value", () -> page.getByText("count 0")
                                                                                      .count() > 0,
                                          TIMEOUT);

        page.locator("button", new Page.LocatorOptions().setHasText("Increment"))
            .click();

        BrowserSettleUtils.awaitCondition(page, "the value changed after load", () -> page.getByText("count 1")
                                                                                          .count() > 0,
                                          TIMEOUT);
        assertEquals(0, page.getByText("count 0")
                            .count());
    }

    private void incrementAndRerender(AtomicInteger counter)
    {
        counter.incrementAndGet();
        this.serverPush.currentView()
                       .ifPresent(view -> view.rerender("counter"));
    }

    @Test
    public void aPushResolvedFromOneTabNeverAppearsInAnotherTabOfTheSameBrowser()
    {
        AtomicInteger clicks = new AtomicInteger(0);
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(childFactory -> childFactory.newStreamingText()
                                                                                                                                                .withName("reply")
                                                                                                                                                .withText(INITIAL_TEXT))
                                                                                                   .addNewComponent(childFactory -> childFactory.newButton()
                                                                                                                                                .withName("Mark")
                                                                                                                                                .onClick(() -> this.appendMark(clicks)))));
        Page tabA = this.context.newPage();
        Page tabB = this.context.newPage();
        this.openPushPage(tabA);
        this.openPushPage(tabB);
        Locator replyA = tabA.locator(STREAMING_TEXT);
        Locator replyB = tabB.locator(STREAMING_TEXT);

        tabA.locator("button", new Page.LocatorOptions().setHasText("Mark"))
            .click();
        BrowserSettleUtils.awaitCondition(tabA, "tab A's own push", () -> "[mark 1]".equals(replyA.textContent()), TIMEOUT);
        BrowserSettleUtils.waitForIdle(tabA);
        assertEquals(INITIAL_TEXT, replyB.textContent(), "tab B must not show the push resolved from tab A's event");

        // appendText accumulates: had tab A's push reached tab B late, tab B's own push would follow it
        tabB.locator("button", new Page.LocatorOptions().setHasText("Mark"))
            .click();
        BrowserSettleUtils.awaitCondition(tabB, "tab B's own push", () -> !INITIAL_TEXT.equals(replyB.textContent()), TIMEOUT);
        BrowserSettleUtils.waitForIdle(tabB);
        assertEquals("[mark 2]", replyB.textContent());
        assertEquals("[mark 1]", replyA.textContent(), "tab A must not show the push resolved from tab B's event");
    }

    private void appendMark(AtomicInteger clicks)
    {
        this.serverPush.currentView()
                       .ifPresent(view -> view.appendText("reply", "[mark " + clicks.incrementAndGet() + "]"));
    }

    /**
     * plan-409 supersedes plan-363's "a page without a push node sends no header": the header is now the page id of every UI request, whether or not a
     * push node mounts. Such a page still opens no stream, and its mount {@code GET ui} and its event carry one and the same id.
     */
    @Test
    public void aPageWithoutAPushNodeOpensNoStreamAndSendsItsPageIdOnEveryUIRequest()
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(childFactory -> childFactory.newText()
                                                                                                                                                .addNonTranslatedText("no push here"))
                                                                                                   .addNewComponent(childFactory -> childFactory.newButton()
                                                                                                                                                .withName("Plain")
                                                                                                                                                .onClick(() ->
                                                                                                                                                {
                                                                                                                                                }))));
        Page page = this.context.newPage();
        List<Request> pushStreamRequests = recordPushStreamRequests(page);
        List<Request> uiRequests = new CopyOnWriteArrayList<>();
        List<Request> eventRequests = new CopyOnWriteArrayList<>();
        page.onRequest(request ->
        {
            if (request.url()
                       .endsWith("/ui"))
            {
                uiRequests.add(request);
            }
            if (request.url()
                       .endsWith("/ui/event"))
            {
                uiRequests.add(request);
                eventRequests.add(request);
            }
        });
        page.navigate(this.baseUrl() + "/");
        BrowserSettleUtils.awaitCondition(page, "the push-free page", () -> page.getByText("no push here")
                                                                                .count() > 0,
                                          TIMEOUT);
        BrowserSettleUtils.waitForIdle(page);

        page.locator("button", new Page.LocatorOptions().setHasText("Plain"))
            .click();
        BrowserSettleUtils.awaitCondition(page, "the event request", () -> !eventRequests.isEmpty(), TIMEOUT);
        BrowserSettleUtils.waitForIdle(page);

        assertEquals(List.of(), pushStreamRequests, "a page without a push node must never request the push stream");
        assertEquals(1, eventRequests.size());
        List<String> viewHeaders = uiRequests.stream()
                                             .map(request -> request.headerValue("x-react4j-view"))
                                             .toList();
        assertTrue(uiRequests.size() >= 2, "the mount GET ui and the event were recorded: " + viewHeaders);
        assertFalse(viewHeaders.contains(null), "every UI request of a page without a push node carries the page id, the mount GET ui included: " + viewHeaders);
        assertEquals(1, viewHeaders.stream()
                                   .distinct()
                                   .count(),
                     "every UI request of one page load carries the same page id: " + viewHeaders);
        assertTrue(Pattern.matches("[A-Za-z0-9_-]{1,128}", viewHeaders.get(0)), "the page id has the view id grammar: " + viewHeaders.get(0));
    }

    /**
     * Navigates to the page and waits until its push stream answered (its headers arrive with the opening frame, written after the view was
     * registered), so an event sent afterwards resolves the view.
     */
    private void openPushPage(Page page)
    {
        Response stream = page.waitForResponse(response -> response.url()
                                                                   .contains(PUSH_STREAM_URL_MARKER),
                                               () -> page.navigate(this.baseUrl() + "/"));
        assertEquals(200, stream.status());
        BrowserSettleUtils.waitForIdle(page);
    }

    private static List<Request> recordPushStreamRequests(Page page)
    {
        List<Request> pushStreamRequests = new CopyOnWriteArrayList<>();
        page.onRequest(request ->
        {
            if (request.url()
                       .contains(PUSH_STREAM_URL_MARKER))
            {
                pushStreamRequests.add(request);
            }
        });
        return pushStreamRequests;
    }

    private String baseUrl()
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
        try (InputStream inputStream = ServerPushBrowserIT.class.getClassLoader()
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
