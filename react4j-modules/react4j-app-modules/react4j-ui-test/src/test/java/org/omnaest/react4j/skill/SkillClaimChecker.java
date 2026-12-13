package org.omnaest.react4j.skill;

import java.io.IOException;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Checks every claim of the skill against the code and the workspace, and returns one failure per stale claim, each naming the claim, where the skill says
 * it, and what was expected.
 * <p>
 * Types and members are resolved by reflection against the test classpath, packages and annotations against a classpath scan, paths and headings against the
 * file system below the workspace root. A method called without a type is looked for on the type the skill names earlier on its line, else on the types
 * the skill uses and the types reachable from them: that is as precise as the skill's own wording lets a check be, and no more.
 */
final class SkillClaimChecker
{
    record Result(List<String> failures, Map<ClaimKind, Long> total, Map<ClaimKind, Long> resolved) {
        long resolved(ClaimKind kind)
        {
            return this.resolved.getOrDefault(kind, 0L);
        }
    }

    private record PathOutcome(Path path, boolean parentOnly, String problem) {
        boolean exists()
        {
            return this.problem == null && (this.parentOnly ? Files.isDirectory(this.path) : Files.exists(this.path));
        }
    }

    private static final String        SCOPE = "org.omnaest.react4j";

    private final ClassIndex           index;
    private final WorkspaceDirectories directories;

    SkillClaimChecker(ClassIndex index, Path workspaceRoot)
    {
        this.index = index;
        this.directories = new WorkspaceDirectories(workspaceRoot);
    }

    Result check(List<SkillClaim> claims)
    {
        Map<SkillClaim, String> failures = new IdentityHashMap<>();
        Set<Class<?>> skillTypes = new LinkedHashSet<>();

        for (SkillClaim claim : claims)
        {
            this.checkTypeBearing(claim, skillTypes)
                .ifPresent(failure -> failures.put(claim, failure));
        }

        Set<String> skillPackages = claims.stream()
                                          .filter(claim -> claim.kind() == ClaimKind.PACKAGE)
                                          .map(SkillClaim::text)
                                          .collect(Collectors.toCollection(TreeSet::new));
        Set<Class<?>> skillUniverse = this.universe(this.withReceiverTypes(skillTypes, skillTypes, claims, false), 2);
        Set<Class<?>> blockUniverse = this.universe(this.withReceiverTypes(this.blockTypes(claims), skillTypes, claims, true), 1);
        Map<String, Class<?>> variableTypes = new java.util.HashMap<>();

        for (SkillClaim claim : claims)
        {
            Optional<String> failure = switch (claim.kind())
            {
                case ANNOTATION -> this.checkAnnotation(claim, skillPackages);
                case PACKAGE -> this.index.hasPackage(claim.text()) ? Optional.empty()
                        : Optional.of("expected a Java package '" + claim.text() + "' holding classes on the classpath");
                case PATH -> this.checkPath(claim);
                case HEADING -> this.checkHeading(claim);
                case PROJECT -> this.checkProject(claim);
                case BARE_METHOD, METHOD_CALL -> this.checkMethod(claim, skillTypes, skillUniverse, blockUniverse, variableTypes);
                default -> Optional.empty();
            };
            failure.ifPresent(message -> failures.put(claim, message));
        }

        List<String> messages = new ArrayList<>();
        Map<ClaimKind, Long> total = new EnumMap<>(ClaimKind.class);
        Map<ClaimKind, Long> resolved = new EnumMap<>(ClaimKind.class);
        for (SkillClaim claim : claims)
        {
            total.merge(claim.kind(), 1L, Long::sum);
            if (failures.containsKey(claim))
            {
                messages.add(claim.describe() + " is stale: " + failures.get(claim));
            }
            else
            {
                resolved.merge(claim.kind(), 1L, Long::sum);
            }
        }
        return new Result(messages, total, resolved);
    }

    // ---- types, members, constants ------------------------------------------------------------------------------------------------------------------

