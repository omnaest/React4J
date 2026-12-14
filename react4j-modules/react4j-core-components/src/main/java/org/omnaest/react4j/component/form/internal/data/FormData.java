package org.omnaest.react4j.component.form.internal.data;

import java.util.List;

import org.omnaest.react4j.component.form.internal.element.RenderableFormElement;
import org.omnaest.react4j.domain.DataEventHandler;
import org.omnaest.react4j.domain.context.document.Document;

import lombok.Builder;
import lombok.Builder.Default;
import lombok.Data;
import lombok.Singular;

@Data
@Builder(toBuilder = true)
public class FormData
{
    @Singular("addElement")
    private List<RenderableFormElement> elements;

    @Default
    private boolean                     responsive = true;

    private boolean                     inlineControls;

    private boolean                     buttonRow;

    private Document                    document;

    private DataEventHandler            eventHandler;
}
