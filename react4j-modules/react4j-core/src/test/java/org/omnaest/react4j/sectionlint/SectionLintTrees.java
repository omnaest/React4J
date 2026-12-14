package org.omnaest.react4j.sectionlint;

import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * The two screens the section structure lint tests of {@code react4j-core} render (plan-372 K10d): one that breaks every rule once and one arranged the way the
 * lint wants. Shared by the pipeline tests (render-time warning, output pin) and the Spring test of the helper over {@code GET /ui}, so that all of them look
 * at the same trees.
 * <p>
 * Lives in a package of its own, outside the two that {@code @EnableReactUI} scans.
 */
public final class SectionLintTrees
{
    /**
     * A page that breaks every rule of the section structure lint once: a SUMMARY section after another block (index 1 of the page content), a Card directly
     * in a section, and sections nested four deep.
     */
    public static final UIComponentFactoryFunction BAD_TREE   = f -> f.newPage()
                                                                      .withTitle("Bad structure")
                                                                      .addContent(f.newText()
                                                                                   .addText("An intro text before the summary."))
                                                                      .addSection(summary -> summary.withRole(Section.Role.SUMMARY)
                                                                                                    .withTitle("Summary too late")
                                                                                                    .addContent(f.newText()
                                                                                                                 .addText("tile")))
                                                                      .addSection(cards -> cards.withTitle("Cards")
                                                                                                .addContent(f.newCard()
                                                                                                             .withContent(f.newText()
                                                                                                                           .addText("boxed"))))
                                                                      .addSection(one -> one.withTitle("L1")
                                                                                            .addSection(two -> two.withTitle("L2")
                                                                                                                  .addSection(three -> three.withTitle("L3")
                                                                                                                                            .addSection(four -> four.withTitle("L4")
                                                                                                                                                                    .addContent(f.newText()
                                                                                                                                                                                 .addText("too deep"))))));

    /**
     * The same kinds of blocks, arranged the way the lint wants them: SUMMARY first (of the page and of a section), non-Card blocks in sections, a Card
     * outside any section, a section INSIDE a Card, and three levels.
     */
    public static final UIComponentFactoryFunction CLEAN_TREE = f -> f.newPage()
                                                                      .withTitle("Clean structure")
                                                                      .addSection(summary -> summary.withRole(Section.Role.SUMMARY)
                                                                                                    .withTitle("Summary first")
                                                                                                    .addContent(f.newText()
                                                                                                                 .addText("tile")))
                                                                      .addSection(one -> one.withTitle("L1")
                                                                                            .addSection(inner -> inner.withRole(Section.Role.SUMMARY)
                                                                                                                      .withTitle("Inner summary first")
                                                                                                                      .addContent(f.newText()
                                                                                                                                   .addText("tile")))
                                                                                            .addSection(two -> two.withTitle("L2")
                                                                                                                  .addSection(three -> three.withTitle("L3")
                                                                                                                                            .addContent(f.newText()
                                                                                                                                                         .addText("deepest allowed")))))
                                                                      .addContent(f.newCard()
                                                                                   .withContent(f.newSection()
                                                                                                 .withTitle("Section inside a card")
                                                                                                 .addContent(f.newText()
                                                                                                              .addText("text"))));

    private SectionLintTrees()
    {
        // constants only
    }
}
