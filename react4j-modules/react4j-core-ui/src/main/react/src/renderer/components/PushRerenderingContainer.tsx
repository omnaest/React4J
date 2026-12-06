import React from "react";
import { Backend } from "../../backend/Backend";
import { PushClient } from "../../push/PushClient";
import { Node, Renderer, Target } from "../Renderer";
import { RenderingSupportContext } from "../support/RenderingSupportContext";
import { RenderingSupportHelper, UIContextsState, UpdateActions } from "../support/RenderingSupportHelper";

export interface PushRerenderingContainerNode extends Node
{
    name: string;
    content: Node;
}

export interface Props
{
    node: PushRerenderingContainerNode;
}

interface State
{
}

type PropsWithReduxStore = Props & UIContextsState & UpdateActions;

/**
 * The client of the server's PushRerenderingContainer (plan-363): IntervalRerenderingContainer with a pushed trigger instead
 * of a timer. While mounted it is registered with PushClient under its name; a pushed `rerender(name)`, and every heal,
 * re-fetches it through `POST ui {target}` (Backend.getUISubNode) and dispatches the node to the store, which this
 * component is connected to exactly as IntervalRerenderingContainer is.
 *
 * Latest re-fetch wins (plan-363 S2b): re-fetches of one container may overlap (a rerender at turn start and another at turn
 * end, or a heal), and their responses may arrive in any order. Each re-fetch takes the next number, and its response is
 * dispatched only while it is still the most recently started one, so an older response arriving last is discarded. A
 * failed latest re-fetch dispatches nothing, so it never lets an older response through either. Nothing is aborted or
 * skipped: every re-fetch is still sent.
 */
class PushRerenderingContainer extends React.Component<PropsWithReduxStore, State>
{
    public static TYPE: string = "PUSHRERENDERINGCONTAINER";

    private unregister: (() => void) | null = null;
    /** The number of this container's most recently started re-fetch: only that re-fetch's response is dispatched (plan-363 S2b). */
    private latestRefetch = 0;

    public componentDidMount(): void
    {
        PushClient.activate();
        this.unregister = PushClient.registerContainer(() => this.props.node?.name, () => this.reloadAndRefresh());
    }

    public componentWillUnmount(): void
    {
        if (this.unregister)
        {
            this.unregister();
            this.unregister = null;
        }
    }

    private reloadAndRefresh(): void
    {
        const target: Target = this.props?.node?.target;
        if (target)
        {
            const refetch = ++this.latestRefetch;
            Backend.getUISubNode(target)
                .then((node) => {
                    if (node && refetch === this.latestRefetch)
                    {
                        this.props.updateNodeAction(node);
                    }
                })
                .catch((error) => console.warn("React4J server push: re-fetching push container " + target.join(".") + " failed", error));
        }
    }

    public render(): JSX.Element
    {
        const renderingSupport = RenderingSupportHelper.newRenderingSupport(this.props, this.props);
        return (
            <RenderingSupportContext.Provider value={renderingSupport}>
                {
                    Renderer.render(this.props.node?.content, renderingSupport)
                }
            </RenderingSupportContext.Provider>
        );
    }
}

export default RenderingSupportHelper.connect<typeof PushRerenderingContainer>(PushRerenderingContainer, (props: Props) => props.node?.content?.uiContextIds, (props: Props) => props.node);
