package dev.datacircle.spring.boot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** The four calls on the live API: {@code ./mvnw test -Ddatacircle.live=true}. */
@EnabledIfSystemProperty(named = "datacircle.live", matches = "true")
class DatacircleLiveTest {

    final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DatacircleAutoConfiguration.class));

    @Test
    void theFourCallsOnLive() {
        runner.run(context -> {
            DatacircleClient client = context.getBean(DatacircleClient.class);

            List<Api> apis = client.listApis();
            assertThat(apis).hasSizeGreaterThan(50);
            Api email = apis.stream().filter(a -> "email-finder".equals(a.slug())).findFirst().orElseThrow();
            assertThat(email.plans()).isPositive();
            assertThat(email.best()).isNotNull();
            assertThat(email.sheetPage()).isEqualTo("https://datacircle.dev/email-finder-api-pricing");

            BestPlans best = client.bestPlans("email-finder", 3);
            assertThat(best.plans()).hasSize(3);
            assertThat(best.plans().get(0).rank()).isEqualTo(1);
            assertThat(best.plans().get(0).score()).isNotNull();
            assertThat(best.plans().get(0).page()).startsWith("https://datacircle.dev/");
            assertThat(best.total()).isGreaterThan(3);

            PlanPage page = client.searchPlans(PlanQuery.all().withApi("email-finder").withQuery("hunter")
                    .withSort(PlanSort.PRICE).withLimit(2));
            assertThat(page.plans()).hasSize(2).allSatisfy(p -> assertThat(p.provider()).containsIgnoringCase("hunter"));
            assertThat(page.sheetPage()).isEqualTo("https://datacircle.dev/email-finder-api-pricing");

            Provider hunter = client.provider("Hunter", ProviderPlans.BEST);
            assertThat(hunter.slug()).isEqualTo("hunter");
            assertThat(hunter.apis()).isNotEmpty().allSatisfy(a -> assertThat(a.plans()).hasSizeLessThanOrEqualTo(1));
            assertThat(client.provider("hunter", ProviderPlans.NONE).apis()).allSatisfy(a -> assertThat(a.plans()).isEmpty());
            System.out.printf("live: %d APIs; best email finder %s %s (%s); %d Hunter plans found; Hunter on %d APIs%n",
                    apis.size(), best.plans().get(0).provider(), best.plans().get(0).plan(), best.plans().get(0).score(),
                    page.total(), hunter.apis().size());
        });
    }

    @Test
    void refusalsInTheApisWords() {
        DatacircleClient client = DatacircleClient.create();
        assertThatThrownBy(() -> client.bestPlans("nope")).isInstanceOfSatisfying(DatacircleException.class, e -> {
            assertThat(e.status()).isEqualTo(404);
            assertThat(e.slugs()).contains("email-finder");
        });
        assertThatThrownBy(() -> client.searchPlans(PlanQuery.all().withLimit(99)))
                .isInstanceOfSatisfying(DatacircleException.class, e -> {
                    assertThat(e.status()).isEqualTo(400);
                    assertThat(e.getMessage()).contains("limit must be");
                });
        assertThatThrownBy(() -> client.provider("no-such-provider-xyz")).isInstanceOfSatisfying(DatacircleException.class,
                e -> assertThat(e.status()).isEqualTo(404));
    }
}
