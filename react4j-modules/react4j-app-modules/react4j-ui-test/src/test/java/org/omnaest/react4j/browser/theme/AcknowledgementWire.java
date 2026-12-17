package org.omnaest.react4j.browser.theme;

import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.RequestOptions;

/**
 * Plan-372 section 39 (K9 fix round 1, F2): the wire side of a gated button ({@code Form.ButtonFormElement#withDisabledUntilChecked}) in a template. The gate is
 * a convenience of the client, and React4J's client also ignores a click on a button whose property says disabled, so a bypass cannot be made in the page: the
 * event of a legitimate click (box ticked) is captured, the acknowledgement field of it is set to false, and the event is replayed through the browser's
 * request context, which is what a hand-made request or a client without the gate sends. The server's own check of the template must refuse it.
 */
final class AcknowledgementWire
{
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AcknowledgementWire()
    {
    }

    /**
     * Records the body of every {@code /ui/event} request the page sends from now on
     */
    static List<String> recordEventBodies(Page page)
    {
        List<String> bodies = new CopyOnWriteArrayList<>();
        page.onRequest(request ->
        {
            if (request.url()
                       .contains("/ui/event")
                && request.postData() != null)
            {
                bodies.add(request.postData());
            }
        });
        return bodies;
    }

    /**
     * The captured event with every field whose name starts with the prefix set to false, and the number of fields it changed (0 means the event does not
     * carry the acknowledgement, so the replay would prove nothing)
     */
    static Unticked untick(String eventBody, String fieldNamePrefix) throws java.io.IOException
    {
        JsonNode copy = MAPPER.readTree(eventBody)
                              .deepCopy();
        int changed = untick(copy, fieldNamePrefix);
        return new Unticked(MAPPER.writeValueAsString(copy), changed);
    }

    /**
     * Posts the body to the event endpoint and returns the answer text
     */
    static String replay(Page page, String baseUrl, String body)
    {
        return page.request()
                   .post(baseUrl + "/ui/event", RequestOptions.create()
                                                              .setHeader("Content-Type", "application/json")
                                                              .setData(body))
                   .text();
    }

    static final class Unticked
    {
        final String body;
        final int    changed;

        private Unticked(String body, int changed)
        {
            this.body = body;
            this.changed = changed;
        }
    }

    private static int untick(JsonNode node, String prefix)
    {
        int changed = 0;
        if (node.isObject())
        {
            ObjectNode object = (ObjectNode) node;
            List<String> names = new java.util.ArrayList<>();
            object.fieldNames()
                  .forEachRemaining(names::add);
            for (String name : names)
            {
                if (name.startsWith(prefix) && "true".equals(object.get(name)
                                                                   .asText()))
                {
                    object.put(name, "false");
                    changed++;
                }
            }
            for (Iterator<JsonNode> it = object.elements(); it.hasNext();)
            {
                changed += untick(it.next(), prefix);
            }
        }
        else if (node.isArray())
        {
            for (JsonNode child : node)
            {
                changed += untick(child, prefix);
            }
        }
        return changed;
    }
}
