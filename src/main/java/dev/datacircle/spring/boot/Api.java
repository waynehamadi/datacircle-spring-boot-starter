package dev.datacircle.spring.boot;

import java.util.List;
import java.util.Map;

/**
 * An API on Datacircle's sheet, from {@code GET /apis}.
 *
 * @param api the API's name on the sheet, like "Employee email"
 * @param slug its slug, the words of its sheet's address, like {@code email-finder}
 * @param plans how many plans it has on the sheet
 * @param providers how many providers sell it
 * @param sheetPage its sheet on datacircle.dev, its plans and their prices
 * @param bestPage its best page on datacircle.dev, which ranks its providers, or {@code null} where it has none
 * @param best the plan the sheet ranks first, or {@code null} where none of its plans has a rank
 */
public record Api(String api, String slug, int plans, int providers, String sheetPage, String bestPage, Best best) {

    static Api from(Map<String, Object> object) {
        Map<String, Object> best = Values.objectOrNull(object.get("best"), "an API's best plan");
        return new Api(Values.text(object, "api"), Values.text(object, "slug"), Values.count(object, "plans"),
                Values.count(object, "providers"), Values.text(object, "sheetPage"), Values.text(object, "bestPage"),
                best == null ? null : Best.from(best));
    }

    static List<Api> list(Object value) {
        return Values.list(value, "the list of APIs", Api::from);
    }
}
