package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.omnaest.react4j.JLiteUI;
import org.omnaest.react4j.test.BrowserSettleUtils;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.ColorScheme;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 J-lite harness: the neutral photograph of screen classes. For every fully qualified class name in the system property
 * {@value #SCREENS_PROPERTY} (comma separated) it starts the application under the {@value JLiteUI#PROFILE} profile serving that class, waits until the
 * page has settled, and writes two screenshots of the viewport, light colour mode, device scale 1:
 * <ul>
 * <li>{@code <last package segment>-desktop.png}, 1280 x 900 and</li>
 * <li>{@code <last package segment>-phone.png}, 400 x 900,</li>
 * </ul>
 * to {@code docs/<folder>} of the React4J repository (relative to the module directory, the working directory of the failsafe fork), where the folder is the
 * value of {@value #OUTPUT_DIRECTORY_PROPERTY} and {@value #DEFAULT_OUTPUT_FOLDER} when it is not given, so the baseline of the first trial is not overwritten
 * by a later one that names its own folder. Every screen gets the same treatment: the test adds no style, hides nothing and touches nothing on the page.
 * <p>
 * Plan-372 K9-H: after each photograph, on the same settled page, it runs axe-core ({@link JLiteAxe}) and writes every violation of every impact (id, impact,
 * number of nodes, target of the first node) to {@code <name>-desktop-axe.json} and {@code <name>-phone-axe.json} beside the screenshots, and prints one
 * {@code JLITE-AXE} summary line per capture. Violations are measurements and never fail the test; an axe that could not run, or returned no result object,
 * does.
 * <p>
 * Without the property the test is skipped, so the normal suite is unaffected. Run it with, for example,
 * {@code mvn -o verify "-DexcludedGroups=" "-Dit.test=JLiteScreenshotIT" "-Djlite.screens=org.omnaest.react4j.jlite.abc.SetupScreen,org.omnaest.react4j.jlite.xyz.ListScreen"}.
 * The classes are loaded by name, so they may live in {@code src/test/java} as well as in {@code src/main/java}.
 * <p>
 * A screen the provider could not serve is a failure, never a photograph: the page of the harness error is detected and reported. Whether the image shows the
 * whole screen is not decided here (the application scrolls inside the page); each capture prints the vertical overflow it hides, in pixels, to the
 * test output.
 */
@Tag("browser")
@EnabledIfSystemProperty(named = JLiteScreenshotIT.SCREENS_PROPERTY, matches = ".+", disabledReason = "J-lite screenshots are skipped: set the system property "
                                                                                                      + JLiteScreenshotIT.SCREENS_PROPERTY
                                                                                                      + " to a comma separated list of fully qualified screen class names, e.g. -D"
                                                                                                      + JLiteScreenshotIT.SCREENS_PROPERTY
                                                                                                      + "=org.omnaest.react4j.jlite.abc.SetupScreen")
public class JLiteScreenshotIT
{
    static final String         SCREENS_PROPERTY          = "jlite.screens";
    static final String         OUTPUT_DIRECTORY_PROPERTY = "jlite.outputDir";
    static final String         DEFAULT_OUTPUT_FOLDER     = "jlite";

    static final int            HEIGHT                    = 900;
    static final int            DESKTOP_WIDTH             = 1280;
    static final int            PHONE_WIDTH               = 400;

    /**
     * The docs folder of the React4J repository, relative to the module directory: react4j-ui-test -> react4j-app-modules -> react4j-modules -> React4J
     */
    private static final Path   DOCS_DIRECTORY            = Paths.get("..", "..", "..", "docs");

    /**
     * The largest vertical overflow of the document or of any scrolling container, and the horizontal overflow of the document, in pixels
     */
    private static final String OVERFLOW_JS               = "(() => { let vertical = Math.max(0, document.documentElement.scrollHeight - window.innerHeight);"
                                                            + " for (const e of document.querySelectorAll('*')) { const s = getComputedStyle(e);"
                                                            + " if ((s.overflowY === 'auto' || s.overflowY === 'scroll') && e.scrollHeight - e.clientHeight > 1)"
                                                            + " { vertical = Math.max(vertical, e.scrollHeight - e.clientHeight); } }"
                                                            + " return [vertical, Math.max(0, document.documentElement.scrollWidth - window.innerWidth)]; })()";

    @TestFactory
    Stream<DynamicTest> everyNamedScreenIsPhotographedOnDesktopAndPhone()
    {
        List<String> screens = screenClassNames(System.getProperty(SCREENS_PROPERTY));
        assertTrue(!screens.isEmpty(), SCREENS_PROPERTY + " names no class");
        return screens.stream()
                      .map(screen -> DynamicTest.dynamicTest(screen, () -> this.photograph(screen)));
    }

    /**
     * The trimmed, non-empty entries of a comma separated list
     */
    static List<String> screenClassNames(String commaSeparated)
    {
        if (commaSeparated == null)
        {
            return List.of();
        }
        return Arrays.stream(commaSeparated.split(","))
                     .map(String::trim)
                     .filter(name -> !name.isEmpty())
                     .toList();
    }

    /**
     * The name the screenshots carry: the last segment of the package of the class
     *
     * @throws IllegalArgumentException
     *             if the class has no package
     */
    static String screenshotBaseName(String fullyQualifiedClassName)
    {
        String[] segments = fullyQualifiedClassName.split("\\.");
        if (segments.length < 2)
        {
            throw new IllegalArgumentException("the screen class '" + fullyQualifiedClassName + "' has no package, so there is no name for its screenshots");
        }
        return segments[segments.length - 2];
    }

    /**
     * The directory the captures are written to: {@code docs/<folder>} of the React4J repository, relative to the module directory. A blank or missing folder
     * name is the default, {@value #DEFAULT_OUTPUT_FOLDER}, so the baseline of the first trial is not touched by a run that names no other folder.
     *
     * @param folder
     *            the value of {@value #OUTPUT_DIRECTORY_PROPERTY}: one plain folder name (letters, digits, dot, dash, underscore, starting with a letter or
     *            digit), never a path
     * @throws IllegalArgumentException
     *             if the folder name is not such a name, so that a run cannot write outside {@code docs}
     */
    static Path outputDirectory(String folder)
    {
        String name = folder == null || folder.isBlank() ? DEFAULT_OUTPUT_FOLDER : folder.trim();
        if (!name.matches("[A-Za-z0-9][A-Za-z0-9._-]*"))
        {
            throw new IllegalArgumentException(OUTPUT_DIRECTORY_PROPERTY + " must be one folder name below docs (letters, digits, '.', '-', '_'), not '" + folder + "'");
        }
        return DOCS_DIRECTORY.resolve(name);
    }

    private void photograph(String screenClassName) throws IOException
    {
        String baseName = screenshotBaseName(screenClassName);
        Path outputDirectory = outputDirectory(System.getProperty(OUTPUT_DIRECTORY_PROPERTY));
        try (JLiteApplication application = JLiteApplication.start(screenClassName);
                Playwright playwright = Playwright.create();
                Browser browser = playwright.chromium()
                                            .launch(new BrowserType.LaunchOptions().setHeadless(true)))
        {
            this.capture(browser, application.baseUrl(), screenClassName, DESKTOP_WIDTH, outputDirectory, baseName + "-desktop");
            this.capture(browser, application.baseUrl(), screenClassName, PHONE_WIDTH, outputDirectory, baseName + "-phone");
        }
    }

    /**
     * Photographs the viewport to {@code <stem>.png} and then, on the same settled page, measures it with axe-core into {@code <stem>-axe.json}. The axe run
     * comes second so that nothing it does can reach the photograph.
     */
    private void capture(Browser browser, String baseUrl, String screenClassName, int width, Path outputDirectory, String stem) throws IOException
    {
        String fileName = stem + ".png";
        try (BrowserContext context = browser.newContext(new Browser.NewContextOptions().setViewportSize(width, HEIGHT)
                                                                                        .setDeviceScaleFactor(1)
                                                                                        .setColorScheme(ColorScheme.LIGHT)))
        {
            Page page = context.newPage();
            page.navigate(baseUrl + "/");
            page.waitForSelector(".App");
            BrowserSettleUtils.waitForIdle(page);
            page.evaluate("document.fonts.ready.then(() => true)");
            BrowserSettleUtils.waitForNoRunningAnimations(page);

            assertEquals(0, page.getByText(JLiteUI.ERROR_TITLE)
                                .count(),
                         "the harness shows its error page instead of " + screenClassName + ": " + page.locator("body")
                                                                                                       .innerText());
            assertEquals("light", page.evaluate("document.documentElement.getAttribute('data-bs-theme')"), "the page is not in light colour mode");

            byte[] png = page.screenshot(new Page.ScreenshotOptions().setFullPage(false)
                                                                     .setAnimations(ScreenshotAnimations.DISABLED)
                                                                     .setCaret(ScreenshotCaret.HIDE));
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            assertEquals(width, image.getWidth(), fileName + " width");
            assertEquals(HEIGHT, image.getHeight(), fileName + " height");

            Path target = outputDirectory.resolve(fileName)
                                         .normalize();
            Files.createDirectories(target.getParent());
            Files.write(target, png);
            System.out.println("JLITE " + screenClassName + " -> " + target.toAbsolutePath()
                                                                           .normalize()
                               + " (" + width + "x" + HEIGHT + ", hidden overflow [vertical, horizontal] px: " + page.evaluate(OVERFLOW_JS) + ")");

            JLiteAxe.Report axe = JLiteAxe.run(page);
            Path axeTarget = outputDirectory.resolve(stem + "-axe.json")
                                            .normalize();
            Files.writeString(axeTarget, axe.toJson(screenClassName, width, HEIGHT), StandardCharsets.UTF_8);
            System.out.println(axe.summaryLine(screenClassName, width, HEIGHT) + " -> " + axeTarget.toAbsolutePath()
                                                                                                   .normalize());
        }
    }
}
