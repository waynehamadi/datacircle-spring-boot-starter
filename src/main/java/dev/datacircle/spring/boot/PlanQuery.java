package dev.datacircle.spring.boot;

/**
 * A search of the plans, for {@link DatacircleClient#searchPlans(PlanQuery)}. Each value left {@code null} is the
 * API's default.
 *
 * <pre>{@code
 * PlanQuery.all().withApi("email-finder").withQuery("hunter").withSort(PlanSort.PRICE).withLimit(5)
 * }</pre>
 *
 * @param api the API, its name or its slug as {@code GET /apis} gives them, in any case; every API when {@code null}
 * @param query words that must all appear in the provider's or plan's name, ignoring case and accents
 * @param sort the order, {@link PlanSort#SCORE} by default
 * @param limit how many plans to give, 1 to 50, 10 by default
 * @param offset how many found plans to skip first, 0 by default
 */
public record PlanQuery(String api, String query, PlanSort sort, Integer limit, Integer offset) {

    /** Every plan of every API, best first, 10 at a time. */
    public static PlanQuery all() {
        return new PlanQuery(null, null, null, null, null);
    }

    public PlanQuery withApi(String api) {
        return new PlanQuery(api, query, sort, limit, offset);
    }

    public PlanQuery withQuery(String query) {
        return new PlanQuery(api, query, sort, limit, offset);
    }

    public PlanQuery withSort(PlanSort sort) {
        return new PlanQuery(api, query, sort, limit, offset);
    }

    public PlanQuery withLimit(int limit) {
        return new PlanQuery(api, query, sort, limit, offset);
    }

    public PlanQuery withOffset(int offset) {
        return new PlanQuery(api, query, sort, limit, offset);
    }
}
