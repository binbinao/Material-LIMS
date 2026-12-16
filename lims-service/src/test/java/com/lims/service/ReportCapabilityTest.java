package com.lims.service;

import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.dao.mapper.ReportMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.model.entity.Report;
import com.lims.model.enums.ReportStatus;
import com.lims.service.publication.PublicationCapability;
import com.lims.service.publication.PublicationService;
import com.lims.service.report.ReportTemplateService;
import com.lims.service.report.WordToPdfConverter;
import com.lims.service.security.DataPermissionScope;
import com.lims.service.security.ScopedQueryService;
import com.lims.service.storage.FileStorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static com.lims.service.ReportCapability.Action;
import static com.lims.service.ReportCapability.Reason;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Behavioral tests for the Report capability seam: one Report query returns
 * allowed actions, reasons and the Publication edit capability. No source-text
 * assertions and no second edit-URL fetch.
 */
class ReportCapabilityTest {

    private static final String EDIT_URL = "https://editor.example.test/report-1";

    private ReportMapper reportMapper;
    private ScopedQueryService scopedQueries;
    private PublicationService publicationService;
    private ReportService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        reportMapper = mock(ReportMapper.class);
        scopedQueries = mock(ScopedQueryService.class);
        publicationService = mock(PublicationService.class);
        service = new ReportService(reportMapper, mock(AnalysisTaskMapper.class),
                mock(RequestMapper.class), mock(ReportTemplateService.class),
                mock(WordToPdfConverter.class), mock(FileStorageService.class),
                publicationService, scopedQueries,
                mock(com.lims.service.report.SignedTransitionService.class));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void capabilitiesUseOneReportQueryAndThePublicationCapability() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.IN_REVIEW);
        when(scopedQueries.selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1")))
                .thenReturn(report);
        PublicationCapability edit = PublicationCapability.enabled(EDIT_URL);
        when(publicationService.capability(report)).thenReturn(edit);
        grantRole("manager-1", "MANAGER");

        ReportCapability capability = service.getCapabilities("rpt-1", "manager-1");

        assertThat(capability.editCapability()).isEqualTo(edit);
        verify(scopedQueries, times(1))
                .selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1"));
        verify(publicationService, times(1)).capability(report);
    }

    @Test
    void managerMayReviewAnotherAuthorsReportInReview() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.IN_REVIEW);
        when(scopedQueries.selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1")))
                .thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());
        grantRole("manager-1", "MANAGER");

        ReportCapability capability = service.getCapabilities("rpt-1", "manager-1");

        assertThat(capability.allowedActions()).containsExactlyInAnyOrder(Action.APPROVE, Action.REJECT);
        assertThat(capability.reasons()).doesNotContainKeys(Action.APPROVE, Action.REJECT);
        assertThat(capability.reasons().get(Action.SUBMIT)).isEqualTo(Reason.STATUS_NOT_SUBMITTABLE);
        assertThat(capability.reasons().get(Action.REVISE)).isEqualTo(Reason.STATUS_NOT_APPROVED);
    }

    @Test
    void authorCannotReviewOwnReportBecauseOfFourEyes() {
        Report report = report("rpt-1", "manager-1", ReportStatus.IN_REVIEW);
        when(scopedQueries.selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1")))
                .thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());
        grantRole("manager-1", "MANAGER");

        ReportCapability capability = service.getCapabilities("rpt-1", "manager-1");

        assertThat(capability.allowedActions()).doesNotContain(Action.APPROVE, Action.REJECT);
        assertThat(capability.reasons().get(Action.APPROVE)).isEqualTo(Reason.FOUR_EYES);
        assertThat(capability.reasons().get(Action.REJECT)).isEqualTo(Reason.FOUR_EYES);
    }

    @Test
    void nonReviewerCannotSeeReviewActions() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.IN_REVIEW);
        when(scopedQueries.selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1")))
                .thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());
        grantRole("engineer-2", "ENGINEER");

        ReportCapability capability = service.getCapabilities("rpt-1", "engineer-2");

        assertThat(capability.allowedActions()).doesNotContain(Action.APPROVE, Action.REJECT);
        assertThat(capability.reasons().get(Action.APPROVE)).isEqualTo(Reason.ROLE_REQUIRED);
        assertThat(capability.reasons().get(Action.REJECT)).isEqualTo(Reason.ROLE_REQUIRED);
    }

    @Test
    void nonAuthorCannotSeeSubmitAction() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.REVISING);
        when(scopedQueries.selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1")))
                .thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());
        grantRole("engineer-2", "ENGINEER");

        ReportCapability capability = service.getCapabilities("rpt-1", "engineer-2");

        assertThat(capability.allowedActions()).doesNotContain(Action.SUBMIT);
        assertThat(capability.reasons().get(Action.SUBMIT)).isEqualTo(Reason.NOT_AUTHOR);
    }

    @Test
    void authorMaySubmitDraftReport() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.DRAFT);
        when(scopedQueries.selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1")))
                .thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());
        grantRole("engineer-1", "ENGINEER");

        ReportCapability capability = service.getCapabilities("rpt-1", "engineer-1");

        assertThat(capability.allowedActions()).contains(Action.SUBMIT);
        assertThat(capability.reasons()).doesNotContainKey(Action.SUBMIT);
    }

    @Test
    void authorMayReviseApprovedReport() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.APPROVED);
        when(scopedQueries.selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1")))
                .thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());
        grantRole("engineer-1", "ENGINEER");

        ReportCapability capability = service.getCapabilities("rpt-1", "engineer-1");

        assertThat(capability.allowedActions()).contains(Action.REVISE);
        assertThat(capability.reasons()).doesNotContainKey(Action.REVISE);
    }

    @Test
    void crossUserCannotReadCapabilitiesOfAnotherUsersReport() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.IN_REVIEW);
        when(scopedQueries.selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1")))
                .thenAnswer(invocation -> {
                    DataPermissionScope scope = invocation.getArgument(0);
                    return scope.privileged() || scope.userId().equals("engineer-1") ? report : null;
                });
        grantRole("engineer-2", "ENGINEER");

        assertThatThrownBy(() -> service.getCapabilities("rpt-1", "engineer-2"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.DATA_NOT_FOUND.getCode());
        verify(publicationService, never()).capability(any(Report.class));
    }

    @Test
    void authorAndManagerCanReadCapabilities() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.IN_REVIEW);
        when(scopedQueries.selectById(any(DataPermissionScope.class), eq(Report.class), eq("rpt-1")))
                .thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());

        grantRole("engineer-1", "ENGINEER");
        ReportCapability authorCapability = service.getCapabilities("rpt-1", "engineer-1");
        assertThat(authorCapability).isNotNull();
        assertThat(authorCapability.reasons().get(Action.SUBMIT)).isEqualTo(Reason.STATUS_NOT_SUBMITTABLE);

        grantRole("manager-1", "MANAGER");
        ReportCapability managerCapability = service.getCapabilities("rpt-1", "manager-1");
        assertThat(managerCapability).isNotNull();
        assertThat(managerCapability.allowedActions()).contains(Action.APPROVE, Action.REJECT);
    }

    private Report report(String id, String authorId, ReportStatus status) {
        Report report = new Report();
        report.setId(id);
        report.setRequestId("req-1");
        report.setAuthorId(authorId);
        report.setStatus(status.getValue());
        return report;
    }

    private void grantRole(String userId, String... roles) {
        List<SimpleGrantedAuthority> authorities = java.util.Arrays.stream(roles)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, "n/a", authorities));
    }
}
