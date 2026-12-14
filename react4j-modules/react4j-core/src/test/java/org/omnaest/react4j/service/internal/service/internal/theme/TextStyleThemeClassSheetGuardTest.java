package org.omnaest.react4j.service.internal.service.internal.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.omnaest.react4j.domain.Text;

/**
 * plan-283 S1 / plan-372 K1 guard: every {@link Text.Style} maps to theme classes that produce the member's INTENDED PROPERTY in EVERY stylesheet React4J
 * serves (the modern theme, stock Bootstrap and Tabler). A class that one of them does not define, or defines with another effect, would make the style a
 * silent no-op on that preset, with no error anywhere. The intended property is declared per member: MUTED sets the text colour, LEAD sets a font size
 * larger than the body font size, SMALL one smaller than it.
 * <p>
 * The sheets are read from the installed react4j-core-ui artifact, the same ones {@code IndexHtmlController} links, so install it first.
 */
public class TextStyleThemeClassSheetGuardTest
{
    enum Intent
    {
        SETS_COLOUR, LARGER_THAN_BODY, SMALLER_THAN_BODY
    }

    /**
     * The one declaration of what each member is for. A new member without an entry fails {@link #testEveryMemberHasAnIntendedProperty}.
     */
    private static final Map<Text.Style, Intent> INTENT = new EnumMap<>(Text.Style.class);
    static
    {
        INTENT.put(Text.Style.MUTED, Intent.SETS_COLOUR);
        INTENT.put(Text.Style.LEAD, Intent.LARGER_THAN_BODY);
        INTENT.put(Text.Style.SMALL, Intent.SMALLER_THAN_BODY);
    }

