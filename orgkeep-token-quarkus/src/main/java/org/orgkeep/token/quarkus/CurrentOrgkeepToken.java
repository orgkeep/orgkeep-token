package org.orgkeep.token.quarkus;

import io.quarkus.security.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import org.orgkeep.token.OrgkeepToken;

/**
 * The Orgkeep token of the request in progress. The {@link SecurityIdentity} is injected as a client proxy: each call
 * resolves the identity of the current request, so this bean must be used on a request thread.
 */
@ApplicationScoped
public class CurrentOrgkeepToken {
    private final SecurityIdentity identity;

    public CurrentOrgkeepToken(SecurityIdentity identity) {
        this.identity = identity;
    }

    /**
     * The token of the caller.
     *
     * @throws UnauthorizedException the caller is anonymous (a {@code 401}, as with the Spring module)
     */
    public OrgkeepToken get() {
        if (identity.isAnonymous()) {
            throw new UnauthorizedException("No token for the current call");
        }
        if (identity.getAttribute(CatalogRolesAugmentor.TOKEN_ATTRIBUTE) instanceof OrgkeepToken token) {
            return token;
        }
        return OrgkeepToken.of(QuarkusClaims.of(identity));
    }

    /** True if the token was verified by introspection (a lightweight token), false if offline (a full token). */
    public boolean introspected() {
        return QuarkusClaims.introspected(identity);
    }
}
