import React from "react";
import { Node, Renderer } from "../Renderer";
import { I18nTextValue, I18nRenderer } from "./I18nText";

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
                                        <td key={cellIndex}>{Renderer.render(cell.content)}</td>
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