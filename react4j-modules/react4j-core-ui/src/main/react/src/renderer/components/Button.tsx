import React from "react";
import { Node, RenderingSupport } from "../Renderer";
import { RenderingSupportContext } from "../support/RenderingSupportContext";
import { BusyScopeContext } from "../support/BusyScopeContext";
import { SelectedRowContext } from "../support/SelectedRowContext";
import { Handler, HandlerFactory } from "../handler/Handler";
import { I18nRenderer, I18nTextValue } from "./I18nText";
import { hasVisibleText, renderSlotIcon } from "./Icon";
import { Button as BSButton, Spinner as BSSpinner } from "react-bootstrap";

export interface ButtonNode extends Node {
    name: I18nTextValue;
    style: string;
    ariaLabel?: string;
    /** The Font Awesome key of the icon shown before the text; absent when the button has none. */
    icon?: string;
    /** Internal: true for the name link of a table row (`Table.Cell#withLink`); absent for every other button. */
    inlineLink?: boolean;
    /** Internal: true for the "back" button of `MasterDetails#withBackAction`; absent for every other button. After its round trip the selected link of the master pane beside it takes the focus. */
    returnFocusToSelection?: boolean;
    onClick?: Handler;
}

export interface Props {
    node: ButtonNode;
}

interface State {
    busy: boolean;
}

/**
 * The utilities that turn a `btn-link` into an inline name link, plus the unstyled hook `react4j-inline-link` (Tabler gives `.btn` a 40px minimum height, see
 * react4j-tabler.scss item 8); only the table name link (`inlineLink`) carries them, and the server's static table render writes the same tokens.
 */
export const INLINE_LINK_CLASS = "p-0 border-0 align-baseline text-start react4j-inline-link";

/**
 * Added to the inline link of the SELECTED row or record only (see `SelectedRowContext`): the primary link colour measures under 4.5:1 on the tint of a selected
 * row on the stock sheet, and the body emphasis colour reads on every sheet and mode. The static table render writes the same token.
 */
export const SELECTED_LINK_CLASS = "text-body-emphasis";

/** How many animation frames the focus move after "back" waits for the master pane to be displayed again (about one second at 60 Hz). Then it gives up silently. */
export const FOCUS_RETURN_MAX_FRAMES = 60;

/**
 * After the "back" button of a master-detail screen: moves the focus to the link of the selected row or record in the master pane BESIDE the button, never
 * anywhere else in the document (the navigation marks its current page `aria-current="page"`, which must never match). The master pane is found by walking up from
 * the clicked button to the first ancestor `.column` that has a sibling `.column` in its row. Only `[aria-current="true"]` rows and records match; without a
 * selected one the first link of that pane is used.
 *
 * TWO STEPS, because the button is gone by the time its round trip is over: the server re-renders the screen with the other pane active, and the back button only
 * exists while the details are active. `prepareFocusReturn` therefore reads the structure NOW (at the click, with the button still attached) and remembers the row
 * element; the function it returns runs after the round trip, reads the panes of that row again and retries each animation frame, at most
 * {@link FOCUS_RETURN_MAX_FRAMES} times, because the master pane is still hidden (display none) until the re-render is committed and a hidden element takes no
 * focus. Then it gives up silently.
 */
export function prepareFocusReturn(origin: Element): () => void {
    let ownPane: Element | null = null;
    let row: Element | null = null;
    for (let node: Element | null = origin; node && node.parentElement; node = node.parentElement) {
        if (node.classList.contains("column")) {
            const others = Array.from(node.parentElement.children).filter((child) => child !== node && child.classList.contains("column"));
            if (others.length > 0) {
                ownPane = node;
                row = node.parentElement;
                break;
            }
        }
    }
    return () => {
        if (!row || !ownPane) {
            return;
        }
        let frames = 0;
        const attempt = (): void => {
            const panes = Array.from(row!.children).filter((child) => child !== ownPane && child.classList.contains("column"));
            for (const pane of panes) {
                const selected = pane.querySelector<HTMLElement>('[aria-current="true"] .react4j-inline-link');
                const target = selected || pane.querySelector<HTMLElement>(".react4j-inline-link, a[href]");
                if (target) {
                    // focusing an element that is still display:none does nothing, so the check on activeElement is the "is it displayed yet" test
                    target.focus();
                    if (document.activeElement === target) {
                        return;
                    }
                }
            }
            if (++frames < FOCUS_RETURN_MAX_FRAMES) {
                window.requestAnimationFrame(attempt);
            }
        };
        window.requestAnimationFrame(attempt);
    };
}
/**
 * A button that shows, and enforces, that it is waiting on the server.
 *
 * WHY IT TRACKS ITS OWN ROUND TRIP RATHER THAN THE GLOBAL ONE. `InFlightTracker` counts every request the
 * application has outstanding, which is the right input for the page-level indicator and the wrong one here: a
 * table fetching its next page in another panel would spin an unrelated button. This waits on the promise its own
 * click returned.
 *
 * WHY DISABLING MATTERS MORE THAN THE SPINNER. A server handler is usually a mutation. Without this, a slow
 * handler invites a second click - and a second click means doing the thing twice, silently. That is not a
 * hypothetical: it was hit during development, clicking Send while an Enter-triggered submission of the same form
 * was still in flight. The spinner explains the disabling; the disabling is the part that prevents a bug.
 *
 * NO APPEARANCE DELAY, unlike the page-level indicator. That one waits before appearing because a bar sweeping
 * across the top of the window on every fast interaction is visual noise. A button briefly disabling is
 * imperceptible at the same durations, and delaying it would leave exactly the window in which a double click
 * lands.
 */
