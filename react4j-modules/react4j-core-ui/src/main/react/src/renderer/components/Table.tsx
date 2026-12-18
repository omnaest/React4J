import React from "react";
import { Node, Renderer } from "../Renderer";
import { I18nTextValue, I18nRenderer } from "./I18nText";
import { SelectedRowContext } from "../support/SelectedRowContext";

export interface TableNode extends Node {
    columnTitles: I18nTextValue[];
    rows: TableRow[];
    options?: TableOptions;
    /** The visually hidden header text of the trailing actions column; the column exists when a row carries `actions`. */
    rowActionsLabel?: I18nTextValue;
}

export interface TableOptions {
    size: "sm" | "md" | "lg" | "xl" | "xxl";
    responsive: boolean;
    /** The enum name of a density other than the default (absent for the default). */
    density?: string;
    hover?: boolean;
    striped?: boolean;
    /** The enum name of the breakpoint below which rows reflow into stacked records (absent: never). */
    stackedBelow?: string;
    /** The zero-based indexes of the columns whose label and value take the whole width of a stacked record (absent: none; column 0 is the title line already). */
    stackedFullWidthColumns?: number[];
}

export interface TableRow {
    cells: TableCell[];
    /** The action menu of the row (a DROPDOWN node); absent for a row without one. */
    actions?: Node;
    /** True for the selected row; absent otherwise. */
    selected?: boolean;
}

/**
 * The selected row: Bootstrap's active background plus a semibold weight, so the selection is not colour alone. The weight moves nothing: no border or padding is added, so the
 * text of every row keeps the left edge and baseline of its column header. aria-selected is not allowed on a row (aria-current is written instead).
 */
const SELECTED_ROW_CLASS = "table-active fw-semibold";

export interface TableCell {
    content: Node;
}

export interface Props {
    node: TableNode;
}

/**
 * The ONE mapping from a server density (the enum name) to its Bootstrap class; the server's `Table.Density#toCssClass` is the same table. An absent or
 * unknown density adds nothing, like REGULAR.
 */
export const DENSITY_CLASS: { [density: string]: string } = {
    REGULAR: "",
    COMPACT: "table-sm"
};

/** The English of the header text of the actions column; the node's framework label (ROW_ACTIONS) wins, this is the fallback of a server that predates it. */
const ROW_ACTIONS_ENGLISH = "Actions";

export function tableClassName(options?: TableOptions): string {
    const tokens = ["table"];
    const density = options?.density ? DENSITY_CLASS[options.density] : "";
    if (density) {
        tokens.push(density);
    }
    if (options?.hover) {
        tokens.push("table-hover");
    }
    if (options?.striped) {
        tokens.push("table-striped");
    }
    return tokens.join(" ");
}

export class Table extends React.Component<Props, {}> {
    public static TYPE: string = "TABLE";

    public render(): JSX.Element {
        const stackedBelow = this.props.node?.options?.stackedBelow;
        if (stackedBelow) {
            return <StackedTable node={this.props.node} breakpoint={stackedBelow} />;
        }
        const tableSizeClassNameSuffix = this.props.node?.options?.size ? "-" + this.props.node?.options?.size : "";
        return this.props.node?.options?.responsive ? (
            <div className={"table-responsive" + tableSizeClassNameSuffix}>
                {this.renderTable()}
            </div>
        ) : this.renderTable();
    }

    public renderTable(): JSX.Element {
        const hasRowActions = this.props.node.rows.some(row => !!row.actions);
        return (
            <table className={tableClassName(this.props.node?.options)}>
                <thead>
                    <tr>
                        {
                            this.props.node.columnTitles.map((title, index) => (
                                <th key={index} scope="col">{I18nRenderer.render(title)}</th>
                            ))
                        }
                        {
                            hasRowActions ? (
                                <th scope="col"><span className="visually-hidden">{I18nRenderer.renderLabel(this.props.node.rowActionsLabel, ROW_ACTIONS_ENGLISH)}</span></th>
                            ) : null
                        }
                    </tr>
                </thead>
                <tbody>
                    {
                        this.props.node.rows.map((row, index) => (
                            <tr key={index} className={row.selected ? SELECTED_ROW_CLASS : undefined} aria-current={row.selected ? "true" : undefined}>
                                {
                                    row.cells.map((cell, cellIndex) => (
                                        <td key={cellIndex}><SelectedRowContext.Provider value={!!row.selected}>{Renderer.render(cell.content)}</SelectedRowContext.Provider></td>
                                    ))
                                }
                                {
                                    hasRowActions ? (
                                        <td className="text-end">{row.actions ? Renderer.render(row.actions) : null}</td>
                                    ) : null
                                }
                            </tr>
                        ))
                    }
                </tbody>
            </table>
        );
    }
}

/** Bootstrap's breakpoint infixes by the server's `GridContainer.Breakpoint` name, the ONE total mapping (an unknown name gives undefined and the table form). */
const BREAKPOINT_TOKEN: { [breakpoint: string]: string } = { SM: "sm", MD: "md", LG: "lg", XL: "xl", XXL: "xxl" };

