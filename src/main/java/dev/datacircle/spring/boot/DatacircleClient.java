package dev.datacircle.spring.boot;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.SSLException;

/**
 * A client of Datacircle's open API at {@code https://api.datacircle.dev/v1}: every GTM API on Datacircle's sheet, who
 * is best for each, a search of every plan and a provider's ranks.
 *
 * <p>The API needs no key and no account. It allows 60 calls a minute from one address: a call it refuses for that
 * is waited out once, for as long as its Retry-After asks and at most {@link Builder#rateLimitWait(Duration)}, then
 * made again. Each call asks for gzip and unpacks it. A client is thread-safe: Spring Boot makes one bean of it.
 */
public final class DatacircleClient {

    /** The API's address. */
    public static final String DEFAULT_BASE_URL = "https://api.datacircle.dev/v1";

    /** How long a call waits for the API's answer by default. */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    /** The longest a call refused for the rate limit is waited out by default before it is made again. */
    public static final Duration DEFAULT_RATE_LIMIT_WAIT = Duration.ofSeconds(60);

    static final String USER_AGENT = "datacircle-spring-boot-starter/0.1.0";
    private static final int MAX_ERROR_LENGTH = 300;

    private final HttpClient httpClient;
    private final String baseUrl;
    private final Duration timeout;
    private final Duration rateLimitWait;

    private DatacircleClient(Builder builder) {
        this.baseUrl = normalizeBaseUrl(builder.baseUrl);
        this.timeout = positive(builder.timeout, "timeout");
        this.rateLimitWait = Objects.requireNonNull(builder.rateLimitWait, "rateLimitWait must not be null");
        if (rateLimitWait.isNegative()) {
            throw new IllegalArgumentException("rateLimitWait must be 0 or more");
        }
        this.httpClient = builder.httpClient != null ? builder.httpClient : HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /** A client of the API at its own address, with the defaults. */
    public static DatacircleClient create() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /** {@code GET /apis}: every API on the sheet, in its order, each with its best plan. */
    public List<Api> listApis() {
        return Api.list(get("/apis"));
    }

    /** {@code GET /apis/{slug}/best}: one API's 10 best plans, best first. */
    public BestPlans bestPlans(String api) {
        return bestPlans(api, 10);
    }

    /**
     * {@code GET /apis/{slug}/best}: one API's best plans, best first.
     *
     * @param api the API's slug, like {@code email-finder}: an unknown one fails with every slug in
     *     {@link DatacircleException#slugs()}
     * @param limit how many plans to give, 1 to 50
     */
    public BestPlans bestPlans(String api, int limit) {
        String slug = notBlank(api, "api").trim().toLowerCase(Locale.ROOT);
        return BestPlans.from(get("/apis/" + encodePath(slug) + "/best?limit=" + limit));
    }

    /** {@code GET /plans}: the 10 best plans of every API. */
    public PlanPage searchPlans() {
        return searchPlans(PlanQuery.all());
    }

    /** {@code GET /plans}: the plans of every API, or of one, by words in the provider's or plan's name. */
    public PlanPage searchPlans(PlanQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        List<String> parameters = new ArrayList<>();
        if (query.api() != null && !query.api().isBlank()) {
            parameters.add("api=" + encode(query.api().trim()));
        }
        if (query.query() != null && !query.query().isBlank()) {
            parameters.add("query=" + encode(query.query().trim()));
        }
        if (query.sort() != null) {
            parameters.add("sort=" + query.sort().value());
        }
        parameters.add("limit=" + (query.limit() == null ? 10 : query.limit()));
        if (query.offset() != null) {
            parameters.add("offset=" + query.offset());
        }
        return PlanPage.from(get("/plans?" + String.join("&", parameters)));
    }

    /**
     * {@code GET /providers/{slug}}: one provider on every API it sells, with every plan of it on each. For a big
     * provider, that is many megabytes: {@link #provider(String, ProviderPlans)} with {@link ProviderPlans#BEST} gives
     * its best plan on each API alone.
     *
     * @param provider the provider's slug, like {@code bright-data}, or its name, like "Bright Data"
     */
    public Provider provider(String provider) {
        return provider(provider, ProviderPlans.ALL);
    }

    /**
     * {@code GET /providers/{slug}}: one provider on every API it sells, with its rank there.
     *
     * @param provider the provider's slug, like {@code bright-data}, or its name, like "Bright Data"
     * @param plans which of its plans each API gives: all, its best alone, or none
     */
    public Provider provider(String provider, ProviderPlans plans) {
        Objects.requireNonNull(plans, "plans must not be null");
        return Provider.from(get("/providers/" + encodePath(providerSlug(provider)) + "?plans=" + plans.value()));
    }

    /** The API's address this client calls. */
    public String baseUrl() {
        return baseUrl;
    }

    /**
     * A provider's slug from its name: accents dropped, lowercase letters and digits, the rest a hyphen, as the API
     * makes them ("Bright Data" is {@code bright-data}).
     */
    static String providerSlug(String name) {
        String slug = Normalizer.normalize(notBlank(name, "provider"), Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (slug.isEmpty()) {
            throw new IllegalArgumentException("Datacircle writes each provider's name in Latin letters, so \""
                    + name.trim() + "\" finds none. Pass the name in Latin letters or its slug, like ihuyi.");
        }
        return slug;
    }

    private Object get(String path) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(timeout)
                .header("Accept", "application/json")
                .header("Accept-Encoding", "gzip")
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();
        HttpResponse<byte[]> response = send(request);
        if (response.statusCode() == 429) {
            Duration wait = retryAfter(response);
            if (wait != null && wait.compareTo(rateLimitWait) <= 0) {
                pause(wait);
                response = send(request);
            }
        }
        int status = response.statusCode();
        String body = body(response);
        if (status < 200 || status > 299) {
            Object error = parseOrNull(body);
            throw new DatacircleException(status, errorMessage(status, error), slugs(error), null);
        }
        try {
            return Json.parse(body);
        } catch (IllegalArgumentException e) {
            throw new DatacircleException(status, "The Datacircle API answered something other than JSON.", List.of(), e);
        }
    }

    private HttpResponse<byte[]> send(HttpRequest request) {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DatacircleException("The call to the Datacircle API was interrupted.", e);
        } catch (IOException | RuntimeException e) {
            throw new DatacircleException(transportErrorMessage(e), e);
        }
    }

