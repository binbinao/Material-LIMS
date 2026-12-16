package com.lims.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.dao.mapper.ReportMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.model.entity.Report;
import com.lims.model.entity.Request;
import com.lims.model.enums.ReportStatus;
import com.lims.model.enums.RequestStatus;
import com.lims.service.publication.PublicationService;
import com.lims.service.report.ReportTemplateService;
import com.lims.service.report.SignedTransitionService;
import com.lims.service.report.WordToPdfConverter;
import com.lims.service.security.DataPermissionScope;
import com.lims.service.security.InMemoryScopedQueryService;
import com.lims.service.security.ScopedQueryService;
import com.lims.service.security.ScopedRowSource;
import com.lims.service.storage.FileStorageService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.Serializable;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Behavior of the Report command and scoped-query interfaces. These tests
 * replace source-text checks of create/submit/approve/reject/revisions rules.
 * Successful approval is already covered by
 * {@link ReportServiceApprovalSignedTransitionTest}; successful rejection and
 * its rejectedBy/rejectedAt evidence by
 * {@link ReportServiceRejectStatusGuardTest}; single-query capability,
 * four-eyes reasons and Publication capability by {@link ReportCapabilityTest}.
 */
class ReportServiceGuardBehaviorTest {

    private static final DataPermissionScope AUTHOR =
            new DataPermissionScope("author-1", Set.of("ENGINEER"));

