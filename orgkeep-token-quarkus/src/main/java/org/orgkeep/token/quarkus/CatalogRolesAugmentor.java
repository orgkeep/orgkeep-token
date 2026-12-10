package org.orgkeep.token.quarkus;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import org.orgkeep.token.OrgkeepToken;

import java.util.Map;

/**
 * Gives the roles of the catalog ({@code resource_access.<catalog>.roles}) to the identity, for both kinds of tokens,
 * so that {@code @RolesAllowed("billing:search")} works the same. Quarkus OIDC reads the roles of an introspected JWT
 * in the claims of the JWT itself, which are empty for a lightweight token, not in the answer of the introspection.
 * <p>
 * It also stores the parsed {@link OrgkeepToken} in the identity, and refuses an identity built from a JWT that carries
 * the lightweight marker: such a token has no rights of its own and must have been introspected (a safety net behind
 * the tenant resolver).
 */
@ApplicationScoped
public class CatalogRolesAugmentor implements SecurityIdentityAugmentor {
    /** The attribute of the identity that holds the {@link OrgkeepToken}. */
    public static final String TOKEN_ATTRIBUTE = OrgkeepToken.class.getName();

    private final OrgkeepTokenConfig config;

    public CatalogRolesAugmentor(OrgkeepTokenConfig config) {
        this.config = config;
    }

    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context) {
        if (identity.isAnonymous()) {
            return Uni.createFrom().item(identity);
        }
        Map<String, Object> claims = QuarkusClaims.of(identity);
        if (claims.isEmpty()) {
            // not a bearer token (basic authentication, a test identity...): nothing to read
            return Uni.createFrom().item(identity);
        }
        OrgkeepToken token = OrgkeepToken.of(claims);
        if (token.isLightweight() && !QuarkusClaims.introspected(identity)) {
            return Uni.createFrom().failure(
                    new AuthenticationFailedException("A lightweight token must be verified by introspection"));
        }
        return Uni.createFrom().item(QuarkusSecurityIdentity.builder(identity)
                .addRoles(token.catalog(config.catalog()).roles())
                .addAttribute(TOKEN_ATTRIBUTE, token)
                .build());
    }
}
