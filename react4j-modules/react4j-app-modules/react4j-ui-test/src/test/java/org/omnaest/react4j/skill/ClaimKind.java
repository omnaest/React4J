package org.omnaest.react4j.skill;

/**
 * The kinds of statement the {@code /react4j-ui} skill makes about the code and the workspace, as {@link SkillClaimExtractor} recognises them by the shape of
 * a backticked token or of a call in the skill's Java code block. Each kind has one way of being checked in {@link SkillClaimChecker}.
 */
enum ClaimKind
{
    /** A type named by its simple name, such as {@code Page}. */
    TYPE,
    /** A nested type named through its outer type, such as {@code Page.Width}. */
    NESTED_TYPE,
    /** A method or field of a type, such as {@code Form#addRange} or {@code Button.withAriaLabel}. */
    MEMBER,
    /** An enum constant or constant field, qualified ({@code Page.Width.NARROW}) or bare ({@code NARROW}, owned by the enum named just before it). */
    CONSTANT,
    /** An annotation, such as {@code @Template(name, intent)}, with the members it is written with. */
    ANNOTATION,
    /** A Java package, such as {@code org.omnaest.react4j.template}. */
    PACKAGE,
    /** A file or directory path, absolute or relative to a project directory. */
    PATH,
    /** A section heading of a {@code CLAUDE.md}, such as {@code "Screen templates"}. */
    HEADING,
    /** A project directory named by its artifact name, such as {@code react4j-core-components}. */
    PROJECT,
    /** A method named without a type, such as {@code withLabel(...)}: it must exist on the type named earlier on its line, else on a type the skill uses. */
    BARE_METHOD,
    /** A method called inside the skill's Java code block or inside an inline code expression. */
    METHOD_CALL
}