    /** The answer's text, unpacked when it came as gzip. */
    private static String body(HttpResponse<byte[]> response) {
        byte[] bytes = response.body() == null ? new byte[0] : response.body();
        boolean gzip = response.headers().allValues("Content-Encoding").stream()
                .anyMatch(value -> value.toLowerCase(Locale.ROOT).contains("gzip"));
        if (!gzip) {
            return new String(bytes, StandardCharsets.UTF_8);
        }
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DatacircleException(response.statusCode(), "The Datacircle API's gzip answer could not be unpacked.",
                    List.of(), e);
        }
    }

    private static Duration retryAfter(HttpResponse<byte[]> response) {
        return response.headers().firstValue("Retry-After").map(value -> {
            try {
                return Duration.ofSeconds(Math.max(0, Long.parseLong(value.trim())));
            } catch (NumberFormatException e) {
                return null;
            }
        }).orElse(null);
    }

    private static void pause(Duration wait) {
        try {
            Thread.sleep(wait.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DatacircleException("The wait for the Datacircle API's rate limit was interrupted.", e);
        }
    }

    /** Says why no answer came: a timeout, an unknown host, a TLS failure, a refused or a lost connection. */
    private String transportErrorMessage(Throwable error) {
        List<Throwable> causes = new ArrayList<>();
        for (Throwable cause = error; cause != null && !causes.contains(cause); cause = cause.getCause()) {
            causes.add(cause);
        }
        if (causes.stream().anyMatch(HttpTimeoutException.class::isInstance)) {
            return "The Datacircle API did not answer within "
                    + (timeout.toMillis() < 1000 ? timeout.toMillis() + " ms." : timeout.toSeconds() + " s.");
        }
        if (causes.stream().anyMatch(c -> c instanceof UnknownHostException || c instanceof UnresolvedAddressException)) {
            return "The Datacircle API's host " + URI.create(baseUrl).getHost() + " could not be found.";
        }
        if (causes.stream().anyMatch(SSLException.class::isInstance)) {
            return "The secure connection to the Datacircle API failed.";
        }
        if (causes.stream().anyMatch(ConnectException.class::isInstance)) {
            return "The Datacircle API at " + baseUrl + " refused the connection.";
        }
        if (causes.stream().anyMatch(IOException.class::isInstance)) {
            return "The connection to the Datacircle API was lost before it answered.";
        }
        return "The call to the Datacircle API failed: " + error.getClass().getSimpleName() + ".";
    }

    private static String errorMessage(int status, Object error) {
        String words = error instanceof Map<?, ?> map && map.get("error") instanceof String text && !text.isBlank()
                ? text.trim() : null;
        if (words == null) {
            words = switch (status) {
                case 400 -> "a parameter is out of its range";
                case 404 -> "not found";
                case 429 -> "more than 60 calls in a minute from one address";
                default -> "the call could not be answered";
            };
        }
        if (words.length() > MAX_ERROR_LENGTH) {
            words = words.substring(0, MAX_ERROR_LENGTH - 3) + "...";
        }
        return "Datacircle API, HTTP " + status + ": " + words;
    }

    private static List<String> slugs(Object error) {
        if (error instanceof Map<?, ?> map && map.get("slugs") instanceof List<?> slugs) {
            return slugs.stream().filter(String.class::isInstance).map(String.class::cast).toList();
        }
        return List.of();
    }

    private static Object parseOrNull(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return Json.parse(body);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String notBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be empty");
        }
        return value;
    }

    private static Duration positive(Duration value, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be more than 0");
        }
        return value;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String encodePath(String value) {
        return encode(value);
    }

    private static String normalizeBaseUrl(String baseUrl) {
        String value = baseUrl == null || baseUrl.isBlank() ? DEFAULT_BASE_URL : baseUrl.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("baseUrl is not a valid URL", e);
        }
        String scheme = uri.getScheme();
        if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("baseUrl must use HTTP or HTTPS");
        }
        if (uri.getHost() == null) {
            throw new IllegalArgumentException("baseUrl must include a host");
        }
        return value;
    }

    /** Builds a {@link DatacircleClient}. */
    public static final class Builder {

        private String baseUrl = DEFAULT_BASE_URL;
        private Duration timeout = DEFAULT_TIMEOUT;
        private Duration rateLimitWait = DEFAULT_RATE_LIMIT_WAIT;
        private HttpClient httpClient;

        private Builder() {
        }

        /** The API's address, {@value DatacircleClient#DEFAULT_BASE_URL} by default. */
        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        /** How long a call waits for the API's answer, 30 s by default. */
        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        /**
         * The longest a call refused for the rate limit is waited out, once, before it is made again: 60 s by default,
         * 0 to fail at once.
         */
        public Builder rateLimitWait(Duration rateLimitWait) {
            this.rateLimitWait = rateLimitWait;
            return this;
        }

        /** The JDK HTTP client to call with, for a proxy or an executor of your own. */
        public Builder httpClient(HttpClient httpClient) {
            this.httpClient = httpClient;
            return this;
        }

        public DatacircleClient build() {
            return new DatacircleClient(this);
        }
    }
}
