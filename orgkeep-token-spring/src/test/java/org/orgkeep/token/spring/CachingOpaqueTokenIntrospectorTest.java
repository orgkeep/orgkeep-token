package org.orgkeep.token.spring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OAuth2IntrospectionAuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CachingOpaqueTokenIntrospectorTest {
    private static final Instant START = Instant.parse("2026-12-10T10:00:00Z");

    private Instant now;
    private final Clock clock = new Clock() {
        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };
    private final AtomicInteger calls = new AtomicInteger();
    private Duration tokenLifetime;

    // the delegate answers "active" with an exp of tokenLifetime from now, except for the token "inactive"
    private final OpaqueTokenIntrospector delegate = token -> {
        calls.incrementAndGet();
        if (token.equals("inactive")) {
            throw new BadOpaqueTokenException("Provided token isn't active");
        }
        return new OAuth2IntrospectionAuthenticatedPrincipal(token,
                Map.of("exp", now.plus(tokenLifetime), "sub", token), List.of());
    };

    @BeforeEach
    void setUp() {
        now = START;
        tokenLifetime = Duration.ofMinutes(10);
    }

    @Test
    void servesFromTheCacheBeforeTheTokenExpiresAndCallsAgainAfter() {
        tokenLifetime = Duration.ofMinutes(2);
        var introspector = new CachingOpaqueTokenIntrospector(delegate, 10, Duration.ofMinutes(5), clock);

        OAuth2AuthenticatedPrincipal first = introspector.introspect("a");
        now = START.plusSeconds(60);
        assertThat(introspector.introspect("a")).isSameAs(first);
        assertThat(calls).hasValue(1);

        now = START.plusSeconds(121);
        introspector.introspect("a");
        assertThat(calls).hasValue(2);
    }

    @Test
    void maxTtlCapsTheLifeOfAnEntry() {
        var introspector = new CachingOpaqueTokenIntrospector(delegate, 10, Duration.ofMinutes(1), clock);
        introspector.introspect("a");
        now = START.plusSeconds(30);
        introspector.introspect("a");
        assertThat(calls).hasValue(1);
        now = START.plusSeconds(61);
        introspector.introspect("a");
        assertThat(calls).hasValue(2);
    }

    @Test
    void anInactiveTokenIsNeverCached() {
        var introspector = new CachingOpaqueTokenIntrospector(delegate, 10, Duration.ofMinutes(5), clock);
        assertThatThrownBy(() -> introspector.introspect("inactive")).isInstanceOf(BadOpaqueTokenException.class);
        assertThatThrownBy(() -> introspector.introspect("inactive")).isInstanceOf(BadOpaqueTokenException.class);
        assertThat(calls).hasValue(2);
        assertThat(introspector.size()).isZero();
    }

    @Test
    void evictsTheLeastRecentlyUsedPastMaxSize() {
        var introspector = new CachingOpaqueTokenIntrospector(delegate, 2, Duration.ofMinutes(5), clock);
        introspector.introspect("a");
        introspector.introspect("b");
        introspector.introspect("a"); // a is now the most recently used
        introspector.introspect("c"); // evicts b
        assertThat(introspector.size()).isEqualTo(2);
        calls.set(0);
        introspector.introspect("a");
        introspector.introspect("c");
        assertThat(calls).hasValue(0);
        introspector.introspect("b");
        assertThat(calls).hasValue(1);
    }

    @Test
    void purgesTheExpiredEntriesOnWrite() {
        var introspector = new CachingOpaqueTokenIntrospector(delegate, 10, Duration.ofMinutes(5), clock);
        introspector.introspect("a");
        introspector.introspect("b");
        now = START.plus(Duration.ofMinutes(6));
        introspector.introspect("c");
        assertThat(introspector.size()).isEqualTo(1);
    }
}
