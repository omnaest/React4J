package org.omnaest.react4j.component.form.internal.renderer.node.element;

import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Handler;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FormButtonNode
{
    @JsonProperty
    private I18nTextValue text;

    @JsonProperty
    private boolean       outline;

    @JsonProperty
    private String        variant;

    @JsonProperty
    private String        size;

    @JsonProperty
    private Handler       onClick;

    /** The Font Awesome key of the icon shown before the text; absent from the JSON when no icon was set. */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String        icon;

}
