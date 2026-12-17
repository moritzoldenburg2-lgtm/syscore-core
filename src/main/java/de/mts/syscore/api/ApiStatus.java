package de.mts.syscore.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * API stability markers for SysCore Core (the JetBrains annotation set has no {@code Stable}).
 * Everything below {@code de.mts.syscore.api} is {@link Stable}: no breaking changes within a major version.
 * Everything else is {@link Internal} and may change without notice.
 */
public final class ApiStatus {

    private ApiStatus() {
    }

    /** Part of the stable public add-on API (semantic versioning applies). */
    @Documented
    @Retention(RetentionPolicy.CLASS)
    @Target({ElementType.PACKAGE, ElementType.TYPE, ElementType.METHOD, ElementType.FIELD, ElementType.CONSTRUCTOR})
    public @interface Stable {
    }

    /** Internal implementation detail; add-ons must not depend on it. */
    @Documented
    @Retention(RetentionPolicy.CLASS)
    @Target({ElementType.PACKAGE, ElementType.TYPE, ElementType.METHOD, ElementType.FIELD, ElementType.CONSTRUCTOR})
    public @interface Internal {
    }
}
