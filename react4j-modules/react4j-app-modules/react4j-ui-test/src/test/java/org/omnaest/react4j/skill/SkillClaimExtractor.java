package org.omnaest.react4j.skill;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the claims out of the skill text itself, by the shape of what is written: every backticked token and every call in a fenced {@code java} block is
 * classified by its form (a dotted type path, a package, a path, a bare method, an annotation, ...). No list of expected claims is kept anywhere, because a
 * list copied into the test would rot exactly as the skill does.
 * <p>
 * A token of no recognised shape (a CSS selector, a shell fragment, a tool name, an ordinary word in code font) is not a claim. It is recorded in
 * {@link Extraction#ignored()} instead of being dropped silently, and the floors of the guard test (resolved claims per kind) are what notice an extractor
 * that has started ignoring too much.
 */
final class SkillClaimExtractor
{
    record Extraction(List<SkillClaim> claims, List<String> ignored) {
        long count(ClaimKind kind)
        {
            return this.claims.stream()
                              .filter(claim -> claim.kind() == kind)
                              .count();
        }
    }

    private static final Pattern   SPAN            = Pattern.compile("`([^`]+)`");
    private static final Pattern   ANNOTATION      = Pattern.compile("^@([A-Z][A-Za-z0-9_]*)(?:\\((.*?)\\)?)?$");
    private static final Pattern   HEADING_TAIL    = Pattern.compile("^,\\s*\"([^\"]+)\"");
    private static final Pattern   TYPE_PATH       = Pattern.compile("^([A-Z][A-Za-z0-9_]*(?:[.#][A-Za-z_][A-Za-z0-9_]*)*)(\\(\\))?$");
    private static final Pattern   BARE_CALL       = Pattern.compile("^([a-z_][A-Za-z0-9_]*)\\((?:\\.\\.\\.)?\\)$");
    private static final Pattern   PACKAGE         = Pattern.compile("^[a-z][a-z0-9_]*(?:\\.[a-z][a-z0-9_]*){2,}$");
    private static final Pattern   PROJECT         = Pattern.compile("^react4j(?:-[a-z0-9]+)+$");
    private static final Pattern   CAMEL_CASE_WORD = Pattern.compile("^[a-z][a-z0-9]*[A-Z][A-Za-z0-9]*$");
    private static final Pattern   CONSTANT_NAME   = Pattern.compile("^[A-Z][A-Z0-9_]*$");
    private static final Pattern   TYPE_NAME       = Pattern.compile("^[A-Z][A-Za-z0-9_]*$");
    private static final Pattern   ENVIRONMENT     = Pattern.compile("%[A-Za-z_]+%|\\$env:");
    private static final Pattern   ABSOLUTE_PATH   = Pattern.compile("^[A-Za-z]:[\\\\/].*");
    private static final Pattern   TYPE_REFERENCE  = Pattern.compile("(?<![\\w.])[A-Z][A-Za-z0-9_]*(?:\\.[A-Za-z_][A-Za-z0-9_]*)+");
    private static final Pattern   CALL_AFTER_DOT  = Pattern.compile("\\.\\s*([a-z_][A-Za-z0-9_]*)\\s*\\(");
    private static final Pattern   CALL_AT_START   = Pattern.compile("^\\s*([a-z_][A-Za-z0-9_]*)\\s*\\(");
    private static final Pattern   RECEIVER_BEFORE = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*$");

    private final List<SkillClaim> claims          = new ArrayList<>();
    private final List<String>     ignored         = new ArrayList<>();
    private final List<String>     docTypes        = new ArrayList<>();
    private final List<String>     docPaths        = new ArrayList<>();
    private final List<String>     lineTypes       = new ArrayList<>();

    private SkillClaimExtractor()
    {
    }

    static Extraction extract(String skillText)
    {
        SkillClaimExtractor extractor = new SkillClaimExtractor();
        extractor.run(skillText);
        return new Extraction(List.copyOf(extractor.claims), List.copyOf(extractor.ignored));
    }

    private void run(String skillText)
    {
        String[] lines = skillText.split("\\R", -1);
        boolean inFence = false;
        boolean javaFence = false;
        int blockStartLine = 0;
        StringBuilder block = new StringBuilder();
        for (int index = 0; index < lines.length; index++)
        {
            String line = lines[index];
            int lineNumber = index + 1;
            if (line.stripLeading()
                    .startsWith("```"))
            {
                if (!inFence)
                {
                    inFence = true;
                    javaFence = line.strip()
                                    .equalsIgnoreCase("```java");
                    blockStartLine = lineNumber + 1;
                    block.setLength(0);
                    this.lineTypes.clear();
                    if (!javaFence)
                    {
                        this.ignored.add("line " + lineNumber + " fenced block (" + line.strip() + "): not a java block");
                    }
                }
                else
                {
                    if (javaFence)
                    {
                        this.extractCode(block.toString(), blockStartLine, true, "");
                    }
                    inFence = false;
                    javaFence = false;
                }
                continue;
            }
            if (inFence)
            {
                block.append(line)
                     .append('\n');
                continue;
            }

            this.lineTypes.clear();
            Matcher spans = SPAN.matcher(line);
            while (spans.find())
            {
                this.classify(spans.group(1)
                                   .strip(),
                              lineNumber,
                              line.substring(spans.end()));
            }
        }
    }

    private void classify(String token, int line, String remainderOfLine)
    {
        if (token.isEmpty())
        {
            return;
        }
        if (ENVIRONMENT.matcher(token)
                       .find())
        {
            this.ignore(line, token, "environment placeholder");
            return;
        }

        Matcher annotation = ANNOTATION.matcher(token);
        if (annotation.matches())
        {
            List<String> members = new ArrayList<>();
            if (annotation.group(2) != null)
            {
                for (String argument : annotation.group(2)
                                                 .split(","))
                {
                    String member = argument.split("=")[0].strip();
                    if (!member.isEmpty())
                    {
                        members.add(member);
                    }
                }
            }
            this.claims.add(this.claim(ClaimKind.ANNOTATION, token, line, annotation.group(1), null, members, false));
            return;
        }

        if (token.endsWith("CLAUDE.md"))
        {
            Matcher heading = HEADING_TAIL.matcher(remainderOfLine);
            if (heading.find())
            {
                this.claims.add(this.claim(ClaimKind.HEADING, token, line, token, heading.group(1), List.of(), false));
                this.registerPath(token, line);
            }
            else if (token.contains("\\") || token.contains("/"))
            {
                this.registerPath(token, line);
            }
            else
            {
                this.ignore(line, token, "a bare CLAUDE.md with no quoted section heading after it names nothing to check");
            }
            return;
        }

        Matcher typePath = TYPE_PATH.matcher(token);
        if (typePath.matches())
        {
            this.classifyTypePath(typePath.group(1), token, line, false);
            return;
        }

        Matcher bareCall = BARE_CALL.matcher(token);
        if (bareCall.matches())
        {
            this.claims.add(this.claim(ClaimKind.BARE_METHOD, token, line, null, bareCall.group(1), List.of(), false));
            return;
        }

        if (token.contains("("))
        {
            this.extractCode(token, line, false, token);
            return;
        }

        if (isPathShaped(token))
        {
            if (token.startsWith("target/") || token.startsWith("target\\"))
            {
                this.ignore(line, token, "build output path, exists only after a build");
                return;
            }
            this.registerPath(token, line);
            return;
        }

        if (PACKAGE.matcher(token)
                   .matches())
        {
            this.claims.add(this.claim(ClaimKind.PACKAGE, token, line, null, null, List.of(), false));
            return;
        }

        if (PROJECT.matcher(token)
                   .matches())
        {
            this.claims.add(this.claim(ClaimKind.PROJECT, token, line, null, null, List.of(), false));
            return;
        }

        if (CAMEL_CASE_WORD.matcher(token)
                           .matches())
        {
            if (this.lineTypes.isEmpty())
            {
                // a camel-case word is a method of this API only where the skill gives its owner; elsewhere it may be a parameter of another tool
                this.ignore(line, token, "camel-case word with no type named before it on its line, so no owner to check it against");
            }
            else
            {
                this.claims.add(this.claim(ClaimKind.BARE_METHOD, token, line, null, token, List.of(), false));
            }
            return;
        }

        this.ignore(line, token, "no recognised shape");
    }

    private static boolean isPathShaped(String token)
    {
        return (token.contains("\\") || token.contains("/")) && token.chars()
                                                                     .noneMatch(c -> c == ' ' || c == '(' || c == '[' || c == '=' || c == '"');
    }

    private void registerPath(String token, int line)
    {
        if (token.contains("\\") || token.contains("/"))
        {
            this.claims.add(this.claim(ClaimKind.PATH, token, line, null, null, List.of(), false));
            this.docPaths.add(token);
        }
    }

    /**
     * Classifies a dotted path whose first segment is a type: {@code Page} (type), {@code Page.Width} (nested type), {@code Form#addRange} (member),
     * {@code Page.Width.NARROW} (constant), or a bare constant such as {@code NARROW}.
     */
    private void classifyTypePath(String path, String text, int line, boolean inCodeBlock)
    {
        String[] segments = path.split("[.#]");
        if (segments.length == 1)
        {
            if (CONSTANT_NAME.matcher(segments[0])
                             .matches()
                && segments[0].length() > 1)
            {
                this.claims.add(this.claim(ClaimKind.CONSTANT, text, line, null, segments[0], List.of(), inCodeBlock));
            }
            else
            {
                this.claims.add(this.claim(ClaimKind.TYPE, text, line, segments[0], null, List.of(), inCodeBlock));
                this.rememberType(segments[0]);
            }
            return;
        }

        List<String> typeSegments = new ArrayList<>();
        typeSegments.add(segments[0]);
        String last = null;
        for (int index = 1; index < segments.length; index++)
        {
            String segment = segments[index];
            boolean isLast = index == segments.length - 1;
            if (isLast && CONSTANT_NAME.matcher(segment)
                                       .matches())
            {
                last = segment;
            }
            else if (TYPE_NAME.matcher(segment)
                              .matches())
            {
                typeSegments.add(segment);
            }
            else
            {
                last = segment;
            }
        }
        String typePath = String.join(".", typeSegments);
        if (last == null)
        {
            this.claims.add(this.claim(ClaimKind.NESTED_TYPE, text, line, typePath, null, List.of(), inCodeBlock));
            this.rememberType(typePath);
        }
        else if (CONSTANT_NAME.matcher(last)
                              .matches())
        {
            this.claims.add(this.claim(ClaimKind.CONSTANT, text, line, typePath, last, List.of(), inCodeBlock));
            this.rememberType(typePath);
        }
        else
        {
            this.claims.add(this.claim(ClaimKind.MEMBER, text, line, typePath, last, List.of(), inCodeBlock));
            this.rememberType(typePath);
        }
    }

    private void rememberType(String typePath)
    {
        this.docTypes.add(typePath);
        this.lineTypes.add(typePath);
    }

    /**
     * Reads the type references and the method calls of a piece of code: the fenced block, or an inline code span that holds an expression. Comments and
     * string literals are blanked first, keeping the line structure, so what is written inside them is never taken for a claim.
     */
    private void extractCode(String code, int firstLine, boolean inCodeBlock, String tokenText)
    {
        String blanked = blank(code);

        // the calls are read before the types named inside the same expression, so a call's same-line hint is the type written before it
        this.extractCalls(blanked, firstLine, inCodeBlock, tokenText);

        Matcher references = TYPE_REFERENCE.matcher(blanked);
        while (references.find())
        {
            String reference = references.group();
            int line = firstLine + countNewlines(blanked, references.start());
            this.classifyTypePath(reference, inCodeBlock ? reference : tokenText, line, inCodeBlock);
        }
    }

    private void extractCalls(String blanked, int firstLine, boolean inCodeBlock, String tokenText)
    {
        Matcher start = CALL_AT_START.matcher(blanked);
        if (!inCodeBlock && start.find())
        {
            this.claims.add(this.claim(ClaimKind.METHOD_CALL, tokenText, firstLine, null, start.group(1), List.of(), false));
        }
        Matcher calls = CALL_AFTER_DOT.matcher(blanked);
        while (calls.find())
        {
            int line = firstLine + countNewlines(blanked, calls.start());
            Matcher receiver = RECEIVER_BEFORE.matcher(blanked.substring(0, calls.start()));
            String receiverName = receiver.find() ? receiver.group(1) : null;
            if (receiverName != null && Character.isUpperCase(receiverName.charAt(0)))
            {
                continue; // a call on a type path: already read as a MEMBER claim above
            }
            String text = inCodeBlock ? "." + calls.group(1) + "(" : tokenText;
            this.claims.add(this.claim(ClaimKind.METHOD_CALL, text, line, receiverName, calls.group(1), List.of(), inCodeBlock));
        }
    }

    /** Replaces comments and the content of string literals by spaces, keeping every newline, so offsets and line numbers stay valid. */
    private static String blank(String code)
    {
        StringBuilder result = new StringBuilder(code.length());
        int index = 0;
        while (index < code.length())
        {
            char current = code.charAt(index);
            if (code.startsWith("/*", index))
            {
                int end = code.indexOf("*/", index + 2);
                int stop = end < 0 ? code.length() : end + 2;
                appendBlanked(result, code, index, stop);
                index = stop;
            }
            else if (code.startsWith("//", index))
            {
                int end = code.indexOf('\n', index);
                int stop = end < 0 ? code.length() : end;
                appendBlanked(result, code, index, stop);
                index = stop;
            }
            else if (current == '"')
            {
                int stop = index + 1;
                while (stop < code.length() && code.charAt(stop) != '"')
                {
                    stop += code.charAt(stop) == '\\' ? 2 : 1;
                }
                stop = Math.min(stop + 1, code.length());
                result.append('"');
                appendBlanked(result, code, index + 1, Math.max(index + 1, stop - 1));
                result.append('"');
                index = stop;
            }
            else
            {
                result.append(current);
                index++;
            }
        }
        return result.toString();
    }

    private static void appendBlanked(StringBuilder target, String code, int from, int to)
    {
        for (int index = from; index < to; index++)
        {
            target.append(code.charAt(index) == '\n' ? '\n' : ' ');
        }
    }

    private static int countNewlines(String text, int upTo)
    {
        int count = 0;
        for (int index = 0; index < upTo; index++)
        {
            if (text.charAt(index) == '\n')
            {
                count++;
            }
        }
        return count;
    }

    private void ignore(int line, String token, String reason)
    {
        this.ignored.add("line " + line + " `" + token + "` (" + reason + ")");
    }

    private SkillClaim claim(ClaimKind kind, String text, int line, String owner, String member, List<String> details, boolean inCodeBlock)
    {
        return new SkillClaim(kind, text, line, owner, member, details, nearestFirst(this.lineTypes), nearestFirst(this.docTypes), nearestFirst(this.docPaths),
                              inCodeBlock);
    }

    private static List<String> nearestFirst(List<String> inOrder)
    {
        List<String> copy = new ArrayList<>(inOrder);
        Collections.reverse(copy);
        return List.copyOf(copy);
    }
}