    private Optional<String> checkTypeBearing(SkillClaim claim, Set<Class<?>> skillTypes)
    {
        switch (claim.kind())
        {
            case TYPE :
            case NESTED_TYPE :
            {
                ClassIndex.Resolution resolution = this.index.resolve(claim.owner(), claim.sameLineTypes());
                if (!resolution.ok())
                {
                    return Optional.of("expected the type " + claim.owner() + ": " + resolution.problem());
                }
                skillTypes.add(resolution.type());
                return Optional.empty();
            }
            case MEMBER :
            {
                ClassIndex.Resolution resolution = this.index.resolve(claim.owner(), claim.sameLineTypes());
                if (!resolution.ok())
                {
                    return Optional.of("expected the type " + claim.owner() + " to own '" + claim.member() + "': " + resolution.problem());
                }
                skillTypes.add(resolution.type());
                return hasMember(resolution.type(), claim.member()) ? Optional.empty()
                        : Optional.of("expected " + resolution.type()
                                                              .getName()
                                      + " to have a public method, field or nested type '" + claim.member() + "'; its public method names: "
                                      + methodNames(resolution.type()));
            }
            case CONSTANT :
                return this.checkConstant(claim, skillTypes);
            default :
                return Optional.empty();
        }
    }

    private Optional<String> checkConstant(SkillClaim claim, Set<Class<?>> skillTypes)
    {
        Class<?> owner;
        if (claim.owner() != null)
        {
            ClassIndex.Resolution resolution = this.index.resolve(claim.owner(), claim.sameLineTypes());
            if (!resolution.ok())
            {
                return Optional.of("expected the type " + claim.owner() + " to own the constant " + claim.member() + ": " + resolution.problem());
            }
            owner = resolution.type();
        }
        else
        {
            owner = null;
            for (String candidate : claim.precedingTypes())
            {
                ClassIndex.Resolution resolution = this.index.resolve(candidate, List.of());
                if (resolution.ok() && resolution.type()
                                                 .isEnum())
                {
                    owner = resolution.type();
                    break;
                }
            }
            if (owner == null)
            {
                return Optional.of("a bare constant is owned by the enum the skill names just before it, and no enum is named before it");
            }
        }
        skillTypes.add(owner);
        return constantNames(owner).contains(claim.member()) ? Optional.empty()
                : Optional.of("expected " + owner.getName() + " to have the constant " + claim.member() + "; its constants: " + constantNames(owner));
    }

    private static boolean hasMember(Class<?> type, String name)
    {
        return Arrays.stream(type.getMethods())
                     .anyMatch(method -> method.getName()
                                               .equals(name))
               || Arrays.stream(type.getFields())
                        .anyMatch(field -> field.getName()
                                                .equals(name))
               || Arrays.stream(type.getClasses())
                        .anyMatch(nested -> nested.getSimpleName()
                                                  .equals(name));
    }

    private static Set<String> constantNames(Class<?> type)
    {
        Set<String> names = new TreeSet<>();
        if (type.isEnum())
        {
            Arrays.stream(type.getEnumConstants())
                  .forEach(constant -> names.add(((Enum<?>) constant).name()));
        }
        for (Field field : type.getFields())
        {
            if (Modifier.isStatic(field.getModifiers()) && Modifier.isFinal(field.getModifiers()))
            {
                names.add(field.getName());
            }
        }
        return names;
    }

    private static Set<String> methodNames(Class<?> type)
    {
        return Arrays.stream(type.getMethods())
                     .map(Method::getName)
                     .collect(Collectors.toCollection(TreeSet::new));
    }

