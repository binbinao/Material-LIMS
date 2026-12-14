package com.lims.service.report;

import com.lims.dao.mapper.ReportMapper;
import com.lims.model.entity.AuditLog;
import com.lims.model.entity.Report;
import com.lims.model.enums.ReportStatus;
import com.lims.service.audit.AuditEvidenceWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Report-owned implementation of the signed-transition seam. The state
 * update and the Audit trail write share the caller's transaction; an
 * evidence write failure therefore rolls the approval back.
 */
@Service
@RequiredArgsConstructor
public class ReportSignedTransitionService implements SignedTransitionService {

    private final ReportMapper reportMapper;
    private final AuditEvidenceWriter auditEvidenceWriter;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Report report, String approverId, String meaning) {
        String previousState = "status=" + nz(report.getStatus());
        LocalDateTime signedAt = LocalDateTime.now();

        report.setStatus(ReportStatus.APPROVED.getValue());
        report.setApprovedBy(approverId);
        report.setApprovedAt(signedAt);
        report.setSignatureUserId(approverId);
        report.setSignatureMeaning(meaning);
        report.setSignedAt(signedAt);
        reportMapper.updateById(report);

        AuditLog evidence = new AuditLog();
        evidence.setModule("REPORT");
        evidence.setAction("APPROVE");
        evidence.setEntityId(report.getId());
        evidence.setUserId(approverId);
        evidence.setDetail("{\"reportId\":\"" + nz(report.getId()) + "\",\"requestId\":\""
                + nz(report.getRequestId()) + "\"}");
        evidence.setCreatedAt(signedAt);
        evidence.setBeforeValue(previousState);
        evidence.setAfterValue("status=" + ReportStatus.APPROVED.getValue()
                + ";signatureUserId=" + nz(approverId)
                + ";signatureMeaning=" + nz(meaning)
                + ";signedAt=" + signedAt);
        evidence.setSignatureUserId(approverId);
        evidence.setSignatureMeaning(meaning);
        evidence.setSignedAt(signedAt);
        auditEvidenceWriter.write(evidence);
    }

    private static String nz(String value) {
        return value != null ? value : "";
    }
}
