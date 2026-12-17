package org.omnaest.react4j.browser.theme;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.ReducedMotion;

/**
 * Plan-372 section 39 (K9 fix round 1, F1): the gate of {@code Form.ButtonFormElement#withDisabledUntilChecked} in a real browser, on MODERN, TABLER and stock
 * Bootstrap, light and dark (stock dark through the attribute {@code data-bs-theme}, see {@link #extraColorModes()}). The fixture is the "Record" form of
 * {@value SectionWalkingSkeletonUI#CONTROLS_PROFILE}: the button "Delete record" is gated by the acknowledgement checkbox.
 * <ul>
 * <li>The button is disabled (the native attribute, and visibly so) until the box is ticked, enabled as soon as it is ticked and disabled again when it is unticked,
 * at 1280 and at 400, and none of this sends a request to the server.</li>
 * <li>While it is disabled the button is described by the label of the checkbox (accessible description), its accessible name stays its text, every id reference
 * resolves; once enabled it carries no such description.</li>
 * <li>The server side check stays the second line: the event of a legitimate click replayed on the wire with the acknowledgement unticked (a bypass of the gate) is
 * answered with the validation message, the legitimate one with the confirmation. (Enter in a field is covered by {@code Form.gate.test.tsx}: a form with two text
 * fields has no implicit submission in a browser, so no browser test of it can fail.)</li>
 * </ul>
 * Every limb has a negative control in this class (testing P13): the probe, run on a page made to violate the property, must report it.
 */
