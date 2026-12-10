package org.orgkeep.token.quarkus;

import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.Priority;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

/** Checks {@link RequiresFeature}: the feature is a role of the catalog, given by {@link CatalogRolesAugmentor}. */
@Interceptor
@RequiresFeature("")
@Priority(Interceptor.Priority.PLATFORM_BEFORE + 100)
public class RequiresFeatureInterceptor {
    private final SecurityIdentity identity;

    public RequiresFeatureInterceptor(SecurityIdentity identity) {
        this.identity = identity;
    }

    @AroundInvoke
    Object check(InvocationContext context) throws Exception {
        RequiresFeature binding = context.getInterceptorBinding(RequiresFeature.class);
        if (identity.isAnonymous()) {
            throw new UnauthorizedException();
        }
        if (!identity.hasRole(binding.value())) {
            throw new ForbiddenException();
        }
        return context.proceed();
    }
}
