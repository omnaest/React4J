package org.omnaest.react4j.component.section.lint;

/**
 * The rules of the section structure lint (plan-372 K10d). A finding is advisory: the screen still renders exactly as it would without the lint.
 */
public enum SectionLintRule
{
    /**
     * A card directly in the content of a section: two boundaries, one inside the other.
     */
    CARD_IN_SECTION("a Card directly in a Section draws a second boundary inside the section's own; nest a Section instead (Section#addSection)"),

    /**
     * A section with the role SUMMARY that is not the first block of its parent page or section.
     */
    SUMMARY_NOT_FIRST("a SUMMARY Section belongs first in its parent Page or Section; move it before the other content blocks"),

    /**
     * A section at level 4 or deeper: it renders the level 3 look, so the extra nesting shows nothing.
     */
    DEEPER_THAN_LEVEL_3("a Section nested deeper than level 3 renders the level 3 look; flatten the structure to at most three levels");

    private final String remedy;

    private SectionLintRule(String remedy)
    {
        this.remedy = remedy;
    }

    /**
     * A one-line remedy for a finding of this rule.
     *
     * @return
     */
    public String remedy()
    {
        return this.remedy;
    }
}