/** Bootstrap 5's documented breakpoint widths, used only when the served sheet does not define `--bs-breakpoint-<bp>`. */
const BREAKPOINT_FALLBACK_PX: { [token: string]: number } = { sm: 576, md: 768, lg: 992, xl: 1200, xxl: 1400 };

/**
 * The width in px from which the table form shows. Read from the served sheet's `--bs-breakpoint-<bp>` custom property (so a themed sheet that moves a
 * breakpoint is followed), else Bootstrap's documented value. Undefined for an unknown breakpoint name.
 */
export function stackedBelowWidth(breakpoint: string): { px: number; source: "sheet" | "fallback" } | undefined {
    const token = BREAKPOINT_TOKEN[breakpoint];
    if (!token) {
        return undefined;
    }
    const raw = typeof document !== "undefined" && typeof getComputedStyle === "function"
        ? getComputedStyle(document.documentElement).getPropertyValue("--bs-breakpoint-" + token).trim()
        : "";
    const match = /^(\d+(?:\.\d+)?)px$/.exec(raw);
    return match ? { px: parseFloat(match[1]), source: "sheet" } : { px: BREAKPOINT_FALLBACK_PX[token], source: "fallback" };
}

/** True while the viewport is at or above the breakpoint. Without `matchMedia` (a test renderer, a very old browser) the table form is the answer. */
function useTableFormShows(breakpoint: string): boolean {
    const width = stackedBelowWidth(breakpoint);
    const query = width ? "(min-width: " + width.px + "px)" : undefined;
    const hasMatchMedia = typeof window !== "undefined" && typeof window.matchMedia === "function";
    const [shows, setShows] = React.useState<boolean>(() => (query && hasMatchMedia ? window.matchMedia(query).matches : true));
    React.useEffect(() => {
        if (!query || !hasMatchMedia) {
            setShows(true);
            return undefined;
        }
        const list = window.matchMedia(query);
        const onChange = () => setShows(list.matches);
        onChange();
        if (list.addEventListener) {
            list.addEventListener("change", onChange);
            return () => list.removeEventListener("change", onChange);
        }
        list.addListener(onChange);
        return () => list.removeListener(onChange);
    }, [query, hasMatchMedia]);
    return shows;
}

/**
 * A table that reflows (plan-372 K3d, reshaped by K9 fix round 1, plan-372 section 39). ONE DOM at a time: the table at and above the breakpoint, below it
 * `div[role=list]` with one `div[role=listitem]` record per row. A record is built for a phone: its title line is the FIRST column's cell (the entry's name, a
 * link when the cell is one, text-break so a long name wraps) with the row menu at the top right, and the remaining columns follow as `dl.row.row-cols-2`: per field a
 * `div.col` holding the column title (`dt`, small and muted) above the cell (`dd`), two fields per line; a column declared in `options.stackedFullWidthColumns`
 * (K9 fix round 3: a long value such as an e-mail address wrapped mid-word in a half-width slot) is `col-12`, so it takes a line of its own at the record's whole
 * content width. No field is dropped (the first column's title is
 * the one title not shown, because the title line IS that field) and no id or handler exists twice. A selected row keeps `fw-semibold` and `aria-current` and
 * gets the tint.
 */
function StackedTable(props: { node: TableNode; breakpoint: string }): JSX.Element {
    const tableForm = useTableFormShows(props.breakpoint);
    const node = props.node;
    // a declared column is `col-12` (a Bootstrap utility): inside `row-cols-2` it overrides the half width, so its label and value use the record's whole content width
    const fullWidth = new Set<number>(node.options?.stackedFullWidthColumns ?? []);
    if (tableForm) {
        const options = { ...node.options!, stackedBelow: undefined };
        return <Table node={{ ...node, options }} />;
    }
    return (
        <div role="list">
            {
                node.rows.map((row, index) => (
                    <div key={index}
                         className={"react4j-table-record border-bottom py-2 px-2" + (row.selected ? " bg-body-tertiary fw-semibold" : "")}
                         role="listitem" aria-current={row.selected ? "true" : undefined}>
                        <SelectedRowContext.Provider value={!!row.selected}>
                            <div className="react4j-table-record-head d-flex align-items-center gap-2">
                                <div className="react4j-table-record-title flex-grow-1 text-break">{row.cells.length > 0 ? Renderer.render(row.cells[0].content) : null}</div>
                                {row.actions ? <div className="flex-shrink-0">{Renderer.render(row.actions)}</div> : null}
                            </div>
                            <dl className="row row-cols-2 gx-2 gy-0 mb-0 mt-1">
                                {
                                    row.cells.slice(1).map((cell, offset) => (
                                        <div className={"col" + (fullWidth.has(offset + 1) ? " col-12" : "")} key={offset + 1}>
                                            <dt className="small lh-base text-body-secondary fw-normal">{I18nRenderer.render(node.columnTitles[offset + 1])}</dt>
                                            <dd className="mb-0 lh-base text-break">{Renderer.render(cell.content)}</dd>
                                        </div>
                                    ))
                                }
                            </dl>
                        </SelectedRowContext.Provider>
                    </div>
                ))
            }
        </div>
    );
}