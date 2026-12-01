package dev.datacircle.spring.boot;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code datacircle.*} properties of the {@link DatacircleClient} bean. */
@ConfigurationProperties("datacircle")
public class DatacircleProperties {

    /** Whether to make the DatacircleClient bean. */
    private boolean enabled = true;

    /** The Datacircle API's address. */
    private String baseUrl = "https://api.datacircle.dev/v1";

    /** How long a call waits for the API's answer. */
    private Duration timeout = Duration.ofSeconds(30);

    /** The longest a call refused for the API's rate limit (60 calls a minute) is waited out, once, before it is made again; 0 to fail at once. */
    private Duration rateLimitWait = Duration.ofSeconds(60);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public void setTimeout(Duration timeout) {
        this.timeout = timeout;
    }

    public Duration getRateLimitWait() {
        return rateLimitWait;
    }

    public void setRateLimitWait(Duration rateLimitWait) {
        this.rateLimitWait = rateLimitWait;
    }
}
