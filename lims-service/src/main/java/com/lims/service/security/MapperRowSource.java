package com.lims.service.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.dao.mapper.ReportMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.dao.mapper.SampleMapper;
import com.lims.model.entity.AnalysisTask;
import com.lims.model.entity.Report;
import com.lims.model.entity.Request;
import com.lims.model.entity.Sample;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Production row source: delegates to the MyBatis-Plus mappers for the four
 * controlled tables. It deliberately applies no Data permission itself.
 */
@Component
public class MapperRowSource implements ScopedRowSource {

    private final Map<Class<?>, BaseMapper<?>> mappers;

    public MapperRowSource(RequestMapper requestMapper, AnalysisTaskMapper analysisTaskMapper,
                           ReportMapper reportMapper, SampleMapper sampleMapper) {
        this.mappers = Map.of(
                Request.class, requestMapper,
                AnalysisTask.class, analysisTaskMapper,
                Report.class, reportMapper,
                Sample.class, sampleMapper);
    }

    /** Test-friendly constructor; callers pass one mapper per controlled entity. */
    public MapperRowSource(Map<Class<?>, BaseMapper<?>> mappers) {
        this.mappers = Map.copyOf(mappers);
    }

    @Override
    public <T> List<T> selectList(Class<T> entity, LambdaQueryWrapper<T> wrapper) {
        return mapperFor(entity).selectList(wrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Page<T> selectPage(Class<T> entity, LambdaQueryWrapper<T> wrapper, Page<?> page) {
        return mapperFor(entity).selectPage((Page<T>) page, wrapper);
    }

    @Override
    public <T> T selectById(Class<T> entity, Serializable id) {
        return mapperFor(entity).selectById(id);
    }

    @SuppressWarnings("unchecked")
    private <T> BaseMapper<T> mapperFor(Class<T> entity) {
        BaseMapper<?> mapper = entity == null ? null : mappers.get(entity);
        if (mapper == null) {
            throw new IllegalArgumentException("No mapper registered for " + entity);
        }
        return (BaseMapper<T>) mapper;
    }
}
