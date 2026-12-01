package dev.datacircle.spring.boot;

import java.util.List;
import java.util.Map;

/**
 * One API a provider sells, in {@link Provider#apis()}.
 *
 * @param api the API's name on the sheet
 * @param slug its slug
 * @param rank the provider's place among the API's providers, by its best plan, 1 the best, or {@code null} where none
 *     of its plans has a rank
 * @param planCount how many plans the provider has on the API, whichever plans were asked for
 * @param sheetPage the API's sheet on datacircle.dev
 * @param bestPage the API's best page on datacircle.dev, or {@code null} where it has none
 * @param plans the provider's plans on the API, best first: every one, the best alone, or none, as asked
 */
public record ProviderApi(String api, String slug, Integer rank, int planCount, String sheetPage, String bestPage,
                          List<Plan> plans) {

    static ProviderApi from(Map<String, Object> object) {
        return new ProviderApi(Values.text(object, "api"), Values.text(object, "slug"), Values.whole(object, "rank"),
                Values.count(object, "planCount"), Values.text(object, "sheetPage"), Values.text(object, "bestPage"),
                Plan.list(object.get("plans")));
    }
}
