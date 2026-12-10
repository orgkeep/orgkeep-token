# Token fixtures

The claims of the tokens of the Orgkeep demo (organisation `acme`, realm `demo`, catalog `prod`), in the format of
**Orgkeep 0.4** (see "Contrat du format du token" in the Orgkeep design docs). One directory per Orgkeep version whose
format they follow: `0.4/`.

| File | What it is |
|---|---|
| `paul-full.json` | access token of Paul (team `sales`), `scope=openid prod` |
| `paul-introspection.json` | introspection answer for Paul's lightweight token: same rights, no marker |
| `paul-lightweight.json` | Paul's lightweight access token: marker, identity, no rights |
| `emma-full.json` | access token of Emma (team `accounting`) |
| `service-account.json` | access token of a service account of `acme` (client credentials) |

**Status**: captured on 2026-12-11 from the dev mode of Orgkeep `0.4.0-SNAPSHOT` (Keycloak 26 of Dev Services, realm
`demo`, the data of the demo seeder), with the following additions made through the admin API, because the seeder does
not set them: the exposed attribute `customer_id` and the org attribute `customer_id=C-42` on `acme`, the account id
`ACC-1` of Paul, and a service account `ci-bot` of `acme` (in the team `sales`, catalog `prod`). The lightweight mode of
the login client was switched on for the two lightweight files and off again.

What the real tokens show, against what the hand-written ones assumed:
- `aud` of a client credentials token (the service account) is a plain string (`"prod"`), a list for a user token.
- Paul's token has more roles than the example of the design docs (`billing:stats`, `shop:write`); Emma's `billing:dig`
  quota is 100, not 20; the service account, in `sales`, has the two pools of `billing:search` (`/` 200 and `/sales` 50).
- The service account token has `org` (the exposed attributes) but no `account_id`, and carries `clientHost` and
  `clientAddress` (the address of the caller).
- The introspection answer is the claims of the full token plus `active`, `client_id`, `username` and `token_type`.
- The lightweight token has `sub`, `organization`, `account_id`, `scope` and `lightweight: true`, no `org`.

Only the claims are kept (the payload of the JWT, or the introspection answer); the signature and the header are not
needed: the library reads claims that the framework has verified.

## Refreshing them for a new Orgkeep version

Run the core in dev mode (`mvn -pl orgkeep-core quarkus:dev` in the Orgkeep repository: Keycloak on 8280, the core on
8282), get a token of the login client `demo` by the password grant for `paul` and `emma` (`scope=openid prod`, password
`password`), a client credentials token for a service account of `acme`, and, with the lightweight mode of the login
client on (`PUT /api/admin/login-client`), Paul's lightweight token and its introspection answer
(`POST .../token/introspect` with `prod` and the secret `prod-demo-secret`). Decode the payload of each JWT (or take the
introspection answer as it is) and replace the file. Time-varying values (`exp`, `iat`, `jti`) can
stay as captured. Then run the tests: a failure is a change of the token format, which gets a new row in the
compatibility table of the README.
