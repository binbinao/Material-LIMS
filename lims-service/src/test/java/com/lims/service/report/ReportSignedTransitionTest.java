package com.lims.service.report;

import com.lims.dao.mapper.AuditLogMapper;
import com.lims.dao.mapper.ReportMapper;
import com.lims.service.audit.AuditEvidenceWriter;
import com.lims.model.entity.AuditLog;
import com.lims.model.entity.Report;
import com.lims.model.enums.ReportStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * The approval seam writes the Report state, its E-signature and the
 * matching Audit trail evidence in one signed transition. Assertions are
 * made on the persisted outputs, not on collaborators being called.
 */
class ReportSignedTransitionTest {

    private static final String APPROVER = "manager-1";
    private static final String MEANING = "I approve this report as accurate and complete";

    private ReportMapper reportMapper;
    private AuditLogMapper auditLogMapper;
    private SignedTransitionService transition;

    @BeforeEach
    void setUp() {
        reportMapper = mock(ReportMapper.class);
        auditLogMapper = mock(AuditLogMapper.class);
        transition = new ReportSignedTransitionService(
                reportMapper, new AuditEvidenceWriter(auditLogMapper));
    }

    @Test
    void approveWritesSignedStateAndAuditEvidenceTogether() {
        Report report = reviewableReport();

        transition.approve(report, APPROVER, MEANING);

        ArgumentCaptor<Report> savedReport = ArgumentCaptor.forClass(Report.class);
        ArgumentCaptor<AuditLog> auditEvidence = ArgumentCaptor.forClass(AuditLog.class);
        InOrder writes = inOrder(reportMapper, auditLogMapper);
        writes.verify(reportMapper).updateById(savedReport.capture());
        writes.verify(auditLogMapper).insert(auditEvidence.capture());

        Report signed = savedReport.getValue();
        assertThat(signed.getStatus()).isEqualTo(ReportStatus.APPROVED.getValue());
        assertThat(signed.getApprovedBy()).isEqualTo(APPROVER);
        assertThat(signed.getApprovedAt()).isNotNull();
        assertThat(signed.getSignatureUserId()).isEqualTo(APPROVER);
        assertThat(signed.getSignatureMeaning()).isEqualTo(MEANING);
        assertThat(signed.getSignedAt()).isNotNull();

        AuditLog evidence = auditEvidence.getValue();
        assertThat(evidence.getModule()).isEqualTo("REPORT");
        assertThat(evidence.getAction()).isEqualTo("APPROVE");
        assertThat(evidence.getEntityId()).isEqualTo("rpt-1");
        assertThat(evidence.getUserId()).isEqualTo(APPROVER);
        assertThat(evidence.getSignatureUserId()).isEqualTo(APPROVER);
        assertThat(evidence.getSignatureMeaning()).isEqualTo(MEANING);
        assertThat(evidence.getSignedAt()).isEqualTo(signed.getSignedAt());
        assertThat(evidence.getBeforeValue()).contains(ReportStatus.IN_REVIEW.getValue());
        assertThat(evidence.getAfterValue()).contains(ReportStatus.APPROVED.getValue(), MEANING);
        assertThat(evidence.getEntryHash()).matches("[0-9a-f]{64}");
        assertThat(evidence.getCreatedAt()).isNotNull();
    }

    @Test
    void approveDoesNotHideAuditWriteFailure() {
        Report report = reviewableReport();
        doThrow(new IllegalStateException("audit log unavailable"))
                .when(auditLogMapper).insert(any(AuditLog.class));

        assertThatThrownBy(() -> transition.approve(report, APPROVER, MEANING))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("audit log unavailable");
    }

    private Report reviewableReport() {
        Report report = new Report();
        report.setId("rpt-1");
        report.setRequestId("req-1");
        report.setAuthorId("engineer-1");
        report.setStatus(ReportStatus.IN_REVIEW.getValue());
        report.setSubmittedAt(LocalDateTime.of(2026, 12, 14, 10, 0));
        return report;
    }
}
