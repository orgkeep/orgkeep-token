package org.orgkeep.token.quarkus;

import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.Priority;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

/** Checks {@link RequiresProduct}: the product is a role of the catalog, given by {@link CatalogRolesAugmentor}. */
@Interceptor
@RequiresProduct("")
@Priority(Interceptor.Priority.PLATFORM_BEFORE + 100)
public class RequiresProductInterceptor {
    private final SecurityIdentity identity;

    public RequiresProductInterceptor(SecurityIdentity identity) {
        this.identity = identity;
    }

    @AroundInvoke
    Object check(InvocationContext context) throws Exception {
        RequiresProduct binding = context.getInterceptorBinding(RequiresProduct.class);
        if (identity.isAnonymous()) {
            throw new UnauthorizedException();
        }
        if (!identity.hasRole(binding.value())) {
            throw new ForbiddenException();
        }
        return context.proceed();
    }
}
