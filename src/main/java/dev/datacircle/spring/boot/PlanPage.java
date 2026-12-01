package dev.datacircle.spring.boot;

import java.util.List;
import java.util.Map;

/**
 * The plans a search found, from {@code GET /plans}.
 *
 * @param total how many plans were found
 * @param offset how many found plans were skipped first
 * @param sheetPage the API's sheet on datacircle.dev, when the search names one API, else {@code null}
 * @param bestPage the API's best page on datacircle.dev, when the search names one API that has one, else {@code null}
 * @param plans up to the limit asked, each with its rank on its API
 */
public record PlanPage(int total, int offset, String sheetPage, String bestPage, List<Plan> plans) {

    static PlanPage from(Object value) {
        Map<String, Object> object = Values.object(value, "a search of the plans");
        return new PlanPage(Values.count(object, "total"), Values.count(object, "offset"),
                Values.text(object, "sheetPage"), Values.text(object, "bestPage"), Plan.list(object.get("plans")));
    }
}
