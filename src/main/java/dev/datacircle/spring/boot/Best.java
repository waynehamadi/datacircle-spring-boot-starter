package dev.datacircle.spring.boot;

import java.util.Map;

/**
 * The plan an API's sheet ranks first, in {@link Api#best()}.
 *
 * @param provider who sells it
 * @param plan the plan's name on the provider's pricing page
 * @param score its score out of 100 on Datacircle's benchmark
 * @param perThousand the price of 1,000 items on it, in dollars
 */
public record Best(String provider, String plan, Double score, Double perThousand) {

    static Best from(Map<String, Object> object) {
        return new Best(Values.text(object, "provider"), Values.text(object, "plan"), Values.number(object, "score"),
                Values.number(object, "perThousand"));
    }
}
