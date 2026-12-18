import React from "react";
import { Node, Renderer } from "../Renderer";
import { I18nRenderer, I18nTextValue } from "./I18nText";

export interface DescriptionListItemNode
{
    term: I18nTextValue;
    description?: I18nTextValue | null;
    content?: Node | null;
}

export interface DescriptionListNode extends Node
{
    items?: DescriptionListItemNode[] | null;
}

export interface Props
{
    node: DescriptionListNode;
}

/**
 * A description list (plan-372 K3b): the markup of the server's `description_list.html`. A real `dl` with one `dt` and one `dd` per item, Bootstrap's horizontal
 * description list (a `row`, the term `col-sm-4`, the description `col-sm-8`), so the pair sits side by side from sm and is stacked below it. K9 fix round 3 (a block's
 * content fits inside its container at every supported width): the row has no gutter (`gx-0`), because the gutter's negative margins (12px each side) pushed the row,
 * and so a term's box, past the container it sits in (a Section's content measured scrollWidth 346 in a clientWidth of 334 at 400px); the term keeps a 16px gap to its
 * description from sm (`pe-sm-3`), and a term or description wraps inside its own box (`text-break`), so a long unbroken word can no longer run under the other
 * column. An item's
 * description is its rendered component, else its text, else empty; the `dd` is always there. The client derives nothing. It has no surface of its own: it sits
 * inside a Section or a Card.
 */
export class DescriptionList extends React.Component<Props, {}>
{
    public static TYPE: string = "DESCRIPTIONLIST";

    public render(): JSX.Element
    {
        const items = this.props.node.items || [];
        return (
            <dl className="react4j-description-list row gx-0 mb-0">
                {items.map((item, index) => (
                    <React.Fragment key={index}>
                        <dt className="col-sm-4 pe-sm-3 text-break text-body-secondary fw-normal">{I18nRenderer.render(item.term)}</dt>
                        <dd className="col-sm-8 mb-2 text-break">
                            {item.content ? Renderer.render(item.content) : item.description ? I18nRenderer.render(item.description) : null}
                        </dd>
                    </React.Fragment>
                ))}
            </dl>
        );
    }
}
