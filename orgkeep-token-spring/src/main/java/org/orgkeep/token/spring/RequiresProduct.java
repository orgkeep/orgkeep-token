package org.orgkeep.token.spring;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The caller must have the product, {@code @RequiresProduct("shop-repository")}: same as
 * {@code hasAuthority("shop-repository")}. Needs {@code @EnableMethodSecurity} in the application.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasAuthority('{value}')")
public @interface RequiresProduct {
    /** The product, the name of its role in the catalog. */
    String value();
}
