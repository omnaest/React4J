
import React from "react";
import { Node, Renderer, RenderingSupport, Target } from "../Renderer";
import { RenderingSupportContext } from "../support/RenderingSupportContext";
import { Handler, HandlerFactory } from "../handler/Handler";
import { I18nRenderer, I18nTextValue } from "./I18nText";
import { Modal as BSModal } from "react-bootstrap";

export interface ModalNode extends Node {
    title: I18nTextValue;
    content: Node;
    footer?: Node;
    /** The framework label "Dialog": the accessible name of a modal that has no title. Present only for an untitled modal. */
    dialogLabel?: I18nTextValue;
    visible: boolean;
    size?: string;
    centered: boolean;
    fullscreen: boolean;
    onClose?: Handler;
}

export interface Props {
    node: ModalNode;
}

// A node that carries no location (a hand-built or static one) is told apart by the next number of this counter instead, once per mounted modal.
let nextModalNumber = 0;

/**
 * The id of a modal's title element, derived from the node's location (its target), so it is unique per document and the same on every render of the same
 * modal; every character that is not valid in a plain id token is replaced.
 */
export function modalTitleIdOf(target: Target | undefined | null, fallbackNumber: number): string {
    const location = target && target.length > 0 ? target.join("-").replace(/[^A-Za-z0-9_-]/g, "_") : "n" + fallbackNumber;
    return "react4j-modal-title-" + location;
}

export class Modal extends React.Component<Props, {}> {
    public static TYPE: string = "MODAL";
    public static contextType = RenderingSupportContext;

    private readonly fallbackNumber: number = nextModalNumber++;

    public render(): JSX.Element {
        const node = this.props.node;
        const renderingSupport = this.context as RenderingSupport | undefined;
        const titleText = node.title ? node.title["DEFAULT"] : undefined;
        const titled = !!titleText && titleText.trim().length > 0;
        const titleId = modalTitleIdOf(node.target, this.fallbackNumber);

        return (
            <BSModal
                show={node.visible}
                onHide={node.onClose ? () => HandlerFactory.handleEvent(node.onClose as Handler, renderingSupport?.uiContextAccessor, renderingSupport?.nodeContextAccessor) : () => { }}
                size={node.size ? (node.size as "sm" | "lg" | "xl") : undefined}
                centered={node.centered}
                fullscreen={node.fullscreen ? true : undefined}
                aria-labelledby={titled ? titleId : undefined}
                aria-label={titled ? undefined : I18nRenderer.renderLabel(node.dialogLabel, "Dialog")}
            >
                <BSModal.Header closeButton>
                    <BSModal.Title id={titled ? titleId : undefined}>{I18nRenderer.render(node.title)}</BSModal.Title>
                </BSModal.Header>
                <BSModal.Body>
                    {Renderer.render(node.content)}
                </BSModal.Body>
                {node.footer ? (
                    <BSModal.Footer>
                        {Renderer.render(node.footer)}
                    </BSModal.Footer>
                ) : <></>}
            </BSModal>
        );
    }
}

