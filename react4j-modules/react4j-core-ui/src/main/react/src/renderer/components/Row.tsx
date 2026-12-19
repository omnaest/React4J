import React from "react";
import { Node, Renderer } from "../Renderer";
import { CellNode } from "./Cell";

export interface RowNode extends Node
{
    cells: CellNode[];
}

export interface Props
{
    node: RowNode;
}

/** The React key of a cell: its server-declared identity when it has one, else its position. */
export function cellKey(cell: CellNode, index: number): string
{
    return cell.identity ? "id:" + cell.identity : "pos:" + index;
}

export class Row extends React.Component<Props, {}>
{
    public static TYPE: string = "ROW";

    public render(): JSX.Element
    {
        return (
            <div className="row">
                {this.props.node.cells.map((cell, index) => (
                    // plan-422 S1: a cell with an identity is recognised by it across re-renders, however its position changes; one without keeps the key React
                    // always gave it, its index. The prefixes keep the two spaces apart. A Fragment adds no DOM node, so the markup is unchanged.
                    <React.Fragment key={cellKey(cell, index)}>
                        {Renderer.render(cell)}
                    </React.Fragment>
                ))}
            </div>
        );
    }
}
