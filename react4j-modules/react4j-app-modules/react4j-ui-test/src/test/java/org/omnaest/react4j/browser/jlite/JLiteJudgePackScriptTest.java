package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Plan-372 K9-O: {@code jlite/New-JLiteJudgePack.ps1} run for real on a folder of synthetic captures. What a judge folder holds (only the images, named by pair
 * and X/Y or by a number), where the manifest is (once, outside every judge folder) and that it tells the truth (the bytes of {@code pair-<id>-X-desktop.png}
 * are the capture of the code the manifest names), that the draws are random yet deterministic for a seed, and that the script refuses an output outside
 * {@code %TEMP%} and a capture that carries a metadata chunk.
 * <p>
 * Windows PowerShell only: the test is skipped elsewhere. Its folders are under {@code %TEMP%} (not the redirected java.io.tmpdir of surefire), because the
 * script insists on that.
 */
public class JLiteJudgePackScriptTest
{
    private static final Path         SCRIPT = Paths.get("jlite", "New-JLiteJudgePack.ps1")
                                                    .toAbsolutePath();
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final List<String> CODES  = List.of("aaa", "bbb", "ccc", "ddd", "eee", "fff", "ggg");

    private Path                      work;
    private Path                      captures;

    @BeforeEach
    void createCaptures() throws IOException
    {
        Assumptions.assumeTrue(System.getProperty("os.name")
                                     .toLowerCase()
                                     .contains("windows")
                               && System.getenv("TEMP") != null,
                               "the script is Windows PowerShell");
        Assumptions.assumeTrue(Files.exists(SCRIPT), "the script is not at " + SCRIPT);
        this.work = Paths.get(System.getenv("TEMP"), "jlite-pack-test-" + UUID.randomUUID());
        this.captures = this.work.resolve("captures");
        Files.createDirectories(this.captures);
        for (int i = 0; i < CODES.size(); i++)
        {
            for (String view : List.of("desktop", "phone"))
            {
                for (String suffix : List.of("", "-full"))
                {
                    Files.write(this.captures.resolve(CODES.get(i) + "-" + view + suffix + ".png"), png(i * 20 + (view.equals("phone") ? 7 : 0) + (suffix.isEmpty() ? 0 : 3), null));
                }
            }
            // plan-372 section 39: the phone after the first entry name was tapped exists for the screens that have a list (not for aaa and bbb, the setup pair)
            if (i >= 2)
            {
                Files.write(this.captures.resolve(CODES.get(i) + "-phone-detail-full.png"), png(i * 20 + 11, null));
            }
        }
    }

    @AfterEach
    void deleteWork() throws IOException
    {
        if (this.work != null && Files.exists(this.work))
        {
            try (Stream<Path> walk = Files.walk(this.work))
            {
                walk.sorted(Comparator.reverseOrder())
                    .forEach(path -> path.toFile()
                                         .delete());
            }
        }
    }

    private static byte[] png(int shade, byte[] extraChunk) throws IOException
    {
        BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 8; x++)
        {
            for (int y = 0; y < 8; y++)
            {
                image.setRGB(x, y, (shade * 3 + x) << 16 | (shade + y) << 8 | shade);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        byte[] bytes = out.toByteArray();
        if (extraChunk == null)
        {
            return bytes;
        }
        int iend = bytes.length - 12;
        ByteArrayOutputStream withChunk = new ByteArrayOutputStream();
        withChunk.write(bytes, 0, iend);
        withChunk.write(extraChunk);
        withChunk.write(bytes, iend, 12);
        return withChunk.toByteArray();
    }

    private static byte[] textChunk(String text) throws IOException
    {
        byte[] type = "tEXt".getBytes(StandardCharsets.US_ASCII);
        byte[] data = ("Comment\0" + text).getBytes(StandardCharsets.ISO_8859_1);
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(type);
        crc.update(data);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(java.nio.ByteBuffer.allocate(4)
                                     .putInt(data.length)
                                     .array());
        out.write(type);
        out.write(data);
        out.write(java.nio.ByteBuffer.allocate(4)
                                     .putInt((int) crc.getValue())
                                     .array());
        return out.toByteArray();
    }

    private record Run(int exitCode, String output) {
    }

    private Run run(Path output, int judges, int seed, String suffixArgument, String... extra) throws Exception
    {
        List<String> command = new ArrayList<>(List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", SCRIPT.toString(), "-CaptureFolder",
                                                       this.captures.toString(), "-Pairs", "s1=aaa,bbb;m1=ccc,ddd", "-Singles", "eee,fff,ggg", "-JudgeCount", String.valueOf(judges),
                                                       "-Seed", String.valueOf(seed), "-OutputRoot", output.toString()));
        if (!suffixArgument.isEmpty())
        {
            command.add(suffixArgument);
        }
        command.addAll(List.of(extra));
        Process process = new ProcessBuilder(command).redirectErrorStream(true)
                                                     .start();
        String text = new String(process.getInputStream()
                                        .readAllBytes(),
                                 StandardCharsets.UTF_8);
        assertTrue(process.waitFor(120, TimeUnit.SECONDS), "the script did not finish: " + text);
        return new Run(process.exitValue(), text);
    }

