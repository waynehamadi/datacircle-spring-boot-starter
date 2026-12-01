package dev.datacircle.spring.boot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DatacircleClientTest {

    static final String PLAN = "{\"provider\": \"GetProspect\", \"api\": \"Employee email\", \"plan\": \"Starter\","
            + " \"rank\": 1, \"score\": 81.5, \"perThousand\": 4.9, \"billing\": \"monthly\", \"pay\": 49,"
            + " \"currency\": \"USD\", \"page\": \"https://datacircle.dev/email-finder-apis/getprospect/starter\","
            + " \"website\": \"https://getprospect.com\", \"pricingPage\": \"https://getprospect.com/pricing\","
            + " \"strengths\": [\"under $10 per 1,000\"], \"latencyMs\": 812, \"waterfall\": null}";

    StandIn api;
    DatacircleClient client;

    @BeforeEach
    void start() throws IOException {
        api = new StandIn();
        client = DatacircleClient.builder().baseUrl(api.baseUrl() + "/").timeout(Duration.ofSeconds(5))
                .rateLimitWait(Duration.ofSeconds(2)).build();
    }

    @AfterEach
    void stop() {
        api.close();
    }

    @Test
    void listApisAsksGzipAndUnpacksIt() {
        api.answer(200, "[{\"api\": \"Employee email\", \"slug\": \"email-finder\", \"plans\": 5469, \"providers\": 381,"
                + " \"sheetPage\": \"https://datacircle.dev/email-finder-api-pricing\","
                + " \"bestPage\": \"https://datacircle.dev/best-email-finder-api\", \"best\": {\"provider\": \"GetProspect\","
                + " \"plan\": \"Starter\", \"score\": 81.5, \"perThousand\": 4.9}},"
                + " {\"api\": \"Kuaishou profile\", \"slug\": \"kuaishou-profile\", \"plans\": 75, \"providers\": 16,"
                + " \"sheetPage\": \"https://datacircle.dev/kuaishou-profile-api-pricing\", \"bestPage\": null, \"best\": null}]");
        List<Api> apis = client.listApis();
        assertThat(api.last().pathAndQuery()).isEqualTo("/v1/apis");
        assertThat(api.last().header("Accept-Encoding")).isEqualTo("gzip");
        assertThat(api.last().header("User-Agent")).isEqualTo(DatacircleClient.USER_AGENT);
        assertThat(apis).hasSize(2);
        assertThat(apis.get(0)).isEqualTo(new Api("Employee email", "email-finder", 5469, 381,
                "https://datacircle.dev/email-finder-api-pricing", "https://datacircle.dev/best-email-finder-api",
                new Best("GetProspect", "Starter", 81.5, 4.9)));
        assertThat(apis.get(1).best()).isNull();
        assertThat(apis.get(1).bestPage()).isNull();
    }

    @Test
    void anAnswerNotPackedReadsToo() {
        api.queue(new StandIn.Answer(200, "[]", false, Map.of(), 0));
        assertThat(client.listApis()).isEmpty();
    }

    @Test
    void bestPlansAsksItsLimitAndReadsEachPlan() {
        api.answer(200, "{\"api\": \"Employee email\", \"slug\": \"email-finder\", \"sheetPage\": \"s\", \"bestPage\": \"b\","
                + " \"total\": 5469, \"plans\": [" + PLAN + "]}");
        BestPlans best = client.bestPlans(" Email-Finder ", 3);
        assertThat(api.last().pathAndQuery()).isEqualTo("/v1/apis/email-finder/best?limit=3");
        assertThat(best.total()).isEqualTo(5469);
        Plan plan = best.plans().get(0);
        assertThat(plan.provider()).isEqualTo("GetProspect");
        assertThat(plan.rank()).isEqualTo(1);
        assertThat(plan.score()).isEqualTo(81.5);
        assertThat(plan.perThousand()).isEqualTo(4.9);
        assertThat(plan.pay()).isEqualTo(49.0);
        assertThat(plan.billing()).isEqualTo("monthly");
        assertThat(plan.currency()).isEqualTo("USD");
        assertThat(plan.page()).startsWith("https://datacircle.dev/");
        assertThat(plan.field("latencyMs")).isEqualTo(new BigDecimal("812"));
        assertThat(plan.field("strengths")).isEqualTo(List.of("under $10 per 1,000"));
        assertThat(plan.fields()).containsKey("waterfall");
        client.bestPlans("email-finder");
        assertThat(api.last().pathAndQuery()).isEqualTo("/v1/apis/email-finder/best?limit=10");
    }

    @Test
    void anUnknownApiFailsWithEverySlug() {
        api.answer(404, "{\"error\": \"no API has the slug nope\", \"slugs\": [\"linkedin-profile\", \"email-finder\"]}");
        assertThatThrownBy(() -> client.bestPlans("nope"))
                .isInstanceOfSatisfying(DatacircleException.class, e -> {
                    assertThat(e.status()).isEqualTo(404);
                    assertThat(e.getMessage()).isEqualTo("Datacircle API, HTTP 404: no API has the slug nope");
                    assertThat(e.slugs()).containsExactly("linkedin-profile", "email-finder");
                });
    }

    @Test
    void searchPlansSendsEachValueGiven() {
        api.answer(200, "{\"total\": 2, \"offset\": 5, \"sheetPage\": null, \"bestPage\": null, \"plans\": [" + PLAN + "]}");
        PlanPage page = client.searchPlans(PlanQuery.all().withApi("Employee email").withQuery("get prospect")
                .withSort(PlanSort.PRICE).withLimit(2).withOffset(5));
        assertThat(api.last().pathAndQuery())
                .isEqualTo("/v1/plans?api=Employee%20email&query=get%20prospect&sort=price&limit=2&offset=5");
        assertThat(page.total()).isEqualTo(2);
        assertThat(page.offset()).isEqualTo(5);
        assertThat(page.sheetPage()).isNull();
        assertThat(page.plans()).hasSize(1);
        client.searchPlans();
        assertThat(api.last().pathAndQuery()).isEqualTo("/v1/plans?limit=10");
    }

    @Test
    void aParameterOutOfRangeFailsInTheApisWords() {
        api.answer(400, "{\"error\": \"limit must be 1 or more and 50 or less\"}");
        assertThatThrownBy(() -> client.searchPlans(PlanQuery.all().withLimit(99)))
                .isInstanceOfSatisfying(DatacircleException.class, e -> {
                    assertThat(e.status()).isEqualTo(400);
                    assertThat(e.getMessage()).isEqualTo("Datacircle API, HTTP 400: limit must be 1 or more and 50 or less");
                    assertThat(e.slugs()).isEmpty();
                });
        assertThat(api.last().pathAndQuery()).isEqualTo("/v1/plans?limit=99");
    }

    @Test
    void providerTakesANameOrASlugAndWhichPlans() {
        api.answer(200, "{\"provider\": \"Bright Data\", \"slug\": \"bright-data\", \"website\": \"https://brightdata.com\","
                + " \"apis\": [{\"api\": \"Employee profile\", \"slug\": \"linkedin-profile\", \"rank\": 4, \"sheetPage\": \"s\","
                + " \"bestPage\": \"b\", \"plans\": [" + PLAN + "], \"planCount\": 12},"
                + " {\"api\": \"SERP\", \"slug\": \"serp\", \"rank\": null, \"sheetPage\": \"s\", \"bestPage\": null,"
                + " \"planCount\": 3}]}");
        Provider provider = client.provider("Bright Data", ProviderPlans.BEST);
        assertThat(api.last().pathAndQuery()).isEqualTo("/v1/providers/bright-data?plans=best");
        assertThat(provider.slug()).isEqualTo("bright-data");
        assertThat(provider.apis()).hasSize(2);
        assertThat(provider.apis().get(0).rank()).isEqualTo(4);
        assertThat(provider.apis().get(0).planCount()).isEqualTo(12);
        assertThat(provider.apis().get(0).plans()).hasSize(1);
        assertThat(provider.apis().get(1).rank()).isNull();
        assertThat(provider.apis().get(1).plans()).isEmpty();
        client.provider("Société Générale");
        assertThat(api.last().pathAndQuery()).isEqualTo("/v1/providers/societe-generale?plans=all");
        client.provider("hunter", ProviderPlans.NONE);
        assertThat(api.last().pathAndQuery()).isEqualTo("/v1/providers/hunter?plans=none");
    }

    @Test
    void aNameInAnotherAlphabetOrNothingFailsBeforeAnyCall() {
        assertThatThrownBy(() -> client.provider("互亿无线")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Latin letters");
        assertThatThrownBy(() -> client.bestPlans(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThat(api.requests).isEmpty();
    }

    @Test
    void aRateLimitIsWaitedOutOnce() {
        api.queue(new StandIn.Answer(429, "{\"error\": \"at most 60 calls a minute from one address: try again in 1 seconds\"}",
                true, Map.of("Retry-After", "1"), 0));
        api.answer(200, "[]");
        long start = System.nanoTime();
        assertThat(client.listApis()).isEmpty();
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofMillis(950));
        assertThat(api.requests).hasSize(2);
    }

    @Test
    void aSecondRateLimitFailsInTheApisWords() {
        api.queue(new StandIn.Answer(429, "{\"error\": \"at most 60 calls a minute from one address: try again in 1 seconds\"}",
                true, Map.of("Retry-After", "1"), 0));
        assertThatThrownBy(() -> client.listApis()).isInstanceOfSatisfying(DatacircleException.class, e -> {
            assertThat(e.status()).isEqualTo(429);
            assertThat(e.getMessage()).startsWith("Datacircle API, HTTP 429: at most 60 calls a minute");
        });
        assertThat(api.requests).hasSize(2);
    }

    @Test
    void aRateLimitLongerThanItsWaitFailsAtOnce() {
        api.queue(new StandIn.Answer(429, "{\"error\": \"at most 60 calls a minute from one address: try again in 40 seconds\"}",
                true, Map.of("Retry-After", "40"), 0));
        assertThatThrownBy(() -> client.listApis()).isInstanceOfSatisfying(DatacircleException.class,
                e -> assertThat(e.status()).isEqualTo(429));
        assertThat(api.requests).hasSize(1);
        DatacircleClient never = DatacircleClient.builder().baseUrl(api.baseUrl()).rateLimitWait(Duration.ZERO).build();
        api.queue(new StandIn.Answer(429, "{\"error\": \"try again in 1 seconds\"}", true, Map.of("Retry-After", "1"), 0));
        assertThatThrownBy(never::listApis).isInstanceOf(DatacircleException.class);
        assertThat(api.requests).hasSize(2);
    }

    @Test
    void aServerFaultWithAPageOfHtmlSaysSo() {
        api.answer(502, "<html><body>Bad gateway</body></html>");
        assertThatThrownBy(() -> client.listApis()).isInstanceOfSatisfying(DatacircleException.class, e -> {
            assertThat(e.status()).isEqualTo(502);
            assertThat(e.getMessage()).isEqualTo("Datacircle API, HTTP 502: the call could not be answered");
        });
    }

    @Test
    void htmlWhereJsonShouldBeSaysSo() {
        api.answer(200, "<html><body>Hello</body></html>");
        assertThatThrownBy(() -> client.listApis()).isInstanceOf(DatacircleException.class)
                .hasMessage("The Datacircle API answered something other than JSON.");
    }

    @Test
    void anApiThatNeverAnswersTimesOut() {
        DatacircleClient quick = DatacircleClient.builder().baseUrl(api.baseUrl()).timeout(Duration.ofMillis(300)).build();
        api.queue(new StandIn.Answer(200, "[]", true, Map.of(), 3000));
        assertThatThrownBy(quick::listApis).isInstanceOfSatisfying(DatacircleException.class, e -> {
            assertThat(e.status()).isEqualTo(-1);
            assertThat(e.getMessage()).isEqualTo("The Datacircle API did not answer within 300 ms.");
        });
    }

    @Test
    void aRefusedConnectionSaysSo() throws IOException {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        DatacircleClient nowhere = DatacircleClient.builder().baseUrl("http://127.0.0.1:" + port + "/v1").build();
        assertThatThrownBy(nowhere::listApis).isInstanceOfSatisfying(DatacircleException.class, e -> {
            assertThat(e.status()).isEqualTo(-1);
            assertThat(e.getMessage()).contains("refused the connection");
        });
    }

    @Test
    void aBadBaseUrlFailsAtOnce() {
        assertThatThrownBy(() -> DatacircleClient.builder().baseUrl("ftp://example.com").build())
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(DatacircleClient.builder().baseUrl(null).build().baseUrl()).isEqualTo(DatacircleClient.DEFAULT_BASE_URL);
        assertThat(DatacircleClient.create().baseUrl()).isEqualTo("https://api.datacircle.dev/v1");
    }
}
