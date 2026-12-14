package com.lims.service.security;

import java.util.function.Supplier;

/**
 * Carries the explicit {@link DataPermissionScope} from a scoped-query call
 * to the MyBatis interceptor. This is an implementation detail of the SQL
 * adapter: the caller never reads the SecurityContext to get scoped results.
 */
final class ScopedQueryContext {

    private static final ThreadLocal<DataPermissionScope> CURRENT = new ThreadLocal<>();

    private ScopedQueryContext() {}

    static <T> T callWith(DataPermissionScope scope, Supplier<T> query) {
        DataPermissionScope previous = CURRENT.get();
        CURRENT.set(scope);
        try {
            return query.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    static DataPermissionScope currentOrNull() {
        return CURRENT.get();
    }
}
