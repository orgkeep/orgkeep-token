package org.orgkeep.token.spring;

import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2TokenIntrospectionClaimAccessor;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The introspection of each token, kept until the token expires (at most {@code maxTtl}): the cost depends on the
 * number of tokens, not of requests. Spring Security does not cache introspection.
 * <p>
 * The cache is bounded: expired entries are purged on each write, and past {@code maxSize} the least recently used
 * entry is evicted. The key is the SHA-256 of the token, so the bearer itself is not kept as a map key. An inactive or
 * failed introspection throws: it is never cached. Trade-off: a token revoked in Keycloak stays valid here until its
 * entry expires; a smaller {@code maxTtl} if the revocation matters.
 */
public class CachingOpaqueTokenIntrospector implements OpaqueTokenIntrospector {
    private final OpaqueTokenIntrospector delegate;
    private final int maxSize;
    private final Duration maxTtl;
    private final Clock clock;
    // access order: the eldest entry is the least recently used. Guarded by "this".
    private final Map<String, Cached> cache = new LinkedHashMap<>(16, 0.75f, true);

    private record Cached(OAuth2AuthenticatedPrincipal principal, Instant expiresAt) {
    }

    public CachingOpaqueTokenIntrospector(OpaqueTokenIntrospector delegate, int maxSize, Duration maxTtl) {
        this(delegate, maxSize, maxTtl, Clock.systemUTC());
    }

    CachingOpaqueTokenIntrospector(OpaqueTokenIntrospector delegate, int maxSize, Duration maxTtl, Clock clock) {
        if (maxSize < 1) {
            throw new IllegalArgumentException("maxSize must be at least 1");
        }
        this.delegate = delegate;
        this.maxSize = maxSize;
        this.maxTtl = maxTtl;
        this.clock = clock;
    }

    @Override
    public OAuth2AuthenticatedPrincipal introspect(String token) {
        String key = hash(token);
        Instant now = clock.instant();
        synchronized (this) {
            Cached cached = cache.get(key);
            if (cached != null) {
                if (cached.expiresAt().isAfter(now)) {
                    return cached.principal();
                }
                cache.remove(key);
            }
        }

        // not held during the call: a slow Keycloak does not block the other tokens
        OAuth2AuthenticatedPrincipal principal = delegate.introspect(token);
        if (principal instanceof OAuth2TokenIntrospectionClaimAccessor claims && claims.getExpiresAt() != null) {
            Instant expiresAt = min(claims.getExpiresAt(), now.plus(maxTtl));
            if (expiresAt.isAfter(now)) {
                synchronized (this) {
                    purgeExpired(now);
                    cache.put(key, new Cached(principal, expiresAt));
                    while (cache.size() > maxSize) {
                        Iterator<String> eldest = cache.keySet().iterator();
                        eldest.next();
                        eldest.remove();
                    }
                }
            }
        }
        return principal;
    }

    synchronized int size() {
        return cache.size();
    }

    private void purgeExpired(Instant now) {
        cache.values().removeIf(entry -> !entry.expiresAt().isAfter(now));
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required on every Java platform", e);
        }
    }
}