    // ---- annotations --------------------------------------------------------------------------------------------------------------------------------

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Optional<String> checkAnnotation(SkillClaim claim, Set<String> skillPackages)
    {
        ClassIndex.Resolution resolution = this.index.resolve(claim.owner(), claim.sameLineTypes());
        if (!resolution.ok())
        {
            return Optional.of("expected the annotation @" + claim.owner() + ": " + resolution.problem());
        }
        Class<?> type = resolution.type();
        if (!type.isAnnotation())
        {
            return Optional.of("expected " + type.getName() + " to be an annotation type");
        }
        Set<String> members = Arrays.stream(type.getDeclaredMethods())
                                    .map(Method::getName)
                                    .collect(Collectors.toCollection(TreeSet::new));
        for (String written : claim.details())
        {
            if (!members.contains(written))
            {
                return Optional.of("expected @" + type.getSimpleName() + " to declare the member '" + written + "'; its members: " + members);
            }
        }
        Retention retention = type.getAnnotation(Retention.class);
        if (retention == null || retention.value() != RetentionPolicy.RUNTIME)
        {
            return Optional.of("expected @" + type.getSimpleName() + " to have RUNTIME retention, so that a scan can see which classes carry it");
        }

        Set<String> packagesToSearch = skillPackages.isEmpty() ? Set.of(type.getPackageName()) : skillPackages;
        boolean carried = packagesToSearch.stream()
                                          .flatMap(packageName -> this.index.topLevelClassesIn(packageName)
                                                                            .stream())
                                          .anyMatch(candidate -> candidate.isAnnotationPresent((Class) type));
        return carried ? Optional.empty()
                : Optional.of("expected at least one class in the package(s) the skill names " + packagesToSearch + " to carry @" + type.getSimpleName());
    }

    // ---- paths, headings, projects ------------------------------------------------------------------------------------------------------------------

    private Optional<String> checkPath(SkillClaim claim)
    {
        PathOutcome outcome = this.resolvePath(claim.text());
        if (outcome.problem() != null)
        {
            return Optional.of(outcome.problem());
        }
        if (outcome.exists())
        {
            return Optional.empty();
        }
        return Optional.of(outcome.parentOnly() ? "expected the directory " + outcome.path() + " to exist (the path ends in a <placeholder> segment, so its parent must)"
                : "expected the path " + outcome.path() + " to exist");
    }

    private Optional<String> checkProject(SkillClaim claim)
    {
        List<Path> found = this.directories.find(claim.text());
        return found.size() == 1 ? Optional.empty()
                : Optional.of(found.isEmpty() ? "expected a project directory named '" + claim.text() + "' below the workspace root"
                        : "the project directory name '" + claim.text() + "' is ambiguous: " + found);
    }

    private Optional<String> checkHeading(SkillClaim claim)
    {
        Path file;
        if (claim.owner()
                 .equals("CLAUDE.md"))
        {
            file = null;
            for (String candidate : claim.precedingPaths())
            {
                PathOutcome outcome = this.resolvePath(candidate);
                if (outcome.problem() == null && !outcome.parentOnly() && Files.isDirectory(outcome.path()))
                {
                    file = outcome.path()
                                  .resolve("CLAUDE.md");
                    break;
                }
            }
            if (file == null)
            {
                return Optional.of("a bare CLAUDE.md belongs to the project directory named just before it, and no existing directory is named before it");
            }
        }
        else
        {
            PathOutcome outcome = this.resolvePath(claim.owner());
            if (outcome.problem() != null)
            {
                return Optional.of(outcome.problem());
            }
            file = outcome.path();
        }
        if (!Files.isRegularFile(file))
        {
            return Optional.of("expected " + file + " to exist, to hold the section \"" + claim.member() + "\"");
        }
        List<String> headings;
        try
        {
            headings = Files.readAllLines(file, StandardCharsets.UTF_8)
                            .stream()
                            .filter(line -> line.startsWith("#"))
                            .map(line -> line.replaceFirst("^#+\\s*", "")
                                             .strip())
                            .toList();
        }
        catch (IOException e)
        {
            return Optional.of("cannot read " + file + ": " + e.getMessage());
        }
        String wanted = claim.member()
                             .toLowerCase(Locale.ROOT);
        boolean found = headings.stream()
                                .map(heading -> heading.toLowerCase(Locale.ROOT))
                                .anyMatch(heading -> heading.equals(wanted) || heading.startsWith(wanted) && !Character.isLetterOrDigit(heading.charAt(wanted.length())));
        return found ? Optional.empty() : Optional.of("expected " + file + " to have a section heading \"" + claim.member() + "\" (headings there: " + headings + ")");
    }

