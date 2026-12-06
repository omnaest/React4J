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

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.omnaest.react4j.push.ServerPush;
import org.omnaest.react4j.service.internal.configuration.ServerPushConfiguration;
import org.springframework.context.annotation.Import;

/**
 * Enables the opt-in server push channel of React4J, beside {@link EnableReactUI}: the {@link ServerPush} bean, the push stream endpoint
 * {@code GET ui/push?view=<id>} and the push components ({@code StreamingText}, {@code PushRerenderingContainer}). An application without it has
 * none of these: no endpoint, no bean, no new request or header, and rendering a push component fails naming this annotation.
 * <p>
 * The stream is a plain GET through the application's own security chain. Properties: see {@link ServerPushConfiguration}
 * ({@code react4j.push.*}).
 *
 * @see ServerPush
 * @author omnaest
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Inherited
@Import(ServerPushConfiguration.class)
public @interface EnableReactUIServerPush
{

}
