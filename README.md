# Orgkeep token library

[![Quality gate](https://sonarcloud.io/api/project_badges/measure?project=orgkeep-token&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=orgkeep-token)
[![Security rating](https://sonarcloud.io/api/project_badges/measure?project=orgkeep-token&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=orgkeep-token)
[![Vulnerabilities](https://sonarcloud.io/api/project_badges/measure?project=orgkeep-token&metric=vulnerabilities)](https://sonarcloud.io/summary/new_code?id=orgkeep-token)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=orgkeep-token&metric=coverage)](https://sonarcloud.io/summary/new_code?id=orgkeep-token)

A small Java library for the APIs that sit behind an [Orgkeep](https://github.com/orgkeep/orgkeep) realm. It reads the
claims of an Orgkeep token (the features, the quota pools, the parameters, the organisation) and counts a call against
its pools with the documented "all" strategy.

- **`orgkeep-token`**: plain Java 17, **no dependency**. Reads claims that your framework has already verified and
  counts calls over a pluggable counter store.
- **`orgkeep-token-spring`**: Spring Boot 4 (servlet stack) auto-configuration: the catalog roles as authorities,
  lightweight tokens through introspection, `@RequiresFeature`, quota counting.
- **`orgkeep-token-quarkus`**: the same for Quarkus 3.x and 4.x (4.x needs Java 21), as a plain library with CDI beans (not a Quarkus extension).

The library never parses a raw token: you give it the claims of a JWT that your framework has verified (signature,
issuer, expiry, audience), or an introspection answer. It cannot read unverified claims by mistake.

## Compatibility

The format of the Orgkeep token is a documented contract. The token carries no version marker, so this table is the
source of truth.

| orgkeep-token | Orgkeep | Java | Spring Boot | Quarkus |
|---|---|---|---|---|
| 0.1.x | 0.4.0 and later, until a breaking change of the token format contract | 17+ (21+ with Quarkus 4) | 4.x | 3.x, 4.x |

The row is a statement about the token format, not a promise for every combination of versions. The builds run the
tests of each module on Java 17, 21 and 25 (see [build.yml](.github/workflows/build.yml)); the Spring Boot module is
built against 4.1 and the Quarkus module against 3.40, which the application brings itself (`provided` scope). The Quarkus module tests
are also run against Quarkus 4 on Java 21.

A new Orgkeep release that keeps the contract adds nothing here; a contract change gets a library release that reads
it, and a new row. Pools written by Orgkeep before 0.4 (`limit` as a number, no `quota`) are not read: they are
skipped (see below).

In 0.x, a minor version of the library may break its Java API.

## Getting it

Published on Maven Central, group `org.orgkeep`, one version for the three modules:

```xml
<dependency>
    <groupId>org.orgkeep</groupId>
    <artifactId>orgkeep-token</artifactId>            <!-- or orgkeep-token-spring, orgkeep-token-quarkus -->
    <version>0.1.0</version>
</dependency>
```

The two framework modules bring the core with them. Each jar has an `Automatic-Module-Name`
(`org.orgkeep.token`, `org.orgkeep.token.spring`, `org.orgkeep.token.quarkus`).

## Reading a token

```java
// claims: a Map<String, ?> with Map, List, String, Number, Boolean or null values (Nimbus, Spring Security,
// Quarkus and Vert.x give you that, or a few lines of conversion)
OrgkeepToken token = OrgkeepToken.of(claims);

Optional<String> organisation = token.organisation();      // organization[0]
CatalogAccess prod = token.catalog("prod");                // the catalog of this API

prod.hasFeature("billing:search");                         // or hasFeature("billing", "search")
prod.hasProduct("shop-repository");                        // the access role of a simple product
PoolReading pools = prod.pools("billing", "search");       // the pools of a metered feature
Map<String, Object> params = prod.params("billing");       // {} when absent
```

Names you write in code (catalog, product, feature) must be slugs (`[a-z0-9]([a-z0-9-]*[a-z0-9])?`): anything else
throws `IllegalArgumentException`, as it is a programming error. Data of the token is read leniently and never throws.

A lightweight token (`"lightweight": true`) carries no rights: introspect it. `OrgkeepToken.isLightweight()` and
`LightweightMarker.isMarked(claims)` tell which tokens to send to introspection.

## Counting calls against the quota pools

```java
QuotaCounter quotas = new QuotaCounter(new InMemoryCounterStore(), Clock.systemUTC());

Consumption consumption = quotas.consume(token, "prod", "billing", "search");
if (!consumption.allowed()) {
    // 429, with Retry-After: consumption.retryAfterSeconds()
}
```

A call counts against every pool of the feature: the pool of the organisation (`/`) and the pool of the team of the
member. Every hard pool must have room, otherwise nothing is counted; a soft pool past its quota lets the call through
and records the overage. The counter is keyed by `(organisation, catalog, product, [feature], pool, UTC period)`. The
call is counted before the work, and a failure afterwards is not refunded.

| Outcome | Allowed | Meaning |
|---|---|---|
| `COUNTED` | yes | every pool had room (or is soft) |
| `NOT_METERED` | yes | no pool to count: a plain permission, or a product with no quota |
| `QUOTA_EXCEEDED` | no | a hard pool is full (`fullPools`, `retryAfter`) |
| `NO_ORGANISATION` | no | the token has no organisation |
| `UNREADABLE_POOL` | no | a pool could not be read and `SkippedPools.REFUSE` is set |

**Unreadable pools** (an unknown cycle, a quota that is not a positive integer) are ignored by default: neither checked
nor counted, logged at WARN and listed in `Consumption.skipped()`. The token contract asks readers to accept unknown
values, so an Orgkeep upgrade does not break your API. When money is involved, refuse them instead:
`new QuotaCounter(store, clock, SkippedPools.REFUSE)`.

**Several instances of an API need a shared counter store.** `InMemoryCounterStore` counts per instance and forgets at a
restart: use it for a single instance, tests and demos. Implement `CounterStore` (one method, which must check the hard
counters and increment all of them atomically: a Redis Lua script, a SQL transaction) for the real thing. An API that
serves several realms adds the issuer to its keys itself.

## Spring Boot (`orgkeep-token-spring`)

Spring Boot 4, servlet stack, with `spring-boot-starter-oauth2-resource-server` in your application. (Boot 3 and
WebFlux are not covered: use the core module and a converter of your own.) The auto-configuration is active as soon as
the catalog is set:

```yaml
orgkeep.token.catalog: prod                        # the catalog of this API
spring.security.oauth2.resourceserver.jwt.issuer-uri: https://login.example.com/realms/acme
# only for lightweight tokens (introspection, with the credentials of the catalog client):
orgkeep.token.introspection.client-secret: ${CATALOG_CLIENT_SECRET}
# orgkeep.token.introspection.uri: the introspection endpoint; by default the one of the issuer. In Docker, where the
#                                  issuer of the tokens is not reachable by this name, give the internal URL.
# orgkeep.token.introspection.client-id: the catalog by default
# orgkeep.token.quota.skipped-pools: ignore (default) or refuse
```

What you get: the roles of `resource_access.<catalog>.roles` as authorities (`billing:search`, no prefix), a validator
that requires the catalog in the audience and refuses a token marked lightweight, a `QuotaCounter` with an
`InMemoryCounterStore` (per instance: declare your own `CounterStore` bean for several instances), and the `OrgkeepToken`
as a controller parameter.

**One line in your security configuration** to accept lightweight tokens: Spring Boot does not let a library change
your filter chain.

```java
@Bean
SecurityFilterChain api(HttpSecurity http, LightweightTokenResolver resolver) throws Exception {
    return http
        .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
        .oauth2ResourceServer(server -> server.authenticationManagerResolver(resolver))   // the line to add
        .build();
}
```

Without it the JWT path still works and a lightweight token gets a `401`. Any answer of the introspection other than
`200` is a `401`, with a neutral message (what Keycloak answered is in your log, at WARN). The answers are cached until
the token expires.

**If your application declares its own `JwtDecoder` bean**, Spring Boot does not add the validators of the library to it.
Add them yourself (the expiry, the issuer, the catalog in the audience, and the refusal of a lightweight marker):

```java
NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
decoder.setJwtValidator(OrgkeepJwtValidators.forCatalog(issuer, catalog));
```

The `LightweightTokenResolver` checks the audience and the marker again on the token your decoder returns, so a decoder
without them is not a hole on that path; a `SecurityFilterChain` that does not use the resolver relies on the decoder.

The `OrgkeepToken` controller parameter needs a bearer token: for any other authentication (an anonymous call, a session)
it throws `AuthenticationCredentialsNotFoundException`, a `401`. Dates and URLs of the claims are given back as the token
holds them (epoch seconds, strings), as with Quarkus.

`@RequiresFeature("billing:search")` and `@RequiresProduct("shop-repository")` are method security: **add
`@EnableMethodSecurity`** to a configuration class, as for any `@PreAuthorize`. They are the same as
`hasAuthority("billing:search")` in the request rules.

## Quarkus (`orgkeep-token-quarkus`)

Quarkus 3.x and 4.x (4.x needs Java 21) with `quarkus-oidc`. A plain library (Jandex index, CDI beans), not an extension: the OIDC configuration
stays in your `application.properties`.

```properties
orgkeep.token.catalog=prod
# build property: registers the resolver that sends the lightweight tokens to their tenant. Leave it out if you have
# your own TenantResolver, and call QuarkusLightweight.isMarked(bearer) in it.
orgkeep.token.lightweight-tenant-resolver.enabled=true
# the name of the tenant of the lightweight tokens ("lightweight" by default): the same as in the OIDC block below
# orgkeep.token.lightweight-tenant=lightweight
# orgkeep.token.quota.skipped-pools=ignore            # or refuse

# Default tenant: full tokens, verified offline only. No roles.role-claim-path: the library maps the roles itself.
quarkus.oidc.auth-server-url=https://login.example.com/realms/acme
quarkus.oidc.application-type=service
quarkus.oidc.client-id=prod
quarkus.oidc.token.audience=prod
quarkus.oidc.token.allow-jwt-introspection=false
quarkus.oidc.token.allow-opaque-token-introspection=false

# Tenant "lightweight": always introspected, with the credentials of the catalog client
quarkus.oidc.lightweight.auth-server-url=https://login.example.com/realms/acme
quarkus.oidc.lightweight.application-type=service
quarkus.oidc.lightweight.client-id=prod
quarkus.oidc.lightweight.credentials.secret=${CATALOG_CLIENT_SECRET}
quarkus.oidc.lightweight.token.require-jwt-introspection-only=true
quarkus.oidc.token-cache.max-size=1000
quarkus.oidc.token-cache.time-to-live=5M
```

Put `@RequiresFeature("billing:search")` or `@RequiresProduct("shop-repository")` on a resource method, and inject
`CurrentOrgkeepToken` for the token. Missing role: `403`; anonymous: `401` (also from `CurrentOrgkeepToken.get()`, as with the Spring module). If you set
`quarkus.security.jaxrs.deny-unannotated-endpoints=true`, add `@Authenticated` to those methods too, or they are
denied. A lightweight token that reaches the default tenant is refused (`401`), never read as an empty token.

In your own tests, `@TestSecurity` does not run the library's augmentor unless you ask for it:
`@TestSecurity(user = "paul", augmentors = CatalogRolesAugmentor.class)`, with the `resource_access` claim given by
`@OidcSecurity(claims = ...)`.

## Building

```
mvn verify
```

The library is compiled for Java 17 (`maven.compiler.release=17`) and tested on 17, 21 and 25.

The token fixtures of the tests (`orgkeep-token/src/test/resources/tokens/`) are captured from a running Orgkeep 0.4
(the demo accounts): see the README of that directory.

## Releasing

For the maintainer. One version for the three modules, tag `v<version>`, published to Maven Central by the
[Release workflow](.github/workflows/release.yml). One-time setup: the namespace `org.orgkeep` verified in the Central
Portal, and the repository secrets `CENTRAL_USERNAME`, `CENTRAL_PASSWORD` (a Portal user token), `GPG_PRIVATE_KEY`
(armored) and `GPG_PASSPHRASE` (a dedicated release key, published on a key server).

1. On an up-to-date, clean `main`: `mvn release:prepare -DdevelopmentVersion=0.2.0-SNAPSHOT`. It sets the version,
   commits `Release v0.1.0`, creates the signed tag `v0.1.0`, moves to the next SNAPSHOT and pushes. To rehearse:
   `-DdryRun=true`, then `mvn release:clean`.
2. The tag starts the Release workflow: the tag and the pom version are compared, then `mvn -Prelease deploy` runs the
   tests, builds the sources and javadoc jars, signs, and uploads one bundle to the Central Portal. The GitHub Release
   is created with generated notes. There is no `release:perform`.
3. `autoPublish` is `false` while the first versions are checked: open the deployment in the Central Portal, check it,
   and press **Publish** there. Once it is trusted, set `autoPublish` to `true` in the `release` profile of the parent
   pom.
4. `mvn release:clean` removes the files of the release plugin.

To check the build of the release without signing or uploading: `mvn -Prelease -Dgpg.skip verify` (the upload is bound
to `deploy`, which is not reached).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md): commits are signed off (DCO).

## License

[Apache License 2.0](LICENSE).
