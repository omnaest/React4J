/*******************************************************************************
 * Copyright 2021 Danny Kunz
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You may obtain a copy
 * of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.  See the
 * License for the specific language governing permissions and limitations under
 * the License.
 ******************************************************************************/
package org.omnaest.react4j.template;

import java.util.List;
import java.util.Locale;

import org.omnaest.react4j.component.master.MasterDetails;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.stattile.StatTile;
import org.omnaest.react4j.component.table.Table;
import org.omnaest.react4j.domain.Badge;
import org.omnaest.react4j.domain.GridContainer.Breakpoint;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.Text;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * Screen template {@code dashboard}: an overview that is read top down. A {@code WIDE} {@link Page} "Pump overview" holds, in this order, a SUMMARY section
 * of four {@link StatTile}s (the whole fleet at a glance, one tile in the DANGER tone because it is the one that asks for action), then, only while pumps need
 * attention, the key message: a {@code WARNING} section whose title is one bold sentence with the count and the entries (the pump in fault first), then one
 * {@link MasterDetails}: the master pane is a section with a compact table of the pumps (the name is a link that selects the pump, location, status, flow and
 * last service stand inline in their own columns, the status is a badge with its text) and the details pane is a section of role {@code DETAIL} titled with the
 * selected pump's name, holding a description list of its facts; a NOTE section with one short explanation closes the page. The screen opens with the pump the
 * key message names first selected (the first in fault, else the first that needs attention, else the first), so its details are visible at once beside the list
 * on a desktop; its row is emphasised (bold on a tint, its status badge says why) and everything else is muted. On a phone one pane shows at a time and the list
 * is the first one: tapping a name shows that pump's details, and the back action above them returns to the list. There is no filled button on the screen: a
 * dashboard answers a question, and the actions belong to the detail screens it links to.
 * <p>
 * <b>How to use it.</b> Copy this one file into your application and change the package. Everything it needs is the React4J API: there is no Spring
 * annotation, no injection and no CSS. Serve it by returning it from {@code ReactUI#addNewComponent(...)}, for example
 * {@code reactUI.addNewComponent(new DashboardTemplate())}; to look at it in this workspace, start the {@code react4j-ui-test} application with the Spring
 * profile {@code templates} and the property {@code react4j.template=dashboard}.
 * <p>
 * <b>How to adapt it.</b>
 * <ul>
 * <li>Records: the eight pumps are in-memory sample data created per screen ({@link Screen}); replace {@link Pump} and {@link Screen#pumps} by your own model.
 * The four tile values are computed from the records, never typed in.</li>
 * <li>Texts: the constants at the top.</li>
 * <li><b>Summary first.</b> The SUMMARY section is the first block of the page and holds the tiles only; a tone is given to a tile only where it carries
 * meaning (here the attention count), the others stay neutral. Never put the tiles into a card of their own.</li>
 * <li><b>One container for the whole screen.</b> The selection is server state that the table link changes, and an event refreshes only the rerendering container
 * around the control that raised it, so the page is built inside one container (as in {@link CrudListTemplate}).</li>
 * <li><b>A list with a detail is a {@link MasterDetails}.</b> Never a detail card below a long list: on a phone a tap would show nothing without a long scroll.
 * The block puts the detail beside the list on a desktop and shows one pane at a time on a phone, with a back action (as in {@link MasterDetailTemplate}).</li>
 * </ul>
 */
@Template(name = "dashboard", intent = "Overview of a fleet or a system: a summary row of stat tiles first, then a compact table with name links and status badges, and a short note.")
public class DashboardTemplate implements UIComponentFactoryFunction
{
    public static final String TITLE                 = "Pump overview";
    public static final String SUBTITLE              = "The state of the pump fleet right now.";

    public static final String TILE_PUMPS_LABEL      = "Pumps";
    public static final String TILE_PUMPS_CAPTION    = "%d running";
    public static final String TILE_FLOW_LABEL       = "Total flow";
    public static final String TILE_FLOW_CAPTION     = "of %d pumps in operation";
    public static final String TILE_SERVICE_LABEL    = "Last service";
    public static final String TILE_SERVICE_CAPTION  = "%s, %s";
    public static final String TILE_ATTENTION_LABEL  = "Needs attention";
    public static final String TILE_ATTENTION_NONE   = "All pumps are fine";
    public static final String TILE_ATTENTION_FORMAT = "%d in fault, %d in maintenance";

    /** The key message: one bold sentence with the count and the entries (the pump in fault first), as the title of a WARNING section; the last "%s" is the entries. */
    public static final String ATTENTION_ONE         = "1 pump needs attention: %s.";
    public static final String ATTENTION_MANY        = "%d pumps need attention: %s.";
    public static final String ATTENTION_ENTRY       = "%s is in %s";
    public static final String ATTENTION_ADVICE      = "Select a name to see the pump's details.";

    public static final String TABLE_TITLE           = "Pumps (%d)";
    public static final String BACK_TEXT             = "All pumps";
    public static final String NAME_LABEL            = "Name";
    public static final String LOCATION_LABEL        = "Location";
    public static final String STATUS_LABEL          = "Status";
    public static final String FLOW_LABEL            = "Flow";
    public static final String SERVICE_LABEL         = "Last service";

    public static final String NOTE_TITLE            = "How to read this page";
    public static final String NOTE_TEXT             = "Flow is the current throughput in litres per second. A pump in fault or in maintenance needs attention; select a name to see its details.";

    public static final int    MASTER_SPAN           = 8;
    public static final int    DETAILS_SPAN          = 4;

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        Screen screen = new Screen();
        // The page is built inside one rerendering container: the table links change the selection, and only the container around the control that raised the
        // event is refreshed. The container's server state lives as long as the served root does.
        return factory.newRerenderingContainer()
                      .enableStaticNodeRerendering()
                      .withContent(screen::page);
    }

    /**
     * The status of a pump: its label, the {@link Badge} style that shows it (a label always accompanies the colour) and whether it needs attention.
     */
    public static enum Status
    {
        RUNNING("Running", Badge.Style.SUCCESS, false), MAINTENANCE("Maintenance", Badge.Style.WARNING, true), FAULT("Fault", Badge.Style.DANGER,
                true), STOPPED("Stopped", Badge.Style.SECONDARY, false);

        private final String      label;
        private final Badge.Style style;
        private final boolean     needsAttention;

        private Status(String label, Badge.Style style, boolean needsAttention)
        {
            this.label = label;
            this.style = style;
            this.needsAttention = needsAttention;
        }
    }

    /**
     * One record of the sample data
     */
    public static class Pump
    {
        private final String name;
        private final String location;
        private final Status status;
        private final double flow;
        private final String lastService;

        public Pump(String name, String location, Status status, double flow, String lastService)
        {
            this.name = name;
            this.location = location;
            this.status = status;
            this.flow = flow;
            this.lastService = lastService;
        }
    }

    /**
     * The server state of one screen: the sample data and the selected pump. It is created in {@link #apply} and so belongs to one served root.
     */
    private static class Screen
    {
        private final List<Pump> pumps    = List.of(new Pump("Pump 1", "Boiler room", Status.RUNNING, 12.4, "2026-09-14"),
                                                    new Pump("Pump 2", "Boiler room", Status.RUNNING, 11.8, "2026-10-02"),
                                                    new Pump("Pump 3", "Cooling loop", Status.MAINTENANCE, 0.0, "2026-11-21"),
                                                    new Pump("Pump 4", "Cooling loop", Status.RUNNING, 8.2, "2026-08-30"),
                                                    new Pump("Pump 5", "Well house", Status.FAULT, 0.0, "2026-07-05"),
                                                    new Pump("Pump 6", "Well house", Status.RUNNING, 15.1, "2026-10-19"),
                                                    new Pump("Pump 7", "Basement", Status.STOPPED, 0.0, "2026-06-12"),
                                                    new Pump("Pump 8", "Basement", Status.RUNNING, 6.9, "2026-11-03"));
        /**
         * The pump the details are about. It starts as the pump the key message names first: the most urgent one, the first in fault (else the first that
         * needs attention, else the first pump).
         */
        private Pump             selected = this.needingAttention()
                                                .stream()
                                                .findFirst()
                                                .orElse(this.pumps.get(0));
        /** Whether a phone shows the details (true after a tap on a name) or the list (at first and after "back"); the selection itself survives "back". */
        private boolean          detailsActive;

        /** The pumps that need attention, the ones in fault first: the entries of the key message, in the order it names them. */
        private List<Pump> needingAttention()
        {
            return this.pumps.stream()
                             .filter(pump -> pump.status.needsAttention)
                             .sorted((a, b) -> Boolean.compare(b.status == Status.FAULT, a.status == Status.FAULT))
                             .toList();
        }

        private void select(Pump pump)
        {
            this.selected = pump;
            this.detailsActive = true;
        }

        private Page page(UIComponentFactory factory)
        {
            List<Pump> attention = this.needingAttention();
            Page page = factory.newPage()
                               .withWidth(Page.Width.WIDE)
                               .withTitle(TITLE)
                               .withSubtitle(SUBTITLE)
                               .addSection(section -> this.summary(factory, section));
            if (!attention.isEmpty())
            {
                // The key message comes directly after the summary and opens with one bold sentence: the title of a WARNING section, because someone must act.
                // With nothing to attend to there is no message.
                page.addSection(warning -> warning.withRole(Section.Role.WARNING)
                                                  .withTitle(this.attentionSentence(attention))
                                                  .addContent(factory.newParagraph()
                                                                     .addNonTranslatedText(ATTENTION_ADVICE)));
            }
            return page.addContent(this.masterDetails(factory))
                       .addSection(note -> note.withRole(Section.Role.NOTE)
                                               .withTitle(NOTE_TITLE)
                                               .addContent(factory.newParagraph()
                                                                  .addNonTranslatedText(NOTE_TEXT)));
        }

        /** One short sentence with the count and the entries: "2 pumps need attention: Pump 5 is in fault and Pump 3 is in maintenance." */
        private String attentionSentence(List<Pump> attention)
        {
            List<String> entries = attention.stream()
                                            .map(pump -> String.format(ATTENTION_ENTRY, pump.name, pump.status.label.toLowerCase(Locale.ROOT)))
                                            .toList();
            String list = entries.size() == 1 ? entries.get(0) : String.join(", ", entries.subList(0, entries.size() - 1)) + " and " + entries.get(entries.size() - 1);
            return entries.size() == 1 ? String.format(ATTENTION_ONE, list) : String.format(ATTENTION_MANY, entries.size(), list);
        }

        // ---- the list with its detail: one block, beside each other on a desktop and one pane at a time on a phone

        private UIComponent<?> masterDetails(UIComponentFactory factory)
        {
            return factory.newMasterDetails()
                          .withActivePane(this.detailsActive ? MasterDetails.Pane.DETAILS : MasterDetails.Pane.MASTER)
                          .withBackAction(BACK_TEXT, () -> this.detailsActive = false)
                          .withMasterContainer((master, uiContext) -> master.withColumnSpan(MASTER_SPAN)
                                                                            .withContent(this.pumpList(factory)))
                          .withDetailsContainer((details, uiContext) -> details.withColumnSpan(DETAILS_SPAN)
                                                                               .withContent(this.detailSection(factory, this.selected)));
        }

        private Section detailSection(UIComponentFactory factory, Pump pump)
        {
            return factory.newSection()
                          .withRole(Section.Role.DETAIL)
                          .withTitle(pump.name)
                          .addContent(factory.newDescriptionList()
                                             .addItem(LOCATION_LABEL, pump.location)
                                             .addItem(STATUS_LABEL, factory.newBadge()
                                                                           .withText(pump.status.label)
                                                                           .withStyle(pump.status.style))
                                             .addItem(FLOW_LABEL, String.format(Locale.ROOT, "%.1f l/s", pump.flow))
                                             .addItem(SERVICE_LABEL, pump.lastService));
        }

        // ---- summary first

        private void summary(UIComponentFactory factory, Section summary)
        {
            long running = this.pumps.stream()
                                     .filter(pump -> pump.status == Status.RUNNING)
                                     .count();
            long faults = this.pumps.stream()
                                    .filter(pump -> pump.status == Status.FAULT)
                                    .count();
            long maintenance = this.pumps.stream()
                                         .filter(pump -> pump.status == Status.MAINTENANCE)
                                         .count();
            double flow = this.pumps.stream()
                                    .mapToDouble(pump -> pump.flow)
                                    .sum();
            Pump latest = this.pumps.stream()
                                    .max((a, b) -> a.lastService.compareTo(b.lastService))
                                    .orElse(null);

            summary.withRole(Section.Role.SUMMARY);
            summary.addContent(factory.newStatTile()
                                      .withLabel(TILE_PUMPS_LABEL)
                                      .withValue(String.valueOf(this.pumps.size()))
                                      .withCaption(String.format(TILE_PUMPS_CAPTION, running)));
            summary.addContent(factory.newStatTile()
                                      .withLabel(TILE_FLOW_LABEL)
                                      .withValue(String.format(Locale.ROOT, "%.1f l/s", flow))
                                      .withCaption(String.format(TILE_FLOW_CAPTION, running)));
            // the tone is given where it carries meaning: only the tile that asks for action
            boolean attention = faults + maintenance > 0;
            summary.addContent(factory.newStatTile()
                                      .withLabel(TILE_ATTENTION_LABEL)
                                      .withValue(String.valueOf(faults + maintenance))
                                      .withCaption(attention ? String.format(TILE_ATTENTION_FORMAT, faults, maintenance) : TILE_ATTENTION_NONE)
                                      .withIcon(attention ? StandardIcon.WARNING : StandardIcon.CHECK)
                                      .withTone(attention ? StatTile.Tone.DANGER : StatTile.Tone.NEUTRAL));
            summary.addContent(factory.newStatTile()
                                      .withLabel(TILE_SERVICE_LABEL)
                                      .withValue(latest != null ? latest.lastService : "-")
                                      .withCaption(latest != null ? String.format(TILE_SERVICE_CAPTION, latest.name, latest.location) : null));
        }

        // ---- the task: a compact table with name links, key attributes inline and a status badge

        private Section pumpList(UIComponentFactory factory)
        {
            Section section = factory.newSection()
                                     .withTitle(String.format(TABLE_TITLE, this.pumps.size()));
            // five columns need the room of a desktop pane: below lg the list is stacked records, which keep every field
            Table table = factory.newTable()
                                 .withColumnTitles(NAME_LABEL, LOCATION_LABEL, STATUS_LABEL, FLOW_LABEL, SERVICE_LABEL)
                                 .withDensity(Table.Density.COMPACT)
                                 .withHover(true)
                                 .withStackedBelow(Breakpoint.LG);
            for (Pump pump : this.pumps)
            {
                // the pump that needs attention keeps its normal text; the rest of the row is muted, so the eye goes to the name, the badge and the flow
                table.addRow(row -> row.withSelected(pump == this.selected)
                                       .addCell(cell -> cell.withLink(pump.name, () -> this.select(pump)))
                                       .addCellContent(inner -> this.muted(inner.newText(), pump.location))
                                       .addCellContent(inner -> inner.newBadge()
                                                                     .withText(pump.status.label)
                                                                     .withStyle(pump.status.style))
                                       .addCellContent(inner -> inner.newText()
                                                                     .addNonTranslatedText(String.format(Locale.ROOT, "%.1f l/s", pump.flow)))
                                       .addCellContent(inner -> this.muted(inner.newText(), pump.lastService)));
            }
            return section.addContent(table);
        }

        private Text muted(Text text, String content)
        {
            return text.addNonTranslatedText(content)
                       .withStyle(Text.Style.MUTED);
        }
    }
}
