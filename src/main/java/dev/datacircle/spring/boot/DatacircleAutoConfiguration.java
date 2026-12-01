package dev.datacircle.spring.boot;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Makes a {@link DatacircleClient} bean from the {@code datacircle.*} properties, unless the app makes its own.
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "datacircle", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(DatacircleProperties.class)
public class DatacircleAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public DatacircleClient datacircleClient(DatacircleProperties properties) {
        return DatacircleClient.builder()
                .baseUrl(properties.getBaseUrl())
                .timeout(properties.getTimeout())
                .rateLimitWait(properties.getRateLimitWait())
                .build();
    }
}
