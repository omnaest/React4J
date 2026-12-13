package org.omnaest.react4j.skill;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.classreading.CachingMetadataReaderFactory;

/**
 * The classes a skill's simple type names are resolved against: found by a classpath scan under a root package, so nothing about which types exist is kept in
 * the test. A simple name that more than one class carries is not guessed at: the lookup answers "ambiguous" and lists the candidates.
 */
final class ClassIndex
{
    record Resolution(Class<?> type, String problem) {
        boolean ok()
        {
            return this.type != null;
        }
    }

    private static final List<String>            PLATFORM_PACKAGES    = List.of("java.lang", "java.util.function", "java.util.concurrent",
                                                                                "java.util.concurrent.atomic");

    private static final Map<String, ClassIndex> SCANNED              = new HashMap<>();

    private final ClassLoader                    loader;
    private final Map<String, List<String>>      topLevelBySimpleName = new HashMap<>();
    private final Map<String, List<String>>      nestedBySimpleName   = new HashMap<>();
    private final Map<String, List<String>>      topLevelByPackage    = new HashMap<>();
    private final Map<String, Class<?>>          loaded               = new HashMap<>();

    private ClassIndex(ClassLoader loader, Collection<String> binaryNames)
    {
        this.loader = loader;
        for (String name : binaryNames)
        {
            int dollar = name.lastIndexOf('$');
            String simpleName = name.substring(Math.max(name.lastIndexOf('.'), dollar) + 1);
            if (simpleName.isEmpty() || Character.isDigit(simpleName.charAt(0)) || simpleName.equals("package-info") || simpleName.equals("module-info"))
            {
                continue;
            }
            if (dollar < 0)
            {
                this.topLevelBySimpleName.computeIfAbsent(simpleName, key -> new ArrayList<>())
                                         .add(name);
                this.topLevelByPackage.computeIfAbsent(name.substring(0, Math.max(name.lastIndexOf('.'), 0)), key -> new ArrayList<>())
                                      .add(name);
            }
            else
            {
                this.nestedBySimpleName.computeIfAbsent(simpleName, key -> new ArrayList<>())
                                       .add(name);
            }
        }
    }

    /** The index of every class under {@code rootPackage} on the current classpath (scanned once per root and cached). */
    static synchronized ClassIndex ofClasspath(String rootPackage)
    {
        return SCANNED.computeIfAbsent(rootPackage, ClassIndex::scan);
    }

    /** An index of exactly the given classes, for tests of the lookup itself. */
    static ClassIndex of(Class<?>... classes)
    {
        return new ClassIndex(ClassIndex.class.getClassLoader(), java.util.Arrays.stream(classes)
                                                                                 .map(Class::getName)
                                                                                 .toList());
    }

    private static ClassIndex scan(String rootPackage)
    {
        ClassLoader loader = Thread.currentThread()
                                   .getContextClassLoader();
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver(loader);
        CachingMetadataReaderFactory readers = new CachingMetadataReaderFactory(loader);
        Set<String> names = new TreeSet<>();
        try
        {
            for (Resource resource : resolver.getResources("classpath*:" + rootPackage.replace('.', '/') + "/**/*.class"))
            {
                names.add(readers.getMetadataReader(resource)
                                 .getClassMetadata()
                                 .getClassName());
            }
        }
        catch (IOException e)
        {
            throw new UncheckedIOException("cannot scan the classpath below " + rootPackage, e);
        }
        return new ClassIndex(loader, names);
    }

    int topLevelClassCount()
    {
        return this.topLevelBySimpleName.values()
                                        .stream()
                                        .mapToInt(List::size)
                                        .sum();
    }

    /** Whether a package, or a package below it, holds a class. */
    boolean hasPackage(String packageName)
    {
        return this.topLevelByPackage.keySet()
                                     .stream()
                                     .anyMatch(known -> known.equals(packageName) || known.startsWith(packageName + "."));
    }

    List<Class<?>> topLevelClassesIn(String packageName)
    {
        return this.topLevelByPackage.getOrDefault(packageName, List.of())
                                     .stream()
                                     .map(this::load)
                                     .filter(java.util.Objects::nonNull)
                                     .collect(Collectors.toList());
    }