    private static List<String> names(Path folder) throws IOException
    {
        try (Stream<Path> files = Files.list(folder))
        {
            return files.map(path -> path.getFileName()
                                         .toString())
                        .sorted()
                        .toList();
        }
    }

    @Test
    public void testEachJudgeFolderHoldsOnlyTheNamedImagesAndTheManifestLiesBesideThem() throws Exception
    {
        Path output = this.work.resolve("pack");

        Run run = this.run(output, 3, 42, "-Full");

        assertEquals(0, run.exitCode(), run.output());
        List<String> expected = List.of("pair-m1-X-desktop.png", "pair-m1-X-phone-detail.png", "pair-m1-X-phone.png", "pair-m1-Y-desktop.png", "pair-m1-Y-phone-detail.png", "pair-m1-Y-phone.png",
                                        "pair-s1-X-desktop.png", "pair-s1-X-phone.png", "pair-s1-Y-desktop.png", "pair-s1-Y-phone.png", "single-1-desktop.png", "single-1-phone-detail.png",
                                        "single-1-phone.png", "single-2-desktop.png", "single-2-phone-detail.png", "single-2-phone.png", "single-3-desktop.png", "single-3-phone-detail.png",
                                        "single-3-phone.png");
        Set<String> folders = new HashSet<>();
        try (Stream<Path> children = Files.list(output))
        {
            children.forEach(child -> folders.add(child.getFileName()
                                                       .toString()));
        }
        assertEquals(Set.of("judge-1", "judge-2", "judge-3", "manifest.json"), folders, "the output root holds the judge folders and the one manifest");
        for (int judge = 1; judge <= 3; judge++)
        {
            List<String> inside = names(output.resolve("judge-" + judge));
            assertEquals(expected, inside, "judge " + judge);
            for (String name : inside)
            {
                for (String code : CODES)
                {
                    assertFalse(name.contains(code), name + " names the code " + code);
                }
                assertTrue(Pattern.matches("(pair-[A-Za-z0-9-]+-[XY]|single-[0-9]+)-(desktop|phone|phone-detail)\\.png", name), name);
            }
        }
    }

    /**
     * Plan-372 section 39: a code with a {@code -phone-detail-full.png} capture gets {@code ...-phone-detail.png} beside its other images, under the same neutral
     * names, as a byte copy of that capture, and the manifest names the codes that had one; a code without one (the setup pair, which has no list) gets none.
     * It would fail on the script as it was: its folders held no {@code phone-detail} file and its manifest no {@code phoneDetailCodes}.
     */
    @Test
    public void testThePhoneDetailImageIsCopiedBesideTheOthersForCodesThatHaveOneAndForNoOther() throws Exception
    {
        Path output = this.work.resolve("pack");
        assertEquals(0, this.run(output, 3, 7, "-Full").exitCode());

        JsonNode manifest = MAPPER.readTree(Files.readString(output.resolve("manifest.json")));
        Set<String> listed = new HashSet<>();
        manifest.get("phoneDetailCodes")
                .forEach(code -> listed.add(code.asText()));
        assertEquals(Set.of("ccc", "ddd", "eee", "fff", "ggg"), listed, "the manifest names the codes that had a phone-detail capture");
        for (JsonNode judge : manifest.get("judges"))
        {
            Path folder = output.resolve(judge.get("folder")
                                              .asText());
            for (String pair : List.of("s1", "m1"))
            {
                for (String side : List.of("X", "Y"))
                {
                    String code = judge.get("pairs")
                                       .get(pair)
                                       .get(side)
                                       .asText();
                    Path copy = folder.resolve("pair-" + pair + "-" + side + "-phone-detail.png");
                    if (listed.contains(code))
                    {
                        assertArrayEquals(Files.readAllBytes(this.captures.resolve(code + "-phone-detail-full.png")), Files.readAllBytes(copy), pair + " " + side);
                    }
                    else
                    {
                        assertFalse(Files.exists(copy), "no phone-detail capture exists for " + code + ", so there is no image for " + pair + " " + side);
                    }
                }
            }
            for (int number = 1; number <= 3; number++)
            {
                String code = judge.get("singles")
                                   .get(String.valueOf(number))
                                   .asText();
                assertArrayEquals(Files.readAllBytes(this.captures.resolve(code + "-phone-detail-full.png")), Files.readAllBytes(folder.resolve("single-" + number + "-phone-detail.png")));
            }
        }
    }

