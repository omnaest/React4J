package org.omnaest.react4j.service.internal.attachment;

/**
 * The identity of one browser page for the framework: whose page (the principal name, null for an anonymous request, as the push registry keys
 * it) and which page (the client's page id, null for the one <i>unidentified</i> page a principal has when its client sends no usable id).
 */
public record PageKey(String principal, String pageId) {
    public boolean isIdentified()
    {
        return this.pageId != null;
    }
}
