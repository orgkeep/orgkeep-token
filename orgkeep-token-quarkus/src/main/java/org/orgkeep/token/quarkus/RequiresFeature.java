package org.orgkeep.token.quarkus;

import jakarta.enterprise.util.Nonbinding;
import jakarta.interceptor.InterceptorBinding;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The caller must have the feature (a role of the catalog): same as {@code @RolesAllowed}, answering {@code 401} to an
 * anonymous caller and {@code 403} to a caller without it.
 */
@InterceptorBinding
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequiresFeature {
    /** The feature: {@code product:feature}. */
    @Nonbinding
    String value();
}
