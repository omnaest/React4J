package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.TemplateGalleryUI;
import org.omnaest.react4j.template.CrudListTemplate;
import org.omnaest.react4j.template.DashboardTemplate;
import org.omnaest.react4j.template.LoginSetupTemplate;
import org.omnaest.react4j.template.MasterDetailTemplate;
import org.omnaest.react4j.template.SettingsTemplate;
import org.omnaest.react4j.template.Template;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Plan-372 D1, acceptance criterion 3: the index page of the template gallery ({@link TemplateGalleryUI}) in a real browser. The subclass supplies the Spring
 * context (profile {@code templates}) and says whether it also sets {@code react4j.template} to a name no template carries. In both cases the index lists
 * every template by name and intent; in the second case it also shows the message naming the unknown template, and in the first it must not.
 */
abstract class TemplateIndexChecks extends ThemeBrowserSupport
{
    private static final String SETTLED_JS = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    /**
     * The unknown template name the context is started with, or {@code null} when the property is not set at all
     */
    protected abstract String unknownTemplateName();

    @Test
    public void testTheIndexListsEveryTemplateWithItsIntent()
    {
        this.open();

        assertEquals(TemplateGalleryUI.INDEX_TITLE, this.page.locator("h1")
                                                             .innerText());
        assertEquals(1, this.page.locator("main")
                                 .count(),
                     "exactly one main landmark");
        // the five templates written down by name, not read from the registry, so that a template left out of the registry is red (plan-372 K7a1)
        List<Class<?>> templates = List.of(LoginSetupTemplate.class, MasterDetailTemplate.class, CrudListTemplate.class, DashboardTemplate.class, SettingsTemplate.class);
        assertEquals(templates.size(), this.page.locator("main li")
                                                .count(),
                     "one entry per template");
        for (Class<?> templateClass : templates)
        {
            Template template = templateClass.getAnnotation(Template.class);
            Locator entry = this.page.locator("main li", new Page.LocatorOptions().setHasText(template.name()));
            assertEquals(1, entry.count(), "the list has exactly one entry naming " + template.name());
            assertTrue(entry.innerText()
                            .contains(template.intent()),
                       "the entry for " + template.name() + " carries its intent, but reads: " + entry.innerText());
        }
        assertEquals(0, this.page.locator("main form")
                                 .count(),
                     "the index renders no template, in particular not the login form");
    }

    @Test
    public void testTheUnknownTemplateMessageIsShownExactlyWhenANameWasGivenThatNoTemplateCarries()
    {
        this.open();

        Locator message = this.page.locator("main .alert", new Page.LocatorOptions().setHasText(TemplateGalleryUI.UNKNOWN_MESSAGE));
        if (this.unknownTemplateName() == null)
        {
            assertEquals(0, message.count(), "no unknown template message without a template name");
        }
        else
        {
            assertEquals(1, message.count(), "the unknown template message is visible");
            assertTrue(message.innerText()
                              .contains(TemplateGalleryUI.UNKNOWN_MESSAGE + this.unknownTemplateName()),
                       "the message names the unknown template: " + message.innerText());
        }
    }

    private void open()
    {
        this.page.setViewportSize(1280, 900);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator("h1.react4j-page-title")
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
    }
}
