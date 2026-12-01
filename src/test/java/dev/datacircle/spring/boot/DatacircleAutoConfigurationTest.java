package dev.datacircle.spring.boot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class DatacircleAutoConfigurationTest {

    final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DatacircleAutoConfiguration.class));

    @Test
    void makesAClientOfTheApiByDefault() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(DatacircleClient.class);
            assertThat(context.getBean(DatacircleClient.class).baseUrl()).isEqualTo("https://api.datacircle.dev/v1");
        });
    }

    @Test
    void readsItsProperties() throws IOException {
        try (StandIn api = new StandIn()) {
            api.queue(new StandIn.Answer(200, "[]", true, Map.of(), 2000));
            runner.withPropertyValues("datacircle.base-url=" + api.baseUrl(), "datacircle.timeout=250ms",
                    "datacircle.rate-limit-wait=0s").run(context -> {
                DatacircleClient client = context.getBean(DatacircleClient.class);
                assertThat(client.baseUrl()).isEqualTo(api.baseUrl());
                assertThatThrownBy(client::listApis).hasMessage("The Datacircle API did not answer within 250 ms.");
            });
        }
    }

    @Test
    void theAppsOwnClientComesFirst() {
        runner.withUserConfiguration(OwnClient.class).run(context -> {
            assertThat(context).hasSingleBean(DatacircleClient.class);
            assertThat(context.getBean(DatacircleClient.class).baseUrl()).isEqualTo("http://127.0.0.1:9/v1");
        });
    }

    @Test
    void turnsOff() {
        runner.withPropertyValues("datacircle.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(DatacircleClient.class));
    }

    @Test
    void aBadBaseUrlStopsTheApp() {
        runner.withPropertyValues("datacircle.base-url=ftp://example.com")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void itsPropertiesHaveTheirMetadata() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/META-INF/spring-configuration-metadata.json")) {
            assertThat(in).isNotNull();
            String metadata = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(metadata).contains("\"datacircle.base-url\"", "\"datacircle.timeout\"",
                    "\"datacircle.rate-limit-wait\"", "\"datacircle.enabled\"", "https:\\/\\/api.datacircle.dev\\/v1");
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class OwnClient {
        @Bean
        DatacircleClient myClient() {
            return DatacircleClient.builder().baseUrl("http://127.0.0.1:9/v1").build();
        }
    }
}
