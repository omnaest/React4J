package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.Consumer;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.JLiteUI;
import org.omnaest.react4j.jlite.sample.SampleScreen;
import org.omnaest.react4j.test.BrowserSettleUtils;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;

/**
 * Plan-372 J-lite harness, acceptance criterion 1 in a real browser: under the {@value JLiteUI#PROFILE} profile the application serves the one screen class
 * named by {@value JLiteUI#SCREEN_PROPERTY}, and where that cannot be done the page says what is wrong, in the page, and shows nothing else (in particular
 * not the showcase, which is what the application serves without a selecting profile).
 */
@Tag("browser")
public class JLiteProviderIT
{
    private static final String SHOWCASE_MARKER_BUTTON = "Open modal";

    @Test
    public void testTheNamedScreenClassIsServedAndNothingElse()
    {
        this.openPage(SampleScreen.class.getName(), page ->
        {
            assertEquals(1, page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(SampleScreen.TITLE))
                                .count(),
                         "the title of the named screen is not on the page: " + page.locator("body")
                                                                                    .innerText());
            assertEquals(0, page.getByText(JLiteUI.ERROR_TITLE)
                                .count());
            assertNoShowcase(page);
        });
    }

    @Test
    public void testAMissingPropertyIsAVisibleMessageNamingTheProperty()
    {
        this.openPage(null, page ->
        {
            this.assertErrorPageSays(page, JLiteUI.MISSING_PROPERTY);
            assertNoShowcase(page);
        });
    }

    @Test
    public void testAnUnknownClassIsAVisibleMessageNamingTheClass()
    {
        String name = "org.omnaest.react4j.jlite.nobody.NoSuchScreen";
        this.openPage(name, page ->
        {
            this.assertErrorPageSays(page, JLiteUI.CLASS_NOT_FOUND + name);
            assertNoShowcase(page);
        });
    }

    @Test
    public void testAClassOfTheWrongTypeIsAVisibleMessageNamingTheClass()
    {
        String name = String.class.getName();
        this.openPage(name, page ->
        {
            this.assertErrorPageSays(page, JLiteUI.WRONG_TYPE + name);
            assertNoShowcase(page);
        });
    }

    /**
     * Plan-372 K9-H: the document title is the same neutral, non-empty one on a served screen and on the harness error page (it does not depend on the screen,
     * and it reveals nothing about it), as the browser reports it.
     */
    @Test
    public void testAServedScreenAndTheErrorPageBothHaveTheNeutralNonEmptyDocumentTitle()
    {
        this.openPage(SampleScreen.class.getName(), page -> assertEquals(JLiteUI.DOCUMENT_TITLE, page.title(), "title of a served screen"));
        this.openPage("org.omnaest.react4j.jlite.nobody.NoSuchScreen", page -> assertEquals(JLiteUI.DOCUMENT_TITLE, page.title(), "title of the error page"));
        assertFalse(JLiteUI.DOCUMENT_TITLE.isBlank(), "the neutral title must not be empty");
    }

    /**
     * Plan-372 K9-H: the title belongs to the {@value JLiteUI#PROFILE} profile alone. The default profile and {@code templates} serve the document title they
     * served before (none), because the home page configuration is made only by the provider that exists under {@value JLiteUI#PROFILE}.
     */
    @Test
    public void testTheDefaultProfileAndTheTemplatesProfileStillServeNoDocumentTitle()
    {
        for (String profile : new String[] {null, "templates"})
        {
            try (JLiteApplication application = JLiteApplication.startUnderProfile(profile);
                    Playwright playwright = Playwright.create();
                    Browser browser = playwright.chromium()
                                                .launch(new BrowserType.LaunchOptions().setHeadless(true)))
            {
                Page page = browser.newPage();
                page.navigate(application.baseUrl() + "/");
                page.waitForSelector(".App");
                BrowserSettleUtils.waitForIdle(page);
                assertEquals("", page.title(), "document title under profile " + profile);
            }
        }
    }

    /**
     * Plan-372 K9-H: the axe measurement of the screenshot test, on the served screen: it ran (rules passed), it finds no {@code document-title} violation on
     * the served screen, and it can fail, because the same call on a document without a title reports exactly that serious violation, and a document with an
     * image without a text alternative reports a critical one.
     */
    @Test
    public void testAxeRunsOnTheServedScreenFindsNoMissingTitleAndReportsOneOnADocumentWithoutTitle()
    {
        this.openPage(SampleScreen.class.getName(), page ->
        {
            JLiteAxe.Report served = axe(page);
            assertTrue(served.rulesPassed() > 0, "axe did not run any rule: " + served);
            assertFalse(served.has("document-title"), "the served screen has a document-title violation: " + served);

            page.setContent("<html lang='en'><body><main><h1>x</h1><img src='data:image/gif;base64,R0lGODlhAQABAAAAACw='></main></body></html>");
            JLiteAxe.Report untitled = axe(page);
            assertTrue(untitled.has("document-title"), "axe must report a document without a title: " + untitled);
            assertTrue(untitled.violations()
                               .stream()
                               .anyMatch(violation -> "image-alt".equals(violation.id()) && "critical".equals(violation.impact()) && violation.nodes() == 1),
                       "axe must report the image without alternative text as critical, with its node: " + untitled);
        });
    }

    private static JLiteAxe.Report axe(Page page)
    {
        try
        {
            return JLiteAxe.run(page);
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
    }

    private void assertErrorPageSays(Page page, String expectedText)
    {
        assertEquals(1, page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(JLiteUI.ERROR_TITLE))
                            .count(),
                     "the error title is not on the page: " + page.locator("body")
                                                                  .innerText());
        String body = page.locator("body")
                          .innerText();
        assertTrue(body.contains(expectedText), "the page does not say '" + expectedText + "' but: " + body);
    }

    private static void assertNoShowcase(Page page)
    {
        assertEquals(0, page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SHOWCASE_MARKER_BUTTON)
                                                                                   .setExact(true))
                            .count(),
                     "the showcase is on the page");
    }

    private void openPage(String screenClassName, Consumer<Page> checks)
    {
        try (JLiteApplication application = JLiteApplication.start(screenClassName);
                Playwright playwright = Playwright.create();
                Browser browser = playwright.chromium()
                                            .launch(new BrowserType.LaunchOptions().setHeadless(true)))
        {
            Page page = browser.newPage();
            page.navigate(application.baseUrl() + "/");
            page.waitForSelector(".App");
            BrowserSettleUtils.waitForIdle(page);
            page.getByRole(AriaRole.HEADING)
                .first()
                .waitFor();
            checks.accept(page);
        }
    }
}
