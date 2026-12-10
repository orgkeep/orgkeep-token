package org.orgkeep.token.spring;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * The authorities of a token: the roles of the catalog of the API, {@code resource_access.<catalog>.roles}, as they
 * are (no {@code SCOPE_} or {@code ROLE_} prefix): the role {@code billing:search} is the authority
 * {@code billing:search}, so a rule reads {@code hasAuthority("billing:search")}. The roles of other catalogs and of the
 * organisation client are not authorities of this API. Used for the claims of a JWT and for an introspection answer.
 */
public class CatalogAuthoritiesConverter implements Converter<Map<String, Object>, Collection<GrantedAuthority>> {
    private final String catalog;

    public CatalogAuthoritiesConverter(String catalog) {
        this.catalog = catalog;
    }

    @Override
    public Collection<GrantedAuthority> convert(Map<String, Object> claims) {
        if (claims.get("resource_access") instanceof Map<?, ?> resourceAccess
                && resourceAccess.get(catalog) instanceof Map<?, ?> catalogAccess
                && catalogAccess.get("roles") instanceof Collection<?> roles) {
            return roles.stream()
                    .<GrantedAuthority>map(role -> new SimpleGrantedAuthority(String.valueOf(role)))
                    .toList();
        }
        return List.of();
    }
}
