package com.lims.service.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.util.List;
import java.util.function.Supplier;

/**
 * Production adapter: passes the explicit scope to the registered MyBatis
 * Data permission interceptor, which rewrites SQL for controlled tables.
 * Parse failures are reported by this interface as a fail-closed outcome.
 */
@Component
@Profile("!dev")
public class SqlRewritingScopedQueryService implements ScopedQueryService {

    private final ScopedRowSource source;

    public SqlRewritingScopedQueryService(ScopedRowSource source) {
        this.source = source;
    }

    @Override
    public <T> Page<T> selectPage(DataPermissionScope scope, Class<T> entity,
                                  LambdaQueryWrapper<T> wrapper, Page<?> page) {
        requireScope(scope);
        return query(scope, () -> source.selectPage(entity, wrapper, page));
    }

    @Override
    public <T> List<T> selectList(DataPermissionScope scope, Class<T> entity,
                                  LambdaQueryWrapper<T> wrapper) {
        requireScope(scope);
        return query(scope, () -> source.selectList(entity, wrapper));
    }

    @Override
    public <T> T selectById(DataPermissionScope scope, Class<T> entity, Serializable id) {
        requireScope(scope);
        return query(scope, () -> source.selectById(entity, id));
    }

    /**
     * MyBatis wraps interceptor exceptions in PersistenceException. Expose the
     * original fail-closed outcome to callers of this interface instead of a
     * persistence-layer exception they cannot interpret.
     */
    private <R> R query(DataPermissionScope scope, Supplier<R> action) {
        try {
            return ScopedQueryContext.callWith(scope, action);
        } catch (PersistenceException e) {
            Throwable cause = e.getCause();
            while (cause != null) {
                if (cause instanceof BusinessException business
                        && business.getCode() == ErrorCode.DATA_PERMISSION_FILTER_FAILED.getCode()) {
                    throw business;
                }
                cause = cause.getCause();
            }
            throw e;
        }
    }

    private void requireScope(DataPermissionScope scope) {
        if (scope == null) {
            DataPermissionPolicy.failClosed("missing explicit Data permission scope");
        }
        if (!scope.privileged() && (scope.userId() == null || scope.userId().isBlank())) {
            DataPermissionPolicy.failClosed("Data permission scope has no user id");
        }
    }
}
