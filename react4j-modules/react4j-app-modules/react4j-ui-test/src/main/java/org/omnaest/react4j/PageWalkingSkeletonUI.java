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

import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.domain.ReactUI;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.context.document.Document.Field;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Walking skeleton of {@link Page} (plan-372 B1): a setup screen like the first screen of an application that guards something behind a master password
 * (a title, a sentence of explanation, one password field, one primary button), inside a narrow {@code Page}. Before {@code Page} such a screen was an input
 * and a button glued to the top left corner of an empty window.
 * <p>
 * The SOLE served page when the {@value #PROFILE} Spring profile is active, and only then (never together with {@code treeTableFullWindow}, which keeps
 * its own page): {@code @Profile("pageWalkingSkeleton & !treeTableFullWindow")} here is paired with
 * {@code !pageWalkingSkeleton} on {@link ComponentShowcaseUI} and {@link MockUI}, so that for every combination of the selecting profiles exactly one
 * provider claims the default context path (see {@link TreeTableFullWindowUI} for the mechanism). The browser tests of this screen are {@code PageWalkingSkeletonModernIT} and its siblings in {@code browser.theme}.
 */
@Service
@Profile(PageWalkingSkeletonUI.PROFILE + " & !treeTableFullWindow")
public class PageWalkingSkeletonUI implements ReactUIProvider
{
    public static final String  PROFILE        = "pageWalkingSkeleton";

    public static final String  TITLE          = "Set up your vault";
    public static final String  SUBTITLE       = "Choose a master password. It cannot be recovered.";
    public static final String  PASSWORD_LABEL = "Master password";
    public static final String  SUBMIT_BUTTON  = "Set up";

    private static final String PASSWORD_FIELD = "masterPassword";

    @Override
    public void accept(ReactUI reactUI)
    {
        reactUI.addNewComponent(factory -> factory.newPage()
                                                  .withWidth(Page.Width.NARROW)
                                                  .withTitle(TITLE)
                                                  .withSubtitle(SUBTITLE)
                                                  .addContent(factory.newForm()
                                                                     .withUIContext((form, uiContext, initialData) -> this.fillForm(form, uiContext.getFirstDocument()))));
    }

    private void fillForm(Form form, Document document)
    {
        Field password = document.getField(PASSWORD_FIELD);
        form.addInputField(input -> input.attachToField(password)
                                         .withLabel(PASSWORD_LABEL)
                                         .withType(Form.InputFormElement.InputType.PASSWORD));
        form.addButton(button -> button.withText(SUBMIT_BUTTON)
                                       .withVariant(Form.ButtonFormElement.Variant.PRIMARY)
                                       .onClick((data, context) -> data));
    }
}
