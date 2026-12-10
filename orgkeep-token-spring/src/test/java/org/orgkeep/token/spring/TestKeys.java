package org.orgkeep.token.spring;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A key pair for the tests, and tokens signed with it (the role of the keys of Keycloak). */
final class TestKeys {
    static final String ISSUER = "http://localhost:8280/realms/demo";
    static final RSAPublicKey PUBLIC;
    private static final RSAPrivateKey PRIVATE;

    static {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            PUBLIC = (RSAPublicKey) pair.getPublic();
            PRIVATE = (RSAPrivateKey) pair.getPrivate();
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private TestKeys() {
    }

    /** The claims of a valid full token of the catalog prod, to change with {@code with(...)}. */
    static Map<String, Object> claims(String subject) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("iss", ISSUER);
        claims.put("sub", subject);
        claims.put("aud", List.of("prod"));
        claims.put("exp", Instant.now().plusSeconds(3600).getEpochSecond());
        claims.put("organization", List.of("acme"));
        claims.put("resource_access", Map.of("prod", Map.of("roles", List.of("billing:search", "shop-repository"))));
        return claims;
    }

    static String sign(Map<String, Object> claims) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), JWTClaimsSet.parse(claims));
            jwt.sign(new RSASSASigner(PRIVATE));
            return jwt.serialize();
        } catch (JOSEException | ParseException e) {
            throw new IllegalStateException(e);
        }
    }
}
