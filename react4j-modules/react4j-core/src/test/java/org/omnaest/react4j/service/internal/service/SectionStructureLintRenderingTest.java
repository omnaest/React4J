package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.section.internal.renderer.SectionStructureWarnings;
import org.omnaest.react4j.component.section.lint.SectionLintRule;
import org.omnaest.react4j.component.section.lint.SectionStructureFinding;
import org.omnaest.react4j.component.section.lint.SectionStructureLint;
import org.omnaest.react4j.sectionlint.SectionLintTrees;

/**
 * Plan-372 K10d, AC2: the render-time half of the structure lint through the REAL pipeline. A real log appender is attached to the logger of the lint, so what
 * is asserted is the line that production writes: one WARN per finding, naming the rule, the location and the remedy; once across two renders; none for a
 * clean tree. That a finding changes nothing in the output is pinned beside it by {@link SectionStructureLintOutputPinTest}.
 */
public class SectionStructureLintRenderingTest
{
    private static final String       LOGGER_NAME = SectionStructureWarnings.class.getName();

    private final CapturingAppender   appender    = new CapturingAppender();
    private LoggerContext             context;

    @BeforeEach
    public void captureTheLog()
    {
        SectionStructureWarnings.forgetAll();
        this.context = (LoggerContext) LogManager.getContext(false);
        Configuration configuration = this.context.getConfiguration();
        this.appender.start();
        configuration.addAppender(this.appender);
        LoggerConfig loggerConfig = new LoggerConfig(LOGGER_NAME, Level.WARN, false);
        loggerConfig.addAppender(this.appender, Level.WARN, null);
        configuration.addLogger(LOGGER_NAME, loggerConfig);
        this.context.updateLoggers();
    }

    @AfterEach
    public void releaseTheLog()
    {
        Configuration configuration = this.context.getConfiguration();
        configuration.removeLogger(LOGGER_NAME);
        configuration.getAppenders()
                     .remove(this.appender.getName());
        this.appender.stop();
        this.context.updateLoggers();
        SectionStructureWarnings.forgetAll();
    }

    @Test
    public void testEachFindingOfATreeThatBreaksEveryRuleIsOneWarnNamingTheRuleTheLocationAndTheRemedy()
    {
        SectionPipeline.json(SectionLintTrees.BAD_TREE);

        List<String> warnings = this.appender.warnings();
        assertEquals(3, warnings.size(), "one line per finding: " + warnings);
        this.assertOneLine(warnings, SectionLintRule.SUMMARY_NOT_FIRST, "pageimpl/content/component1/section");
        this.assertOneLine(warnings, SectionLintRule.CARD_IN_SECTION, "pageimpl/content/component2/section/content/component0");
        this.assertOneLine(warnings, SectionLintRule.DEEPER_THAN_LEVEL_3,
                           "pageimpl/content/component3/section/content/component0/section/content/component0/section/content/component0/section");
    }

    @Test
    public void testTheSameFindingsAreLoggedOnceAcrossTwoRendersOfTheSameTree()
    {
        String first = SectionPipeline.json(SectionLintTrees.BAD_TREE);
        int afterTheFirst = this.appender.warnings()
                                         .size();
        String second = SectionPipeline.json(SectionLintTrees.BAD_TREE);

        assertEquals(3, afterTheFirst);
        assertEquals(3, this.appender.warnings()
                                     .size(),
                     "a re-render logs nothing more: " + this.appender.warnings());
        assertEquals(first, second, "and renders the same output");
    }

    @Test
    public void testAFreshMemoryLogsTheFindingsAgain()
    {
        SectionPipeline.json(SectionLintTrees.BAD_TREE);
        SectionStructureWarnings.forgetAll();
        SectionPipeline.json(SectionLintTrees.BAD_TREE);

        assertEquals(6, this.appender.warnings()
                                     .size(), "the once-only behaviour is the memory's, not something that suppresses the lint for good");
    }

    @Test
    public void testACleanTreeLogsNothing()
    {
        SectionPipeline.json(SectionLintTrees.CLEAN_TREE);
        SectionPipeline.html(SectionLintTrees.CLEAN_TREE);

        assertEquals(List.of(), this.appender.warnings());
    }

    /**
     * The seam between the two walkers: the lines the renderer logs and the findings the helper reports over the JSON of the same render name the same rules,
     * the same number of times, for a tree with findings and for one without.
     */
    @Test
    public void testTheRenderTimeWarningsAndTheTestHelperAgreeOnWhatAFindingIs()
    {
        String badJson = SectionPipeline.json(SectionLintTrees.BAD_TREE);
        List<String> loggedRules = this.appender.warnings()
                                                .stream()
                                                .map(line -> line.split(" ")[2])
                                                .sorted()
                                                .toList();
        List<String> helperRules = SectionStructureLint.findingsIn(badJson)
                                                       .stream()
                                                       .map(SectionStructureFinding::rule)
                                                       .map(SectionLintRule::name)
                                                       .sorted()
                                                       .toList();

        assertEquals(3, helperRules.size(), "the helper finds the three seeded findings: " + helperRules);
        assertEquals(helperRules, loggedRules);
        assertEquals(List.of(), SectionStructureLint.findingsIn(SectionPipeline.json(SectionLintTrees.CLEAN_TREE)), "and none in the clean tree");
    }

    @Test
    public void testASectionWithAFindingStillRendersItsContent()
    {
        String html = SectionPipeline.html(SectionLintTrees.BAD_TREE);

        assertTrue(html.contains("boxed") && html.contains("too deep") && html.contains("Summary too late"), "the lint warns and renders everything");
    }

    private void assertOneLine(List<String> warnings, SectionLintRule rule, String location)
    {
        String expected = "Section structure " + rule.name() + " at " + location + ": " + rule.remedy();
        assertEquals(1, warnings.stream()
                                .filter(expected::equals)
                                .count(),
                     "expected exactly one line '" + expected + "' in " + warnings);
    }

    /**
     * Collects the formatted message of every WARN event it receives
     */
    private static final class CapturingAppender extends AbstractAppender
    {
        private final List<String> warnings = new CopyOnWriteArrayList<>();

        CapturingAppender()
        {
            super("SectionStructureLintCapture", null, null, true, Property.EMPTY_ARRAY);
        }

        @Override
        public void append(LogEvent event)
        {
            if (event.getLevel() == Level.WARN)
            {
                this.warnings.add(event.getMessage()
                                       .getFormattedMessage());
            }
        }

        List<String> warnings()
        {
            return List.copyOf(this.warnings);
        }
    }
}
