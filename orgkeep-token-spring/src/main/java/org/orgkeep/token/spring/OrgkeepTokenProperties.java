package org.orgkeep.token.spring;

import org.orgkeep.token.quota.SkippedPools;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * The settings of the integration, {@code orgkeep.token.*}. The auto-configuration is active when {@code catalog} is set.
 *
 * @param catalog       the catalog of the API: its rights are in {@code resource_access.<catalog>}
 * @param introspection how the lightweight tokens are verified
 * @param quota         how the quotas are counted
 */
@ConfigurationProperties("orgkeep.token")
public record OrgkeepTokenProperties(String catalog,
                                     @DefaultValue Introspection introspection,
                                     @DefaultValue Quota quota) {

    /**
     * @param uri          the introspection endpoint; by default the issuer of
     *                     {@code spring.security.oauth2.resourceserver.jwt.issuer-uri} + {@code /protocol/openid-connect/token/introspect}
     * @param clientId     the client that introspects; by default the catalog
     * @param clientSecret its secret; empty: the lightweight tokens are refused ({@code 401})
     * @param cache        the cache of the answers
     */
    public record Introspection(String uri, String clientId, String clientSecret, @DefaultValue Cache cache) {
    }

    /**
     * @param maxSize number of answers kept at most
     * @param maxTtl  an answer lives until {@code min(exp of the token, now + maxTtl)}
     */
    public record Cache(@DefaultValue("10000") int maxSize, @DefaultValue("5m") Duration maxTtl) {
    }

    /**
     * @param skippedPools what to do with a pool the library cannot read: {@code ignore} (WARN) or {@code refuse}
     */
    public record Quota(@DefaultValue("ignore") SkippedPools skippedPools) {
    }
}
