package org.omnaest.react4j.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.data.annotations.EnableReactUIInMemoryRepository;
import org.omnaest.react4j.security.WebSecurityConfiguration;
import org.omnaest.react4j.service.ReactUIService;
import org.omnaest.react4j.service.i18n.TranslationProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

/**
 * plan-372 A2, acceptance criterion 4, in real Chromium against the freshly installed react4j-core-ui bundle: with a German request locale and a test
 * {@link TranslationProvider}, the skip link text and the navigation toggle's aria-label of the root frame are German; with an English request locale they are
 * today's English. A stale bundle (one that still hard-codes the English) cannot pass the German test.
 * <p>
 * The provider is a bean of this class's own nested application only, so no other integration test has it.
 * <p>
 * There is deliberately ONE test and no English twin in this class: the index page is cached for five seconds with the locale of the request that produced it embedded
 * (the html lang attribute, which the client reads to pick its {languageTag}/ui path), so a second request of another locale inside that window is served the first
 * one's language. That is how the application texts always behaved, not something the labels added; the English default is pinned by the jest markup pins and by
 * FrameworkLabelsWithoutProviderEndToEndTest.
 */
@Tag("browser")
@SpringBootTest(classes = FrameworkLabelsBrowserIT.TestApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
public class FrameworkLabelsBrowserIT
{
    private static final double       TIMEOUT_MILLIS = 15000;
    private static final String       TOGGLE         = "button.navbar-toggler";
    private static final String       SKIP_LINK      = "a.visually-hidden-focusable";

    @LocalServerPort
    private int                       port;

    @Autowired
    private ReactUIService            reactUIService;

    private Playwright                playwright;
    private Browser                   browser;

    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIInMemoryRepository
    @Import(WebSecurityConfiguration.class)
    public static class TestApplication
    {
        private static final Map<String, String> GERMAN = Map.of("Skip to main content", "Zum Hauptinhalt springen", "Toggle navigation", "Navigation umschalten");

        @Bean
        public TranslationProvider germanFrameworkLabelProvider()
        {
            return new TranslationProvider() {
                @Override
                public Optional<Translator> getTranslator(Locale sourceLocale, Locale targetLocale)
                {
                    if (targetLocale == null || !"de".equals(targetLocale.getLanguage()) || !"en".equals(sourceLocale.getLanguage()))
                    {
                        return Optional.empty();
                    }
                    return Optional.of((key, text) -> Optional.ofNullable(GERMAN.get(text)));
                }

                @Override
                public boolean isSlow()
                {
                    return false;
                }
            };
        }
    }

    @BeforeEach
    public void openBrowserAndRegisterPage()
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newNavigationBar()
                                                                                                   .addEntry(entry -> entry.withText("Home")))
                                                                .addNewComponent(factory -> factory.newParagraph()
                                                                                                   .addNonTranslatedText("frame labels")));
        this.playwright = Playwright.create();
        this.browser = this.playwright.chromium()
                                      .launch(new BrowserType.LaunchOptions().setHeadless(true));
    }

    @AfterEach
    public void closeBrowser()
    {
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
    public void aGermanRequestShowsTheSkipLinkAndTheToggleLabelInGerman()
    {
        BrowserContext context = this.browser.newContext(new Browser.NewContextOptions().setLocale("de-DE"));
        Page page = context.newPage();
        page.navigate("http://localhost:" + this.port + "/");
        page.waitForSelector(TOGGLE, new Page.WaitForSelectorOptions().setTimeout(TIMEOUT_MILLIS));

        assertEquals("Navigation umschalten", page.locator(TOGGLE)
                                                  .getAttribute("aria-label"));
        assertEquals("Zum Hauptinhalt springen", page.locator(SKIP_LINK)
                                                     .textContent());
    }
}