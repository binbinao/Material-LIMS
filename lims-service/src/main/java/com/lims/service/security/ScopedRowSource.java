package com.lims.service.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.io.Serializable;
import java.util.List;

/**
 * Internal row source behind both scoped-query adapters. In production it is
 * backed by MyBatis mappers; dev and tests can supply rows directly. It does
 * not apply Data permission — the adapters own that decision.
 */
public interface ScopedRowSource {

    <T> List<T> selectList(Class<T> entity, LambdaQueryWrapper<T> wrapper);

    <T> Page<T> selectPage(Class<T> entity, LambdaQueryWrapper<T> wrapper, Page<?> page);

    <T> T selectById(Class<T> entity, Serializable id);
}