    @BeforeAll
    static void initLambdaMetadata() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("ReportServiceGuardBehaviorTest");
        TableInfoHelper.initTableInfo(assistant, Report.class);
    }

    private ReportMapper reportMapper;
    private RequestMapper requestMapper;
    private ReportTemplateService templates;
    private FileStorageService storage;
    private WordToPdfConverter pdfConverter;
    private PublicationService publication;
    private SignedTransitionService signedTransitions;
    private ScopedQueryService scopedQueries;
    private ReportService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        reportMapper = mock(ReportMapper.class);
        requestMapper = mock(RequestMapper.class);
        templates = mock(ReportTemplateService.class);
        storage = mock(FileStorageService.class);
        pdfConverter = mock(WordToPdfConverter.class);
        publication = mock(PublicationService.class);
        signedTransitions = mock(SignedTransitionService.class);
        scopedQueries = mock(ScopedQueryService.class);
        service = new ReportService(reportMapper, mock(AnalysisTaskMapper.class), requestMapper,
                templates, pdfConverter, storage, publication, scopedQueries, signedTransitions);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authorCannotApproveOwnReportEvenWithManagerRole() {
        stubReport(report("rpt-1", "author-1", ReportStatus.IN_REVIEW));
        grantRole("MANAGER");

        assertThatThrownBy(() -> service.approveReport("rpt-1", "author-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED.getCode());

        verifyNoInteractions(signedTransitions);
        verify(reportMapper, never()).updateById(any());
    }

    @Test
    void authorCannotRejectOwnReportEvenWithManagerRole() {
        stubReport(report("rpt-1", "author-1", ReportStatus.IN_REVIEW));
        grantRole("MANAGER");

        assertThatThrownBy(() -> service.rejectReport("rpt-1", "author-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED.getCode());

        verify(reportMapper, never()).updateById(any());
    }

    @Test
    void nonAuthorCannotSubmitReport() {
        stubReport(report("rpt-1", "author-1", ReportStatus.DRAFT));

        assertThatThrownBy(() -> service.submitReport("rpt-1", "another-engineer"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED.getCode());

        verify(reportMapper, never()).updateById(any());
    }

    @Test
    void authorSubmitsDraftReportForReview() {
        Report report = report("rpt-1", "author-1", ReportStatus.DRAFT);
        stubReport(report);

        service.submitReport("rpt-1", "author-1");

        assertThat(report.getStatus()).isEqualTo(ReportStatus.IN_REVIEW.getValue());
        assertThat(report.getSubmittedAt()).isNotNull();
        verify(reportMapper).updateById(report);
    }

    @Test
    void createReportRefusesMissingParentRequest() {
        assertThatThrownBy(() -> service.createReport("req-missing", "author-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.DATA_NOT_FOUND.getCode());

        verify(reportMapper, never()).insert(any());
    }

    @Test
    void createReportRefusesParentBeforeReporting() {
        Request parent = parentRequest(RequestStatus.SUBMITTED);
        when(requestMapper.selectById("req-1")).thenReturn(parent);

        assertThatThrownBy(() -> service.createReport("req-1", "author-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());

        verify(reportMapper, never()).insert(any());
    }

    @Test
    void createReportCreatesDraftReportForReportableRequest() {
        Request parent = parentRequest(RequestStatus.REPORTING);
        when(requestMapper.selectById("req-1")).thenReturn(parent);
        when(reportMapper.nextReportNumber()).thenReturn(12L);
        when(templates.generate(anyString(), anyString(), anyString(), any()))
                .thenReturn(Path.of("report.docx"));
        when(storage.upload(any(), anyString())).thenReturn("https://files.example.test/report.docx");
        when(pdfConverter.convert(any())).thenReturn(null);

        Report created = service.createReport("req-1", "author-1");

        assertThat(created.getId()).isEqualTo("rpt-012");
        assertThat(created.getRequestId()).isEqualTo("req-1");
        assertThat(created.getAuthorId()).isEqualTo("author-1");
        assertThat(created.getStatus()).isEqualTo(ReportStatus.DRAFT.getValue());
        verify(reportMapper).insert(created);
    }

    @Test
    void getRevisionsReturnsTheParentRequestsFullVersionHistory() {
        Report v2 = report("rpt-v2", "author-1", ReportStatus.APPROVED);
        v2.setRequestId("req-1");
        v2.setVersionNumber("V2.0");
        Report v1 = report("rpt-v1", "author-1", ReportStatus.APPROVED);
        v1.setRequestId("req-1");
        v1.setVersionNumber("V1.0");
        Report otherRequest = report("rpt-other", "author-1", ReportStatus.DRAFT);
        otherRequest.setRequestId("req-2");
        otherRequest.setVersionNumber("V3.0");
        service = serviceWithScopedQueries(reportsByRequestId(List.of(v2, v1, otherRequest)));

        List<Report> revisions = service.getRevisions(AUTHOR, "rpt-v2");

        assertThat(revisions).extracting(Report::getId).containsExactly("rpt-v2", "rpt-v1");
    }

    @Test
    void getRevisionsReturnsNothingWhenReportIsOutsideTheScope() {
        Report hidden = report("rpt-hidden", "someone-else", ReportStatus.DRAFT);
        service = serviceWithScopedQueries(reportsByRequestId(List.of(hidden)));

        assertThat(service.getRevisions(AUTHOR, "rpt-hidden")).isEmpty();
    }

    private ReportService serviceWithScopedQueries(ScopedRowSource rows) {
        return new ReportService(reportMapper, mock(AnalysisTaskMapper.class), requestMapper,
                templates, pdfConverter, storage, publication,
                new InMemoryScopedQueryService(rows), signedTransitions);
    }

    /** Persistence boundary stand-in: applies the query's request-id value like the mapper would. */
    private ScopedRowSource reportsByRequestId(List<Report> rows) {
        return new ScopedRowSource() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> List<T> selectList(Class<T> entity, LambdaQueryWrapper<T> wrapper) {
                wrapper.getSqlSegment(); // materializes the request-id parameter in the wrapper
                Object requestId = wrapper.getParamNameValuePairs().values().stream().findFirst().orElse(null);
                return (List<T>) rows.stream()
                        .filter(row -> row.getRequestId().equals(requestId))
                        .sorted(Comparator.comparing(Report::getVersionNumber).reversed())
                        .toList();
            }

            @Override
            public <T> Page<T> selectPage(Class<T> entity, LambdaQueryWrapper<T> wrapper, Page<?> page) {
                throw new UnsupportedOperationException();
            }

            @Override
            @SuppressWarnings("unchecked")
            public <T> T selectById(Class<T> entity, Serializable id) {
                return (T) rows.stream().filter(row -> id.equals(row.getId())).findFirst().orElse(null);
            }
        };
    }

    private Request parentRequest(RequestStatus status) {
        Request parent = new Request();
        parent.setId("req-1");
        parent.setStatus(status.getValue());
        return parent;
    }

    private Report report(String id, String authorId, ReportStatus status) {
        Report report = new Report();
        report.setId(id);
        report.setRequestId("req-1");
        report.setAuthorId(authorId);
        report.setStatus(status.getValue());
        return report;
    }

    private void stubReport(Report report) {
        when(reportMapper.selectById(report.getId())).thenReturn(report);
    }

    private void grantRole(String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("manager-1", "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