    @Test
    public void testEveryMemberHasAnIntendedProperty()
    {
        assertEquals(Arrays.asList(Text.Style.values()), Arrays.asList(Text.Style.values()).stream().filter(INTENT::containsKey).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/public/css/theme/react4j-modern.css", "/public/css/theme/bootstrap.min.css", "/public/css/theme/react4j-tabler.css"})
    public void testEveryTextStyleMapsToClassesThatProduceTheIntendedPropertyInTheShippedSheet(String sheetPath)
    {
        String css = this.shipped(sheetPath);

        for (Text.Style style : Text.Style.values())
        {
            assertTrue(this.producesIntent(css, style.toCssClass(), INTENT.get(style)),
                       "the classes '" + style.toCssClass() + "' of the text style " + style + " do not produce " + INTENT.get(style) + " in " + sheetPath
                               + " (font size ratio to body " + this.fontSizeRatio(css, style.toCssClass()) + ")");
        }
    }

    @Test
    public void testTheGuardCanFailForAClassTheSheetDoesNotDefineAndForAClassThatSetsNoColour()
    {
        String css = ".other{color:red}.text-body-secondary-ish{color:blue}.no-colour{margin:0}";

        assertFalse(this.producesIntent(css, "text-body-secondary", Intent.SETS_COLOUR));
        assertFalse(this.producesIntent(css, "no-colour", Intent.SETS_COLOUR));
        assertTrue(this.producesIntent(css, "other", Intent.SETS_COLOUR));
    }

    @Test
    public void testTheFontSizeIntentsCanFailForAnUndefinedClassAForSizeThatEqualsOrContradictsTheBodyAndAreSatisfiedByTheRightSize()
    {
        String body = ":root{--bs-body-font-size:0.875rem}";

        // not defined at all
        assertFalse(this.producesIntent(body, "lead", Intent.LARGER_THAN_BODY));
        assertFalse(this.producesIntent(body, "small", Intent.SMALLER_THAN_BODY));
        // the Tabler defect itself: .lead is the body size (0.875rem), then inherits
        assertFalse(this.producesIntent(body + ".lead{font-size:0.875rem}", "lead", Intent.LARGER_THAN_BODY));
        assertFalse(this.producesIntent(body + ".lead{font-size:1.25rem}.lead{font-size:inherit}", "lead", Intent.LARGER_THAN_BODY));
        // the wrong direction
        assertFalse(this.producesIntent(body + ".lead{font-size:0.5rem}", "lead", Intent.LARGER_THAN_BODY));
        assertFalse(this.producesIntent(body + ".small{font-size:1.2em}", "small", Intent.SMALLER_THAN_BODY));
        // the right direction, in both units; a second class of the list may carry the size (the hook)
        assertTrue(this.producesIntent(body + ".lead{font-size:1.25rem}", "lead", Intent.LARGER_THAN_BODY));
        assertTrue(this.producesIntent(body + ".lead{font-size:0.875rem}.hook{font-size:1.125rem}", "lead hook", Intent.LARGER_THAN_BODY));
        assertTrue(this.producesIntent(body + "small,.small{font-size:0.875em}", "small", Intent.SMALLER_THAN_BODY));
    }

    private boolean producesIntent(String css, String cssClasses, Intent intent)
    {
        switch (intent)
        {
            case SETS_COLOUR :
                return Arrays.stream(cssClasses.split(" "))
                             .anyMatch(cssClass -> this.setsColour(css, cssClass));
            case LARGER_THAN_BODY :
                return this.fontSizeRatio(css, cssClasses) > 1.0;
            case SMALLER_THAN_BODY :
                return this.fontSizeRatio(css, cssClasses) < 1.0;
            default :
                throw new IllegalStateException("No check for " + intent);
        }
    }

    /**
     * The font size the classes give, as a multiple of the body font size: the LAST declaration (sheet order, as the cascade resolves equal specificity) of
     * {@code font-size} whose selector names one of the classes; {@code NaN} when none does or the value is not understood. {@code rem} is divided by the
     * body size ({@code --bs-body-font-size}, in rem), {@code em} is already relative, {@code inherit} is the body size.
     */
    private double fontSizeRatio(String css, String cssClasses)
    {
        List<CssSheet.Declaration> declarations = CssSheet.parse(css);
        double bodyRem = declarations.stream()
                                     .filter(declaration -> "--bs-body-font-size".equals(declaration.getProperty()) && declaration.getValue()
                                                                                                                                .endsWith("rem"))
                                     .map(declaration -> Double.parseDouble(declaration.getValue()
                                                                                       .replace("rem", "")))
                                     .findFirst()
                                     .orElse(Double.NaN);
        List<String> classes = Arrays.asList(cssClasses.split(" "));
        String last = null;
        for (CssSheet.Declaration declaration : declarations)
        {
            if ("font-size".equals(declaration.getProperty()) && Arrays.stream(declaration.getSelector()
                                                                                          .split(","))
                                                                       .anyMatch(selector -> classes.stream()
                                                                                                    .anyMatch(cssClass -> selector.equals("." + cssClass))))
            {
                last = declaration.getValue();
            }
        }
        if (last == null)
        {
            return Double.NaN;
        }
        if ("inherit".equals(last))
        {
            return 1.0;
        }
        if (last.endsWith("rem"))
        {
            return Double.parseDouble(last.replace("rem", "")) / bodyRem;
        }
        if (last.endsWith("em"))
        {
            return Double.parseDouble(last.replace("em", ""));
        }
        return Double.NaN;
    }

    private boolean setsColour(String css, String cssClass)
    {
        return CssSheet.parse(css)
                       .stream()
                       .anyMatch(declaration -> "color".equals(declaration.getProperty()) && Arrays.asList(declaration.getSelector()
                                                                                                                      .split(","))
                                                                                                   .contains("." + cssClass));
    }

    private String shipped(String sheetPath)
    {
        try (InputStream stream = TextStyleThemeClassSheetGuardTest.class.getResourceAsStream(sheetPath))
        {
            if (stream == null)
            {
                throw new IllegalStateException("The shipped " + sheetPath + " is not on the test classpath: install react4j-core-ui first");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            throw new IllegalStateException("Cannot read the shipped " + sheetPath, e);
        }
    }
}
