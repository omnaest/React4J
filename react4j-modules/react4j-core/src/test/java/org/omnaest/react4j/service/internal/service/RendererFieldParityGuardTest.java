package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.i18n.UILocale;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.rendering.RenderableUIComponent;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.rendering.node.NodeRenderer;
import org.omnaest.react4j.domain.rendering.node.NodeRendererRegistry;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.push.ServerPushEnabledTestConfiguration;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.service.RendererFieldParityCases.ParityCase;
import org.omnaest.react4j.service.internal.service.RendererFieldParityClassification.Category;
import org.omnaest.react4j.service.internal.service.RendererFieldParityClassification.Entry;
import org.omnaest.react4j.service.internal.service.RendererFieldParityInventory.Property;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Renderer field parity guard (kanban fb604efe, plan-320 S28): the static HTML renderer and the React renderer are two independent hand written
 * implementations of the same node contract, and a node field can be honoured by one and ignored by the other with every test green. That happened for the
 * Breadcrumb {@code linkedId}, for the NavigationBar {@code linkedId}, {@code active}, {@code disabled} and {@code target}, and for 17 fields of seven
 * components (plan-320 S13). This guard compares the two field by field.
 * <ol>
 * <li><b>Inventory.</b> Every node class with a registered static HTML renderer, and every node class reachable from their serialised properties, with the
 * property set that the mapper of the production {@code /ui} endpoint actually serialises ({@link RendererFieldParityInventory}). Keyed by the serialised
 * class plus the property name, never by the node type string.</li>
 * <li><b>Classification.</b> Each key is BOTH, STRUCTURAL, BASELINE or KNOWN_STATIC_DIVERGENT ({@link RendererFieldParityClassification}); an unclassified
 * key, a stale key, a blank reason and a BASELINE count that differs from the committed constant fail by name.</li>
 * <li><b>Cases.</b> A BOTH key has a case ({@link RendererFieldParityCases}): the component built with the field and without it, and one selector (or text)
 * that must show in the output with the field and not without it. This test checks it on the real static renderer; the jest test in {@code react4j-core-ui}
 * checks it on the real React renderer.</li>
 * <li><b>Golden.</b> For the jest side, the cases' node JSON exactly as {@code GET /ui} answers it is written to {@link #GOLDEN_RELATIVE_PATH}. It is written
 * only when the system property {@value #CAPTURE_PROPERTY} is {@code true}; every ordinary run compares it and fails naming the command when it is stale.</li>
 * </ol>
 * Can it fail? Three controls, stated separately because each of them can pass while another does not: the predicate ({@link #testThePredicatesFlagTheirViolations}
 * feeds the check functions synthetic input), the denominator ({@link #testEveryPropertyOfEveryRegisteredNodeClassIsClassified} asserts and reports how many
 * classes and keys it looked at) and the real population (a property added to a real node class turns the guard red by name; shown by hand, not permanent).
 */
// server push enabled for the StreamingText case (plan-363), by a configuration outside @EnableReactUI's scan
@SpringBootTest(classes = {NodeRendererRegistrationKeyGuardTest.TestApplication.class, ServerPushEnabledTestConfiguration.class}, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class RendererFieldParityGuardTest
{
    /**
     * The system property that switches the golden file from compared to written
     */
    static final String                  CAPTURE_PROPERTY        = "react4j.parity.capture";

    /**
     * Relative to the module directory of {@code react4j-core}
     */
    static final String                  GOLDEN_RELATIVE_PATH    = "../react4j-core-ui/src/main/react/src/parity/renderer-field-parity-cases.json";

    static final String                  CAPTURE_COMMAND         = "mvn -o -f C:\\W\\workspace\\React4J\\react4j-modules\\react4j-core\\pom.xml test -Dtest=RendererFieldParityGuardTest -D"
                                                                   + CAPTURE_PROPERTY + "=true";

    private static final String          FRONTEND_PROJECT_MARKER = "../react4j-core-ui/src/main/react/package.json";

    private static final ObjectMapper    PLAIN_MAPPER            = new ObjectMapper();

    @Autowired
    private MockMvc                      mockMvc;

    @Autowired
    private ReactUIServiceImpl           reactUIService;

    @Autowired
    private UIComponentFactoryService    uiComponentFactoryService;

    @Autowired
    private RequestMappingHandlerAdapter requestMappingHandlerAdapter;

    // ------------------------------------------------------------------------------------------------------------------------------------------------
    // the classification
    // ------------------------------------------------------------------------------------------------------------------------------------------------

    /**
     * Every serialised property of every node class with a static renderer is classified, and nothing classified is stale. Also the DENOMINATOR control: it
     * asserts and reports how many classes and keys the inventory enumerated, so a guard that looked at nothing cannot pass.
     */
    @Test
    public void testEveryPropertyOfEveryRegisteredNodeClassIsClassified()
    {
        Set<Class<?>> registered = this.registeredStaticNodeClasses();
        RendererFieldParityInventory inventory = RendererFieldParityInventory.of(this.productionMapper(), registered);

        Map<String, Property> properties = inventory.propertiesByKey();
        Set<String> universalKeys = new TreeSet<>();
        Set<String> usedRules = new TreeSet<>();
        properties.forEach((key, property) ->
        {
            String rule = universalRuleOf(property);
            if (rule != null)
            {
                universalKeys.add(key);
                usedRules.add(rule);
            }
        });
        Set<String> rulesWithoutAKey = new TreeSet<>(RendererFieldParityClassification.UNIVERSAL_REASONS.keySet());
        rulesWithoutAKey.removeAll(usedRules);

        Map<String, Entry> declared = RendererFieldParityClassification.declared();
        Set<String> caseKeys = RendererFieldParityCases.all()
                                                       .stream()
                                                       .map(ParityCase::key)
                                                       .collect(Collectors.toCollection(TreeSet::new));

        Map<Category, Integer> perCategory = new EnumMap<>(Category.class);
        declared.values()
                .forEach(entry -> perCategory.merge(entry.category(), 1, Integer::sum));
        System.out.println("RendererFieldParityGuardTest denominator: " + registered.size() + " node classes with a registered static HTML renderer, "
                           + inventory.classes()
                                      .size()
                           + " node classes in the inventory, " + properties.size() + " serialised properties (" + universalKeys.size()
                           + " classified by the universal rules, " + declared.size() + " explicitly: " + perCategory + "), " + caseKeys.size() + " cases");

        assertTrue(registered.size() >= 35 && registered.size() <= 60, "denominator: the survey counted 41 node classes with a static renderer, the factory enumeration found " + registered.size());
        assertTrue(inventory.classes()
                            .size() >= registered.size(),
                   "denominator: the inventory cannot hold fewer classes than the registered ones");
        assertTrue(properties.size() >= 200 && properties.size() <= 500,
                   "denominator: the survey counted about 185 annotated fields plus the inherited ones, the inventory holds " + properties.size());
        assertTrue(properties.containsKey("CardNode#adjust") && properties.containsKey("NavigationBarNode.Entry#linkedId")
                   && properties.containsKey("TableNode.OptionsNode#size"),
                   "denominator: the components this guard was written for, including nested sub-nodes, must be in the inventory");

        List<String> problems = RendererFieldParityClassification.problems(properties.keySet(), universalKeys, rulesWithoutAKey, declared, caseKeys,
                                                                           RendererFieldParityClassification.BASELINE_COUNT);
        assertEquals(List.of(), problems, "the renderer field classification is incomplete or inconsistent. Classify each key in RendererFieldParityClassification#declared as "
                                          + "BOTH (and write its case in RendererFieldParityCases), STRUCTURAL (with the reason), BASELINE (and raise BASELINE_COUNT deliberately) or "
                                          + "KNOWN_STATIC_DIVERGENT (with the reason and its tracking card). See the class comments for the categories");
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------
    // the cases against the static renderer
    // ------------------------------------------------------------------------------------------------------------------------------------------------

    /**
     * Each case shows its field in the real static output with the field and not without it; a KNOWN_STATIC_DIVERGENT case shows it in neither, and turns
     * stale the moment the static renderer honours the field. Besides, the field has to reach the wire at all: the node JSON of the two variants differs in
     * the very property the case is keyed by.
     */
    @Test
    public void testEveryCaseShowsItsFieldInTheStaticOutputWithTheFieldAndNotWithoutIt() throws Exception
    {
        Map<String, Entry> declared = RendererFieldParityClassification.declared();
        List<ParityCase> cases = RendererFieldParityCases.all();
        assertFalse(cases.isEmpty(), "denominator: there are no cases");

        List<String> problems = new ArrayList<>();
        for (ParityCase parityCase : cases)
        {
            Rendered with = this.render(parityCase.with());
            Rendered without = this.render(parityCase.without());
            Entry entry = declared.get(parityCase.key());
            boolean staticHonoursTheField = entry == null || entry.category() != Category.KNOWN_STATIC_DIVERGENT;
            problems.addAll(caseProblems(parityCase, with.html, without.html, staticHonoursTheField));
            problems.addAll(wireProblems(parityCase, with.json, without.json));
        }
        assertEquals(List.of(), problems, "the static renderer and the case disagree");
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------
    // the golden file for the React side
    // ------------------------------------------------------------------------------------------------------------------------------------------------

    /**
     * The golden file holds exactly what {@code GET /ui} answers for every case, with and without the field. Written when {@value #CAPTURE_PROPERTY} is
     * {@code true}, compared otherwise.
     */
    @Test
    public void testTheGoldenFileForTheReactSideIsCurrent() throws Exception
    {
        Path golden = goldenPath();
        assertTrue(Files.isRegularFile(Path.of(moduleDirectory().toString(), FRONTEND_PROJECT_MARKER).normalize()),
                   "dead root: the frontend project of react4j-core-ui is not where this guard looks for it: " + Path.of(moduleDirectory().toString(), FRONTEND_PROJECT_MARKER).normalize());

        ObjectNode current = this.goldenContent();
        assertTrue(current.get("cases")
                          .size() >= 25,
                   "denominator: the golden file would hold " + current.get("cases")
                                                                       .size()
                                         + " cases");
        if (Boolean.getBoolean(CAPTURE_PROPERTY))
        {
            Files.createDirectories(golden.getParent());
            Files.write(golden, prettyPrint(current).getBytes(StandardCharsets.UTF_8));
            System.out.println("RendererFieldParityGuardTest captured " + current.get("cases")
                                                                                 .size()
                               + " cases into " + golden);
            return;
        }
        assertTrue(Files.isRegularFile(golden), "the golden file is missing: " + golden + ". Write it with: " + CAPTURE_COMMAND);
        JsonNode onDisk;
        try
        {
            onDisk = PLAIN_MAPPER.readTree(Files.readString(golden, StandardCharsets.UTF_8));
        }
        catch (IOException e)
        {
            throw new AssertionError("the golden file is not readable JSON: " + golden + " (" + e.getMessage() + "). Regenerate it with: " + CAPTURE_COMMAND, e);
        }
        if (!current.equals(onDisk))
        {
            throw new AssertionError("the golden file is stale: " + golden + " differs from what the cases render now (" + describeDifference(current, onDisk)
                                     + "). Regenerate it and commit the result with: " + CAPTURE_COMMAND);
        }
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------
    // can it fail: the predicate control, on synthetic input
    // ------------------------------------------------------------------------------------------------------------------------------------------------

    /**
     * The check functions flag an unclassified key, a stale key, a blank reason, a wrong BASELINE count, and a case whose selector matches both variants.
     */
    @Test
    public void testThePredicatesFlagTheirViolations()
    {
        Set<String> inventory = Set.of("AlphaNode#a", "AlphaNode#b", "AlphaNode#type");
        Set<String> universal = Set.of("AlphaNode#type");
        Map<String, Entry> good = new LinkedHashMap<>();
        good.put("AlphaNode#a", RendererFieldParityClassification.both());
        good.put("AlphaNode#b", RendererFieldParityClassification.baseline());
        Set<String> cases = Set.of("AlphaNode#a");

        assertEquals(List.of(), RendererFieldParityClassification.problems(inventory, universal, Set.of(), good, cases, 1), "control: a complete classification is clean");

        Map<String, Entry> unclassified = new LinkedHashMap<>(good);
        unclassified.remove("AlphaNode#b");
        assertSingleProblem(RendererFieldParityClassification.problems(inventory, universal, Set.of(), unclassified, cases, 0), "unclassified: AlphaNode#b");

        Map<String, Entry> stale = new LinkedHashMap<>(good);
        stale.put("GoneNode#x", RendererFieldParityClassification.structural("reason"));
        assertSingleProblem(RendererFieldParityClassification.problems(inventory, universal, Set.of(), stale, cases, 1), "stale: GoneNode#x");

        Map<String, Entry> blank = new LinkedHashMap<>(good);
        blank.put("AlphaNode#b", RendererFieldParityClassification.structural("  "));
        assertSingleProblem(RendererFieldParityClassification.problems(inventory, universal, Set.of(), blank, cases, 0), "blank reason: AlphaNode#b");

        assertSingleProblem(RendererFieldParityClassification.problems(inventory, universal, Set.of(), good, cases, 2), "BASELINE count: 1 keys");
        assertSingleProblem(RendererFieldParityClassification.problems(inventory, universal, Set.of(), good, cases, 0), "BASELINE count: 1 keys");

        Map<String, Entry> noCard = new LinkedHashMap<>(good);
        noCard.put("AlphaNode#b", RendererFieldParityClassification.knownStaticDivergent("reason", " "));
        assertSingleProblem(RendererFieldParityClassification.problems(inventory, universal, Set.of(), noCard, Set.of("AlphaNode#a", "AlphaNode#b"), 0),
                            "no tracking card: AlphaNode#b");

        assertSingleProblem(RendererFieldParityClassification.problems(inventory, universal, Set.of(), good, Set.of(), 1), "BOTH without a case: AlphaNode#a");
        assertSingleProblem(RendererFieldParityClassification.problems(inventory, universal, Set.of("nowhere"), good, cases, 1), "stale universal rule");

        ParityCase bothMatch = new ParityCase("AlphaNode#a", "a.x", null, null, null);
        assertSingleProblem(caseProblems(bothMatch, "<a class=\"x\">1</a>", "<a class=\"x\">1</a>", true), "does not discriminate");
        assertSingleProblem(caseProblems(bothMatch, "<b>1</b>", "<b>1</b>", true), "does not show the field");
        assertEquals(List.of(), caseProblems(bothMatch, "<a class=\"x\">1</a>", "<a>1</a>", true), "control: a discriminating selector is clean");
        assertSingleProblem(caseProblems(bothMatch, "<a class=\"x\">1</a>", "<a>1</a>", false), "divergence is gone");
        assertEquals(List.of(), caseProblems(bothMatch, "<a>1</a>", "<a>1</a>", false), "control: a pinned divergence is clean");

        ParityCase textMatch = new ParityCase("AlphaNode#a", null, "zqtext", null, null);
        assertSingleProblem(caseProblems(textMatch, "<p>zqtext</p>", "<p>zqtext</p>", true), "does not discriminate");
        assertEquals(List.of(), caseProblems(textMatch, "<p>zqtext</p>", "<p></p>", true), "control: a discriminating text is clean");

        assertSingleProblem(caseProblems(new ParityCase("AlphaNode#a", "a:contains(x)", null, null, null), "<a>x</a>", "<a></a>", true), "outside the selector grammar");
        assertSingleProblem(caseProblems(new ParityCase("AlphaNode#a", "a, b", null, null, null), "<a>x</a>", "<a></a>", true), "outside the selector grammar");
        assertSingleProblem(caseProblems(new ParityCase("AlphaNode#a", null, "zq-text", null, null), "<a>zq-text</a>", "<a></a>", true), "not alphanumeric");
        assertEquals(List.of(),
                     caseProblems(new ParityCase("AlphaNode#a", "li.dropdown > a:not(.disabled)[href=\"#zq1\"]", null, null, null), "<ul><li class=\"dropdown\"><a href=\"#zq1\">x</a></li></ul>",
                                  "<ul></ul>", true),
                     "control: the grammar accepts what the cases use");
    }

    /**
     * Every selector the cases use is inside the grammar that the browser's {@code querySelector} and jsoup agree on, and every key has exactly one case.
     */
    @Test
    public void testEveryCaseUsesAKeyOnceAndASelectorInsideTheGrammar()
    {
        List<ParityCase> cases = RendererFieldParityCases.all();
        List<String> keys = cases.stream()
                                 .map(ParityCase::key)
                                 .collect(Collectors.toList());
        assertEquals(new TreeSet<>(keys).size(), keys.size(), "a key has more than one case: " + keys);
        for (ParityCase parityCase : cases)
        {
            assertTrue((parityCase.selector() == null) != (parityCase.text() == null), parityCase.key() + " must have exactly one of selector and text");
            assertEquals(List.of(), grammarProblems(parityCase), parityCase.key());
        }
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------
    // the pure checks
    // ------------------------------------------------------------------------------------------------------------------------------------------------

    static List<String> caseProblems(ParityCase parityCase, String htmlWith, String htmlWithout, boolean staticHonoursTheField)
    {
        List<String> problems = new ArrayList<>(grammarProblems(parityCase));
        if (!problems.isEmpty())
        {
            return problems;
        }
        boolean shownWith = shows(parityCase, htmlWith);
        boolean shownWithout = shows(parityCase, htmlWithout);
        String what = parityCase.selector() != null ? "selector '" + parityCase.selector() + "'" : "text '" + parityCase.text() + "'";
        if (shownWithout)
        {
            problems.add(parityCase.key() + ": " + what + " does not discriminate, it shows in the static output WITHOUT the field as well: " + abbreviate(htmlWithout));
        }
        if (staticHonoursTheField && !shownWith)
        {
            problems.add(parityCase.key() + ": the static renderer does not show the field: " + what + " does not show in the output with it: " + abbreviate(htmlWith)
                         + " (a real static side divergence: reclassify KNOWN_STATIC_DIVERGENT with a tracking card, do not fix the renderer in this guard)");
        }
        if (!staticHonoursTheField && shownWith)
        {
            problems.add(parityCase.key() + ": the divergence is gone, the static renderer shows the field now (" + what + "): reclassify BOTH and lower the divergence list");
        }
        return problems;
    }

    static List<String> grammarProblems(ParityCase parityCase)
    {
        List<String> problems = new ArrayList<>();
        if (parityCase.selector() != null && !RendererFieldParityCases.SELECTOR_GRAMMAR.matcher(parityCase.selector())
                                                                                       .matches())
        {
            problems.add(parityCase.key() + ": selector '" + parityCase.selector() + "' is outside the selector grammar shared with the browser's querySelector");
        }
        if (parityCase.text() != null && !parityCase.text()
                                                    .matches("[A-Za-z0-9]+"))
        {
            problems.add(parityCase.key() + ": text '" + parityCase.text() + "' is not alphanumeric (the static output is HTML escaped)");
        }
        return problems;
    }

    private static boolean shows(ParityCase parityCase, String html)
    {
        Document document = Jsoup.parseBodyFragment(html);
        return parityCase.selector() != null ? !document.select(parityCase.selector())
                                                        .isEmpty()
                : document.text()
                          .contains(parityCase.text());
    }

    /**
     * The case is keyed by {@code Owner#property}; the node JSON of its two variants has to differ in that property, wherever in the tree it sits, or the case
     * does not exercise the field it claims to.
     */
    private static List<String> wireProblems(ParityCase parityCase, JsonNode with, JsonNode without)
    {
        String property = parityCase.key()
                                    .substring(parityCase.key()
                                                         .indexOf('#')
                                               + 1);
        List<JsonNode> valuesWith = valuesOf(with, property);
        List<JsonNode> valuesWithout = valuesOf(without, property);
        if (valuesWith.equals(valuesWithout))
        {
            return List.of(parityCase.key() + ": the node JSON of the two variants holds the same values for the property '" + property + "' (" + valuesWith
                           + "): the case does not exercise the field it is keyed by");
        }
        return List.of();
    }

    private static List<JsonNode> valuesOf(JsonNode tree, String property)
    {
        List<JsonNode> values = new ArrayList<>();
        if (tree.isObject())
        {
            tree.fields()
                .forEachRemaining(field ->
                {
                    if (field.getKey()
                             .equals(property))
                    {
                        values.add(field.getValue());
                    }
                    values.addAll(valuesOf(field.getValue(), property));
                });
        }
        else if (tree.isArray())
        {
            tree.forEach(element -> values.addAll(valuesOf(element, property)));
        }
        return values;
    }

    private static void assertSingleProblem(List<String> problems, String expectedFragment)
    {
        assertEquals(1, problems.size(), "expected exactly one problem containing '" + expectedFragment + "' but got " + problems);
        assertTrue(problems.get(0)
                           .contains(expectedFragment),
                   "expected a problem containing '" + expectedFragment + "' but got " + problems);
    }

    private static String universalRuleOf(Property property)
    {
        if (property.name()
                    .equals("type")
            || property.declaredByAbstractNode())
        {
            return RendererFieldParityClassification.UNIVERSAL_REASONS.containsKey(property.name()) ? property.name() : null;
        }
        return null;
    }

    private static String abbreviate(String html)
    {
        String compact = html.replaceAll("\\s+", " ")
                             .trim();
        return compact.length() <= 300 ? compact : compact.substring(0, 300) + "...";
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------
    // rendering through the real pipeline
    // ------------------------------------------------------------------------------------------------------------------------------------------------

    private static final class Rendered
    {
        private final String   html;
        private final JsonNode json;

        Rendered(String html, JsonNode json)
        {
            this.html = html;
            this.json = json;
        }
    }

    /**
     * The component as the default root, then the node tree the frontend receives for it from the real {@code GET /ui}, and the static HTML render of the
     * very same root. One root, so that the JSON the React renderer is given and the HTML the static renderer produced are the same page.
     */
    private Rendered render(UIComponentFactoryFunction component) throws Exception
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(component));
        // the response declares no charset, so MockMvc would decode the UTF-8 body as ISO-8859-1; a browser reads UTF-8
        String json = this.mockMvc.perform(get("/ui"))
                                  .andExpect(status().isOk())
                                  .andReturn()
                                  .getResponse()
                                  .getContentAsString(StandardCharsets.UTF_8);
        String html = this.reactUIService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);
        return new Rendered(html, PLAIN_MAPPER.readTree(json));
    }

    private ObjectNode goldenContent() throws Exception
    {
        ObjectNode root = PLAIN_MAPPER.createObjectNode();
        root.put("about", "Written by react4j-core RendererFieldParityGuardTest, read by the jest test in this directory. For every case: the node JSON that GET /ui answers for the "
                          + "component built with the field and without it, and what must be visible in the rendered output. Never edit by hand; regenerate with the capture command.");
        root.put("captureCommand", CAPTURE_COMMAND);
        ArrayNode cases = root.putArray("cases");
        Map<String, ParityCase> byKey = new TreeMap<>();
        RendererFieldParityCases.all()
                                .forEach(parityCase -> byKey.put(parityCase.key(), parityCase));
        Map<String, Entry> declared = RendererFieldParityClassification.declared();
        for (ParityCase parityCase : byKey.values())
        {
            ObjectNode node = cases.addObject();
            node.put("key", parityCase.key());
            node.put("classification", Optional.ofNullable(declared.get(parityCase.key()))
                                               .map(entry -> entry.category()
                                                                  .name())
                                               .orElse("UNCLASSIFIED"));
            node.put("selector", parityCase.selector());
            node.put("text", parityCase.text());
            node.set("with", this.render(parityCase.with()).json);
            node.set("without", this.render(parityCase.without()).json);
        }
        return root;
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------
    // the inventory's inputs
    // ------------------------------------------------------------------------------------------------------------------------------------------------

    /**
     * The mapper of the real {@code /ui} endpoint: the one of the Jackson message converter that the MVC handler adapter writes the response with.
     */
    private ObjectMapper productionMapper()
    {
        for (HttpMessageConverter<?> converter : this.requestMappingHandlerAdapter.getMessageConverters())
        {
            if (converter instanceof MappingJackson2HttpMessageConverter)
            {
                return ((MappingJackson2HttpMessageConverter) converter).getObjectMapper();
            }
        }
        throw new IllegalStateException("the MVC handler adapter has no Jackson message converter, so the mapper of /ui cannot be read");
    }

    /**
     * The node classes with a registered static HTML renderer, collected the way {@code NodeRendererRegistrationKeyGuardTest} collects registrations (every
     * argument free {@code new*} method of the real component factory) plus the walk into sub components that {@code ReactUIServiceImpl} does when it collects
     * renderers, from the components that only have sub components once they are configured.
     */
    private Set<Class<?>> registeredStaticNodeClasses()
    {
        UIComponentFactory factory = this.uiComponentFactoryService.newInstanceFor(UILocale.of(Locale.ENGLISH));
        Set<Class<?>> classes = new LinkedHashSet<>();
        NodeRendererRegistry registry = new NodeRendererRegistry() {
            @Override
            public <N extends Node> NodeRendererRegistry register(Class<N> nodeType, NodeRenderType renderType, NodeRenderer<N> nodeRenderer)
            {
                if (renderType == NodeRenderType.HTML)
                {
                    classes.add(nodeType);
                }
                return this;
            }
        };
        for (Method method : UIComponentFactory.class.getMethods())
        {
            boolean isArgumentlessComponentFactoryMethod = method.getName()
                                                                 .startsWith("new")
                                                           && method.getParameterCount() == 0 && !Modifier.isStatic(method.getModifiers());
            if (isArgumentlessComponentFactoryMethod)
            {
                this.collect(this.invoke(factory, method), registry, false);
            }
        }
        // a component that reaches a renderer only through a sub component it was configured with; ReactUIServiceImpl walks sub components the same way
        this.collect(factory.newListView()
                            .withElement(element -> element.withContent(factory.newText())),
                     registry, true);
        return classes;
    }

    private void collect(Object component, NodeRendererRegistry registry, boolean includingSubComponents)
    {
        if (component instanceof RenderableUIComponent)
        {
            RenderableUIComponent<?> renderable = (RenderableUIComponent<?>) component;
            renderable.asRenderer()
                      .manageNodeRenderers(registry);
            if (includingSubComponents)
            {
                renderable.asRenderer()
                          .getSubComponents(null)
                          .map(parentAndComponent -> parentAndComponent.getComponent())
                          .forEach(subComponent -> this.collect(subComponent, registry, true));
            }
        }
    }

    private Object invoke(UIComponentFactory factory, Method method)
    {
        try
        {
            return method.invoke(factory);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("could not create the component of " + method.getName(), e);
        }
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------
    // paths and files
    // ------------------------------------------------------------------------------------------------------------------------------------------------

    private static Path moduleDirectory()
    {
        return Path.of(System.getProperty("basedir", ".")).toAbsolutePath()
                   .normalize();
    }

    private static Path goldenPath()
    {
        return moduleDirectory().resolve(GOLDEN_RELATIVE_PATH)
                                .normalize();
    }

    private static String prettyPrint(JsonNode node) throws IOException
    {
        DefaultIndenter indenter = new DefaultIndenter("  ", "\n");
        DefaultPrettyPrinter printer = new DefaultPrettyPrinter().withObjectIndenter(indenter)
                                                                 .withArrayIndenter(indenter);
        return PLAIN_MAPPER.writer(printer)
                           .writeValueAsString(node)
               + "\n";
    }

    private static String describeDifference(JsonNode current, JsonNode onDisk)
    {
        Map<String, JsonNode> currentCases = casesByKey(current);
        Map<String, JsonNode> diskCases = casesByKey(onDisk);
        List<String> differing = new ArrayList<>();
        for (String key : new TreeSet<>(currentCases.keySet()))
        {
            if (!currentCases.get(key)
                             .equals(diskCases.get(key)))
            {
                differing.add(key);
            }
        }
        for (String key : new TreeSet<>(diskCases.keySet()))
        {
            if (!currentCases.containsKey(key))
            {
                differing.add(key + " (no longer a case)");
            }
        }
        return differing.isEmpty() ? "only the header differs" : "cases that differ: " + differing;
    }

    private static Map<String, JsonNode> casesByKey(JsonNode golden)
    {
        Map<String, JsonNode> byKey = new LinkedHashMap<>();
        JsonNode cases = golden.path("cases");
        if (cases.isArray())
        {
            cases.forEach(node -> byKey.put(node.path("key")
                                                .asText(),
                                            node));
        }
        return byKey;
    }
}
