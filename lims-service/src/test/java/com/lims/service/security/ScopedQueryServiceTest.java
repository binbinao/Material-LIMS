package com.lims.service.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.model.entity.AnalysisTask;
import com.lims.model.entity.Report;
import com.lims.model.entity.Request;
import com.lims.model.entity.Sample;
import org.junit.jupiter.api.Test;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Behavior of the scoped-query seam. Tests observe only what a caller of
 * {@link ScopedQueryService} sees, for both adapters.
 */
class ScopedQueryServiceTest {

    private static Request request(String id, String requesterId) {
        Request r = new Request();
        r.setId(id);
        r.setRequesterId(requesterId);
        return r;
    }

    private static AnalysisTask task(String id, String assigneeId) {
        AnalysisTask t = new AnalysisTask();
        t.setId(id);
        t.setAssigneeId(assigneeId);
        return t;
    }

    private static Report report(String id, String authorId) {
        Report r = new Report();
        r.setId(id);
        r.setAuthorId(authorId);
        return r;
    }

    private static Sample sample(String id, String receivedBy) {
        Sample s = new Sample();
        s.setId(id);
        s.setCustodianId(receivedBy);
        return s;
    }

    private static ScopedRowSource rowsOf(Map<Class<?>, List<?>> rows) {
        return new ScopedRowSource() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> List<T> selectList(Class<T> entity, LambdaQueryWrapper<T> wrapper) {
                return new ArrayList<>((List<T>) rows.getOrDefault(entity, List.of()));
            }

            @Override
            public <T> Page<T> selectPage(Class<T> entity, LambdaQueryWrapper<T> wrapper, Page<?> page) {
                throw new UnsupportedOperationException();
            }

            @Override
            @SuppressWarnings("unchecked")
            public <T> T selectById(Class<T> entity, Serializable id) {
                return (T) rows.getOrDefault(entity, List.of()).stream()
                        .filter(row -> id.equals(((com.lims.model.entity.BaseEntity) row).getId()))
                        .findFirst().orElse(null);
            }
        };
    }

    @Test
    void requesterSeesOnlyOwnRequests() {
        ScopedQueryService service = new InMemoryScopedQueryService(rowsOf(Map.of(
                Request.class, List.of(request("req-1", "u-req"), request("req-2", "u-other")))));

        List<Request> visible = service.selectList(
                new DataPermissionScope("u-req", Set.of("REQUESTER")),
                Request.class, new LambdaQueryWrapper<>());

        assertThat(visible).extracting(Request::getId).containsExactly("req-1");
    }

    @Test
    void technicianSeesOnlyAssignedTasksAndReceivedSamples() {
        ScopedRowSource source = rowsOf(Map.of(
                AnalysisTask.class, List.of(task("task-1", "u-tech"), task("task-2", "u-other")),
                Sample.class, List.of(sample("s-1", "u-tech"), sample("s-2", "u-other"))));
        ScopedQueryService service = new InMemoryScopedQueryService(source);

        assertThat(service.selectList(new DataPermissionScope("u-tech", Set.of("TECHNICIAN")),
                AnalysisTask.class, new LambdaQueryWrapper<>()))
                .extracting(AnalysisTask::getId).containsExactly("task-1");
        assertThat(service.selectList(new DataPermissionScope("u-tech", Set.of("TECHNICIAN")),
                Sample.class, new LambdaQueryWrapper<>()))
                .extracting(Sample::getId).containsExactly("s-1");
    }

    @Test
    void engineerSeesOnlyOwnReports() {
        ScopedQueryService service = new InMemoryScopedQueryService(rowsOf(Map.of(
                Report.class, List.of(report("rpt-1", "u-eng"), report("rpt-2", "u-other")))));

        assertThat(service.selectList(new DataPermissionScope("u-eng", Set.of("ENGINEER")),
                Report.class, new LambdaQueryWrapper<>()))
                .extracting(Report::getId).containsExactly("rpt-1");
    }

    @Test
    void managerAndAdminKeepFullVisibility() {
        ScopedRowSource source = rowsOf(Map.of(Request.class,
                List.of(request("req-1", "u-req"), request("req-2", "u-other"))));
        ScopedQueryService service = new InMemoryScopedQueryService(source);

        assertThat(service.selectList(new DataPermissionScope("u-manager", Set.of("MANAGER")),
                Request.class, new LambdaQueryWrapper<>())).hasSize(2);
        assertThat(service.selectList(new DataPermissionScope("u-admin", Set.of("ADMIN")),
                Request.class, new LambdaQueryWrapper<>())).hasSize(2);
    }

    @Test
    void selectByIdHidesRowOwnedByAnotherUser() {
        ScopedQueryService service = new InMemoryScopedQueryService(rowsOf(Map.of(
                Request.class, List.of(request("req-1", "u-req"), request("req-2", "u-other")))));

        assertThat(service.selectById(new DataPermissionScope("u-req", Set.of("REQUESTER")),
                Request.class, "req-2")).isNull();
        assertThat(service.selectById(new DataPermissionScope("u-req", Set.of("REQUESTER")),
                Request.class, "req-1")).isNotNull();
    }

    @Test
    void pagedQueryCountsOnlyVisibleRows() {
        ScopedRowSource source = rowsOf(Map.of(Request.class,
                List.of(request("req-1", "u-req"), request("req-2", "u-other"))));
        ScopedQueryService service = new InMemoryScopedQueryService(source);
        Page<Request> page = new Page<>(1, 10);

        Page<Request> result = service.selectPage(
                new DataPermissionScope("u-req", Set.of("REQUESTER")),
                Request.class, new LambdaQueryWrapper<>(), page);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getRecords()).extracting(Request::getId).containsExactly("req-1");
    }

    @Test
    void missingOrAnonymousScopeFailsClosed() {
        ScopedQueryService service = new InMemoryScopedQueryService(rowsOf(Map.of(
                Request.class, List.of(request("req-1", "u-req")))));

        assertThatThrownBy(() -> service.selectList(null, Request.class, new LambdaQueryWrapper<>()))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo(ErrorCode.DATA_PERMISSION_FILTER_FAILED.getCode());
        assertThatThrownBy(() -> service.selectList(
                new DataPermissionScope("", Set.of("REQUESTER")),
                Request.class, new LambdaQueryWrapper<>()))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo(ErrorCode.DATA_PERMISSION_FILTER_FAILED.getCode());
    }
}