    private PathOutcome resolvePath(String token)
    {
        String[] segments = token.split("[\\\\/]");
        Path base;
        if (token.matches("^[A-Za-z]:[\\\\/].*"))
        {
            base = Paths.get(segments[0] + "\\");
        }
        else
        {
            List<Path> projects = this.directories.find(segments[0]);
            if (projects.isEmpty())
            {
                return new PathOutcome(null, false, "expected a project directory named '" + segments[0] + "' below the workspace root, to resolve the path " + token);
            }
            if (projects.size() > 1)
            {
                return new PathOutcome(null, false, "the project directory name '" + segments[0] + "' is ambiguous, candidates: " + projects);
            }
            base = projects.get(0);
        }
        boolean parentOnly = false;
        for (int index = 1; index < segments.length; index++)
        {
            String segment = segments[index];
            if (segment.isEmpty())
            {
                continue;
            }
            if (segment.contains("<"))
            {
                parentOnly = true;
                break;
            }
            base = base.resolve(segment);
        }
        return new PathOutcome(base, parentOnly, null);
    }

    // ---- methods ------------------------------------------------------------------------------------------------------------------------------------

    private Optional<String> checkMethod(SkillClaim claim, Set<Class<?>> skillTypes, Set<Class<?>> skillUniverse, Set<Class<?>> blockUniverse, Map<String, Class<?>> variableTypes)
    {
        String method = claim.member();
        if (claim.owner() != null)
        {
            Class<?> receiverType = variableTypes.computeIfAbsent(claim.owner(), name -> this.typeOfVariable(name, skillTypes));
            if (receiverType != null)
            {
                return hasMethod(receiverType, method) ? Optional.empty()
                        : Optional.of("expected " + receiverType.getName() + " (the type of '" + claim.owner() + "') to have a public method '" + method + "'");
            }
        }

        if (!claim.inCodeBlock())
        {
            List<Class<?>> hints = new ArrayList<>();
            for (String typePath : claim.sameLineTypes())
            {
                ClassIndex.Resolution resolution = this.index.resolve(typePath, List.of());
                if (resolution.ok())
                {
                    hints.add(resolution.type());
                }
            }
            if (claim.owner() == null && !hints.isEmpty())
            {
                Set<Class<?>> scope = this.universe(hints, 1);
                return scope.stream()
                            .anyMatch(type -> hasMethod(type, method)) ? Optional.empty()
                                    : Optional.of("expected a public method '" + method + "' on " + ClassIndex.names(hints) + " or a type reachable from "
                                                  + "it (the skill names it on the same line)");
            }
        }

        Set<Class<?>> universe = claim.inCodeBlock() ? blockUniverse : skillUniverse;
        return universe.stream()
                       .anyMatch(type -> hasMethod(type, method)) ? Optional.empty()
                               : Optional.of("expected a public method '" + method + "' on one of the " + universe.size() + " types the "
                                             + (claim.inCodeBlock() ? "code block" : "skill") + " uses or reaches (such as "
                                             + universe.stream()
                                                       .limit(6)
                                                       .map(Class::getSimpleName)
                                                       .toList()
                                             + ")");
    }

    private static boolean hasMethod(Class<?> type, String name)
    {
        try
        {
            return Arrays.stream(type.getMethods())
                         .anyMatch(method -> method.getName()
                                                   .equals(name));
        }
        catch (LinkageError e)
        {
            return false;
        }
    }

    /**
     * The type a receiver variable stands for, by its name: a type the skill names whose simple name ends with the variable's ({@code factory} is a
     * {@code UIComponentFactory}), else the one scanned class whose simple name equals it ignoring case ({@code messaging} is a {@code Messaging}). No
     * unique answer means the receiver is unknown, and the call is then looked for on the types the skill uses.
     */
    private Class<?> typeOfVariable(String variable, Set<Class<?>> skillTypes)
    {
        String lower = variable.toLowerCase(Locale.ROOT);
        List<Class<?>> named = skillTypes.stream()
                                         .filter(type -> type.getSimpleName()
                                                             .toLowerCase(Locale.ROOT)
                                                             .endsWith(lower))
                                         .distinct()
                                         .collect(Collectors.toList());
        if (named.size() == 1)
        {
            return named.get(0);
        }
        List<Class<?>> scanned = this.index.topLevelCandidates(Character.toUpperCase(variable.charAt(0)) + variable.substring(1));
        if (scanned.isEmpty())
        {
            scanned = this.index.topLevelCandidates(variable);
        }
        return scanned.size() == 1 ? scanned.get(0) : null;
    }