export class Button extends React.Component<Props, State> {
    public static TYPE: string = "BUTTON";
    public static contextType = RenderingSupportContext;

    /** Guards against a state update after the button has gone, which React warns about and which leaks. */
    private mounted: boolean = false;

    public constructor(props: Props) {
        super(props);
        this.state = { busy: false };
    }

    public componentDidMount(): void {
        this.mounted = true;
    }

    public componentWillUnmount(): void {
        this.mounted = false;
    }

    public render(): JSX.Element {
        const renderingSupport = this.context as RenderingSupport | undefined;
        return (
            <SelectedRowContext.Consumer>
            {(selectedRow) => (
            <BusyScopeContext.Consumer>
                {(busyScope) => (
                    <BSButton
                        // react-bootstrap builds "btn-<variant>" itself, so pass the bare token. An unset style stays
                        // "" (not undefined, which react-bootstrap would default to "primary") so no btn-* class is added.
                        variant={this.props.node.style || ""}
                        // The table name link: no padding or border, so its text sits on the baseline and the left edge of the cells around it.
                        className={this.props.node.inlineLink ? INLINE_LINK_CLASS + (selectedRow ? " " + SELECTED_LINK_CLASS : "") : undefined}
                        aria-label={this.props.node.ariaLabel || undefined}
                        // A busy inline link stays enabled (aria-disabled, clicks ignored): a focused button that becomes disabled loses the keyboard focus, and the
                        // link of a table row is activated with Enter or Space and must still hold the focus when the round trip is over.
                        disabled={this.props.node.inlineLink ? undefined : this.state.busy}
                        aria-disabled={this.props.node.inlineLink && this.state.busy ? true : undefined}
                        // Tells assistive technology that this control is working, which a visual spinner
                        // conveys to everyone else. Without it the button simply goes quiet and unresponsive.
                        aria-busy={this.state.busy || undefined}
                        onClick={this.props.node.onClick
                            ? (event: React.MouseEvent<HTMLButtonElement>) => this.handleClick(event, busyScope, renderingSupport)
                            : undefined}
                    >
                        {this.state.busy && (
                            <>
                                <BSSpinner as="span" animation="border" size="sm" role="status" aria-hidden="true" />
                                &nbsp;
                            </>
                        )}
                        {renderSlotIcon(this.props.node.icon, hasVisibleText(this.props.node.name))}
                        {I18nRenderer.render(this.props.node.name)}
                    </BSButton>
                )}
            </BusyScopeContext.Consumer>
            )}
            </SelectedRowContext.Consumer>
        );
    }

    private handleClick(event: React.MouseEvent<HTMLButtonElement>, busyScope: { reportBusy(busy: boolean): void }, renderingSupport?: RenderingSupport): void {
        // read the structure before the round trip: the back button is removed from the page by the re-render (see prepareFocusReturn)
        const returnFocus = this.props.node.returnFocusToSelection ? prepareFocusReturn(event.currentTarget) : undefined;
        if (this.props.node.inlineLink && this.state.busy) {
            return;
        }
        this.setState({ busy: true });
        busyScope.reportBusy(true);

        HandlerFactory.onClick(this.props.node.onClick as Handler, renderingSupport?.uiContextAccessor, renderingSupport?.nodeContextAccessor)(event)
            .finally(() => {
                // Always cleared, including on failure. A control left disabled after an error is a dead end on
                // the one occasion the user most needs to try again - which is why handleEvent resolves rather
                // than rejects when a round trip fails.
                busyScope.reportBusy(false);
                if (this.mounted) {
                    this.setState({ busy: false });
                }
                if (returnFocus) {
                    returnFocus();
                }
            });
    }
}
