package com.lims.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.common.security.SecurityUtils;
import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.dao.mapper.ReportMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.model.entity.Report;
import com.lims.model.entity.Request;
import com.lims.model.enums.ReportStatus;
import com.lims.model.enums.RequestStatus;
import com.lims.service.publication.PublicationCapability;
import com.lims.service.publication.PublicationService;
import com.lims.service.report.ReportTemplateService;
import com.lims.service.report.SampleReportBuilder;
import com.lims.service.report.SignedTransitionService;
import com.lims.service.report.WordToPdfConverter;
import com.lims.service.security.DataPermissionScope;
import com.lims.service.security.ScopedQueryService;
import com.lims.service.storage.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final String APPROVAL_MEANING =
            "I approve this report as accurate and complete";

    private final ReportMapper reportMapper;
    @SuppressWarnings("unused")
    private final AnalysisTaskMapper analysisTaskMapper;
    private final RequestMapper requestMapper;
    private final ReportTemplateService reportTemplateService;
    private final WordToPdfConverter wordToPdfConverter;
    private final FileStorageService fileStorageService;
    private final PublicationService publicationService;
    private final ScopedQueryService scopedQueries;
    private final SignedTransitionService signedTransitions;

    @org.springframework.beans.factory.annotation.Value("${lims.demo.enabled:false}")
    private boolean demoEnabled;

    public Page<Report> list(int page, int size, String status, String requestId) {
        return list(DataPermissionScope.current(), page, size, status, requestId);
    }

    public Page<Report> list(DataPermissionScope scope, int page, int size,
                             String status, String requestId) {
        LambdaQueryWrapper<Report> wrapper = new LambdaQueryWrapper<>();
        if (status != null) wrapper.eq(Report::getStatus, status);
        if (requestId != null) wrapper.eq(Report::getRequestId, requestId);
        wrapper.orderByDesc(Report::getCreatedAt);
        long current = page <= 0 ? 1 : page;
        return scopedQueries.selectPage(scope, Report.class, wrapper, new Page<>(current, size));
    }

    public Report getById(String id) {
        return getById(DataPermissionScope.current(), id);
    }

    public Report getById(DataPermissionScope scope, String id) {
        return scopedQueries.selectById(scope, Report.class, id);
    }

    public List<Report> getRevisions(String reportId) {
        return getRevisions(DataPermissionScope.current(), reportId);
    }

    public List<Report> getRevisions(DataPermissionScope scope, String reportId) {
        // Issue #60 (P1): the caller passes a report id, but the
        // conceptual query is "all reports that have ever been generated
        // for this request" — i.e. all rows whose request_id matches the
        // parent report's request_id. The original implementation
        // filtered by report.id (== only the current row), hiding the
        // revision history.
        Report current = getById(scope, reportId);
        if (current == null) return List.of();
        return scopedQueries.selectList(scope, Report.class,
                new LambdaQueryWrapper<Report>()
                        .eq(Report::getRequestId, current.getRequestId())
                        .orderByDesc(Report::getVersionNumber));
    }

    /**
     * Create a new report for a request: render docx template → upload → store URL.
     */
    @Transactional(rollbackFor = Exception.class)
    public Report createReport(String requestId, String authorId) {
        // Issue #58 (P5): a report is only meaningful once the request has
        // results worth reporting. Reject when the parent request is still
        // DRAFT/SUBMITTED/ASSIGNED/SAMPLING.
        Request parent = requestMapper.selectById(requestId);
        if (parent == null) {
            throw new BusinessException(ErrorCode.DATA_NOT_FOUND, "Request not found: " + requestId);
        }
        String parentStatus = parent.getStatus();
        if (!RequestStatus.REPORTING.getValue().equals(parentStatus)
                && !RequestStatus.APPROVING.getValue().equals(parentStatus)
                && !RequestStatus.COMPLETED.getValue().equals(parentStatus)) {
            throw new BusinessException(ErrorCode.REQUEST_STATUS_INVALID,
                    "Request not in a reportable state (must be REPORTING, APPROVING, or COMPLETED)");
        }

        Report report = new Report();
        report.setRequestId(requestId);
        report.setAuthorId(authorId);
        report.setVersionNumber("V1.0");
        report.setStatus(ReportStatus.DRAFT.getValue());
        // Stamp a sequential "rpt-NNN" id atomically through PostgreSQL.
        report.setId("rpt-" + String.format("%03d", reportMapper.nextReportNumber()));
        reportMapper.insert(report);

        try {
            String reportNo = "RPT-" + report.getId();
            Path docx = reportTemplateService.generate(requestId, reportNo, report.getVersionNumber(), null);
            String docxUrl = fileStorageService.upload(docx, "reports/" + requestId);
            report.setFileUrl(docxUrl);

            // Publication decides adapter, path and best-effort failure handling.
            publicationService.publishIfEnabled(report, parent, docx);

            Path pdf = wordToPdfConverter.convert(docx);
            if (pdf != null) {
                String pdfUrl = fileStorageService.upload(pdf, "reports/" + requestId);
                report.setPdfUrl(pdfUrl);
            }
            reportMapper.updateById(report);
        } catch (Exception e) {
            log.warn("Report file generation failed (record kept): {}", e.getMessage());
        }

        log.info("Created report: requestId={}, reportId={}", requestId, report.getId());
        return report;
    }

    /**
     * Submit report for approval
     */
    @Transactional(rollbackFor = Exception.class)
    public void submitReport(String reportId, String authorId) {
        Report report = reportMapper.selectById(reportId);
        validateReportOwnership(report, reportId, authorId);

        if (!ReportStatus.DRAFT.getValue().equals(report.getStatus())
                && !ReportStatus.REVISING.getValue().equals(report.getStatus())) {
            throw new BusinessException(ErrorCode.REPORT_NOT_EDITABLE);
        }

        report.setStatus(ReportStatus.IN_REVIEW.getValue());
        report.setSubmittedAt(LocalDateTime.now());
        reportMapper.updateById(report);

        log.info("Submitted report for approval: reportId={}", reportId);
    }

    /**
     * Approve report
     */
    @Transactional(rollbackFor = Exception.class)
    public void approveReport(String reportId, String managerId) {
        Report report = reportMapper.selectById(reportId);
        if (report == null) throw new BusinessException(ErrorCode.DATA_NOT_FOUND);
        if (!ReportStatus.IN_REVIEW.getValue().equals(report.getStatus())) {
            throw new BusinessException(ErrorCode.REPORT_NOT_EDITABLE);
        }
        // Issue #52 (P4): four-eyes principle. The author may not approve
        // their own report — even if they also hold a MANAGER/ADMIN role.
        // Without this guard, the dev user (and any manager who authors a
        // report) could self-approve, bypassing the review step entirely.
        if (report.getAuthorId() != null && report.getAuthorId().equals(managerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED,
                    "Approver must not be the report author");
        }
        // Defense-in-depth: even if a future controller forgets
        // @PreAuthorize("hasAnyRole('MANAGER','ADMIN')"), the service
        // still refuses non-manager/non-admin callers. The caller is
        // the current authenticated user; roles are read from the
        // SecurityContext via SecurityUtils.
        requireRoleAny(managerId, "MANAGER", "ADMIN");

        // State, E-signature and Audit trail evidence are persisted by one
        // Report-module transition so a reviewer cannot see a signed Report
        // whose evidence was written separately (or not at all).
        signedTransitions.approve(report, managerId, APPROVAL_MEANING);

        log.info("Approved report with e-signature: reportId={}, approvedBy={}", reportId, managerId);
    }

    /**
     * Reject report (return to engineer for revision)
     */
    @Transactional(rollbackFor = Exception.class)
    public void rejectReport(String reportId, String managerId) {
        Report report = reportMapper.selectById(reportId);
        if (report == null) throw new BusinessException(ErrorCode.DATA_NOT_FOUND);
        // Defense-in-depth: same role guard as approve. The dev profile
        // regression (engineer could reject IN_REVIEW reports because
        // @EnableMethodSecurity was scoped to prod-only) is what
        // surfaced this gap — push the check down to the service so
        // no future controller wiring can quietly bypass it.
        requireRoleAny(managerId, "MANAGER", "ADMIN");
        // Issue (review H5): mirror the four-eyes check from approveReport.
        // Without this, a MANAGER who also authors a report could self-
        // reject, send the report back to REVISING, edit, and re-submit
        // without a second pair of eyes ever reviewing the content. The
        // impact is lower than approve (a self-reject demotes the report,
        // not advances it), but the asymmetry is a foot-gun and was the
        // only difference between approve and reject in this file.
        if (report.getAuthorId() != null && report.getAuthorId().equals(managerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED,
                    "Rejector must not be the report author");
        }
        checkReviewable(report);

        report.setStatus(ReportStatus.REVISING.getValue());
        report.setRejectedBy(managerId);
        report.setRejectedAt(LocalDateTime.now());
        reportMapper.updateById(report);

        log.info("Rejected report, returned for revision: reportId={}, rejectedBy={}",
                reportId, managerId);
    }

    /**
     * Revise report — create new version (Major+1, Minor reset to 0)
     */
    @Transactional(rollbackFor = Exception.class)
    public Report reviseReport(String reportId, String revisionNote, String userId) {
        Report report = reportMapper.selectById(reportId);
        if (report == null) throw new BusinessException(ErrorCode.DATA_NOT_FOUND);
        if (!ReportStatus.APPROVED.getValue().equals(report.getStatus())) {
            throw new BusinessException(ErrorCode.REQUEST_STATUS_INVALID, "Only approved reports can be revised");
        }
        if (revisionNote == null || revisionNote.isBlank()) {
            throw new BusinessException(ErrorCode.REVISION_NOTE_REQUIRED);
        }

        String newVersion = incrementVersion(report.getVersionNumber());
        report.setVersionNumber(newVersion);
        report.setRevisionNote(revisionNote);
        report.setStatus(ReportStatus.REVISING.getValue());
        report.setApprovedBy(null);
        report.setApprovedAt(null);
        reportMapper.updateById(report);

        // Regenerate docx with revision note
        try {
            String reportNo = "RPT-" + report.getId();
            Path docx = reportTemplateService.generate(report.getRequestId(), reportNo, newVersion, revisionNote);
            String docxUrl = fileStorageService.upload(docx, "reports/" + report.getRequestId());
            report.setFileUrl(docxUrl);

            Request parentForPath = requestMapper.selectById(report.getRequestId());
            publicationService.publishIfEnabled(report, parentForPath, docx);

            Path pdf = wordToPdfConverter.convert(docx);
            if (pdf != null) {
                report.setPdfUrl(fileStorageService.upload(pdf, "reports/" + report.getRequestId()));
            }
            reportMapper.updateById(report);
        } catch (Exception e) {
            log.warn("Revise re-generation failed: {}", e.getMessage());
        }

        log.info("Revised report: reportId={}, newVersion={}", reportId, newVersion);
        return report;
    }

    /**
     * Return the Report's capabilities from one query: allowed actions,
     * the reasons for unavailable actions and the Publication edit entry.
     */
    public ReportCapability getCapabilities(String reportId, String userId) {
        Report report = getById(DataPermissionScope.current(), reportId);
        if (report == null) throw new BusinessException(ErrorCode.DATA_NOT_FOUND);
        PublicationCapability editCapability = publicationService.capability(report);

        Set<ReportCapability.Action> allowed = new LinkedHashSet<>();
        Map<ReportCapability.Action, ReportCapability.Reason> reasons = new LinkedHashMap<>();
        boolean reviewer = SecurityUtils.hasRole("MANAGER") || SecurityUtils.hasRole("ADMIN");
        boolean editor = reviewer || SecurityUtils.hasRole("ENGINEER");
        boolean reviewable = isReviewable(report);
        boolean submittable = ReportStatus.DRAFT.getValue().equals(report.getStatus())
                || ReportStatus.REVISING.getValue().equals(report.getStatus());
        boolean author = report.getAuthorId() != null && report.getAuthorId().equals(userId);
        ReportCapability.Reason submitReason = !editor ? ReportCapability.Reason.ROLE_REQUIRED
                : !submittable ? ReportCapability.Reason.STATUS_NOT_SUBMITTABLE
                : !author ? ReportCapability.Reason.NOT_AUTHOR
                : null;
        if (submitReason == null) allowed.add(ReportCapability.Action.SUBMIT);
        else reasons.put(ReportCapability.Action.SUBMIT, submitReason);
        boolean approved = ReportStatus.APPROVED.getValue().equals(report.getStatus());
        ReportCapability.Reason reviseReason = !editor ? ReportCapability.Reason.ROLE_REQUIRED
                : !approved ? ReportCapability.Reason.STATUS_NOT_APPROVED
                : null;
        if (reviseReason == null) allowed.add(ReportCapability.Action.REVISE);
        else reasons.put(ReportCapability.Action.REVISE, reviseReason);
        for (ReportCapability.Action action
                : List.of(ReportCapability.Action.APPROVE, ReportCapability.Action.REJECT)) {
            ReportCapability.Reason reason = !reviewer ? ReportCapability.Reason.ROLE_REQUIRED
                    : !reviewable ? ReportCapability.Reason.STATUS_NOT_REVIEWABLE
                    : author ? ReportCapability.Reason.FOUR_EYES
                    : null;
            if (reason == null) allowed.add(action);
            else reasons.put(action, reason);
        }
        return new ReportCapability(allowed, reasons, editCapability);
    }

    /**
     * Get M365 online edit URL from the Publication capability result.
     * Returns null when publication is not available for this Report.
     */
    public String getEditUrl(String reportId) {
        Report report = reportMapper.selectById(reportId);
        if (report == null) throw new BusinessException(ErrorCode.DATA_NOT_FOUND);
        return publicationService.capability(report).editUrl();
    }

    /**
     * Generate a randomized sample .docx for the report and return it as
     * a byte array.
     *
     * Issue #84: Restricted to dev/demo profile. In production, calling
     * this method throws to prevent fake business data from leaking.
     */
    public byte[] getSampleWordBytes(String reportId) {
        if (!demoEnabled) {
            throw new BusinessException(ErrorCode.OPERATION_NOT_ALLOWED,
                    "Sample word generation is only available in dev/demo mode");
        }
        Report report = reportMapper.selectById(reportId);
        if (report == null) throw new BusinessException(ErrorCode.DATA_NOT_FOUND);
        try (XWPFDocument doc = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            com.lims.service.report.SampleReportBuilder.build(doc, report);
            doc.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED,
                    "Failed to build sample docx: " + e.getMessage());
        }
    }


    /**
     * Sync report content from SharePoint.
     *
     * Replaces the previous dev-only no-op (issue #84) with a real implementation that
     * downloads the docx from SharePoint, writes it locally, regenerates the PDF, and
     * updates file_url / pdf_url. Failures are logged but do not throw — the local
     * record remains usable.
     */
    @Transactional(rollbackFor = Exception.class)
    public void syncFromSharePoint(String reportId) {
        Report report = reportMapper.selectById(reportId);
        if (report == null) throw new BusinessException(ErrorCode.DATA_NOT_FOUND);
        Optional<byte[]> content = publicationService.downloadIfEnabled(report);
        if (content.isEmpty()) {
            log.warn("Sync requested for reportId={} but publication has no content — no-op", reportId);
            return;
        }
        try {
            Path tmp = Files.createTempFile("lims-sharepoint-sync-" + reportId, ".docx");
            Files.write(tmp, content.get());
            String newUrl = fileStorageService.upload(tmp, "reports/" + report.getRequestId());
            report.setFileUrl(newUrl);
            Path pdf = wordToPdfConverter.convert(tmp);
            if (pdf != null) {
                report.setPdfUrl(fileStorageService.upload(pdf, "reports/" + report.getRequestId()));
            }
            reportMapper.updateById(report);
            log.info("Synced SharePoint content into local report: reportId={}, fileId={}",
                reportId, report.getSharepointFileId());
        } catch (java.io.IOException e) {
            log.warn("Publication sync failed (file_url unchanged): {}", e.getMessage());
        }
    }

    private void validateReportOwnership(Report report, String reportId, String userId) {
        if (report == null) throw new BusinessException(ErrorCode.DATA_NOT_FOUND);
        if (!report.getAuthorId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }

    /**
     * Defense-in-depth role guard for state-transitioning actions
     * (approve / reject). Reads roles from the SecurityContext (so the
     * check is independent of the {@code userId} parameter, which is
     * just for audit) and refuses if none of {@code allowed} matches.
     * Throws ACCESS_DENIED on failure.
     *
     * Why a service-layer check at all: @PreAuthorize on the controller
     * is the first line of defense, but historically it was scoped to
     * prod only (see SecurityConfig — bug fixed in this commit), which
     * let engineer-dev users approve IN_REVIEW reports in dev. The
     * controller annotation is now active in both profiles, but pushing
     * the check down here means a future controller that forgets the
     * annotation still cannot bypass the rule.
     */
    /** A Report is reviewable only while it is IN_REVIEW. */
    private boolean isReviewable(Report report) {
        return ReportStatus.IN_REVIEW.getValue().equals(report.getStatus());
    }

    /** Refuse rejection transitions from terminal or otherwise unreviewable states. */
    private void checkReviewable(Report report) {
        if (!isReviewable(report)) {
            throw new BusinessException(ErrorCode.REPORT_NOT_EDITABLE,
                    "Report is not in a reviewable state");
        }
    }

    private void requireRoleAny(String userId, String... allowed) {
        for (String r : allowed) {
            if (SecurityUtils.hasRole(r)) return;
        }
        throw new BusinessException(ErrorCode.ACCESS_DENIED,
                "Operation requires one of roles: " + String.join(",", allowed));
    }

    private String incrementVersion(String currentVersion) {
        if (currentVersion == null || !currentVersion.startsWith("V")) return "V1.0";
        String numPart = currentVersion.substring(1);
        try {
            int major = Integer.parseInt(numPart.split("\\.")[0]);
            return "V" + (major + 1) + ".0";
        } catch (NumberFormatException e) {
            return "V1.0";
        }
    }
}
