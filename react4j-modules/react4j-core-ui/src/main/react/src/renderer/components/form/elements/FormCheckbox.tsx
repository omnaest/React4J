import React from "react";
import { I18nRenderer, I18nTextValue } from "../../I18nText";
import { FormLabelHelper } from "../helper/FormLabelHelper";
import { FormElement } from "../Form";
import { RenderingSupport } from "../../../Renderer";
import { ValidationMessageHelper } from "../helper/ValidationMessageHelper";
import { FormDescriptionHelper } from "../helper/FormDescriptionHelper";
import { DataContextManager } from "../../../data/DataContextManager";
import { Form, FormCheck } from "react-bootstrap";
import Feedback from "react-bootstrap/esm/Feedback";

export interface FormCheckboxFormElement extends FormElement {
    checkbox: FromCheckboxNode;
}

export interface FromCheckboxNode {
    checkboxType: "regular" | "switch"
}

export interface Props {
    id: string;
    element: FormCheckboxFormElement
    renderingSupport?: RenderingSupport;
    onUpdate: (element: FormCheckboxFormElement, value: string) => void
    updateCounter: number;
    /** Set (by the form) only for a checkbox that gates a button (Form.ButtonFormElement#withDisabledUntilChecked): the id of a span around the label text, which the button's aria-describedby names. */
    labelId?: string;
}

export class FormCheckbox extends React.Component<Props, {}> {
    public static TYPE: string = "FORMCHECKBOX";

    /** Appended to the checkbox's html id to form the id of the label span of a gating checkbox. */
    public static GATE_LABEL_ID_SUFFIX: string = "_label";

    private handleInputChange(element: FormCheckboxFormElement, value: string) {
        this.props.onUpdate(element, value);
    }

    public render(): JSX.Element {
        const element = this.props.element;
        const uiContext = this.props.renderingSupport?.uiContextAccessor?.getUIContextById(element.contextId);
        const htmlId = this.props.id;
        const ariaDescribedByValidation = ValidationMessageHelper.determineValidationFeedbackJoinedHtmlIds(htmlId, uiContext, element.field);
        const value = DataContextManager.getFieldValue(element.contextId, element.field, this.props.renderingSupport?.uiContextAccessor);
        return (
            <>
                <Form.Check
                    type={element.checkbox?.checkboxType === "switch" ? "switch" : "checkbox"}
                    id={htmlId}
                    label={this.props.labelId ? <span id={this.props.labelId}>{I18nRenderer.render(element.label)}</span> : I18nRenderer.render(element.label)}
                    checked={value === "true"}
                    onChange={(event) => this.handleInputChange(element, event.target.checked ? "true" : "false")}
                    disabled={element.disabled}
                    readOnly={element.readonly}
                    required={element.required}
                    {...ValidationMessageHelper.determineFormControlValidationProperties(htmlId, uiContext, element.field)}
                    aria-describedby={FormDescriptionHelper.determineAriaDescribedBy(htmlId, element.description, true, ariaDescribedByValidation)}
                />
                {FormDescriptionHelper.renderDescription(htmlId, element.description)}
            </>
        );
    }
}
