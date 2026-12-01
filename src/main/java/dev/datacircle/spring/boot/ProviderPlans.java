package dev.datacircle.spring.boot;

import java.util.Locale;

/** Which of a provider's plans each API gives, {@code plans} of {@code GET /providers/{slug}}. */
public enum ProviderPlans {

    /** Every plan, the API's default: for a big provider, the answer is many megabytes. */
    ALL,

    /** The provider's best plan on each API alone, as ranked. */
    BEST,

    /** No plans: the provider's rank on each API alone. */
    NONE;

    String value() {
        return name().toLowerCase(Locale.ROOT);
    }
}