abstract class FormGateChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH   = 1280;
    static final int            PHONE_WIDTH     = 400;
    static final int            VIEWPORT_HEIGHT = 900;

    private static final String NO_MOTION_STYLE = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                  + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS      = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    protected abstract String expectedThemeSheet();

    /** Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element. */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    // ---- freshness

    @Test
    public void testTheServedBundleHoldsTheGate()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        assertTrue(script.contains("disabledUntilChecked"), "freshness: the served bundle " + bundle.group(1) + " lacks 'disabledUntilChecked', a stale bundle was served");
    }

    // ---- the gate

    @Test
    public void testTheButtonIsDisabledUntilTheBoxIsTickedAndDisabledAgainWhenItIsUntickedAtBothWidthsWithoutARoundTrip()
    {
        this.checkEverywhere(DESKTOP_WIDTH, this::gateViolations);
        this.checkEverywhere(PHONE_WIDTH, this::gateViolations);
    }

    @Test
    public void testTheDisabledButtonIsDescribedByTheLabelOfTheCheckboxAndKeepsItsNameAndTheEnabledOneIsNot()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            Locator button = this.deleteButton();
            Locator box = this.acknowledgement();

            assertThat(button).isDisabled();
            assertThat(button).hasAccessibleName(SectionWalkingSkeletonUI.CONTROLS_DELETE);
            assertThat(button).hasAccessibleDescription(SectionWalkingSkeletonUI.CONTROLS_ACK_LABEL);
            assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "every id reference resolves while the button is disabled (" + width + ")");
            assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page), "no duplicate id (" + width + ")");

            box.check();
            assertThat(button).isEnabled();
            assertThat(button).hasAccessibleName(SectionWalkingSkeletonUI.CONTROLS_DELETE);
            assertThat(button).hasAccessibleDescription("");
            assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "every id reference resolves while the button is enabled (" + width + ")");

            box.uncheck();
            assertThat(button).isDisabled();
            assertThat(button).hasAccessibleDescription(SectionWalkingSkeletonUI.CONTROLS_ACK_LABEL);
        }
    }

    @Test
    public void testTheLabelTextStillTicksTheBoxWhenItIsTheDescriptionOfTheButton()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.locator("main label.form-check-label span#ack_label")
                 .click();
        assertTrue(this.acknowledgement()
                       .isChecked(),
                   "a click on the label text, which is now a span, ticks the box");
        assertThat(this.deleteButton()).isEnabled();
    }

    // ---- the second line: the server

    /**
     * The gate is a convenience of the client: React4J's own client also ignores a click on a button whose property says disabled, so removing the attribute in the
     * page cannot press it. The second line is therefore proven where a bypass really happens, on the wire: the event of a legitimate click (box ticked) is captured
     * and replayed with the acknowledgement unticked, which is what a hand-made request or a client without the gate sends. The server must answer with the validation
     * message, and answer the legitimate event with the confirmation.
     */
    @Test
    public void testAnEventSentWithTheGateBypassedIsStillAnsweredWithTheValidationMessageAndTheLegitimateOneIsConfirmed() throws Exception
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            List<String> bodies = new CopyOnWriteArrayList<>();
            this.page.onRequest(request ->
            {
                if (request.url()
                           .contains("/ui/event")
                    && request.postData() != null)
                {
                    bodies.add(request.postData());
                }
            });
            this.acknowledgement()
                .check();
            this.deleteButton()
                .click();
            assertThat(this.page.locator("main")
                                .getByText(SectionWalkingSkeletonUI.CONTROLS_DELETED)).isVisible();
            assertEquals(1, bodies.size(), "the legitimate click sent one event: " + bodies);

            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode legitimate = mapper.readTree(bodies.get(0));
            com.fasterxml.jackson.databind.JsonNode bypass = legitimate.deepCopy();
            int changed = untick(bypass);
            assertTrue(changed > 0, "the captured event carries the acknowledgement, so it can be replayed unticked: " + bodies.get(0));

            String confirmation = this.replay(mapper.writeValueAsString(legitimate));
            assertTrue(confirmation.contains(SectionWalkingSkeletonUI.CONTROLS_DELETED), "the legitimate event is confirmed by the server (" + width + "): " + confirmation);
            String refusal = this.replay(mapper.writeValueAsString(bypass));
            assertTrue(refusal.contains(SectionWalkingSkeletonUI.CONTROLS_NOT_ACKNOWLEDGED), "the bypassed event is refused by the server (" + width + "): " + refusal);
            assertFalse(refusal.contains(SectionWalkingSkeletonUI.CONTROLS_DELETED), "the bypassed event is not confirmed (" + width + "): " + refusal);
        }
    }

    private String replay(String body)
    {
        return this.page.request()
                        .post(this.baseUrl() + "/ui/event", com.microsoft.playwright.options.RequestOptions.create()
                                                                                                           .setHeader("Content-Type", "application/json")
                                                                                                           .setData(body))
                        .text();
    }

    /** Sets every field "ack" of the event to false and returns how many it changed. */
    private static int untick(com.fasterxml.jackson.databind.JsonNode node)
    {
        int changed = 0;
        if (node.isObject())
        {
            com.fasterxml.jackson.databind.node.ObjectNode object = (com.fasterxml.jackson.databind.node.ObjectNode) node;
            if (object.has("ack") && "true".equals(object.get("ack")
                                                         .asText()))
            {
                object.put("ack", "false");
                changed++;
            }
            for (java.util.Iterator<com.fasterxml.jackson.databind.JsonNode> it = object.elements(); it.hasNext();)
            {
                changed += untick(it.next());
            }
        }
        else if (node.isArray())
        {
            for (com.fasterxml.jackson.databind.JsonNode child : node)
            {
                changed += untick(child);
            }
        }
        return changed;
    }
    // ---- negative controls: the probe reports a page that violates the property

    @Test
    public void testTheGateProbeReportsAnEnabledButtonAMissingDescriptionAndADisabledStateThatCannotBeSeen()
    {
        this.openAt(DESKTOP_WIDTH);
        assertEquals(List.of(), this.stateViolations(false), "the control starts from a page that is fine");

        this.page.evaluate("text => Array.from(document.querySelectorAll('main .react4j-form-buttons button')).find(b => b.textContent.trim() === text).removeAttribute('disabled')",
                           SectionWalkingSkeletonUI.CONTROLS_DELETE);
        assertTrue(this.stateViolations(false)
                       .stream()
                       .anyMatch(violation -> violation.contains("not disabled")),
                   "a button that is enabled while the box is unticked is reported");

        this.openAt(DESKTOP_WIDTH);
        this.page.evaluate("text => Array.from(document.querySelectorAll('main .react4j-form-buttons button')).find(b => b.textContent.trim() === text).removeAttribute('aria-describedby')",
                           SectionWalkingSkeletonUI.CONTROLS_DELETE);
        assertTrue(this.stateViolations(false)
                       .stream()
                       .anyMatch(violation -> violation.contains("describ")),
                   "a disabled button without its description is reported");

        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main .react4j-form-buttons button:disabled { opacity: 1 !important; }"));
        assertTrue(this.stateViolations(false)
                       .stream()
                       .anyMatch(violation -> violation.contains("visibly")),
                   "a disabled button that looks like an enabled one is reported");

        this.openAt(DESKTOP_WIDTH);
        this.acknowledgement()
            .check();
        assertTrue(this.stateViolations(false)
                       .stream()
                       .anyMatch(violation -> violation.contains("not disabled")),
                   "an enabled button is a violation for the state 'unticked'");
        assertEquals(List.of(), this.stateViolations(true), "ticked box, enabled button, no description: fine");
    }

    // ---- probes

    private List<String> gateViolations()
    {
        List<String> violations = new ArrayList<>();
        List<String> requests = this.recordEventRequests();
        violations.addAll(this.stateViolations(false));

        this.acknowledgement()
            .check();
        this.page.waitForFunction("text => { const b = Array.from(document.querySelectorAll('main .react4j-form-buttons button')).find(b => b.textContent.trim() === text); return b && !b.disabled; }",
                                  SectionWalkingSkeletonUI.CONTROLS_DELETE);
        violations.addAll(this.stateViolations(true));

        this.acknowledgement()
            .uncheck();
        this.page.waitForFunction("text => { const b = Array.from(document.querySelectorAll('main .react4j-form-buttons button')).find(b => b.textContent.trim() === text); return b && b.disabled; }",
                                  SectionWalkingSkeletonUI.CONTROLS_DELETE);
        violations.addAll(this.stateViolations(false));
        if (!requests.isEmpty())
        {
            violations.add("ticking and unticking sent " + requests.size() + " request(s) to the server: " + requests);
        }
        return violations;
    }

    /**
     * The state of the gated button for the given state of the box: unticked means disabled, visibly disabled (a lower opacity than an enabled button) and described by
     * the label text of the box; ticked means enabled, with no description.
     */
    private List<String> stateViolations(boolean ticked)
    {
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> state = (java.util.Map<String, Object>) this.page.evaluate("""
                text => {
                  const buttons = Array.from(document.querySelectorAll('main .react4j-form-buttons button'));
                  const button = buttons.find(b => b.textContent.trim() === text);
                  const other = buttons.find(b => b !== button && !b.disabled);
                  const tokens = (button.getAttribute('aria-describedby') || '').split(/\\s+/).filter(Boolean);
                  return { disabled: button.disabled, opacity: parseFloat(getComputedStyle(button).opacity), otherOpacity: other ? parseFloat(getComputedStyle(other).opacity) : 1,
                    described: tokens.map(t => document.getElementById(t) ? document.getElementById(t).textContent.trim() : null) }; }
                """, SectionWalkingSkeletonUI.CONTROLS_DELETE);
        List<String> violations = new ArrayList<>();
        boolean disabled = Boolean.TRUE.equals(state.get("disabled"));
        @SuppressWarnings("unchecked")
        List<String> described = (List<String>) state.get("described");
        if (ticked)
        {
            if (disabled)
            {
                violations.add("the button is disabled although the box is ticked");
            }
            if (!described.isEmpty())
            {
                violations.add("the enabled button still carries a description: " + described);
            }
            return violations;
        }
        if (!disabled)
        {
            violations.add("the button is not disabled while the box is unticked");
        }
        if (((Number) state.get("opacity")).doubleValue() >= ((Number) state.get("otherOpacity")).doubleValue() - 0.01)
        {
            violations.add("the disabled button is not visibly different from an enabled one (opacity " + state.get("opacity") + " against " + state.get("otherOpacity") + ")");
        }
        if (!described.contains(SectionWalkingSkeletonUI.CONTROLS_ACK_LABEL))
        {
            violations.add("the disabled button is not described by the label of the checkbox, its description tokens resolve to " + described);
        }
        return violations;
    }

    // ---- plumbing

    private Locator deleteButton()
    {
        return this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SectionWalkingSkeletonUI.CONTROLS_DELETE)
                                                                               .setExact(true));
    }

    private Locator acknowledgement()
    {
        return this.page.getByLabel(SectionWalkingSkeletonUI.CONTROLS_ACK_LABEL, new Page.GetByLabelOptions().setExact(true));
    }

    private List<String> recordEventRequests()
    {
        List<String> requests = new CopyOnWriteArrayList<>();
        this.page.onRequest(request ->
        {
            if (request.url()
                       .contains("/ui/event"))
            {
                requests.add(request.method() + " " + request.url());
            }
        });
        return requests;
    }

    private interface Probe
    {
        List<String> violations();
    }

    private void checkEverywhere(int width, Probe probe)
    {
        List<String> violations = new ArrayList<>();
        List<String> modes = new ArrayList<>();
        modes.add(null);
        modes.addAll(this.extraColorModes());
        for (String mode : modes)
        {
            this.openAt(width);
            if (mode != null)
            {
                this.page.evaluate("mode => document.documentElement.setAttribute('data-bs-theme', mode)", mode);
            }
            violations.addAll(probe.violations()
                                   .stream()
                                   .map(violation -> "[" + this.expectedThemeSheet() + ", mode " + (mode == null ? "served" : mode) + ", width " + width + "] " + violation)
                                   .toList());
        }
        assertEquals(List.of(), violations);
    }

    private void openAt(int width)
    {
        this.page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
        this.page.setViewportSize(width, VIEWPORT_HEIGHT);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator("h1.react4j-page-title")
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(NO_MOTION_STYLE));
        this.page.evaluate("document.fonts.ready.then(() => true)");
    }
}
