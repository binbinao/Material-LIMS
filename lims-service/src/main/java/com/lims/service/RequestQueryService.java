package com.lims.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.model.entity.AnalysisTask;
import com.lims.model.entity.Request;
import com.lims.service.security.DataPermissionScope;
import com.lims.service.security.ScopedQueryService;
import com.lims.workflow.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 委托查询服务——负责委托生命周期中的所有读操作（CQRS Query 端）。
 * <p>
 * Read methods expose an overload that takes an explicit
 * {@link DataPermissionScope}; the legacy signatures keep controller call
 * sites and the HTTP contract unchanged and supply the current scope.
 *
 * @see RequestCommandService 委托写操作
 * @see AnalysisTaskService 任务管理
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RequestQueryService {

    private final RequestMapper requestMapper;
    @SuppressWarnings("unused")
    private final AnalysisTaskMapper analysisTaskMapper;
    private final WorkflowService workflowService;
    private final ScopedQueryService scopedQueries;

    /**
     * 分页查询委托列表，支持按状态、品牌、关键词筛选
     */
    public Page<Request> listRequests(int page, int size, String status, String brandId, String keyword) {
        return listRequests(DataPermissionScope.current(), page, size, status, brandId, keyword);
    }

    public Page<Request> listRequests(DataPermissionScope scope, int page, int size,
                                      String status, String brandId, String keyword) {
        long current = page <= 0 ? 1 : page;
        Page<Request> pageParam = new Page<>(current, size);
        LambdaQueryWrapper<Request> wrapper = new LambdaQueryWrapper<>();

        if (status != null) {
            wrapper.eq(Request::getStatus, status);
        }
        if (brandId != null) {
            wrapper.eq(Request::getBrandId, brandId);
        }
        if (keyword != null) {
            wrapper.and(w -> w
                    .like(Request::getRequestNo, keyword)
                    .or().like(Request::getPartNumber, keyword)
                    .or().like(Request::getPartName, keyword));
        }
        wrapper.orderByDesc(Request::getCreatedAt);

        return scopedQueries.selectPage(scope, Request.class, wrapper, pageParam);
    }

    /**
     * 根据 ID 查询委托详情
     */
    public Request getRequest(String requestId) {
        return getRequest(DataPermissionScope.current(), requestId);
    }

    public Request getRequest(DataPermissionScope scope, String requestId) {
        Request request = scopedQueries.selectById(scope, Request.class, requestId);
        if (request == null) {
            throw new BusinessException(ErrorCode.DATA_NOT_FOUND);
        }
        return request;
    }

    /**
     * 获取委托的分析任务列表
     */
    public List<AnalysisTask> getAnalysisTasks(String requestId) {
        return getAnalysisTasks(DataPermissionScope.current(), requestId);
    }

    public List<AnalysisTask> getAnalysisTasks(DataPermissionScope scope, String requestId) {
        return scopedQueries.selectList(scope, AnalysisTask.class,
                new LambdaQueryWrapper<AnalysisTask>()
                        .eq(AnalysisTask::getRequestId, requestId)
                        .orderByAsc(AnalysisTask::getSortOrder));
    }

    /**
     * 获取委托的 Flowable 工作流当前任务信息
     */
    public Map<String, Object> getWorkflowStatus(String requestId) {
        return workflowService.getCurrentTask(requestId);
    }

    /**
     * 获取用户的待办工作流任务列表
     */
    public List<Map<String, Object>> getMyPendingTasks(String userId) {
        return getMyPendingTasks(DataPermissionScope.current(), userId);
    }

    public List<Map<String, Object>> getMyPendingTasks(DataPermissionScope scope, String userId) {
        String scopedUserId = scope != null && !scope.privileged() && scope.userId() != null
                ? scope.userId() : userId;
        return workflowService.getPendingTasks(scopedUserId);
    }
}