    @Test
    public void testTheViewportSuffixLooksForTheViewportPhoneDetailAndFindsNoneWhenOnlyTheFullOnesExist() throws Exception
    {
        Path output = this.work.resolve("pack");
        assertEquals(0, this.run(output, 1, 1, "").exitCode());

        assertFalse(names(output.resolve("judge-1")).stream()
                                                    .anyMatch(name -> name.contains("phone-detail")),
                    "with the viewport suffix the full-length phone-detail captures are not used");
        assertEquals(0, MAPPER.readTree(Files.readString(output.resolve("manifest.json")))
                              .get("phoneDetailCodes")
                              .size());
    }

    @Test
    public void testAPhoneDetailCaptureThatCarriesATextChunkIsRefusedBeforeAnythingIsWritten() throws Exception
    {
        Files.write(this.captures.resolve("ccc-phone-detail-full.png"), png(1, textChunk("C:\\secret\\path\\ccc")));
        Path output = this.work.resolve("pack");

        Run run = this.run(output, 1, 1, "-Full");

        assertNotEquals(0, run.exitCode(), run.output());
        assertTrue(run.output()
                      .contains("metadata chunks"),
                   run.output());
        assertFalse(Files.exists(output));
    }

    @Test
    public void testTheManifestMapsEveryImageToTheCaptureItWasCopiedFrom() throws Exception
    {
        Path output = this.work.resolve("pack");
        assertEquals(0, this.run(output, 4, 5, "-Full").exitCode());

        JsonNode manifest = MAPPER.readTree(Files.readString(output.resolve("manifest.json")));

        assertEquals(4, manifest.get("judges")
                                .size());
        for (JsonNode judge : manifest.get("judges"))
        {
            Path folder = output.resolve(judge.get("folder")
                                              .asText());
            Set<String> pairCodes = new HashSet<>();
            for (String pair : List.of("s1", "m1"))
            {
                for (String side : List.of("X", "Y"))
                {
                    String code = judge.get("pairs")
                                       .get(pair)
                                       .get(side)
                                       .asText();
                    pairCodes.add(code);
                    for (String view : List.of("desktop", "phone"))
                    {
                        assertArrayEquals(Files.readAllBytes(this.captures.resolve(code + "-" + view + "-full.png")),
                                          Files.readAllBytes(folder.resolve("pair-" + pair + "-" + side + "-" + view + ".png")), pair + " " + side + " " + view);
                    }
                }
            }
            assertEquals(Set.of("aaa", "bbb", "ccc", "ddd"), pairCodes);
            Set<String> singleCodes = new HashSet<>();
            for (int number = 1; number <= 3; number++)
            {
                String code = judge.get("singles")
                                   .get(String.valueOf(number))
                                   .asText();
                singleCodes.add(code);
                assertArrayEquals(Files.readAllBytes(this.captures.resolve(code + "-desktop-full.png")), Files.readAllBytes(folder.resolve("single-" + number + "-desktop.png")));
            }
            assertEquals(Set.of("eee", "fff", "ggg"), singleCodes);
        }
    }

    @Test
    public void testTheSuffixSelectsTheViewportCapturesWhenItIsEmpty() throws Exception
    {
        Path output = this.work.resolve("pack");
        assertEquals(0, this.run(output, 1, 1, "").exitCode());

        JsonNode judge = MAPPER.readTree(Files.readString(output.resolve("manifest.json")))
                               .get("judges")
                               .get(0);
        String code = judge.get("pairs")
                           .get("s1")
                           .get("X")
                           .asText();

        assertArrayEquals(Files.readAllBytes(this.captures.resolve(code + "-desktop.png")), Files.readAllBytes(output.resolve("judge-1")
                                                                                                                     .resolve("pair-s1-X-desktop.png")));
    }

