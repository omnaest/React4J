package org.omnaest.react4j;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.util.StreamUtils;

/**
 * Plan-372 R3-Y, defect e7845022: the script bundles that the {@code react4j-core-ui} jar ships under {@code public/static/js} on this module's classpath are
 * exactly the one bundle that the classpath's {@code public/index.html} references. A build that copies a fresh bundle beside the stale ones of earlier
 * builds ships them all, so every application that depends on the jar carries several megabytes it never serves, and nothing in a green build says so (see
 * the memory entry on a green build serving a stale bundle).
 * <p>
 * The check is made on the classpath, not on the jar file, so it holds for the jar this module really resolves, wherever it came from. It is shown able to
 * fail and able to pass independently of that jar (testing P13): the decision is a pure function of the index text and the shipped names, and the whole
 * pipeline (resolution included) is run over class loaders of synthetic directories holding one referenced bundle plus one extra, and exactly the
 * referenced one.
 */
public class ServedBundleGuardTest
{
    private static final String  INDEX_PATTERN         = "classpath*:public/index.html";
    private static final String  BUNDLE_PATTERN        = "classpath*:public/static/js/main.*.js";
    private static final Pattern BUNDLE_REFERENCE      = Pattern.compile("/static/js/(main\\.[0-9a-f]+\\.js)(?![\\w.])");

    private static final String  REFERENCED_BUNDLE     = "main.aaaa1111.js";
    private static final String  EXTRA_BUNDLE          = "main.bbbb2222.js";
    private static final String  INDEX_REFERENCING_ONE = "<html><head><script defer=\"defer\" src=\"/static/js/" + REFERENCED_BUNDLE + "\"></script></head></html>";

    @Test
    public void testTheBundlesOnTheClasspathAreExactlyTheOneThatTheIndexReferences() throws IOException
    {
        List<String> violations = violations(ServedBundleGuardTest.class.getClassLoader());

        assertEquals(List.of(), violations, "the react4j-core-ui jar on this module's classpath must ship exactly the bundle that its index.html references");
    }

    @Test
    public void testAnExtraBundleBesideTheReferencedOneIsReported(@TempDir Path root) throws IOException
    {
        this.writeClasspathRoot(root, INDEX_REFERENCING_ONE, REFERENCED_BUNDLE, EXTRA_BUNDLE);

        List<String> violations = this.violationsOverOnly(root);

        assertEquals(1, violations.size(), "only the extra bundle is a violation: " + violations);
        assertTrue(violations.get(0)
                             .contains(EXTRA_BUNDLE),
                   "the extra bundle must be named: " + violations);
    }

    @Test
    public void testExactlyTheReferencedBundlePasses(@TempDir Path root) throws IOException
    {
        this.writeClasspathRoot(root, INDEX_REFERENCING_ONE, REFERENCED_BUNDLE);

        assertEquals(List.of(), this.violationsOverOnly(root));
    }

    @Test
    public void testTheSourceMapAndLicenseFilesOfTheReferencedBundleAreNotBundles(@TempDir Path root) throws IOException
    {
        this.writeClasspathRoot(root, INDEX_REFERENCING_ONE, REFERENCED_BUNDLE);
        Path directory = root.resolve("public/static/js");
        Files.writeString(directory.resolve(REFERENCED_BUNDLE + ".map"), "{}");
        Files.writeString(directory.resolve(REFERENCED_BUNDLE + ".LICENSE.txt"), "license");

        assertEquals(List.of(), this.violationsOverOnly(root));
    }

    @Test
    public void testAReferencedBundleThatIsNotShippedIsReported(@TempDir Path root) throws IOException
    {
        this.writeClasspathRoot(root, INDEX_REFERENCING_ONE, EXTRA_BUNDLE);

        List<String> violations = this.violationsOverOnly(root);

        assertEquals(2, violations.size(), "the missing referenced bundle and the extra one: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains(REFERENCED_BUNDLE) && violation.contains("not on the classpath")),
                   "the missing referenced bundle must be named: " + violations);
    }

