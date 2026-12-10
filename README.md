# Orgkeep token library

A small Java library for the APIs that sit behind an [Orgkeep](https://github.com/orgkeep/orgkeep) realm. It reads the
claims of an Orgkeep token (the features, the quota pools, the parameters, the organisation) and counts a call against
its pools with the documented "all" strategy.

- **`orgkeep-token`**: plain Java 17, **no dependency**. Reads claims that your framework has already verified and
  counts calls over a pluggable counter store.
- Spring Boot and Quarkus integrations (`orgkeep-token-spring`, `orgkeep-token-quarkus`) are being added to this
  repository.

The library never parses a raw token: you give it the claims of a JWT that your framework has verified (signature,
issuer, expiry, audience), or an introspection answer. It cannot read unverified claims by mistake.

## Compatibility

The format of the Orgkeep token is a documented contract. The token carries no version marker, so this table is the
source of truth.

| orgkeep-token | Orgkeep | Java | Spring Boot | Quarkus |
|---|---|---|---|---|
| 0.1.x | 0.4.0 and later, until a breaking change of the token format contract | 17+ | 4.x | 3.x |

A new Orgkeep release that keeps the contract adds nothing here; a contract change gets a library release that reads
it, and a new row. Pools written by Orgkeep before 0.4 (`limit` as a number, no `quota`) are not read: they are
skipped (see below).

In 0.x, a minor version of the library may break its Java API.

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

## Building

```
mvn verify
```

The library is compiled for Java 17 (`maven.compiler.release=17`) and tested on 17, 21 and 25.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md): commits are signed off (DCO).

## License

[Apache License 2.0](LICENSE).
