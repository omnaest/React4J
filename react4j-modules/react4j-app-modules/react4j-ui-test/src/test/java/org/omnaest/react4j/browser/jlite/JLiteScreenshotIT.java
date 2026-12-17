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
import java.util.Map;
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
 * Plan-372 K9-O: with {@code -D}{@value #FULL_LENGTH_PROPERTY}{@code =true} it also writes {@code <name>-desktop-full.png} and {@code <name>-phone-full.png}, the
 * whole content of the screen (see {@link #captureFullLength}); the viewport captures above are written exactly as before.
 * <p>
 * Plan-372 section 39 (F2): with the same property it also writes {@code <name>-phone-detail-full.png}, the whole content at 400 wide after the name of the first
 * entry was tapped (see {@link #capturePhoneDetailFullLength}), for a screen that has a list of entries; for one that has none it writes nothing and says why.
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

    /**
     * Plan-372 K9-O: {@code -Djlite.fullLength=true} additionally writes {@code <name>-desktop-full.png} (1280 wide) and {@code <name>-phone-full.png} (400
     * wide), the whole content of the screen. Without it the output is what it was before.
     */
    static final String         FULL_LENGTH_PROPERTY      = "jlite.fullLength";
    static final int            FULL_LENGTH_MAX_STEPS     = 8;
    static final int            FULL_LENGTH_MAX_HEIGHT    = 16000;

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
     *            the value of {@value #OUTPUT_DIRECTORY_PROPERTY}: a plain folder name (letters, digits, dot, dash, underscore, starting with a letter or
     *            digit), or several of them separated by {@code /} (plan-372 K9-O: {@code k9o/calibration}); never an absolute path, a backslash, or a
     *            segment that starts with a dot
     * @throws IllegalArgumentException
     *             if the folder name is not such a name, so that a run cannot write outside {@code docs}
     */
    static Path outputDirectory(String folder)
    {
        String name = folder == null || folder.isBlank() ? DEFAULT_OUTPUT_FOLDER : folder.trim();
        if (!name.matches("[A-Za-z0-9][A-Za-z0-9._-]*(/[A-Za-z0-9][A-Za-z0-9._-]*)*"))
        {
            throw new IllegalArgumentException(OUTPUT_DIRECTORY_PROPERTY + " must be a folder name below docs (letters, digits, '.', '-', '_', several separated by '/'), not '" + folder + "'");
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
            if (Boolean.parseBoolean(System.getProperty(FULL_LENGTH_PROPERTY)))
            {
                this.captureFullLength(browser, application.baseUrl(), screenClassName, DESKTOP_WIDTH, outputDirectory, baseName + "-desktop-full");
                this.captureFullLength(browser, application.baseUrl(), screenClassName, PHONE_WIDTH, outputDirectory, baseName + "-phone-full");
                this.capturePhoneDetailFullLength(browser, application.baseUrl(), screenClassName, outputDirectory, baseName + "-phone-detail-full");
            }
        }
    }

    /**
     * Plan-372 K9-O: the whole content of the screen in one image, light colour mode, default preset. The application scrolls inside the page, so a full-page
     * screenshot would show the viewport only; instead the viewport grows by the vertical overflow that is hidden, until nothing is hidden any more
     * (the content may react to the height it is given, so it is measured again after every step). The image is the viewport at that point, and the capture
     * is valid only because the hidden vertical overflow is then 0, which is asserted. Nothing on the page is changed, only the size of the window.
     */
    private void captureFullLength(Browser browser, String baseUrl, String screenClassName, int width, Path outputDirectory, String stem) throws IOException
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

            this.writeFullLength(page, screenClassName, width, outputDirectory, fileName, "JLITE-FULL ");
        }
    }

    /**
     * Plan-372 section 39 (K9 fix round 1, F2): what a phone user reaches next. On a screen that has a list of entries, the name of the first entry is tapped at
     * 400 wide, the page is settled, and the whole content is written to {@code <name>-phone-detail-full.png} exactly as {@link #captureFullLength} writes the
     * other full-length images (hidden vertical overflow 0 asserted). The entry is found and activated by the very functions C6 of the rubric uses
     * ({@link JLiteRubricChecks#c6PrepareTarget}, {@link JLiteRubricChecks#c6ActivateTarget}), so the check and the photograph agree on "the first entry". A
     * screen without a list (setup), or whose entry names are not links or buttons, writes nothing, and the reason is printed.
     */
    private void capturePhoneDetailFullLength(Browser browser, String baseUrl, String screenClassName, Path outputDirectory, String stem) throws IOException
    {
        String fileName = stem + ".png";
        try (BrowserContext context = browser.newContext(new Browser.NewContextOptions().setViewportSize(PHONE_WIDTH, HEIGHT)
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

            Map<String, Object> target = JLiteRubricChecks.c6PrepareTarget(page);
            if (!Boolean.TRUE.equals(target.get("found")))
            {
                System.out.println("JLITE-PHONE-DETAIL " + screenClassName + ": no " + fileName + " written, the screen has no list of entries to tap (" + target.get("why") + ")");
                return;
            }
            if (!Boolean.TRUE.equals(target.get("hasTarget")))
            {
                System.out.println("JLITE-PHONE-DETAIL " + screenClassName + ": no " + fileName + " written, the name of the first entry '" + target.get("name")
                                   + "' is not a link or a button, so there is nothing to tap");
                return;
            }
            JLiteRubricChecks.c6ActivateTarget(page);
            System.out.println("JLITE-PHONE-DETAIL " + screenClassName + ": tapped the entry name '" + target.get("name") + "' at " + PHONE_WIDTH + " wide");
            this.writeFullLength(page, screenClassName, PHONE_WIDTH, outputDirectory, fileName, "JLITE-PHONE-DETAIL-FULL ");
        }
    }

    /**
     * Grows the viewport by the hidden vertical overflow until nothing is hidden, photographs it and writes {@code fileName}
     */
    private void writeFullLength(Page page, String screenClassName, int width, Path outputDirectory, String fileName, String logPrefix) throws IOException
    {
        int height = HEIGHT;
        int hidden = hiddenVerticalOverflow(page);
        for (int step = 0; hidden > 0 && step < FULL_LENGTH_MAX_STEPS; step++)
        {
            height += hidden;
            assertTrue(height <= FULL_LENGTH_MAX_HEIGHT, fileName + " would be " + height + "px high, over the limit of " + FULL_LENGTH_MAX_HEIGHT + "px");
            page.setViewportSize(width, height);
            BrowserSettleUtils.waitForIdle(page);
            BrowserSettleUtils.waitForNoRunningAnimations(page);
            hidden = hiddenVerticalOverflow(page);
        }
        assertEquals(0, hidden, fileName + ": the viewport of " + width + "x" + height + " still hides vertical overflow, so the capture would not show the whole screen");

        byte[] png = page.screenshot(new Page.ScreenshotOptions().setFullPage(false)
                                                                 .setAnimations(ScreenshotAnimations.DISABLED)
                                                                 .setCaret(ScreenshotCaret.HIDE));
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        assertEquals(width, image.getWidth(), fileName + " width");
        assertEquals(height, image.getHeight(), fileName + " height");
        assertEquals(0, hiddenVerticalOverflow(page), fileName + ": hidden vertical overflow at capture time");

        Path target = outputDirectory.resolve(fileName)
                                     .normalize();
        Files.createDirectories(target.getParent());
        Files.write(target, png);
        System.out.println(logPrefix + screenClassName + " -> " + target.toAbsolutePath()
                                                                        .normalize()
                           + " (" + width + "x" + height + ", hidden vertical overflow at capture time: " + hiddenVerticalOverflow(page) + " px)");
    }

    private static int hiddenVerticalOverflow(Page page)
    {
        return ((Number) ((List<?>) page.evaluate(OVERFLOW_JS)).get(0)).intValue();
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
