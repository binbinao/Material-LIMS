package com.lims.service;

import com.lims.dao.mapper.AuditLogMapper;
import com.lims.dao.mapper.ReportMapper;
import com.lims.model.entity.AuditLog;
import com.lims.model.entity.Report;
import com.lims.model.enums.ReportStatus;
import com.lims.service.audit.AuditEvidenceWriter;
import com.lims.service.publication.PublicationService;
import com.lims.service.report.ReportSignedTransitionService;
import com.lims.service.report.ReportTemplateService;
import com.lims.service.report.SignedTransitionService;
import com.lims.service.report.WordToPdfConverter;
import com.lims.service.security.ScopedQueryService;
import com.lims.service.storage.FileStorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The public ReportService approval path must produce the same signed
 * evidence as the signed-transition seam. This asserts persisted outputs
 * rather than that ReportService called a particular collaborator.
 */
class ReportServiceApprovalSignedTransitionTest {

    private ReportMapper reportMapper;
    private AuditLogMapper auditLogMapper;
    private ReportService service;

    @BeforeEach
    void setUp() {
        reportMapper = mock(ReportMapper.class);
        auditLogMapper = mock(AuditLogMapper.class);
        SignedTransitionService signedTransitions = new ReportSignedTransitionService(
                reportMapper, new AuditEvidenceWriter(auditLogMapper));
        service = new ReportService(reportMapper, null, null, mock(ReportTemplateService.class),
                mock(WordToPdfConverter.class), mock(FileStorageService.class),
                mock(PublicationService.class), mock(ScopedQueryService.class), signedTransitions);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("manager-1", "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_MANAGER"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void approveReportWritesSignedStateAndOneAuditEvidenceEntry() {
        Report report = new Report();
        report.setId("rpt-1");
        report.setRequestId("req-1");
        report.setAuthorId("engineer-1");
        report.setStatus(ReportStatus.IN_REVIEW.getValue());
        when(reportMapper.selectById("rpt-1")).thenReturn(report);

        service.approveReport("rpt-1", "manager-1");

        ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
        ArgumentCaptor<AuditLog> evidence = ArgumentCaptor.forClass(AuditLog.class);
        verify(reportMapper).updateById(saved.capture());
        verify(auditLogMapper).insert(evidence.capture());

        assertThat(saved.getValue().getStatus()).isEqualTo(ReportStatus.APPROVED.getValue());
        assertThat(saved.getValue().getSignatureUserId()).isEqualTo("manager-1");
        assertThat(saved.getValue().getSignedAt()).isNotNull();
        assertThat(evidence.getValue().getSignatureUserId()).isEqualTo("manager-1");
        assertThat(evidence.getValue().getSignatureMeaning()).isNotBlank();
        assertThat(evidence.getValue().getSignedAt())
                .isEqualTo(saved.getValue().getSignedAt());
        assertThat(evidence.getValue().getEntryHash()).matches("[0-9a-f]{64}");
    }
}
