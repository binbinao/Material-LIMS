package com.lims.service.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.io.Serializable;
import java.util.List;

/**
 * Explicit Data permission seam. Callers pass the identity and roles they
 * are acting for; every returned row is already limited by the Data
 * permission rule. Both production (SQL rewriting) and dev/test (in-memory)
 * adapters implement this one interface.
 */
public interface ScopedQueryService {

    <T> Page<T> selectPage(DataPermissionScope scope, Class<T> entity,
                           LambdaQueryWrapper<T> wrapper, Page<?> page);

    <T> List<T> selectList(DataPermissionScope scope, Class<T> entity,
                           LambdaQueryWrapper<T> wrapper);

    <T> T selectById(DataPermissionScope scope, Class<T> entity, Serializable id);
}
