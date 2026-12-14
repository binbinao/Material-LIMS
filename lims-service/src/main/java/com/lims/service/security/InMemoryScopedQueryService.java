package com.lims.service.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;

import java.io.Serializable;
import java.util.List;

/**
 * In-memory Data permission adapter. It applies the same rule as the SQL
 * adapter, but evaluates it against entity rows instead of rewriting SQL.
 * Wired for the dev profile so local development has observable Data
 * permission without a live SQL parser.
 */
@Component
@Profile("dev")
public class InMemoryScopedQueryService implements ScopedQueryService {

    private final ScopedRowSource source;

    public InMemoryScopedQueryService(ScopedRowSource source) {
        this.source = source;
    }

    @Override
    public <T> List<T> selectList(DataPermissionScope scope, Class<T> entity,
                                  LambdaQueryWrapper<T> wrapper) {
        return source.selectList(entity, wrapper).stream()
                .filter(row -> visible(scope, row))
                .toList();
    }

    @Override
    public <T> Page<T> selectPage(DataPermissionScope scope, Class<T> entity,
                                  LambdaQueryWrapper<T> wrapper, Page<?> page) {
        // Dev reads the unfiltered rows once, applies the rule in memory,
        // then paginates the visible result so totals cannot leak other rows.
        long current = page == null || page.getCurrent() <= 0 ? 1 : page.getCurrent();
        long size = page == null || page.getSize() <= 0 ? 10 : page.getSize();
        List<T> visible = source.selectList(entity, wrapper).stream()
                .filter(row -> visible(scope, row))
                .toList();
        long from = Math.min((current - 1) * size, visible.size());
        long to = Math.min(from + size, visible.size());
        Page<T> result = new Page<>(current, size, visible.size());
        result.setRecords(visible.subList((int) from, (int) to));
        return result;
    }

    @Override
    public <T> T selectById(DataPermissionScope scope, Class<T> entity, Serializable id) {
        T row = source.selectById(entity, id);
        return visible(scope, row) ? row : null;
    }

    private boolean visible(DataPermissionScope scope, Object row) {
        if (scope == null) {
            DataPermissionPolicy.failClosed("missing explicit Data permission scope");
        }
        if (scope.privileged()) return true;
        if (scope.userId() == null || scope.userId().isBlank()) {
            DataPermissionPolicy.failClosed("Data permission scope has no user id");
        }
        if (row == null) return false;
        String owner = TableColumnPolicy.ownerOf(row);
        return owner != null && owner.equals(scope.userId());
    }
}
