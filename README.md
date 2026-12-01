# Datacircle Spring Boot Starter

Find the best GTM APIs. We benchmark all the GTM APIs and we put the results on our website.

Our website: https://datacircle.dev

This starter gives a Spring Boot app a `DatacircleClient` bean. The client calls Datacircle's open API, https://api.datacircle.dev/v1. You need no key and no account.

| Method | Answer | Call |
| --- | --- | --- |
| `listApis()` | Every GTM API on Datacircle, with the API's slug, number of plans, number of providers and best plan | `GET /apis` |
| `bestPlans(api, limit)` | One API's plans, sorted by score out of 100, best first | `GET /apis/{slug}/best` |
| `searchPlans(query)` | Plans that match a provider or plan name, on all APIs or on one API. You can sort them by score, provider or price | `GET /plans` |
| `provider(provider, plans)` | The APIs a provider sells, and the provider's rank on each API | `GET /providers/{slug}` |

## Install

The starter is on [JitPack](https://jitpack.io/#waynehamadi/datacircle-spring-boot-starter). With Maven:

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependency>
    <groupId>com.github.waynehamadi</groupId>
    <artifactId>datacircle-spring-boot-starter</artifactId>
    <version>0.1.0</version>
</dependency>
```

With Gradle:

```kotlin
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.waynehamadi:datacircle-spring-boot-starter:0.1.0")
}
```

The starter runs on Spring Boot 3 and 4, on Java 17 or later. The starter adds no other dependency.

## Use the client

```java
import dev.datacircle.spring.boot.BestPlans;
import dev.datacircle.spring.boot.DatacircleClient;
import org.springframework.stereotype.Service;

@Service
class EmailFinders {

    private final DatacircleClient datacircle;

    EmailFinders(DatacircleClient datacircle) {
        this.datacircle = datacircle;
    }

    void printTheBest() {
        BestPlans best = datacircle.bestPlans("email-finder", 3);
        best.plans().forEach(plan -> System.out.println(
                plan.rank() + ". " + plan.provider() + " " + plan.plan() + ": " + plan.score() + "/100, $"
                        + plan.perThousand() + " per 1,000, " + plan.page()));
    }
}
```

Each plan has these main values as fields: `provider`, `plan`, `rank`, `score`, `perThousand`, `billing`, `pay`, `currency` and `page`. The `page` field holds the plan's page on datacircle.dev. `plan.fields()` holds all of the plan's values, as the API sends them.

Search the plans:

```java
import dev.datacircle.spring.boot.PlanQuery;
import dev.datacircle.spring.boot.PlanSort;

PlanPage cheapest = datacircle.searchPlans(PlanQuery.all()
        .withApi("email-finder")
        .withQuery("hunter")
        .withSort(PlanSort.PRICE)
        .withLimit(5));
```

Leave a value out and the search uses the API's default. The defaults are every API, every plan, best first and 10 plans at a time.

Get a provider by the provider's slug or name:

```java
import dev.datacircle.spring.boot.ProviderPlans;

Provider hunter = datacircle.provider("Hunter", ProviderPlans.BEST);
hunter.apis().forEach(api -> System.out.println(api.api() + ": rank " + api.rank()));
```

`provider(name)` gives every plan of the provider on each API. For a big provider, the answer is many megabytes. Pass `ProviderPlans.BEST` to get the provider's best plan on each API. Pass `ProviderPlans.NONE` to get the ranks alone.

Find an API's slug with `listApis()`. The slug is also in the address of the API's pricing page on datacircle.dev. The page https://datacircle.dev/email-finder-api-pricing has the slug `email-finder`.

## Errors

A failed call throws a `DatacircleException`. The exception's message has the API's own words, such as `Datacircle API, HTTP 400: limit must be 1 or more and 50 or less`. `status()` gives the HTTP status, or -1 when no answer came. `slugs()` gives the list of slugs after a call with an unknown API slug.

The API allows 60 calls a minute from one address. Above 60 calls a minute, the API refuses the call. The client then waits for the delay in the API's answer and retries one time.

## Properties

| Property | Default | Use |
| --- | --- | --- |
| `datacircle.base-url` | `https://api.datacircle.dev/v1` | The API's address |
| `datacircle.timeout` | `30s` | The time a call waits for the API's answer |
| `datacircle.rate-limit-wait` | `60s` | The API takes 60 calls a minute. A call past that limit waits this long at most. With `0s`, the call fails at once |
| `datacircle.enabled` | `true` | `false` stops the starter from making a client |

To use a proxy, make your own bean. The starter then skips the default client:

```java
@Bean
DatacircleClient datacircleClient() {
    return DatacircleClient.builder()
            .httpClient(HttpClient.newBuilder().proxy(ProxySelector.of(new InetSocketAddress("proxy", 3128))).build())
            .build();
}
```

Outside Spring, `DatacircleClient.create()` gives a client with the default values from the table.

## The data

We publish the data under CC BY 4.0. Next to the data, name https://datacircle.dev as the source. The API's spec is at https://api.datacircle.dev/v1/openapi.json.

## License

MIT
