import React, { Dispatch } from "react";
import { ConnectedComponent, connect } from 'react-redux';
import { RootReducerState, UIContextStates } from '../../reducer/StoreStates';
import { Node, RenderingSupport } from '../Renderer';
import { UIContext, UIContextAccessor } from '../data/DataContextManager';
import { Actions } from "../../reducer/Actions";
import * as actions from '../../reducer/Action';
import LocalRerenderingContainer from "../components/LocalRerenderingContainer";

export interface UIContextsState {
    uiContextRenderingCounter: number;
    uiContexts: UIContextStates;
}

export interface UpdateUIContextAction {
    (uiContext: UIContext): void;
}

export interface UpdateNodeAction {
    (node: Node): void;
}

export interface UpdateUIContextActions {
    updateUIContext: UpdateUIContextAction;
}

export interface UpdateActions extends UpdateUIContextActions {
    updateNodeAction: UpdateNodeAction;
}

export class RenderingSupportHelper {
    public static connect<C extends typeof React.Component>(container: C, uiContextIdsExtractor: (props: any) => string[] | undefined, defaultNodeProvider: (props: any) => any): ConnectedComponent<C, any> {
        const mapStateToProps = ({ uiContexts, nodes }: RootReducerState, props: any) => {
            let uiContextRenderingCounter = 0;
            const contextIds = uiContextIdsExtractor(props);
            contextIds?.forEach((contextId) => {
                const uiContext: UIContext = uiContexts[contextId];
                uiContextRenderingCounter += uiContext?.updateCounter || 0;
            })
            const node = (nodes[props.node?.target?.join(".")] || defaultNodeProvider(props));
            return { uiContextRenderingCounter, uiContexts, node } as UIContextsState;
        }
        const mapDispatcherToProps = (dispatch: Dispatch<Actions>) => {
            const updateUIContextAction: UpdateUIContextAction = (uiContext: UIContext) => dispatch(actions.updateUIContext(uiContext.contextId, uiContext));
            const updateNodeAction: UpdateNodeAction = (node: Node) => dispatch(actions.updateNode(node.target, node));
            return {
                updateUIContext: updateUIContextAction,
                updateNodeAction: updateNodeAction
            } as UpdateActions;
        }
        return connect(mapStateToProps, mapDispatcherToProps)(container);
    }

    public static newRenderingSupport(uiContextsState: UIContextsState, updateActions: UpdateActions): RenderingSupport {
        return {
            uiContextAccessor: RenderingSupportHelper.newUIContextAccessor(uiContextsState, updateActions),
            nodeContextAccessor: {
                updateNode: (node) => {
                    updateActions.updateNodeAction(node);
                }
            }
        };
    }

    /** Copies the own top-level keys of `source` that `target` does not hold, in place; true when one was added. */
    private static addAbsentKeys(target: { [key: string]: any } | undefined, source: { [key: string]: any } | undefined): boolean {
        let added = false;
        if (target && source) {
            Object.keys(source).forEach((key) => {
                if (!Object.prototype.hasOwnProperty.call(target, key)) {
                    target[key] = source[key];
                    added = true;
                }
            });
        }
        return added;
    }

    private static newUIContextAccessor(uiContextsState: UIContextsState, updateUIContextAction: UpdateUIContextActions): UIContextAccessor {
        const updateUIContext = (uiContext: UIContext) => {
            if (uiContext) {
                uiContext.updateCounter = 1 + Math.max(uiContextsState.uiContexts[uiContext.contextId]?.updateCounter || 0, uiContext.updateCounter || 0);
                uiContextsState.uiContexts[uiContext.contextId] = uiContext;
                updateUIContextAction.updateUIContext(uiContext);
            }
        };
        const getUIContextById = (contextId: string) => {
            if (!uiContextsState.uiContexts[contextId]) {
                uiContextsState.uiContexts[contextId] = {
                    contextId: contextId,
                    data: {},
                    internalData: {},
                    updateCounter: 0
                };
            }
            return uiContextsState.uiContexts[contextId];
        };
        return {
            updateUIContext: updateUIContext,
            initializeUIContext: (uiContextNode?) => {
                const heldUIContext = uiContextNode?.contextId ? uiContextsState.uiContexts[uiContextNode.contextId] : undefined;
                if (uiContextNode?.contextId && heldUIContext) {
                    // plan-372 e71534a5 (O2): a second node with a known id (two Card>Form pairs share "cardimpl.formimpl",
                    // or getUIContextById pre-created an empty entry) only adds the top-level keys the context does not hold.
                    // A held key is never overwritten, so user input survives a re-render; dispatch only when a key was added.
                    const addedData = RenderingSupportHelper.addAbsentKeys(heldUIContext.data, uiContextNode.data);
                    const addedInternalData = RenderingSupportHelper.addAbsentKeys(heldUIContext.internalData, uiContextNode.internalData);
                    if (addedData || addedInternalData) {
                        updateUIContext(heldUIContext);
                    }
                }
                else if (uiContextNode?.contextId) {
                    const uiContext = {
                        ...uiContextNode,
                        updateCounter: 0
                    };
                    if (!uiContext.data) {
                        uiContext.data = {};
                    }
                    if (!uiContext.internalData) {
                        uiContext.internalData = {};
                    }
                    updateUIContext(uiContext);
                }
            },
            getUIContextById: getUIContextById,
            getAllUIContexts: () => Object.values(uiContextsState.uiContexts)
        };
    }
}

