package org.orgkeep.token.spring;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The caller must have the feature, {@code @RequiresFeature("billing:search")}: same as
 * {@code hasAuthority("billing:search")}. Needs {@code @EnableMethodSecurity} in the application.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasAuthority('{value}')")
public @interface RequiresFeature {
    /** The feature, {@code product:feature}. */
    String value();
}