    private Set<Class<?>> withReceiverTypes(Set<Class<?>> seeds, Set<Class<?>> namePool, List<SkillClaim> claims, boolean codeBlockOnly)
    {
        Set<Class<?>> all = new LinkedHashSet<>(seeds);
        for (SkillClaim claim : claims)
        {
            if (claim.owner() != null && (claim.kind() == ClaimKind.METHOD_CALL) && (!codeBlockOnly || claim.inCodeBlock()))
            {
                Class<?> receiver = this.typeOfVariable(claim.owner(), namePool);
                if (receiver != null)
                {
                    all.add(receiver);
                }
            }
        }
        return all;
    }

    private Set<Class<?>> blockTypes(List<SkillClaim> claims)
    {
        Set<Class<?>> types = new LinkedHashSet<>();
        for (SkillClaim claim : claims)
        {
            if (claim.inCodeBlock() && claim.owner() != null && claim.kind() != ClaimKind.METHOD_CALL)
            {
                ClassIndex.Resolution resolution = this.index.resolve(claim.owner(), List.of());
                if (resolution.ok())
                {
                    types.add(resolution.type());
                }
            }
        }
        return types;
    }

    // ---- reachable types ----------------------------------------------------------------------------------------------------------------------------

    /** The seeds, their supertypes and nested types, and the types in their public method signatures, followed for the given number of hops. */
    private Set<Class<?>> universe(Collection<Class<?>> seeds, int hops)
    {
        Set<Class<?>> all = new LinkedHashSet<>(seeds);
        Set<Class<?>> frontier = new LinkedHashSet<>(seeds);
        for (int hop = 0; hop < hops; hop++)
        {
            Set<Class<?>> next = new LinkedHashSet<>();
            for (Class<?> type : frontier)
            {
                for (Class<?> related : related(type))
                {
                    if (related.getName()
                               .startsWith(SCOPE)
                        && all.add(related))
                    {
                        next.add(related);
                    }
                }
            }
            frontier = next;
        }
        return all;
    }

    private static Set<Class<?>> related(Class<?> type)
    {
        Set<Class<?>> related = new LinkedHashSet<>();
        try
        {
            if (type.getSuperclass() != null)
            {
                related.add(type.getSuperclass());
            }
            related.addAll(Arrays.asList(type.getInterfaces()));
            related.addAll(Arrays.asList(type.getDeclaredClasses()));
            for (Method method : type.getMethods())
            {
                collect(method.getGenericReturnType(), related, new java.util.HashSet<>());
                for (Type parameter : method.getGenericParameterTypes())
                {
                    collect(parameter, related, new java.util.HashSet<>());
                }
            }
        }
        catch (LinkageError e)
        {
            // a type whose signature mentions a class that is not on this classpath contributes what it could be read for
        }
        return related;
    }

    private static void collect(Type type, Set<Class<?>> into, Set<Type> seen)
    {
        if (!seen.add(type))
        {
            return;
        }
        if (type instanceof Class<?> clazz)
        {
            into.add(clazz.isArray() ? clazz.getComponentType() : clazz);
        }
        else if (type instanceof ParameterizedType parameterized)
        {
            collect(parameterized.getRawType(), into, seen);
            Arrays.stream(parameterized.getActualTypeArguments())
                  .forEach(argument -> collect(argument, into, seen));
        }
        else if (type instanceof WildcardType wildcard)
        {
            Arrays.stream(wildcard.getUpperBounds())
                  .forEach(bound -> collect(bound, into, seen));
        }
        else if (type instanceof GenericArrayType array)
        {
            collect(array.getGenericComponentType(), into, seen);
        }
        else if (type instanceof TypeVariable<?> variable)
        {
            Arrays.stream(variable.getBounds())
                  .forEach(bound -> collect(bound, into, seen));
        }
    }
}
