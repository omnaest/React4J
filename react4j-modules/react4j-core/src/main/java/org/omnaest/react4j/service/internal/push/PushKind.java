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
package org.omnaest.react4j.service.internal.push;

/**
 * The closed push vocabulary (plan-363 C3). A fourth kind is a wire contract change that must say whether it is an assertion or a one-shot.
 */
public enum PushKind
{
    /** one-shot, consume-on-apply */
    APPEND_TEXT("appendText", true),
    /** state assertion */
    SET_TEXT("setText", true),
    /** idempotent refresh signal */
    RERENDER("rerender", false);

    private final String  wireName;
    private final boolean carriesText;

    private PushKind(String wireName, boolean carriesText)
    {
        this.wireName = wireName;
        this.carriesText = carriesText;
    }

    /**
     * @return the value of the {@code kind} key of a push frame
     */
    public String getWireName()
    {
        return this.wireName;
    }

    /**
     * @return whether a push frame of this kind carries the {@code text} key
     */
    public boolean carriesText()
    {
        return this.carriesText;
    }
}
