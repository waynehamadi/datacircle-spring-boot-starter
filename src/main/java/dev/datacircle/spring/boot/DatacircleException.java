package dev.datacircle.spring.boot;

import java.util.List;

/**
 * A call to the Datacircle API that failed: its message is the API's own words where it gave some.
 */
public class DatacircleException extends RuntimeException {

    private final int status;
    private final List<String> slugs;

    DatacircleException(String message) {
        this(-1, message, List.of(), null);
    }

    DatacircleException(String message, Throwable cause) {
        this(-1, message, List.of(), cause);
    }

    DatacircleException(int status, String message, List<String> slugs, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.slugs = List.copyOf(slugs);
    }

    /** The HTTP status the API answered, like 400, 404 or 429, or -1 when no answer came. */
    public int status() {
        return status;
    }

    /** On a 404 for an API's slug, every slug the API knows; else empty. */
    public List<String> slugs() {
        return slugs;
    }
}
