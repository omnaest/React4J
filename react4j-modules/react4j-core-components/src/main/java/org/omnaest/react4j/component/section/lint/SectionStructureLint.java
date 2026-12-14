package org.omnaest.react4j.component.section.lint;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.omnaest.react4j.component.section.internal.SectionStructureRules;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Test helper of the section structure lint (plan-372 K10d): walks the node JSON that {@code GET /ui} answers and reports every place where the structure of
 * the sections breaks one of the {@link SectionLintRule rules}. It applies the predicates of {@link SectionStructureRules}, the ones the render-time warning
 * of {@code SectionRenderer} applies, so a test and the log of a running application agree on what a finding is.
 * <p>
 * Meant for a consumer's own Spring test or browser test: fetch {@code /ui}, pass the body to {@link #findingsIn(String)} and assert that the list is empty
 * (or holds exactly the findings the screen was built to show). It reads only what the nodes carry ({@code type}, {@code level}, {@code role},
 * {@code content}), finds sections wherever they sit in the document, and never changes anything.
 */
public final class SectionStructureLint
{
    private static final String        SECTION_TYPE = "SECTION";
    private static final String        PAGE_TYPE    = "PAGE";
    private static final String        CONTENT      = "content";

    private static final ObjectMapper  MAPPER       = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private SectionStructureLint()
    {
        // static helper, no instances
    }

    /**
     * Examines the JSON of a rendered screen.
     *
     * @param uiJson
     *            the body of {@code GET /ui}
     * @return every finding in document order; empty for a clean screen
     * @throws IllegalArgumentException
     *             when the text is null, blank or not well-formed JSON
     */
    public static List<SectionStructureFinding> findingsIn(String uiJson)
    {
        if (uiJson == null || uiJson.isBlank())
        {
            throw new IllegalArgumentException("the UI JSON is null or blank");
        }
        JsonNode root;
        try
        {
            root = MAPPER.readTree(uiJson);
        }
        catch (JsonProcessingException e)
        {
            throw new IllegalArgumentException("the text is not well-formed JSON: " + e.getOriginalMessage(), e);
        }
        List<SectionStructureFinding> findings = new ArrayList<>();
        walk(root, "$", SectionStructureRules.NO_CONTENT_INDEX, findings);
        return findings;
    }

    private static void walk(JsonNode node, String path, int indexInParentContent, List<SectionStructureFinding> findings)
    {
        if (node.isObject())
        {
            boolean contentHolder = isOfType(node, SECTION_TYPE) || isOfType(node, PAGE_TYPE);
            if (isOfType(node, SECTION_TYPE))
            {
                checkSection(node, path, indexInParentContent, findings);
            }
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext())
            {
                Map.Entry<String, JsonNode> field = fields.next();
                boolean contentList = contentHolder && CONTENT.equals(field.getKey());
                walkValue(field.getValue(), path + "/" + field.getKey(), contentList, findings);
            }
        }
        else if (node.isArray())
        {
            walkValue(node, path, false, findings);
        }
    }

    private static void walkValue(JsonNode value, String path, boolean contentList, List<SectionStructureFinding> findings)
    {
        if (value.isArray())
        {
            for (int index = 0; index < value.size(); index++)
            {
                walk(value.get(index), path + "/" + index, contentList ? index : SectionStructureRules.NO_CONTENT_INDEX, findings);
            }
        }
        else
        {
            walk(value, path, SectionStructureRules.NO_CONTENT_INDEX, findings);
        }
    }

    private static void checkSection(JsonNode section, String path, int indexInParentContent, List<SectionStructureFinding> findings)
    {
        if (SectionStructureRules.isDeeperThanLevel3(section.path("level")
                                                            .asInt(1)))
        {
            findings.add(SectionStructureFinding.of(SectionLintRule.DEEPER_THAN_LEVEL_3, path));
        }
        if (SectionStructureRules.isSummaryNotFirst(section.path("role")
                                                           .asText(null),
                                                    indexInParentContent))
        {
            findings.add(SectionStructureFinding.of(SectionLintRule.SUMMARY_NOT_FIRST, path));
        }
        JsonNode content = section.path(CONTENT);
        for (int index = 0; content.isArray() && index < content.size(); index++)
        {
            if (SectionStructureRules.isCardInSection(content.get(index)
                                                             .path("type")
                                                             .asText(null)))
            {
                findings.add(SectionStructureFinding.of(SectionLintRule.CARD_IN_SECTION, path + "/" + CONTENT + "/" + index));
            }
        }
    }

    private static boolean isOfType(JsonNode node, String type)
    {
        return type.equals(node.path("type")
                               .asText(null));
    }
}
