package com.lims.service;

import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.dao.mapper.ReportMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.model.entity.Report;
import com.lims.model.enums.ReportStatus;
import com.lims.service.publication.PublicationCapability;
import com.lims.service.publication.PublicationService;
import com.lims.service.report.ReportTemplateService;
import com.lims.service.report.WordToPdfConverter;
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
import static org.mockito.Mockito.mock;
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
    private PublicationService publicationService;
    private ReportService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        reportMapper = mock(ReportMapper.class);
        publicationService = mock(PublicationService.class);
        service = new ReportService(reportMapper, mock(AnalysisTaskMapper.class),
                mock(RequestMapper.class), mock(ReportTemplateService.class),
                mock(WordToPdfConverter.class), mock(FileStorageService.class),
                publicationService, null, mock(com.lims.service.report.SignedTransitionService.class));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void capabilitiesUseOneReportQueryAndThePublicationCapability() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.IN_REVIEW);
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
        PublicationCapability edit = PublicationCapability.enabled(EDIT_URL);
        when(publicationService.capability(report)).thenReturn(edit);
        grantRole("manager-1", "MANAGER");

        ReportCapability capability = service.getCapabilities("rpt-1", "manager-1");

        assertThat(capability.editCapability()).isEqualTo(edit);
        verify(reportMapper, times(1)).selectById("rpt-1");
        verify(publicationService, times(1)).capability(report);
    }

    @Test
    void managerMayReviewAnotherAuthorsReportInReview() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.IN_REVIEW);
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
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
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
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
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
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
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());
        grantRole("engineer-2", "ENGINEER");

        ReportCapability capability = service.getCapabilities("rpt-1", "engineer-2");

        assertThat(capability.allowedActions()).doesNotContain(Action.SUBMIT);
        assertThat(capability.reasons().get(Action.SUBMIT)).isEqualTo(Reason.NOT_AUTHOR);
    }

    @Test
    void authorMaySubmitDraftReport() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.DRAFT);
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());
        grantRole("engineer-1", "ENGINEER");

        ReportCapability capability = service.getCapabilities("rpt-1", "engineer-1");

        assertThat(capability.allowedActions()).contains(Action.SUBMIT);
        assertThat(capability.reasons()).doesNotContainKey(Action.SUBMIT);
    }

    @Test
    void authorMayReviseApprovedReport() {
        Report report = report("rpt-1", "engineer-1", ReportStatus.APPROVED);
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
        when(publicationService.capability(report)).thenReturn(PublicationCapability.disabled());
        grantRole("engineer-1", "ENGINEER");

        ReportCapability capability = service.getCapabilities("rpt-1", "engineer-1");

        assertThat(capability.allowedActions()).contains(Action.REVISE);
        assertThat(capability.reasons()).doesNotContainKey(Action.REVISE);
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
