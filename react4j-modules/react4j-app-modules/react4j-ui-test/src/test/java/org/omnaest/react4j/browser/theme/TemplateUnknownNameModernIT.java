package org.omnaest.react4j.browser.theme;

import org.junit.jupiter.api.Tag;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.TemplateGalleryUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Plan-372 D1: the index of the template gallery under the default MODERN preset, started with a name no template carries as
 * {@code react4j.template}: the index plus a visible message, no failure.
 *
 * @see TemplateIndexChecks
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = TemplateGalleryUI.TEMPLATE_PROPERTY
                                                                                                           + "=no-such-template")
@ActiveProfiles({TemplateGalleryUI.PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class TemplateUnknownNameModernIT extends TemplateIndexChecks
{
    @Override
    protected String unknownTemplateName()
    {
        return "no-such-template";
    }
}