    @Test
    public void testAnIndexThatReferencesNoBundleIsReportedSoTheCheckCannotPassVacuously(@TempDir Path root) throws IOException
    {
        this.writeClasspathRoot(root, "<html><head></head></html>", REFERENCED_BUNDLE);

        List<String> violations = this.violationsOverOnly(root);

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("references no")),
                   "an index without a bundle reference must be reported: " + violations);
    }

    @Test
    public void testAClasspathWithoutAnIndexIsReported(@TempDir Path root) throws IOException
    {
        List<String> violations = this.violationsOverOnly(root);

        assertEquals(1, violations.size(), "" + violations);
        assertTrue(violations.get(0)
                             .contains("exactly one"),
                   "a missing index must be reported: " + violations);
    }

    @Test
    public void testTheReferenceInTheIndexIsRecognisedOnlyForAWholeBundleName()
    {
        assertEquals(List.of(), violations("<script src=\"/static/js/main.aaaa1111.js\"></script>", List.of("main.aaaa1111.js")));
        assertEquals(1, violations("<script src=\"/static/js/main.aaaa1111.js.map\"></script>", List.of()).size(),
                     "a source map reference is no bundle reference, so the index references no bundle");
    }

    // ---- the guard -----------------------------------------------------------------------------------------------------------

    /**
     * What is wrong with the bundles the given class loader serves: the empty list when exactly the bundle that the one {@code public/index.html}
     * references ships under {@code public/static/js}
     */
    static List<String> violations(ClassLoader classLoader) throws IOException
    {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver(classLoader);

        Resource[] indexes = resolver.getResources(INDEX_PATTERN);
        if (indexes.length != 1)
        {
            List<String> locations = new ArrayList<>();
            for (Resource index : indexes)
            {
                locations.add(index.getURL()
                                   .toString());
            }
            return List.of("expected exactly one " + INDEX_PATTERN + " on the classpath, found " + indexes.length + ": " + locations);
        }

        SortedSet<String> shipped = new TreeSet<>();
        for (Resource bundle : resolver.getResources(BUNDLE_PATTERN))
        {
            shipped.add(bundle.getFilename());
        }
        try (InputStream index = indexes[0].getInputStream())
        {
            return violations(StreamUtils.copyToString(index, StandardCharsets.UTF_8), shipped);
        }
    }

    /**
     * The pure decision: the referenced bundles of the index text against the names of the bundles that ship
     */
    static List<String> violations(String indexHtml, Collection<String> shippedBundleNames)
    {
        SortedSet<String> referenced = new TreeSet<>();
        Matcher matcher = BUNDLE_REFERENCE.matcher(indexHtml);
        while (matcher.find())
        {
            referenced.add(matcher.group(1));
        }

        List<String> violations = new ArrayList<>();
        if (referenced.isEmpty())
        {
            violations.add("public/index.html references no /static/js/main.<hash>.js bundle: " + indexHtml);
        }
        for (String name : referenced)
        {
            if (!shippedBundleNames.contains(name))
            {
                violations.add("public/index.html references " + name + ", which is not on the classpath under public/static/js");
            }
        }
        for (String name : new TreeSet<>(shippedBundleNames))
        {
            if (!referenced.contains(name))
            {
                violations.add("public/static/js/" + name + " ships although public/index.html does not reference it (output of an earlier build, referenced: " + referenced + ")");
            }
        }
        return violations;
    }

    // ---- synthetic classpaths ------------------------------------------------------------------------------------------------

    private void writeClasspathRoot(Path root, String indexHtml, String... bundleNames) throws IOException
    {
        Path directory = Files.createDirectories(root.resolve("public/static/js"));
        Files.writeString(root.resolve("public/index.html"), indexHtml);
        for (String bundleName : bundleNames)
        {
            Files.writeString(directory.resolve(bundleName), "/* bundle */");
        }
    }

    /**
     * The violations over a class loader that sees the given directory and nothing else (no parent), so the real jar cannot reach the result
     */
    private List<String> violationsOverOnly(Path root) throws IOException
    {
        try (URLClassLoader loader = new URLClassLoader(new URL[] {root.toUri()
                                                                       .toURL()},
                                                        null))
        {
            return violations(loader);
        }
    }
}
