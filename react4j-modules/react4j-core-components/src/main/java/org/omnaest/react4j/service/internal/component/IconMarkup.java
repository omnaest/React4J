package org.omnaest.react4j.service.internal.component;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;

/**
 * The ONE place the static HTML markup of an icon is written. Every static renderer that shows an icon (today the {@code Icon} component itself, and
 * through it {@code Paragraph}, {@code UnsortedList} and the markdown icon directive) calls this, so that the accessibility contract holds for all of
 * them: an icon is {@code aria-hidden="true"} unless it carries a label, in which case it is {@code role="img"} with that label as its name.
 * <p>
 * The client has the same helper in {@code Icon.tsx} ({@code renderIconElement}); the two must stay in step, which the parity tests pin.
 */
public final class IconMarkup
{
    private IconMarkup()
    {
    }

    /**
     * A free standing icon: followed by a non-breaking space, as the client renders it. Nothing for a missing key.
     */
    public static String standalone(String key, String ariaLabel)
    {
        return element(key, ariaLabel, "&nbsp;");
    }

    /**
     * A decorative icon that sits in a layout of its own (no non-breaking space after it) and carries one more class, e.g. a tone colour: always
     * {@code aria-hidden}. The client's counterpart is {@code renderIconElement(key, null, cssClass)}. Nothing for a missing key.
     */
    public static String decorated(String key, String cssClass)
    {
        if (StringUtils.isEmpty(key))
        {
            return "";
        }
        return "<i class=\"fas fa-" + StringEscapeUtils.escapeHtml4(key) + " " + StringEscapeUtils.escapeHtml4(cssClass) + "\" aria-hidden=\"true\"></i>";
    }

    /**
     * The icon-only rule: a control that shows an icon but no visible text announces nothing to a screen reader, so the application must name it.
     * Fails loudly at render, in the application's own call path, instead of shipping an unnamed control.
     *
     * @param component
     *            what is being rendered, for the message ("Button", "Dropdown toggle")
     * @param hasIcon
     *            whether an icon was set
     * @param visibleText
     *            the visible text, or {@code null}
     * @param ariaLabel
     *            the accessible name, or {@code null}
     * @param remedy
     *            the method names the message tells the caller to use
     * @throws IllegalStateException
     *             when {@code hasIcon} and there is neither visible text nor an aria label
     */
    public static void requireNameWhenIconOnly(String component, boolean hasIcon, String visibleText, String ariaLabel, String remedy)
    {
        if (hasIcon && StringUtils.isBlank(visibleText) && StringUtils.isBlank(ariaLabel))
        {
            throw new IllegalStateException(component + " has an icon but no visible text and no accessible name, so a screen reader would announce nothing: call "
                                            + remedy);
        }
    }

    private static String element(String key, String ariaLabel, String content)
    {
        if (StringUtils.isEmpty(key))
        {
            return "";
        }
        StringBuilder markup = new StringBuilder("<i class=\"fas fa-").append(StringEscapeUtils.escapeHtml4(key));
        markup.append('"');
        if (StringUtils.isBlank(ariaLabel))
        {
            markup.append(" aria-hidden=\"true\"");
        }
        else
        {
            markup.append(" role=\"img\" aria-label=\"")
                  .append(StringEscapeUtils.escapeHtml4(ariaLabel))
                  .append('"');
        }
        return markup.append('>')
                     .append(content)
                     .append("</i>")
                     .toString();
    }
}
