/*******************************************************************************
 * Copyright 2021 Danny Kunz
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You may obtain a copy
 * of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.  See the
 * License for the specific language governing permissions and limitations under
 * the License.
 ******************************************************************************/
package org.omnaest.react4j;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.domain.Alert;
import org.omnaest.react4j.domain.ReactUI;
import org.omnaest.react4j.domain.Text;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.UnsortedList;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.template.CrudListTemplate;
import org.omnaest.react4j.template.DashboardTemplate;
import org.omnaest.react4j.template.LoginSetupTemplate;
import org.omnaest.react4j.template.MasterDetailTemplate;
import org.omnaest.react4j.template.SettingsTemplate;
import org.omnaest.react4j.template.Template;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * The gallery of the screen templates of package {@code org.omnaest.react4j.template} (plan-372 slice D1). It is the SOLE served page when the
 * {@value #PROFILE} Spring profile is active, and only then.
 * <ul>
 * <li>With the property {@value #TEMPLATE_PROPERTY} set to the name of a template, it renders exactly that template.</li>
 * <li>Without the property it renders an index page listing the name and intent of every template.</li>
 * <li>With an unknown name it renders the same index plus a visible message naming the unknown template; it does not fail.</li>
 * </ul>
 * One provider serves all templates, so a new template costs one registry entry here and no profile of its own, and the sibling providers carry one
 * {@code !templates} negation instead of one per template. The profile expression follows {@link PageWalkingSkeletonUI} and {@link TreeTableFullWindowUI}:
 * {@code @Profile("templates & !treeTableFullWindow & !pageWalkingSkeleton")} here, paired with {@code !templates} on {@link ComponentShowcaseUI} and
 * {@link MockUI}, so that for every combination of the selecting profiles exactly one provider claims the default context path (pinned by
 * {@code PageProviderProfileExclusivityTest}). Where profiles are combined, {@code treeTableFullWindow} wins over
 * {@code pageWalkingSkeleton}, which wins over {@code templates}, so neither of the older providers changes under any combination it was already in.
 * <p>
 * The registry is a hand-written list on purpose: it is the one place that says which templates exist, and {@code TemplateRegistryGuardTest} fails when
 * it and the classes annotated {@link Template} in the template package differ in either direction.
 */
@Service
@Profile(TemplateGalleryUI.PROFILE + " & !treeTableFullWindow & !pageWalkingSkeleton & !" + SectionWalkingSkeletonUI.PROFILE)
public class TemplateGalleryUI implements ReactUIProvider
{
    public static final String                            PROFILE           = "templates";
    public static final String                            TEMPLATE_PROPERTY = "react4j.template";

    public static final String                            INDEX_TITLE       = "Screen templates";
    public static final String                            INDEX_SUBTITLE    = "Start the application with the profile " + PROFILE + " and the property "
                                                                              + TEMPLATE_PROPERTY + "=<name> to see one of them.";
    public static final String                            UNKNOWN_MESSAGE   = "Unknown template: ";

    private static final List<UIComponentFactoryFunction> REGISTRY          = List.of(new LoginSetupTemplate(), new MasterDetailTemplate(),
                                                                                      new CrudListTemplate(), new DashboardTemplate(), new SettingsTemplate());

    private final String                                  requestedTemplate;

    public TemplateGalleryUI(@Value("${" + TEMPLATE_PROPERTY + ":}") String requestedTemplate)
    {
        this.requestedTemplate = requestedTemplate == null ? "" : requestedTemplate.trim();
    }

    /**
     * The templates this gallery serves
     */
    public static List<UIComponentFactoryFunction> registeredTemplates()
    {
        return REGISTRY;
    }

    /**
     * The name a template class declares with {@link Template#name()}
     *
     * @throws IllegalStateException
     *             if the class is not annotated
     */
    public static String templateName(Class<?> templateClass)
    {
        return annotationOf(templateClass).name();
    }

    @Override
    public void accept(ReactUI reactUI)
    {
        Map<String, UIComponentFactoryFunction> templatesByName = this.registeredTemplatesByName();
        if (this.requestedTemplate.isEmpty())
        {
            reactUI.addNewComponent(factory -> this.index(factory, null));
        }
        else if (templatesByName.containsKey(this.requestedTemplate))
        {
            reactUI.addNewComponent(templatesByName.get(this.requestedTemplate));
        }
        else
        {
            reactUI.addNewComponent(factory -> this.index(factory, this.requestedTemplate));
        }
    }

    private UIComponent<?> index(UIComponentFactory factory, String unknownTemplate)
    {
        Page page = factory.newPage()
                           .withTitle(INDEX_TITLE)
                           .withSubtitle(INDEX_SUBTITLE);
        if (unknownTemplate != null)
        {
            page.addContent(factory.newAlert()
                                   .withStyle(Alert.Style.DANGER)
                                   .withContent(factory.newParagraph()
                                                       .addNonTranslatedText(UNKNOWN_MESSAGE + unknownTemplate)));
        }

        UnsortedList list = factory.newUnsortedList();
        REGISTRY.forEach(template -> list.addEntry(factory.newParagraph()
                                                          .addComponent(factory.newText()
                                                                               .addNonTranslatedText(annotationOf(template.getClass()).name())
                                                                               .withEmphasis(Text.Emphasis.BOLD))
                                                          .addNonTranslatedText(" - " + annotationOf(template.getClass()).intent())));
        return page.addContent(list);
    }

    private Map<String, UIComponentFactoryFunction> registeredTemplatesByName()
    {
        Map<String, UIComponentFactoryFunction> templatesByName = new LinkedHashMap<>();
        for (UIComponentFactoryFunction template : REGISTRY)
        {
            String name = annotationOf(template.getClass()).name();
            if (templatesByName.put(name, template) != null)
            {
                throw new IllegalStateException("Two registered templates are named '" + name + "'");
            }
        }
        return templatesByName;
    }

    private static Template annotationOf(Class<?> templateClass)
    {
        Template template = templateClass.getAnnotation(Template.class);
        if (template == null)
        {
            throw new IllegalStateException(templateClass.getName() + " is registered as a screen template but carries no @" + Template.class.getSimpleName());
        }
        return template;
    }
}
