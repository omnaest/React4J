package org.omnaest.react4j.push;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.omnaest.react4j.push.RealHttpReactUIClient.NO_CREDENTIALS;
import static org.omnaest.react4j.push.RealHttpReactUIClient.basicCredentials;
import static org.omnaest.react4j.push.RealHttpReactUIClient.json;

import java.io.IOException;
import java.security.Principal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.EnableReactUIServerPush;
import org.omnaest.react4j.data.annotations.EnableReactUIInMemoryRepository;
import org.omnaest.react4j.push.RealHttpSseStream.Frame;
import org.omnaest.react4j.service.ReactUIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import com.fasterxml.jackson.databind.JsonNode;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;

/**
 * plan-363 S3, AE9 and the per-principal half of AE4 over real HTTP: a push-enabled app whose security chain requires authentication (HTTP Basic,
 * two in-memory users). CSRF is disabled for brevity: the push stream is a GET and is not subject to it, and the event POST's CSRF handling is the
 * app's own concern, unchanged by push.
 * <p>
 * The handler pushes the name of the principal that sent the event, so a frame names who caused it. The async dispatch the servlet container makes
 * when the server completes a stream (here at {@code react4j.push.max-age}) runs through the security chain again (plan risk R4); a probe filter
 * registered after the security chain records every dispatch of the stream path that the chain let through, with its principal.
 */
@SpringBootTest(classes = ServerPushAuthenticatedRealHttpTest.TestApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = "react4j.push.max-age=4s")
public class ServerPushAuthenticatedRealHttpTest
{
    private static final Duration  TIMEOUT      = Duration.ofSeconds(10);
    private static final String    ALICE        = "alice";
    private static final String    BOB          = "bob";
    private static final String    ALICE_SECRET = "alice-secret";
    private static final String    BOB_SECRET   = "bob-secret";

    @LocalServerPort
    private int                    port;

    @Autowired
    private ReactUIService         reactUIService;

    @Autowired
    private ServerPush             serverPush;

    @Autowired
    private StreamDispatchProbe    streamDispatchProbe;

    private final List<Resolution> resolutions  = new CopyOnWriteArrayList<>();

    private RealHttpReactUIClient  client;

    /**
     * What one run of the button handler resolved: the principal that sent the event and whether {@code currentView()} was present.
     */
    record Resolution(String principal, boolean viewPresent) {
    }

    /**
     * A dispatch of the push stream path that the security chain let through.
     */
    record StreamDispatch(DispatcherType dispatcherType, String viewId, String principal) {
    }

    /**
     * Records every dispatch of {@code /ui/push} that reaches it, i.e. that the security chain admitted.
     */
    static class StreamDispatchProbe
    {
        private final List<StreamDispatch> dispatches = new CopyOnWriteArrayList<>();

        List<StreamDispatch> dispatchesOf(String viewId)
        {
            return this.dispatches.stream()
                                  .filter(dispatch -> viewId.equals(dispatch.viewId()))
                                  .collect(Collectors.toList());
        }

        void record(HttpServletRequest request)
        {
            Principal principal = request.getUserPrincipal();
            this.dispatches.add(new StreamDispatch(request.getDispatcherType(), request.getParameter("view"), principal != null ? principal.getName() : null));
        }
    }

    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIInMemoryRepository
    @EnableReactUIServerPush
    @Import({AuthenticatedSecurityConfiguration.class, StreamDispatchProbeConfiguration.class})
    public static class TestApplication
    {
    }

    @Configuration
    public static class AuthenticatedSecurityConfiguration
    {
        @Bean
        SecurityFilterChain authenticatedFilterChain(HttpSecurity http) throws Exception
        {
            return http.authorizeHttpRequests(authorize -> authorize.anyRequest()
                                                                    .authenticated())
                       .httpBasic(Customizer.withDefaults())
                       .csrf(CsrfConfigurer::disable)
                       .build();
        }

        @Bean
        UserDetailsService users()
        {
            return new InMemoryUserDetailsManager(User.withUsername(ALICE)
                                                      .password("{noop}" + ALICE_SECRET)
                                                      .roles("USER")
                                                      .build(),
                                                  User.withUsername(BOB)
                                                      .password("{noop}" + BOB_SECRET)
                                                      .roles("USER")
                                                      .build());
        }
    }

    @Configuration
    public static class StreamDispatchProbeConfiguration
    {
        @Bean
        StreamDispatchProbe streamDispatchProbe()
        {
            return new StreamDispatchProbe();
        }

