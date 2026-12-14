package com.lims.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.dao.mapper.ReportMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.dao.mapper.SampleMapper;
import com.lims.model.entity.AnalysisTask;
import com.lims.model.entity.Report;
import com.lims.model.entity.Request;
import com.lims.model.entity.Sample;
import com.lims.service.report.ReportTemplateService;
import com.lims.service.security.DataPermissionScope;
import com.lims.service.security.InMemoryScopedQueryService;
import com.lims.service.security.ScopedRowSource;
import com.lims.service.sharepoint.SharePointClient;
import com.lims.service.sharepoint.SharePointPathResolver;
import com.lims.service.storage.FileStorageService;
import com.lims.service.report.WordToPdfConverter;
import com.lims.workflow.WorkflowService;
import org.junit.jupiter.api.Test;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.lims.common.security.JwtTokenProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** Query services expose an explicit scope and return already-limited results. */
class ScopedQueryServicesTest {

    private static final DataPermissionScope REQUESTER =
            new DataPermissionScope("u-req", Set.of("REQUESTER"));
    private static final DataPermissionScope MANAGER =
            new DataPermissionScope("u-manager", Set.of("MANAGER"));

    private static Request request(String id, String owner) {
        Request r = new Request();
        r.setId(id);
        r.setRequesterId(owner);
        return r;
    }

    private static ScopedRowSource rows(Map<Class<?>, List<?>> data) {
        return new ScopedRowSource() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> List<T> selectList(Class<T> entity, LambdaQueryWrapper<T> wrapper) {
                return new ArrayList<>((List<T>) data.getOrDefault(entity, List.of()));
            }

            @Override
            public <T> Page<T> selectPage(Class<T> entity, LambdaQueryWrapper<T> wrapper, Page<?> page) {
                throw new UnsupportedOperationException();
            }

            @Override
            @SuppressWarnings("unchecked")
            public <T> T selectById(Class<T> entity, Serializable id) {
                return (T) data.getOrDefault(entity, List.of()).stream()
                        .filter(row -> id.equals(((com.lims.model.entity.BaseEntity) row).getId()))
                        .findFirst().orElse(null);
            }
        };
    }

    @Test
    void requestQueriesHonorExplicitScope() {
        AnalysisTask task = new AnalysisTask();
        task.setId("task-1");
        task.setRequestId("req-1");
        task.setAssigneeId("u-req");
        RequestQueryService service = new RequestQueryService(
                mock(RequestMapper.class), mock(AnalysisTaskMapper.class), mock(WorkflowService.class),
                new InMemoryScopedQueryService(rows(Map.of(
                        Request.class, List.of(request("req-1", "u-req"), request("req-2", "u-other")),
                        AnalysisTask.class, List.of(task)))));

        assertThat(service.listRequests(REQUESTER, 1, 10, null, null, null).getRecords())
                .extracting(Request::getId).containsExactly("req-1");
        assertThatThrownBy(() -> service.getRequest(REQUESTER, "req-2"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo(ErrorCode.DATA_NOT_FOUND.getCode());
        assertThat(service.getRequest(MANAGER, "req-2")).isNotNull();
        assertThat(service.getAnalysisTasks(REQUESTER, "req-1")).extracting(AnalysisTask::getId)
                .containsExactly("task-1");
    }

    @Test
    void reportQueriesHonorExplicitScope() {
        Report own = new Report();
        own.setId("rpt-1");
        own.setAuthorId("u-req");
        own.setRequestId("req-1");
        Report other = new Report();
        other.setId("rpt-2");
        other.setAuthorId("u-other");
        other.setRequestId("req-1");
        ReportService service = new ReportService(
                mock(ReportMapper.class), mock(AnalysisTaskMapper.class), mock(RequestMapper.class),
                mock(ReportTemplateService.class), mock(WordToPdfConverter.class),
                mock(FileStorageService.class), mock(SharePointClient.class),
                mock(SharePointPathResolver.class),
                new InMemoryScopedQueryService(rows(Map.of(Report.class, List.of(own, other)))));

        assertThat(service.list(REQUESTER, 1, 10, null, null).getRecords())
                .extracting(Report::getId).containsExactly("rpt-1");
        assertThat(service.getById(REQUESTER, "rpt-2")).isNull();
        assertThat(service.getRevisions(REQUESTER, "rpt-1")).extracting(Report::getId)
                .containsExactly("rpt-1");
    }

    @Test
    void sampleAndTaskQueriesHonorExplicitScope() {
        Sample sample = new Sample();
        sample.setId("s-1");
        sample.setRequestId("req-1");
        sample.setCustodianId("u-req");
        Sample otherSample = new Sample();
        otherSample.setId("s-2");
        otherSample.setRequestId("req-1");
        otherSample.setCustodianId("u-other");
        AnalysisTask assigned = new AnalysisTask();
        assigned.setId("task-1");
        assigned.setRequestId("req-1");
        assigned.setAssigneeId("u-req");
        AnalysisTask otherTask = new AnalysisTask();
        otherTask.setId("task-2");
        otherTask.setRequestId("req-1");
        otherTask.setAssigneeId("u-other");
        InMemoryScopedQueryService scoped = new InMemoryScopedQueryService(rows(Map.of(
                Sample.class, List.of(sample, otherSample),
                AnalysisTask.class, List.of(assigned, otherTask))));

        SampleService samples = new SampleService(mock(SampleMapper.class), scoped);
        AnalysisTaskService tasks = new AnalysisTaskService(mock(AnalysisTaskMapper.class), scoped);

        assertThatThrownBy(() -> samples.getById(REQUESTER, "s-2"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo(ErrorCode.DATA_NOT_FOUND.getCode());
        assertThat(samples.getByRequestId(REQUESTER, "req-1")).extracting(Sample::getId)
                .containsExactly("s-1");
        assertThat(tasks.getAnalysisTasks(REQUESTER, "req-1")).extracting(AnalysisTask::getId)
                .containsExactly("task-1");
        assertThat(tasks.getAnalysisTasks(MANAGER, "req-1")).hasSize(2);
    }

    @Test
    void legacyGetByIdStillReportsNotFoundForHiddenRows() {
        JwtTokenProvider.AuthPrincipal principal =
                new JwtTokenProvider.AuthPrincipal("u-req", "", "", "REQUESTER", "");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
        try {
            SampleService samples = new SampleService(mock(SampleMapper.class),
                    new InMemoryScopedQueryService(rows(Map.of(Sample.class, List.of()))));

            assertThatThrownBy(() -> samples.getById("missing"))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code").isEqualTo(ErrorCode.DATA_NOT_FOUND.getCode());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
