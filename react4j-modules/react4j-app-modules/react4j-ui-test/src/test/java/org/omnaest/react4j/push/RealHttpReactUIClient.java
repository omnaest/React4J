package org.omnaest.react4j.push;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Drives a React4J page over a real socket with the JDK {@link HttpClient} (plan-363 S3): reads the page JSON of {@code GET /ui}, opens the push
 * stream {@code GET /ui/push?view=<id>} and sends {@code POST /ui/event} carrying the view header, each with optional HTTP Basic credentials. It
 * speaks only the wire, never React4J's internal types. Test infrastructure only.
 */
final class RealHttpReactUIClient
{
    static final String               VIEW_HEADER     = "X-React4J-View";
    static final Optional<String>     NO_CREDENTIALS  = Optional.empty();

    private static final Duration     REQUEST_TIMEOUT = Duration.ofSeconds(20);
    private static final ObjectMapper OBJECT_MAPPER   = new ObjectMapper();

    private final HttpClient          httpClient      = HttpClient.newBuilder()
                                                                  .version(HttpClient.Version.HTTP_1_1)
                                                                  .connectTimeout(Duration.ofSeconds(5))
                                                                  .build();
    private final String              baseUrl;

    RealHttpReactUIClient(int port)
    {
        this.baseUrl = "http://localhost:" + port;
    }

    static Optional<String> basicCredentials(String user, String password)
    {
        return Optional.of("Basic " + Base64.getEncoder()
                                            .encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8)));
    }

    static JsonNode json(String text) throws IOException
    {
        return OBJECT_MAPPER.readTree(text);
    }

    /**
     * The {@code onClick.target} of the one clickable node of the page, read from a real {@code GET /ui}.
     */
    JsonNode onlyOnClickTarget(Optional<String> authorization) throws IOException, InterruptedException
    {
        HttpResponse<String> response = this.httpClient.send(this.request("/ui", authorization)
                                                                 .GET()
                                                                 .build(),
                                                             BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        List<JsonNode> onClickTargets = new ArrayList<>();
        collectOnClickTargets(json(response.body()), onClickTargets);
        assertEquals(1, onClickTargets.size(), "the fixture page must hold exactly one clickable node: " + response.body());
        return onClickTargets.get(0);
    }

    /**
     * Opens the push stream of the given view id. The call returns once the response headers arrived, which the server sends with its opening
     * frame.
     */
    RealHttpSseStream openStream(String viewId, Optional<String> authorization) throws IOException, InterruptedException
    {
        HttpRequest request = this.request("/ui/push?view=" + viewId, authorization)
                                  .header("Accept", "text/event-stream")
                                  .GET()
                                  .build();
        HttpResponse<InputStream> response = this.httpClient.send(request, BodyHandlers.ofInputStream());
        return new RealHttpSseStream(response);
    }

    /**
     * Sends the click event of the given target as the browser client does while its push client is active, with the view header. Returns the
     * HTTP status.
     */
    int postEvent(JsonNode target, String viewId, Optional<String> authorization) throws IOException, InterruptedException
    {
        ObjectNode dataWithContext = OBJECT_MAPPER.createObjectNode()
                                                  .put("contextId", "real-http-test-context");
        dataWithContext.putObject("data");
        dataWithContext.putObject("internalData");
        ObjectNode eventBody = OBJECT_MAPPER.createObjectNode();
        eventBody.set("target", target);
        eventBody.set("dataWithContext", dataWithContext);

        HttpRequest request = this.request("/ui/event", authorization)
                                  .header("Content-Type", "application/json")
                                  .header(VIEW_HEADER, viewId)
                                  .POST(HttpRequest.BodyPublishers.ofString(OBJECT_MAPPER.writeValueAsString(eventBody)))
                                  .build();
        return this.httpClient.send(request, BodyHandlers.ofString())
                              .statusCode();
    }

    private HttpRequest.Builder request(String path, Optional<String> authorization)
    {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(this.baseUrl + path))
                                                 .timeout(REQUEST_TIMEOUT);
        authorization.ifPresent(value -> builder.header("Authorization", value));
        return builder;
    }

    private static void collectOnClickTargets(JsonNode node, List<JsonNode> collector)
    {
        if (node.isObject())
        {
            if (node.has("onClick") && node.get("onClick")
                                           .isObject())
            {
                collector.add(node.get("onClick")
                                  .get("target"));
            }
            Iterator<String> fieldNames = node.fieldNames();
            while (fieldNames.hasNext())
            {
                collectOnClickTargets(node.get(fieldNames.next()), collector);
            }
        }
        else if (node.isArray())
        {
            node.forEach(child -> collectOnClickTargets(child, collector));
        }
    }
}
