package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.omnaest.react4j.JLiteUI;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Brief;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Outcome;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.ColorScheme;

/**
 * Plan-372 K9-O: the twelve objective checks ({@link JLiteRubricChecks}) over the screen classes named in the system property
 * {@value JLiteScreenshotIT#SCREENS_PROPERTY}, so that screens built by different agents can be compared without a human.
 * <p>
 * Each screen runs in every combination of the presets MODERN and TABLER, light and dark, at 1280 x 900 and 400 x 900. Each combination is its own
 * application, started the way {@link JLiteScreenshotIT} starts it with the root kept ({@code ui.cache.duration}, because the checks click and wait) and
 * with the look selected the way the template ITs select it ({@link JLiteLook}); C6 selects an entry and so runs on one more application of its own. The
 * look that was served is checked before anything is measured: a silent fall back to the default look would make every dark and Tabler result a copy of
 * the first.
 * <p>
 * Per screen it writes {@code <code>-checks.json} to {@code docs/<folder>} (the property {@value JLiteScreenshotIT#OUTPUT_DIRECTORY_PROPERTY}, and
 * {@value #DEFAULT_OUTPUT_FOLDER} when it is not given, never the folder of the first trial) and prints one {@code JLITE-CHECKS} line. A FAIL of a check is a
 * measurement and never fails this test; a screen that cannot be served, a look that was not applied, or a script that throws does.
 * <p>
 * Skipped unless the screens are named, like the screenshot test. Run: {@code mvn -o verify "-DexcludedGroups=" "-Dtest=NoSuchTest"
 * "-Dsurefire.failIfNoSpecifiedTests=false" "-Dit.test=JLiteRubricChecksIT" "-Djlite.screens=<fqcns>" "-Djlite.outputDir=k9o/calibration"}.
 */
@Tag("browser")
@EnabledIfSystemProperty(named = JLiteScreenshotIT.SCREENS_PROPERTY, matches = ".+", disabledReason = "J-lite rubric checks are skipped: set the system property "
                                                                                                      + JLiteScreenshotIT.SCREENS_PROPERTY
                                                                                                      + " to a comma separated list of fully qualified screen class names")
public class JLiteRubricChecksIT
{
    static final String        DEFAULT_OUTPUT_FOLDER = "jlite-checks";
    static final List<Integer> WIDTHS                = List.of(JLiteScreenshotIT.DESKTOP_WIDTH, JLiteScreenshotIT.PHONE_WIDTH);

    @TestFactory
    Stream<DynamicTest> everyNamedScreenIsChecked()
    {
        List<String> screens = JLiteScreenshotIT.screenClassNames(System.getProperty(JLiteScreenshotIT.SCREENS_PROPERTY));
        assertTrue(!screens.isEmpty(), JLiteScreenshotIT.SCREENS_PROPERTY + " names no class");
        return screens.stream()
                      .map(screen -> DynamicTest.dynamicTest(screen, () -> this.check(screen)));
    }

    private void check(String screenClassName) throws IOException
    {
        Brief brief = Brief.of(screenClassName);
        JLiteRubricReport report = new JLiteRubricReport(screenClassName, brief);
        try (Playwright playwright = Playwright.create();
                Browser browser = playwright.chromium()
                                            .launch(new BrowserType.LaunchOptions().setHeadless(true)))
        {
            for (JLiteLook look : JLiteLook.values())
            {
                for (int width : WIDTHS)
                {
                    List<Outcome> outcomes = new ArrayList<>(this.checkInitialState(browser, screenClassName, look, width, brief));
                    outcomes.add(this.checkEntryNames(browser, screenClassName, look, width, brief));
                    report.add(JLiteRubricReport.Combination.of(look, width), outcomes);
                }
            }
        }
        Path target = this.outputDirectory()
                          .resolve(report.code() + "-checks.json")
                          .normalize();
        Files.createDirectories(target.getParent());
        Files.writeString(target, report.toJson(), StandardCharsets.UTF_8);
        System.out.println(report.summaryLine() + " -> " + target.toAbsolutePath()
                                                                 .normalize());
    }

    private Path outputDirectory()
    {
        String folder = System.getProperty(JLiteScreenshotIT.OUTPUT_DIRECTORY_PROPERTY);
        return JLiteScreenshotIT.outputDirectory(folder == null || folder.isBlank() ? DEFAULT_OUTPUT_FOLDER : folder);
    }

    private List<Outcome> checkInitialState(Browser browser, String screenClassName, JLiteLook look, int width, Brief brief) throws IOException
    {
        try (JLiteApplication application = JLiteApplication.start(screenClassName, look);
                BrowserContext context = this.newContext(browser, look, width))
        {
            Page page = this.openSettled(context, application, screenClassName, look);
            return JLiteRubricChecks.runInitialState(page, brief, width);
        }
    }

    /**
     * C6 selects an entry, which changes what the screen shows from then on, so it runs on an application of its own and only where there are entries
     */
    private Outcome checkEntryNames(Browser browser, String screenClassName, JLiteLook look, int width, Brief brief)
    {
        if (!brief.hasEntries())
        {
            return JLiteRubricChecks.notApplicable("C6", brief == Brief.UNKNOWN ? JLiteRubricChecks.unknownBriefReason() : "a setup screen has no list of entries");
        }
        try (JLiteApplication application = JLiteApplication.start(screenClassName, look);
                BrowserContext context = this.newContext(browser, look, width))
        {
            Page page = this.openSettled(context, application, screenClassName, look);
            return JLiteRubricChecks.c6EntryNamesLinkToDetail(page);
        }
    }

    private BrowserContext newContext(Browser browser, JLiteLook look, int width)
    {
        return browser.newContext(new Browser.NewContextOptions().setViewportSize(width, JLiteScreenshotIT.HEIGHT)
                                                                 .setDeviceScaleFactor(1)
                                                                 .setColorScheme("dark".equals(look.colorMode()) ? ColorScheme.DARK : ColorScheme.LIGHT));
    }

    @SuppressWarnings("unchecked")
    private Page openSettled(BrowserContext context, JLiteApplication application, String screenClassName, JLiteLook look)
    {
        Page page = context.newPage();
        page.navigate(application.baseUrl() + "/");
        page.waitForSelector(".App");
        JLiteRubricChecks.settle(page);
        page.evaluate("document.fonts.ready.then(() => true)");
        assertEquals(0, page.getByText(JLiteUI.ERROR_TITLE)
                            .count(),
                     "the harness shows its error page instead of " + screenClassName + ": " + page.locator("body")
                                                                                                   .innerText());
        JLiteRubricChecks.install(page);
        Map<String, Object> theme = (Map<String, Object>) page.evaluate("JLiteRubric.theme()");
        assertEquals(look.colorMode(), theme.get("colorMode"), "the colour mode that was served for " + look.label());
        assertTrue(String.valueOf(theme.get("sheets"))
                         .contains("react4j-" + look.preset()),
                   "the theme sheet that was served for " + look.label() + ": " + theme.get("sheets"));
        return page;
    }
}