    List<Class<?>> topLevelCandidates(String simpleName)
    {
        return this.topLevelBySimpleName.getOrDefault(simpleName, List.of())
                                        .stream()
                                        .map(this::load)
                                        .filter(java.util.Objects::nonNull)
                                        .collect(Collectors.toList());
    }

    /**
     * Resolves {@code Outer.Nested.Deeper}. The first segment is looked up as a top-level class; where none carries that name, as a nested class, narrowed
     * to those whose outermost class the skill named earlier on the same line. More than one remaining candidate is a failure that lists them.
     */
    Resolution resolve(String path, List<String> sameLineTypes)
    {
        String[] segments = path.split("\\.");
        List<Class<?>> candidates = this.topLevelCandidates(segments[0]);
        if (candidates.isEmpty())
        {
            candidates = this.nestedBySimpleName.getOrDefault(segments[0], List.of())
                                                .stream()
                                                .map(this::load)
                                                .filter(java.util.Objects::nonNull)
                                                .collect(Collectors.toList());
            List<String> namedBefore = sameLineTypes.stream()
                                                    .map(typePath -> typePath.split("\\.")[0])
                                                    .toList();
            List<Class<?>> narrowed = candidates.stream()
                                                .filter(candidate -> namedBefore.contains(outermost(candidate).getSimpleName()))
                                                .collect(Collectors.toList());
            if (!narrowed.isEmpty())
            {
                candidates = narrowed;
            }
        }
        if (candidates.isEmpty())
        {
            candidates = this.platformCandidates(segments[0]);
        }
        if (candidates.isEmpty())
        {
            return new Resolution(null, "no class named '" + segments[0] + "' exists below the scanned root package or in the core java packages "
                                        + PLATFORM_PACKAGES);
        }
        if (candidates.size() > 1)
        {
            return new Resolution(null, "the simple name '" + segments[0] + "' is ambiguous, candidates: " + names(candidates));
        }

        Class<?> current = candidates.get(0);
        for (int index = 1; index < segments.length; index++)
        {
            Class<?> next = nested(current, segments[index]);
            if (next == null)
            {
                return new Resolution(null, "no nested type '" + segments[index] + "' in " + current.getName() + " (its nested types: "
                                            + names(java.util.Arrays.asList(current.getDeclaredClasses())) + ")");
            }
            current = next;
        }
        return new Resolution(current, null);
    }

    /**
     * The skill also names a few standard library types in passing (an {@code AtomicBoolean} holding state). Where no scanned class carries the name, the
     * core packages of the JDK are tried (not java.util, whose Stack would silently stand in for a removed React4J Stack). This is a list of language packages and says nothing about what the skill claims; a React4J class always wins.
     */
    private List<Class<?>> platformCandidates(String simpleName)
    {
        List<Class<?>> found = new ArrayList<>();
        for (String packageName : PLATFORM_PACKAGES)
        {
            try
            {
                found.add(Class.forName(packageName + "." + simpleName, false, this.loader));
            }
            catch (ClassNotFoundException | LinkageError e)
            {
                // not in that package
            }
        }
        return found;
    }

    private static Class<?> nested(Class<?> outer, String simpleName)
    {
        for (Class<?> candidate : outer.getClasses())
        {
            if (candidate.getSimpleName()
                         .equals(simpleName))
            {
                return candidate;
            }
        }
        for (Class<?> candidate : outer.getDeclaredClasses())
        {
            if (candidate.getSimpleName()
                         .equals(simpleName))
            {
                return candidate;
            }
        }
        return null;
    }

    private static Class<?> outermost(Class<?> type)
    {
        Class<?> current = type;
        while (current.getEnclosingClass() != null)
        {
            current = current.getEnclosingClass();
        }
        return current;
    }

    static String names(Collection<Class<?>> classes)
    {
        return classes.stream()
                      .map(Class::getName)
                      .sorted(Comparator.naturalOrder())
                      .collect(Collectors.joining(", ", "[", "]"));
    }

    private Class<?> load(String binaryName)
    {
        return this.loaded.computeIfAbsent(binaryName, name ->
        {
            try
            {
                return Class.forName(name, false, this.loader);
            }
            catch (ClassNotFoundException | LinkageError e)
            {
                return null;
            }
        });
    }
}
