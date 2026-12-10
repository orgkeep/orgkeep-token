package org.orgkeep.token.quarkus;

import io.quarkus.oidc.runtime.OidcUtils;
import io.quarkus.oidc.TokenIntrospection;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import jakarta.json.Json;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.mockito.Mockito;


/** Identities built by hand for the unit tests. */
final class Identities {
    static final String ROLES = "{\"resource_access\":{\"prod\":{\"roles\":[\"billing\",\"billing:search\"]},"
            + "\"other\":{\"roles\":[\"nope\"]}}";

    private Identities() {
    }

    /** An identity from a verified JWT with these claims (the values are jakarta JSON, as Quarkus gives them). */
    static SecurityIdentity jwt(String claimsJson) {
        var json = Json.createReader(new java.io.StringReader(claimsJson)).readObject();
        JsonWebToken jwt = Mockito.mock(JsonWebToken.class);
        Mockito.when(jwt.getName()).thenReturn("paul");
        Mockito.when(jwt.getClaimNames()).thenReturn(json.keySet());
        Mockito.when(jwt.getClaim(Mockito.anyString())).thenAnswer(call -> json.get(call.<String>getArgument(0)));
        return QuarkusSecurityIdentity.builder().setPrincipal(jwt).build();
    }

    /** An identity whose token was introspected: the principal is the (empty) lightweight JWT. */
    static SecurityIdentity introspected(String answerJson) {
        JsonWebToken empty = Mockito.mock(JsonWebToken.class);
        Mockito.when(empty.getName()).thenReturn("paul");
        Mockito.when(empty.getClaimNames()).thenReturn(java.util.Set.of());
        return QuarkusSecurityIdentity.builder().setPrincipal(empty)
                .addAttribute(OidcUtils.INTROSPECTION_ATTRIBUTE, new TokenIntrospection(answerJson))
                .build();
    }

}
