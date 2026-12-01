package dev.datacircle.spring.boot;

import java.util.List;
import java.util.Map;

/**
 * Who is best for one API, from {@code GET /apis/{slug}/best}: its plans, best first.
 *
 * @param api the API's name on the sheet
 * @param slug its slug
 * @param sheetPage its sheet on datacircle.dev
 * @param bestPage its best page on datacircle.dev, or {@code null} where it has none
 * @param total how many plans the API has
 * @param plans up to the limit asked, best first by score
 */
public record BestPlans(String api, String slug, String sheetPage, String bestPage, int total, List<Plan> plans) {

    static BestPlans from(Object value) {
        Map<String, Object> object = Values.object(value, "an API's best plans");
        return new BestPlans(Values.text(object, "api"), Values.text(object, "slug"), Values.text(object, "sheetPage"),
                Values.text(object, "bestPage"), Values.count(object, "total"), Plan.list(object.get("plans")));
    }
}