    @Test
    public void testTheDrawsAreRandomAcrossJudgesAndPairsYetTheSameForTheSameSeed() throws Exception
    {
        Path first = this.work.resolve("first");
        Path again = this.work.resolve("again");
        Path other = this.work.resolve("other");
        assertEquals(0, this.run(first, 12, 99, "-Full").exitCode());
        assertEquals(0, this.run(again, 12, 99, "-Full").exitCode());
        assertEquals(0, this.run(other, 12, 100, "-Full").exitCode());

        JsonNode judgesFirst = MAPPER.readTree(Files.readString(first.resolve("manifest.json")))
                                     .get("judges");
        JsonNode judgesAgain = MAPPER.readTree(Files.readString(again.resolve("manifest.json")))
                                     .get("judges");
        JsonNode judgesOther = MAPPER.readTree(Files.readString(other.resolve("manifest.json")))
                                     .get("judges");

        assertEquals(judgesFirst, judgesAgain, "the same seed must give the same draws");
        assertNotEquals(judgesFirst, judgesOther, "another seed must give other draws");
        Set<String> xOfFirstPair = new HashSet<>();
        Set<String> firstSingle = new HashSet<>();
        for (JsonNode judge : judgesFirst)
        {
            xOfFirstPair.add(judge.get("pairs")
                                  .get("s1")
                                  .get("X")
                                  .asText());
            firstSingle.add(judge.get("singles")
                                 .get("1")
                                 .asText());
        }
        assertEquals(Set.of("aaa", "bbb"), xOfFirstPair, "X must be either code of the pair across twelve judges");
        assertTrue(firstSingle.size() >= 2, "the single screens must be numbered differently for different judges: " + firstSingle);
    }

    @Test
    public void testAnOutputOutsideTempIsRefused() throws Exception
    {
        Path outside = Paths.get(System.getenv("SystemDrive") + "\\", "jlite-judge-pack-must-not-be-written");
        Assumptions.assumeFalse(outside.startsWith(Paths.get(System.getenv("TEMP"))), "the system drive root is not under TEMP");

        Run run = this.run(outside, 1, 1, "-Full");

        assertNotEquals(0, run.exitCode(), run.output());
        assertTrue(run.output()
                      .contains("must lie under"),
                   run.output());
        assertFalse(Files.exists(outside), "nothing may be written outside TEMP");
    }

    @Test
    public void testACaptureThatCarriesATextChunkIsRefusedBeforeAnythingIsWritten() throws Exception
    {
        Files.write(this.captures.resolve("aaa-phone-full.png"), png(1, textChunk("C:\\secret\\path\\aaa")));
        Path output = this.work.resolve("pack");

        Run run = this.run(output, 1, 1, "-Full");

        assertNotEquals(0, run.exitCode(), run.output());
        assertTrue(run.output()
                      .contains("metadata chunks"),
                   run.output());
        assertFalse(Files.exists(output), "no judge folder may be built from a capture that could name a path");
    }

    @Test
    public void testANonEmptyOutputIsRefusedUnlessForceRebuildsItWithoutLeftovers() throws Exception
    {
        Path output = this.work.resolve("pack");
        assertEquals(0, this.run(output, 1, 1, "-Full").exitCode());
        Files.writeString(output.resolve("leftover.txt"), "from an earlier run");

        Run refused = this.run(output, 1, 1, "-Full");
        Run forced = this.run(output, 1, 1, "-Full", "-Force");

        assertNotEquals(0, refused.exitCode(), refused.output());
        assertTrue(refused.output()
                          .contains("not empty"),
                   refused.output());
        assertEquals(0, forced.exitCode(), forced.output());
        assertEquals(List.of("judge-1", "manifest.json"), names(output), "-Force rebuilds from nothing, so the leftover file is gone");
    }

    @Test
    public void testAMissingCaptureIsNamedAndNothingIsBuilt() throws Exception
    {
        Files.delete(this.captures.resolve("ccc-desktop-full.png"));
        Path output = this.work.resolve("pack");

        Run run = this.run(output, 1, 1, "-Full");

        assertNotEquals(0, run.exitCode(), run.output());
        assertTrue(run.output()
                      .contains("ccc-desktop-full.png"),
                   run.output());
        assertFalse(Files.exists(output));
    }
}
