package org.omnaest.react4j.browser.theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.microsoft.playwright.Page;

/**
 * Plan-372 K9 fix round 3: measures the stacked records of a table ({@code Table#withStackedBelow}) and states what a column declared with
 * {@code Table#withStackedFullWidthColumns} owes. The in-page measurement is separate from {@link #violations}, a pure function, so that the probe can be shown
 * able to fail on synthetic measurements as well as on a real page.
 * <p>
 * A record is a {@code div[role=listitem]} whose first column is the title line and whose other columns are {@code dl > div} fields, each with a {@code dt}
 * (the column title) and a {@code dd} (the value). Declared: the value box (and the label box) spans the record's whole content width, the value does not wrap
 * over several lines, and no other field shares its line. Undeclared: the field stays in one of the two half-width slots.
 */
final class StackedRecordProbe
{
    /** The records the measurement reads: the stacked form of a table. */
    static final String         RECORDS         = "main [role=list] > [role=listitem]";

    /** A value box may differ from the record's content width by this many pixels (sub-pixel layout, the gutter of the row) and still count as spanning it. */
    static final double         WIDTH_TOLERANCE = 1.5;
    /** A value that fits on its line is at most this many lines high. */
    static final double         MAX_SINGLE_LINE = 1.5;
    /** A half-width slot holds a value box between these shares of the record's content width (a half minus the gutter is 0.49). */
    static final double         MIN_HALF_SHARE  = 0.35;
    static final double         MAX_HALF_SHARE  = 0.55;

    private static final String MEASURE_JS      = """
            (selector) => Array.from(document.querySelectorAll(selector)).map(record => {
              const lineOf = el => parseFloat(getComputedStyle(el).lineHeight) || parseFloat(getComputedStyle(el).fontSize) * 1.5;
              const style = getComputedStyle(record); const box = record.getBoundingClientRect();
              const left = box.left + parseFloat(style.paddingLeft) + parseFloat(style.borderLeftWidth);
              const right = box.right - parseFloat(style.paddingRight) - parseFloat(style.borderRightWidth);
              const fields = Array.from(record.querySelectorAll('dl > div')).map(field => {
                const dt = field.querySelector('dt'); const dd = field.querySelector('dd');
                const fieldBox = field.getBoundingClientRect(); const ddBox = dd.getBoundingClientRect(); const dtBox = dt.getBoundingClientRect();
                return { title: dt.textContent.trim(), top: fieldBox.top, bottom: fieldBox.bottom, left: fieldBox.left, ddWidth: ddBox.width, dtWidth: dtBox.width,
                         ddLines: ddBox.height / lineOf(dd), text: dd.textContent.trim(), classes: String(field.className) };
              });
              return { contentWidth: right - left, fields: fields };
            })
            """;

    private StackedRecordProbe()
    {
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> measure(Page page)
    {
        return (List<Map<String, Object>>) page.evaluate(MEASURE_JS, RECORDS);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> fieldsOf(Map<String, Object> record)
    {
        return (List<Map<String, Object>>) record.get("fields");
    }

    private static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }

    /**
     * What the records owe the declaration. An empty list of records is a violation (the probe needs a subject), and so is a record without the declared field.
     *
     * @param records
     *            the result of {@link #measure(Page)}
     * @param fullWidthTitle
     *            the column title of the declared column
     * @return one text per violation, empty when every record is as declared
     */
    static List<String> violations(List<Map<String, Object>> records, String fullWidthTitle)
    {
        List<String> violations = new ArrayList<>();
        if (records.isEmpty())
        {
            return List.of("no stacked record was found, so nothing was measured");
        }
        int index = 0;
        for (Map<String, Object> record : records)
        {
            String where = "record " + index++;
            double content = number(record, "contentWidth");
            List<Map<String, Object>> fields = fieldsOf(record);
            Map<String, Object> declared = fields.stream()
                                                 .filter(field -> fullWidthTitle.equals(field.get("title")))
                                                 .findFirst()
                                                 .orElse(null);
            if (declared == null)
            {
                violations.add(where + ": the declared field '" + fullWidthTitle + "' is missing");
                continue;
            }
            if (Math.abs(number(declared, "ddWidth") - content) > WIDTH_TOLERANCE)
            {
                violations.add(where + ": the value box of '" + fullWidthTitle + "' is " + number(declared, "ddWidth") + "px wide, the content width of the record is " + content + "px");
            }
            if (Math.abs(number(declared, "dtWidth") - content) > WIDTH_TOLERANCE)
            {
                violations.add(where + ": the label box of '" + fullWidthTitle + "' is " + number(declared, "dtWidth") + "px wide, the content width of the record is " + content + "px");
            }
            if (number(declared, "ddLines") > MAX_SINGLE_LINE)
            {
                violations.add(where + ": the value '" + declared.get("text") + "' wraps over " + number(declared, "ddLines") + " lines");
            }
            for (Map<String, Object> other : fields)
            {
                if (other == declared)
                {
                    continue;
                }
                boolean sharesItsLine = number(other, "bottom") > number(declared, "top") + 1 && number(other, "top") < number(declared, "bottom") - 1;
                if (sharesItsLine)
                {
                    violations.add(where + ": '" + other.get("title") + "' shares the line of '" + fullWidthTitle + "'");
                }
                double share = number(other, "ddWidth") / content;
                if (share < MIN_HALF_SHARE || share > MAX_HALF_SHARE)
                {
                    violations.add(where + ": the undeclared field '" + other.get("title") + "' is not in a half-width slot, its value box is " + share + " of the content width");
                }
            }
        }
        return violations;
    }
}
