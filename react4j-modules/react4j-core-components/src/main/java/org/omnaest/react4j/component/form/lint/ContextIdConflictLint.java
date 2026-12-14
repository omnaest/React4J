package org.omnaest.react4j.component.form.lint;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Test helper of the shared-context-id lint (plan-372 e71534a5, O4): walks the node JSON that {@code GET /ui} answers and reports every UI context id that two
 * or more nodes share while their {@code uiContextData.data} holds the same key with different values.
 * <p>
 * Why it exists: the server derives a form's context id from its parent chain, in which only a {@code Card} counts, so two forms under one parent share an id,
 * and the browser keeps one context per id. Distinct keys are merged (the client fills only absent keys) and equal values are the same data, so neither is a
 * finding; the same key with different values cannot be merged and the first node wins. The remedy is {@code Form.withContextKey}. The render-time warning of
 * {@code ContextIdConflictWarnings} reports the same condition in a running application, and both call {@link #findingsIn(JsonNode)}, so a test and the log
 * agree.
 * <p>
 * It sits in the feature sub-package {@code component.form.lint}, the layout of {@code component.section.lint}: the {@code component.form} package root keeps
 * its one entry point, {@code Form} (design principle P16). Meant for a consumer's own Spring test or browser test: fetch {@code /ui}, pass the body to
 * {@link #findingsIn(String)} and assert that the list is empty. A node path is {@code $} for the root, then the field names and list indexes separated by
 * {@code /}, for example {@code $/root/body/elements/0/content/1}. It only reads.
 */
public final class ContextIdConflictLint
{
    private static final String       UI_CONTEXT_DATA = "uiContextData";

    private static final ObjectMapper MAPPER          = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private ContextIdConflictLint()
    {
        // static helper, no instances
    }

    /**
     * Examines the JSON of a rendered screen.
     *
     * @param uiJson
     *            the body of {@code GET /ui}
     * @return one finding per (context id, key) with differing values, in document order; empty for a clean screen
     * @throws IllegalArgumentException
     *             when the text is null, blank or not well-formed JSON
     */
    public static List<ContextIdConflict> findingsIn(String uiJson)
    {
        if (uiJson == null || uiJson.isBlank())
        {
            throw new IllegalArgumentException("the UI JSON is null or blank");
        }
        try
        {
            return findingsIn(MAPPER.readTree(uiJson));
        }
        catch (JsonProcessingException e)
        {
            throw new IllegalArgumentException("the text is not well-formed JSON: " + e.getOriginalMessage(), e);
        }
    }

    /**
     * Examines an already parsed screen.
     *
     * @param root
     *            the node tree of {@code GET /ui}
     * @return the same findings as {@link #findingsIn(String)}
     */
    public static List<ContextIdConflict> findingsIn(JsonNode root)
    {
        // contextId -> key -> [path, value] in document order
        Map<String, Map<String, List<Holding>>> holdings = new LinkedHashMap<>();
        collect(root, "$", holdings);

        List<ContextIdConflict> findings = new ArrayList<>();
        holdings.forEach((contextId, byKey) -> byKey.forEach((key, list) ->
        {
            boolean differ = list.stream()
                                 .map(Holding::value)
                                 .distinct()
                                 .count() > 1;
            if (differ)
            {
                findings.add(new ContextIdConflict(contextId, key, list.stream()
                                                                       .map(Holding::path)
                                                                       .toList(),
                                                   list.stream()
                                                       .map(holding -> holding.value()
                                                                              .toString())
                                                       .toList()));
            }
        }));
        return findings;
    }

    private record Holding(String path, JsonNode value) {
    }

    private static void collect(JsonNode node, String path, Map<String, Map<String, List<Holding>>> holdings)
    {
        if (node.isObject())
        {
            JsonNode uiContextData = node.get(UI_CONTEXT_DATA);
            if (uiContextData != null && uiContextData.isObject())
            {
                register(uiContextData, path, holdings);
            }
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext())
            {
                Map.Entry<String, JsonNode> field = fields.next();
                collect(field.getValue(), path + "/" + field.getKey(), holdings);
            }
        }
        else if (node.isArray())
        {
            for (int index = 0; index < node.size(); index++)
            {
                collect(node.get(index), path + "/" + index, holdings);
            }
        }
    }

    private static void register(JsonNode uiContextData, String path, Map<String, Map<String, List<Holding>>> holdings)
    {
        JsonNode contextId = uiContextData.get("contextId");
        JsonNode data = uiContextData.get("data");
        if (contextId == null || !contextId.isTextual() || data == null || !data.isObject())
        {
            return;
        }
        Map<String, List<Holding>> byKey = holdings.computeIfAbsent(contextId.asText(), id -> new LinkedHashMap<>());
        data.fields()
            .forEachRemaining(entry -> byKey.computeIfAbsent(entry.getKey(), key -> new ArrayList<>())
                                            .add(new Holding(path, entry.getValue())));
    }
}
