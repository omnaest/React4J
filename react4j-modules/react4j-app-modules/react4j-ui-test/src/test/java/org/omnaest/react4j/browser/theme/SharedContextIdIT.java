package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.MockApplication;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Plan-372 e71534a5 (O2 and O3), acceptance criterion 2, in a real browser: four {@code Card>Form} pairs under one page, each form holding one text input with
 * an initial value the server put into its UI context.
 * <ul>
 * <li>The first two forms have no context key, so both carry the server-derived id {@code cardimpl.formimpl} (the RecycleWater shape) and hold distinct field
 * keys. The client used to keep the first form's data and drop the second's, so the second input was empty. It now merges the keys (O2).</li>
 * <li>The last two forms call {@code Form#withContextKey} and hold the SAME field name with different values; only distinct ids keep their values apart (O3).</li>
 * </ul>
 * The value is read from the input element the browser draws, never from anything the server wrote. Without a fix the second input of the first pair shows an
 * empty value, which the test would report; the assertion on the first input proves that the test can tell a shown value from an empty one.
 */
@Tag("browser")
@SpringBootTest(classes = MockApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.SHARED_CONTEXT_PROFILE, ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE})
public class SharedContextIdIT extends ThemeBrowserSupport
{
    private static final String SETTLED_JS = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private void open()
    {
        this.page.setViewportSize(1280, 900);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator("h1.react4j-page-title")
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
    }

    private String shown(String label)
    {
        return this.page.getByLabel(label, new Page.GetByLabelOptions().setExact(true))
                        .inputValue();
    }

    @Test
    public void testTwoFormsThatShareTheDerivedIdAndHoldDistinctKeysBothShowTheirInitialValues()
    {
        this.open();

        assertEquals(SectionWalkingSkeletonUI.SHARED_FIRST_VALUE, this.shown(SectionWalkingSkeletonUI.SHARED_FIRST_LABEL));
        assertEquals(SectionWalkingSkeletonUI.SHARED_SECOND_VALUE, this.shown(SectionWalkingSkeletonUI.SHARED_SECOND_LABEL), "the second form's initial data must not be dropped");
    }

    @Test
    public void testTwoFormsWithDistinctContextKeysShowTheirOwnValueForTheSameFieldName()
    {
        this.open();

        assertEquals(SectionWalkingSkeletonUI.KEYED_FIRST_VALUE, this.shown(SectionWalkingSkeletonUI.KEYED_FIRST_LABEL));
        assertEquals(SectionWalkingSkeletonUI.KEYED_SECOND_VALUE, this.shown(SectionWalkingSkeletonUI.KEYED_SECOND_LABEL));
    }

    @Test
    public void testTypingIntoOneKeyedFormDoesNotChangeTheOther()
    {
        this.open();
        Locator first = this.page.getByLabel(SectionWalkingSkeletonUI.KEYED_FIRST_LABEL, new Page.GetByLabelOptions().setExact(true));

        first.fill("edited");

        assertEquals("edited", first.inputValue());
        assertEquals(SectionWalkingSkeletonUI.KEYED_SECOND_VALUE, this.shown(SectionWalkingSkeletonUI.KEYED_SECOND_LABEL), "the other record is untouched");
        assertEquals(SectionWalkingSkeletonUI.SHARED_SECOND_VALUE, this.shown(SectionWalkingSkeletonUI.SHARED_SECOND_LABEL));
    }
}
