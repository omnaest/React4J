package org.omnaest.react4j.formcontextkey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.omnaest.react4j.component.form.internal.ContextIdConflictWarnings;
import org.omnaest.react4j.component.form.lint.ContextIdConflictLint;
import org.omnaest.react4j.service.ReactUIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.web.servlet.MockMvc;

/**
 * plan-372 e71534a5 (O4), AC4, the render-time half through the real {@code GET /ui}: a real log appender is attached to the logger of the warning, so what is
 * asserted is the line production writes. Once per context id per JVM across repeated renders, none for a clean screen, and the response is the same whether or
 * not anything was logged.
 */
@SpringBootTest(classes = FormContextKeyEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class ContextIdConflictWarningEndToEndTest
{
    private static final String     LOGGER_NAME = ContextIdConflictWarnings.class.getName();

    private final CapturingAppender appender    = new CapturingAppender();
    private LoggerContext           context;

    @Autowired
    private MockMvc                 mockMvc;

    @Autowired
    private ReactUIService          reactUIService;

    @BeforeEach
    public void captureTheLog()
    {
        ContextIdConflictWarnings.forgetAll();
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
        ContextIdConflictWarnings.forgetAll();
    }

    private void createScreen(String keyB, String initialB)
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newComposite()
                                                                                                   .addComponent(factory.newCard()
                                                                                                                        .withContent(factory.newForm()
                                                                                                                                            .withUIContext((f, uiContext, initialData) ->
                                                                                                                                            {
                                                                                                                                                var field = uiContext.getFirstDocument()
                                                                                                                                                                     .getField("name");
                                                                                                                                                initialData.setFieldValue(field, "Alice");
                                                                                                                                                f.addInputField(input -> input.attachToField(field));
                                                                                                                                            })))
                                                                                                   .addComponent(factory.newCard()
                                                                                                                        .withContent(this.formB(factory, keyB, initialB)))));
    }

    private org.omnaest.react4j.component.form.Form formB(org.omnaest.react4j.domain.UIComponentFactory factory, String key, String initial)
    {
        org.omnaest.react4j.component.form.Form form = factory.newForm()
                                                              .withUIContext((f, uiContext, initialData) ->
                                                              {
                                                                  var field = uiContext.getFirstDocument()
                                                                                       .getField("name");
                                                                  initialData.setFieldValue(field, initial);
                                                                  f.addInputField(input -> input.attachToField(field));
                                                              });
        return key != null ? form.withContextKey(key) : form;
    }

    private String ui() throws Exception
    {
        return this.mockMvc.perform(get("/ui"))
                           .andExpect(status().isOk())
                           .andReturn()
                           .getResponse()
                           .getContentAsString();
    }

    @Test
    public void testAConflictingScreenLogsOneWarnPerIdAcrossRepeatedRendersAndTheOutputIsTheSame() throws Exception
    {
        this.createScreen(null, "Bob");

        String first = this.ui();
        String second = this.ui();
        this.ui();

        List<String> warnings = this.appender.warnings();
        assertEquals(1, warnings.size(), "once per id per JVM, however often the screen is rendered: " + warnings);
        assertTrue(warnings.get(0)
                           .contains("'cardimpl.formimpl'"),
                   "names the shared id: " + warnings.get(0));
        assertTrue(warnings.get(0)
                           .contains("Form.withContextKey"),
                   "and the remedy: " + warnings.get(0));
        assertEquals(first, second, "the output never depends on the lint");
        assertTrue(first.contains("\"Alice\"") && first.contains("\"Bob\""), "and drops nothing: both forms' initial data are on the wire");
        assertEquals(1, ContextIdConflictLint.findingsIn(first)
                                             .size(),
                     "the helper reports the same single conflict");
    }

    @Test
    public void testAFreshMemoryLogsTheSameIdAgain() throws Exception
    {
        this.createScreen(null, "Bob");
        this.ui();
        ContextIdConflictWarnings.forgetAll();
        this.ui();

        assertEquals(2, this.appender.warnings()
                                     .size(),
                     "the once-only behaviour is the memory's, not a suppression for good");
    }

    @Test
    public void testAScreenWithEqualDataOnOneSharedIdLogsNothing() throws Exception
    {
        this.createScreen(null, "Alice");

        this.ui();

        assertEquals(List.of(), this.appender.warnings(), "equal values are one piece of data (the AutonomyCore shape)");
    }

    @Test
    public void testAScreenWhoseFormsHaveDistinctKeysLogsNothing() throws Exception
    {
        this.createScreen("record-b", "Bob");

        this.ui();

        assertEquals(List.of(), this.appender.warnings());
    }

    /**
     * Collects the formatted message of every WARN event it receives
     */
    private static final class CapturingAppender extends AbstractAppender
    {
        private final List<String> warnings = new CopyOnWriteArrayList<>();

        CapturingAppender()
        {
            super("ContextIdConflictCapture", null, null, true, Property.EMPTY_ARRAY);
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