        @Bean
        FilterRegistrationBean<Filter> streamDispatchProbeFilter(StreamDispatchProbe probe)
        {
            Filter filter = (request, response, chain) ->
            {
                probe.record((HttpServletRequest) request);
                chain.doFilter(request, response);
            };
            FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>(filter);
            registration.addUrlPatterns("/ui/push");
            registration.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ASYNC);
            // the default order (lowest precedence) places it after the security chain, so it sees only what the chain admitted
            return registration;
        }
    }

    @BeforeEach
    public void registerPage()
    {
        this.client = new RealHttpReactUIClient(this.port);
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addNewComponent(childFactory -> childFactory.newStreamingText()
                                                                                                                                                .withName("reply")
                                                                                                                                                .withText("waiting"))
                                                                                                   .addNewComponent(childFactory -> childFactory.newButton()
                                                                                                                                                .withName("Ask")
                                                                                                                                                .onClick(this::pushThePrincipalName))));
    }

    private void pushThePrincipalName()
    {
        String principal = SecurityContextHolder.getContext()
                                                .getAuthentication()
                                                .getName();
        Optional<PushView> view = this.serverPush.currentView();
        this.resolutions.add(new Resolution(principal, view.isPresent()));
        view.ifPresent(pushView -> pushView.appendText("reply", principal));
    }

    @Test
    public void theStreamIsRefusedByTheSecurityChainWithoutValidCredentials() throws Exception
    {
        try (RealHttpSseStream stream = this.client.openStream(newViewId(), NO_CREDENTIALS))
        {
            assertRefusedByBasicAuthentication(stream);
        }
        try (RealHttpSseStream stream = this.client.openStream(newViewId(), basicCredentials(ALICE, "wrong-secret")))
        {
            assertRefusedByBasicAuthentication(stream);
        }
    }

    @Test
    public void anAuthenticatedStreamOpensAndReceivesThePushOfItsOwnEvent() throws Exception
    {
        JsonNode askTarget = this.client.onlyOnClickTarget(basicCredentials(ALICE, ALICE_SECRET));
        String viewId = newViewId();
        try (RealHttpSseStream stream = this.openOpenedStream(viewId, ALICE, ALICE_SECRET))
        {
            assertEquals(200, this.client.postEvent(askTarget, viewId, basicCredentials(ALICE, ALICE_SECRET)));

            assertEquals(List.of(new Resolution(ALICE, true)), this.resolutions);
            assertPush(stream.awaitFrame(TIMEOUT), 1, ALICE);
        }
    }

    @Test
    public void anEventOfAnotherPrincipalCarryingTheViewIdResolvesNoViewAndPushesNothingToIt() throws Exception
    {
        JsonNode askTarget = this.client.onlyOnClickTarget(basicCredentials(ALICE, ALICE_SECRET));
        String aliceViewId = newViewId();
        try (RealHttpSseStream aliceStream = this.openOpenedStream(aliceViewId, ALICE, ALICE_SECRET))
        {
            assertEquals(200, this.client.postEvent(askTarget, aliceViewId, basicCredentials(BOB, BOB_SECRET)));
            assertEquals(List.of(new Resolution(BOB, false)), this.resolutions, "bob's event must not resolve alice's view");

            // alice's own event afterwards: had bob's event pushed to her view, its frame would arrive first, as seq 1 naming bob
            assertEquals(200, this.client.postEvent(askTarget, aliceViewId, basicCredentials(ALICE, ALICE_SECRET)));
            assertPush(aliceStream.awaitFrame(TIMEOUT), 1, ALICE);
        }
    }

    @Test
    public void aStreamCompletedAtItsMaxAgeIsAsyncDispatchedThroughTheSecurityChainAsItsPrincipal() throws Exception
    {
        String viewId = newViewId();
        try (RealHttpSseStream stream = this.openOpenedStream(viewId, ALICE, ALICE_SECRET))
        {
            List<Frame> framesBeforeEnd = stream.awaitEndOfStream(Duration.ofSeconds(20));
            assertTrue(framesBeforeEnd.stream()
                                      .noneMatch(frame -> frame.event()
                                                               .startsWith("<")),
                       "the server must end the stream cleanly: " + framesBeforeEnd);
        }
        assertEquals(List.of(new StreamDispatch(DispatcherType.REQUEST, viewId, ALICE), new StreamDispatch(DispatcherType.ASYNC, viewId, ALICE)),
                     this.streamDispatchProbe.dispatchesOf(viewId));
    }

    private RealHttpSseStream openOpenedStream(String viewId, String user, String password) throws IOException, InterruptedException
    {
        RealHttpSseStream stream = this.client.openStream(viewId, basicCredentials(user, password));
        assertEquals(200, stream.statusCode());
        Frame open = stream.awaitFrame(TIMEOUT);
        assertEquals("open", open.event());
        assertEquals(viewId, json(open.data()).path("view")
                                              .asText());
        return stream;
    }

    private static void assertRefusedByBasicAuthentication(RealHttpSseStream stream)
    {
        assertEquals(401, stream.statusCode());
        // the refusal is the security chain's own challenge, not some other 401
        assertTrue(stream.header("WWW-Authenticate")
                         .startsWith("Basic"),
                   stream.header("WWW-Authenticate"));
    }

    private static void assertPush(Frame frame, int expectedSeq, String expectedText) throws IOException
    {
        assertEquals("push", frame.event(), "expected a push frame, got " + frame);
        JsonNode data = json(frame.data());
        assertEquals("appendText", data.path("kind")
                                       .asText());
        assertEquals("reply", data.path("name")
                                  .asText());
        assertEquals(expectedText, data.path("text")
                                       .asText());
        assertEquals(expectedSeq, data.path("seq")
                                      .asInt());
    }

    private static String newViewId()
    {
        return "real-http-" + UUID.randomUUID();
    }
}
