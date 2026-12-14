import React from "react";
import { FormElement } from "../Form";
import { DataContextManager } from "../../../data/DataContextManager";
import { I18nRenderer, I18nTextValue } from "../../I18nText";
import { RenderingSupport } from "../../../Renderer";
import { ValidationMessageHelper } from "../helper/ValidationMessageHelper";
import { FormDescriptionHelper } from "../helper/FormDescriptionHelper";
import { FormLabelHelper } from "../helper/FormLabelHelper";
import { Handler, HandlerFactory, ServerHandler } from "../../../handler/Handler";
import { Form } from "react-bootstrap";
import { renderSlotIcon } from "../../Icon";

export interface InputFormElement extends FormElement {
    input: InputFormNode;
}

export interface InputFormNode {
    type: string;
    placeholder: I18nTextValue;
    submitOnEnter?: ServerHandler;
    /** Present (true) only for a password input with a show/hide toggle (server: Form.InputFormElement#withVisibilityToggle); absent renders the input as before. */
    visibilityToggle?: boolean;
    /** The framework labels of the toggle (SHOW_PASSWORD / HIDE_PASSWORD); the English fallback applies when absent. */
    showLabel?: I18nTextValue;
    hideLabel?: I18nTextValue;
}

export interface Props {
    id: string;
    element: InputFormElement
    renderingSupport?: RenderingSupport;
    onUpdate: (element: InputFormElement, value: string) => void
    updateCounter: number;
    /** Rendered inside a Bootstrap input group: emit only the control (see Form.withInlineControls). */
    inline?: boolean;
}

interface State {
    /** Whether the typed password is shown as text; browser-local, never sent to the server (plan-372 K4). */
    revealed: boolean;
}

/** The English of the toggle's accessible names; the node's framework labels (SHOW_PASSWORD, HIDE_PASSWORD) win, this is the fallback of a server that predates them. */
const SHOW_PASSWORD_ENGLISH = "Show password";
const HIDE_PASSWORD_ENGLISH = "Hide password";

/** The hook class of the visibility toggle; Form.tsx skips it when Enter activates "the first enabled button". */
export const VISIBILITY_TOGGLE_CLASS = "react4j-visibility-toggle";

export class Input extends React.Component<Props, State> {
    public static TYPE: string = "INPUT";

    public state: State = { revealed: false };

    private handleInputChange(element: InputFormElement, value: string) {
        this.props.onUpdate(element, value);
    }

    private handleKeyDown(element: InputFormElement, event: React.KeyboardEvent<HTMLInputElement>) {
        const submitOnEnter = element.input?.submitOnEnter;
        if (event.key === "Enter" && submitOnEnter) {
            // Block any implicit native <form> submission (buttons here are deliberately type="button"
            // to avoid double-submit) and replay the server handler via the same /ui/event path the
            // button click and the file-upload onComplete already use. onChange has already committed
            // this keystroke to the data context, so the current value is server-visible before this fires.
            event.preventDefault();
            HandlerFactory.handleEvent(submitOnEnter as Handler, this.props.renderingSupport?.uiContextAccessor, this.props.renderingSupport?.nodeContextAccessor);
        }
    }

    /**
     * The show/hide button of a password input (Form.InputFormElement#withVisibilityToggle). It toggles the control's
     * type locally; the value is never touched and nothing is sent. The accessible name is the label of the action the
     * press performs, so it flips with aria-pressed, as the K4 design asks.
     */
    private renderVisibilityToggle(htmlId: string): JSX.Element {
        const input = this.props.element.input;
        const revealed = this.state.revealed;
        const label = revealed ? I18nRenderer.renderLabel(input.hideLabel, HIDE_PASSWORD_ENGLISH) : I18nRenderer.renderLabel(input.showLabel, SHOW_PASSWORD_ENGLISH);
        return (
            <button
                type="button"
                // Bootstrap's own addon class: its border is the input's border colour on every preset and colour mode (btn-outline-secondary's was clearly darker, and the
                // `border` utility is translucent on Tabler). Reboot keeps the button's pointer cursor and the browser's focus ring.
                className={"input-group-text " + VISIBILITY_TOGGLE_CLASS}
                aria-controls={htmlId}
                aria-pressed={revealed}
                aria-label={label}
                disabled={this.props.element.disabled === true}
                onClick={() => this.setState((previous) => ({ revealed: !previous.revealed }))}
            >
                {renderSlotIcon(revealed ? "eye-slash" : "eye", false)}
            </button>
        );
    }

    public render(): JSX.Element {
        const element = this.props.element;
        const uiContext = this.props.renderingSupport?.uiContextAccessor?.getUIContextById(element.contextId);
        const htmlId = this.props.id;
        const ariaDescribedByValidation = ValidationMessageHelper.determineValidationFeedbackJoinedHtmlIds(htmlId, uiContext, element.field);
        const hasToggle = element.input?.visibilityToggle === true;
        const control = (
            <>
                <Form.Control
                    id={htmlId}
                    type={hasToggle && this.state.revealed ? "text" : element.input?.type || "text"}
                    name={element.field}
                    placeholder={I18nRenderer.render(element.input?.placeholder)}
                    value={DataContextManager.getFieldValue(element.contextId, element.field, this.props.renderingSupport?.uiContextAccessor)}
                    onChange={(event) => this.handleInputChange(element, event.target.value)}
                    onKeyDown={(event) => this.handleKeyDown(element, event as React.KeyboardEvent<HTMLInputElement>)}
                    required={element.required === true}
                    readOnly={element.readonly === true}
                    {...ValidationMessageHelper.determineFormControlValidationProperties(htmlId, uiContext, element.field)}
                    aria-describedby={FormDescriptionHelper.determineAriaDescribedBy(htmlId, element.description, !this.props.inline, ariaDescribedByValidation)}
                    aria-label={I18nRenderer.render(element.label) || I18nRenderer.render(element.input?.placeholder)}
                />
            </>
        );
        const label = !this.props.inline && FormLabelHelper.renderLabel(htmlId, element.label);
        const description = !this.props.inline && FormDescriptionHelper.renderDescription(htmlId, element.description);
        const feedback = ValidationMessageHelper.renderValidationFeedback(htmlId, uiContext, element.field);

        if (!hasToggle) {
            return (
                <>
                    {/* Inline mode emits ONLY the control. Bootstrap flattens the corners of every .input-group child
                        that is not first or last, so a label before the input or a description after it makes the input
                        neither - and the group renders square at both ends instead of rounded. The label's text becomes
                        the accessible name, so nothing is lost to a screen reader. */}
                    {label}
                    {control}
                    {description}
                    {feedback}
                </>
            );
        }
        if (this.props.inline) {
            // Already inside the form's input group: the toggle joins it as one more child.
            return (<>{control}{this.renderVisibilityToggle(htmlId)}{feedback}</>);
        }
        // Bootstrap's documented shape: the validation feedback is the LAST child of a .has-validation group, and the
        // label and the description stay outside it.
        return (
            <>
                {label}
                <div className="input-group has-validation">
                    {control}
                    {this.renderVisibilityToggle(htmlId)}
                    {feedback}
                </div>
                {description}
            </>
        );
    }
}
