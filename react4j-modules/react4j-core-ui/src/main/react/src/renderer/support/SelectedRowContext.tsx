import React from "react";

/**
 * True for the content of a cell of the SELECTED row or record of a table (plan-372 K3c). Provided by `Table.tsx` around every cell; read by the inline name
 * link of `Button.tsx`, which then takes the body emphasis colour: the primary link colour is under 4.5:1 on the tint of the selected row on the stock sheet.
 * A context and not a node field, because the selection is a property of the row and the server already says it there (`row.selected`).
 */
export const SelectedRowContext = React.createContext<boolean>(false);
