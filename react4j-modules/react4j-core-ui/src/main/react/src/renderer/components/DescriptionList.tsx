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
 * description list (a `row`, the term `col-sm-4`, the description `col-sm-8`), so the pair sits side by side from sm and is stacked below it. An item's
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
            <dl className="react4j-description-list row mb-0">
                {items.map((item, index) => (
                    <React.Fragment key={index}>
                        <dt className="col-sm-4 text-body-secondary fw-normal">{I18nRenderer.render(item.term)}</dt>
                        <dd className="col-sm-8 mb-2">
                            {item.content ? Renderer.render(item.content) : item.description ? I18nRenderer.render(item.description) : null}
                        </dd>
                    </React.Fragment>
                ))}
            </dl>
        );
    }
}
