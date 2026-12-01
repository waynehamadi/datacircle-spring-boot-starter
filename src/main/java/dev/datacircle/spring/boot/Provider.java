package dev.datacircle.spring.boot;

import java.util.List;
import java.util.Map;

/**
 * One provider on every API it sells, from {@code GET /providers/{slug}}.
 *
 * @param provider its name
 * @param slug its slug, like {@code bright-data}
 * @param website its website
 * @param apis each API it sells, with its rank there
 */
public record Provider(String provider, String slug, String website, List<ProviderApi> apis) {

    static Provider from(Object value) {
        Map<String, Object> object = Values.object(value, "a provider");
        return new Provider(Values.text(object, "provider"), Values.text(object, "slug"), Values.text(object, "website"),
                Values.list(object.get("apis"), "a provider's APIs", ProviderApi::from));
    }
}
