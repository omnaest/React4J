package org.omnaest.react4j.component.table.internal.data;

import java.util.Collections;
import java.util.List;

import org.omnaest.react4j.component.table.Table;
import org.omnaest.react4j.component.table.internal.TableImpl.RowImpl;
import org.omnaest.react4j.domain.i18n.I18nText;

import lombok.Builder;
import lombok.Builder.Default;
import lombok.Data;
import lombok.Singular;

@Data
@Builder(toBuilder = true)
public class TableData
{
    @Default
    private List<I18nText>                                      columnTitles            = Collections.emptyList();

    @Singular("addRow")
    private List<RowImpl>                                       rows;

    @Default
    private boolean                                             responsive              = true;

    @Default
    private String                                              size                    = "";

    private Table.Density                                       density;

    private boolean                                             hover;

    private boolean                                             striped;

    private org.omnaest.react4j.domain.GridContainer.Breakpoint stackedBelow;

    /** The distinct, ascending, non-negative column indexes that are full width in a stacked record (plan-372 K9 fix round 3). */
    @Default
    private List<Integer>                                       stackedFullWidthColumns = Collections.emptyList();
}
