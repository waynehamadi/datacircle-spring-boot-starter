package dev.datacircle.spring.boot;

import java.util.List;
import java.util.Map;

/**
 * One plan of one API, a row of Datacircle's sheet.
 *
 * <p>Its main values have their own fields. {@link #fields()} holds every key the API gives for the plan, as the API
 * gives it (its prices, limits, fields and the pages it was read from: see the API's spec at
 * https://api.datacircle.dev/v1/openapi.json). A number there is a {@link java.math.BigDecimal}, an object a
 * {@link Map} and a list a {@link List}.
 *
 * @param provider who sells the call
 * @param api the API's name on the sheet
 * @param plan the plan's name on the provider's pricing page
 * @param rank the plan's place among the scored plans of its API, 1 the best, or {@code null} where it has no score
 * @param score its score out of 100, or {@code null} where it has none
 * @param perThousand the price of 1,000 items on it, in dollars, or {@code null}
 * @param billing how you pay: "free", "on-demand", "monthly", "yearly" or "one-time", as the API gives it
 * @param pay its price, in {@code currency}, or {@code null}
 * @param currency the currency of {@code pay}, an ISO 4217 code like "USD"
 * @param page the plan's own page on datacircle.dev
 * @param website the provider's website
 * @param pricingPage the page where you buy the plan
 * @param fields every key of the plan, as the API gives it
 */
public record Plan(String provider, String api, String plan, Integer rank, Double score, Double perThousand,
                   String billing, Double pay, String currency, String page, String website, String pricingPage,
                   Map<String, Object> fields) {

    /** One key of the plan as the API gives it, or {@code null} where the plan has none. */
    public Object field(String key) {
        return fields.get(key);
    }

    static Plan from(Map<String, Object> object) {
        return new Plan(Values.text(object, "provider"), Values.text(object, "api"), Values.text(object, "plan"),
                Values.whole(object, "rank"), Values.number(object, "score"), Values.number(object, "perThousand"),
                Values.text(object, "billing"), Values.number(object, "pay"), Values.text(object, "currency"),
                Values.text(object, "page"), Values.text(object, "website"), Values.text(object, "pricingPage"),
                Values.frozen(object));
    }

    static List<Plan> list(Object value) {
        return Values.list(value, "a list of plans", Plan::from);
    }
}
