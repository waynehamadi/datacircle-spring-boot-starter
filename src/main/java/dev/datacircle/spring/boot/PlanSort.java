package dev.datacircle.spring.boot;

import java.util.Locale;

/** The order of a search's plans, {@code sort} of {@code GET /plans}. */
public enum PlanSort {

    /** Best first, as on the sheet at datacircle.dev: each API's plans stay together, plans with no score last. */
    SCORE,

    /** By provider's name. */
    PROVIDER,

    /** By price, the cheapest first. */
    PRICE;

    String value() {
        return name().toLowerCase(Locale.ROOT);
    }
}
