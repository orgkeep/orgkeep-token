package org.orgkeep.token.spring;

import org.orgkeep.token.OrgkeepToken;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Fills a controller parameter of type {@link OrgkeepToken} with the token of the current call. */
public class OrgkeepTokenArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return OrgkeepToken.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // anonymous or any other authentication that is not a bearer token: a 401, never a 500
        if (!(authentication instanceof JwtAuthenticationToken) && !(authentication instanceof BearerTokenAuthentication)) {
            throw new AuthenticationCredentialsNotFoundException("No bearer token for the current call");
        }
        return SpringOrgkeepTokens.from(authentication);
    }
}
