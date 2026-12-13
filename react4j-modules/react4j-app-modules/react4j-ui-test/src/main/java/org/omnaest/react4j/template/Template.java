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
package org.omnaest.react4j.template;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class of this package as a screen template (plan-372 slice D1): a complete, compiled, copyable full-screen layout built only with the React4J
 * API, rooted in a {@code Page}, for an agent or a developer to start a new screen from.
 * <p>
 * A template is ONE class: it implements {@code UIComponentFactoryFunction}, holds its sample data inline and has no Spring dependency, so copying that
 * single file into an application is the whole adoption. The marker is read by the gallery provider ({@code TemplateGalleryUI}, which lists and renders the
 * templates) and by the registry guard test, which fails when the annotated classes of this package and the gallery's registry differ.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Template
{
    /**
     * The unique name of the template, the value of the property {@code react4j.template} that renders it, in lower case words joined by hyphens
     */
    String name();

    /**
     * One sentence: which screen this template is the starting point for
     */
    String intent();
}
