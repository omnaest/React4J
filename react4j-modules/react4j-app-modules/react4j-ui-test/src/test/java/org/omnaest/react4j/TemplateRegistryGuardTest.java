package org.omnaest.react4j;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.template.Template;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

/**
 * Plan-372 D1, the registry guard: the classes annotated {@link Template} in the template package, found by a classpath scan, are exactly the templates the
 * gallery ({@link TemplateGalleryUI}) registers, in both directions - a template nobody registered would never be served or listed, and a registered class
 * without the marker would be served without being a declared template. Also pins what a template is: one class with its own unique name, no Spring
 * in it, copyable on its own.
 */
public class TemplateRegistryGuardTest
{
    private static final String TEMPLATE_PACKAGE = "org.omnaest.react4j.template";
    private static final Path   TEMPLATE_SOURCES = Paths.get("src", "main", "java", "org", "omnaest", "react4j", "template");

    private static Set<String> annotatedTemplateClasses()
    {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Template.class));
        return scanner.findCandidateComponents(TEMPLATE_PACKAGE)
                      .stream()
                      .map(definition -> definition.getBeanClassName())
                      .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> registeredTemplateClasses()
    {
        return TemplateGalleryUI.registeredTemplates()
                                .stream()
                                .map(template -> template.getClass()
                                                         .getName())
                                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    public void testTheScanFindsAtLeastTheFirstTemplate()
    {
        assertTrue(annotatedTemplateClasses().contains("org.omnaest.react4j.template.LoginSetupTemplate"),
                   "the scan must see the login-setup template, or it cannot be trusted to see any: " + annotatedTemplateClasses());
    }

    @Test
    public void testEveryAnnotatedTemplateIsRegisteredInTheGallery()
    {
        Set<String> unregistered = new TreeSet<>(annotatedTemplateClasses());
        unregistered.removeAll(registeredTemplateClasses());

        assertEquals(Set.of(), unregistered, "annotated with @Template but not in TemplateGalleryUI's registry: it is never listed or served");
    }

    @Test
    public void testEveryRegisteredTemplateIsAnnotatedAndInTheTemplatePackage()
    {
        Set<String> notAnnotated = new TreeSet<>(registeredTemplateClasses());
        notAnnotated.removeAll(annotatedTemplateClasses());

        assertEquals(Set.of(), notAnnotated, "in TemplateGalleryUI's registry but not an @Template class of " + TEMPLATE_PACKAGE);
    }

    @Test
    public void testRegisteredTemplatesHaveUniqueNonBlankNamesAndIntents()
    {
        List<String> names = TemplateGalleryUI.registeredTemplates()
                                              .stream()
                                              .map(template -> TemplateGalleryUI.templateName(template.getClass()))
                                              .collect(Collectors.toList());

        assertEquals(names.size(), Set.copyOf(names)
                                      .size(),
                     "template names must be unique: " + names);
        TemplateGalleryUI.registeredTemplates()
                         .forEach(template ->
                         {
                             Template marker = template.getClass()
                                                       .getAnnotation(Template.class);
                             assertFalse(marker.name()
                                               .isBlank(),
                                         template.getClass() + " has a blank name");
                             assertFalse(marker.intent()
                                               .isBlank(),
                                         template.getClass() + " has a blank intent");
                         });
    }

    /**
     * A template is copied as one file into an application that need not have Spring on the path the template uses: no Spring annotation on the class and
     * no Spring import in its source.
     */
    @Test
    public void testATemplateIsASpringFreeUIComponentFactoryFunction() throws IOException
    {
        for (UIComponentFactoryFunction template : TemplateGalleryUI.registeredTemplates())
        {
            boolean springAnnotated = Stream.of(template.getClass()
                                                        .getAnnotations())
                                            .anyMatch(annotation -> annotation.annotationType()
                                                                              .getName()
                                                                              .startsWith("org.springframework."));
            assertFalse(springAnnotated, template.getClass() + " carries a Spring annotation");
        }

        try (Stream<Path> sources = Files.list(TEMPLATE_SOURCES))
        {
            List<Path> javaFiles = sources.filter(path -> path.toString()
                                                              .endsWith(".java"))
                                          .collect(Collectors.toList());
            assertTrue(javaFiles.size() >= 2, "the template sources were not found under " + TEMPLATE_SOURCES.toAbsolutePath());
            for (Path source : javaFiles)
            {
                assertFalse(Files.readString(source)
                                 .contains("org.springframework"),
                            source.getFileName() + " mentions Spring; a template must be one copyable class without it");
            }
        }
    }
}
