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
package org.omnaest.react4j.service.internal.component;

import org.apache.commons.lang3.StringUtils;

/**
 * The render-time preconditions every push component shares (plan-363 C4): a push component in an application that has not enabled server push
 * fails visibly, naming the annotation, instead of rendering a component whose stream silently never connects; and a push component without a
 * name, which no push could ever address, fails too.
 */
public final class ServerPushRequirement
{
    public static final String ENABLE_ANNOTATION = "@EnableReactUIServerPush";

    private ServerPushRequirement()
    {
    }

    /**
     * @param context
     * @param componentType
     *            the simple name of the public component interface, for the message
     * @param name
     *            the configured push name
     * @return the name
     * @throws IllegalStateException
     *             if server push is not enabled, or the name is blank
     */
    public static String requireEnabledAndNamed(ComponentContext context, String componentType, String name)
    {
        if (context == null || !context.isServerPushEnabled())
        {
            throw new IllegalStateException(componentType + " requires the server push channel, which this application has not enabled: annotate the"
                                            + " application with " + ENABLE_ANNOTATION + " (beside @EnableReactUI)");
        }
        if (StringUtils.isBlank(name))
        {
            throw new IllegalStateException(componentType + " requires a name (withName(String)): pushes address it by that name");
        }
        return name;
    }
}
