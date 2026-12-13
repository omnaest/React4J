import React from "react";
import { I18nRenderer, I18nTextValue } from "../../I18nText";
import { Form } from "react-bootstrap";

export class FormDescriptionHelper {
    public static renderDescriptionLegacy(htmlId: string, description: I18nTextValue): React.ReactNode {
        if (!FormDescriptionHelper.hasText(description)) {
            return null;
        }
        return (
            <small id={FormDescriptionHelper.determineOptionalDescriptionHtmlId(htmlId)}
                className="form-text text-muted"
            >{I18nRenderer.render(description)}</small>
        );
    }

    /**
     * The description element, or nothing when there is no description text: an empty <small> is an element that
     * labels nothing, and the control's aria-describedby must not point at it (see determineAriaDescribedBy).
     * An element without an id of its own (a form button has no field) still shows its text, just without an id.
     */
    public static renderDescription(htmlId: string | null | undefined, description: I18nTextValue): React.ReactNode {
        if (!FormDescriptionHelper.hasText(description)) {
            return null;
        }
        return (
            <Form.Text
                id={FormDescriptionHelper.determineOptionalDescriptionHtmlId(htmlId)}
                muted
            >{I18nRenderer.render(description)}</Form.Text>
        );
    }

    public static hasText(description: I18nTextValue | undefined): boolean {
        return (I18nRenderer.render(description as I18nTextValue) || "").trim().length > 0;
    }

    /**
     * The value of a control's aria-describedby: the description id (only when the description element is rendered
     * and has an id) followed by the validation feedback ids, or undefined when there is nothing to reference, so that
     * no empty or trailing-space attribute reaches the DOM.
     */
    public static determineAriaDescribedBy(htmlId: string | null | undefined, description: I18nTextValue | undefined, descriptionRendered: boolean, validationFeedbackIds: string): string | undefined {
        const descriptionId = descriptionRendered && FormDescriptionHelper.hasText(description)
            ? FormDescriptionHelper.determineOptionalDescriptionHtmlId(htmlId)
            : undefined;
        const tokens = [descriptionId, ...(validationFeedbackIds || "").split(/\s+/)].filter((token) => token && token.length > 0);
        return tokens.length > 0 ? tokens.join(" ") : undefined;
    }

    public static determineDescriptionHtmlId(htmlId: string): string {
        return htmlId + "_description";
    }

    private static determineOptionalDescriptionHtmlId(htmlId: string | null | undefined): string | undefined {
        return htmlId ? FormDescriptionHelper.determineDescriptionHtmlId(htmlId) : undefined;
    }
}
