package com.lims.web.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lims.common.annotation.AuditLog;
import com.lims.common.result.R;
import com.lims.common.security.SecurityUtils;
import com.lims.model.entity.Report;
import com.lims.model.vo.ReportCapabilityVO;
import com.lims.service.ReportCapability;
import com.lims.service.ReportService;
import com.lims.service.publication.PublicationCapability;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Tag(name = "Report Management", description = "报告管理")
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public R<Page<Report>> list(@RequestParam(defaultValue = "1") int page,
                                 @RequestParam(defaultValue = "20") int size,
                                 @RequestParam(required = false) String status,
                                 @RequestParam(required = false) String requestId) {
        return R.ok(reportService.list(page, size, status, requestId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public R<Report> getById(@PathVariable String id) {
        return R.ok(reportService.getById(id));
    }

    /**
     * One authoritative result for the Report detail page: allowed actions,
     * the reason each other action is unavailable and the Publication edit
     * entry. The existing endpoints stay unchanged for older clients.
     */
    @GetMapping("/{id}/capabilities")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get the actions available on a Report")
    public R<ReportCapabilityVO> capabilities(@PathVariable String id) {
        ReportCapability capability = reportService.getCapabilities(id, SecurityUtils.getCurrentUserId());
        Set<String> allowedActions = capability.allowedActions().stream()
                .map(Enum::name)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<String, String> reasons = capability.reasons().entrySet().stream()
                .collect(LinkedHashMap::new,
                        (map, entry) -> map.put(entry.getKey().name(), entry.getValue().name()),
                        LinkedHashMap::putAll);
        PublicationCapability edit = capability.editCapability();
        return R.ok(new ReportCapabilityVO(allowedActions, reasons,
                new ReportCapabilityVO.EditCapability(edit.enabled(), edit.editUrl())));
    }

    @GetMapping("/{id}/edit-url")
    @PreAuthorize("hasAnyRole('ENGINEER','MANAGER','ADMIN')")
    @Operation(summary = "Get Microsoft 365 online edit URL")
    public R<String> getEditUrl(@PathVariable String id) {
        return R.ok(reportService.getEditUrl(id));
    }

    /**
     * Stream a randomized sample .docx for the report. Always returns
     * a valid Word file (built on the fly by SampleReportBuilder) so
     * the "Download Word" button on every report — including seeded
     * rows whose file_url is a placeholder string — produces a real
     * downloadable document. Each call yields a different sample.
     */
    @GetMapping("/{id}/sample-word")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Download a randomized sample Word document for the report")
    public ResponseEntity<byte[]> downloadSampleWord(@PathVariable String id) {
        byte[] bytes = reportService.getSampleWordBytes(id);
        String filename = id + "-sample.docx";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(bytes);
    }

    @PostMapping("/{id}/sync")
    @PreAuthorize("hasAnyRole('ENGINEER','MANAGER','ADMIN')")
    @Operation(summary = "Sync report content from SharePoint")
    @AuditLog(module = "REPORT", action = "SYNC")
    public R<Void> syncFromSharePoint(@PathVariable String id) {
        reportService.syncFromSharePoint(id);
        return R.ok();
    }

    @PostMapping("/requests/{requestId}/reports")
    @Operation(summary = "Create a new report for a request")
    @PreAuthorize("hasAnyRole('ENGINEER', 'MANAGER', 'ADMIN')")
    @AuditLog(module = "REPORT", action = "CREATE")
    public R<Report> create(@PathVariable String requestId) {
        return R.ok(reportService.createReport(requestId, SecurityUtils.getCurrentUserId()));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit report for approval")
    @PreAuthorize("hasAnyRole('ENGINEER','MANAGER','ADMIN')")
    @AuditLog(module = "REPORT", action = "SUBMIT")
    public R<Void> submit(@PathVariable String id) {
        reportService.submitReport(id, SecurityUtils.getCurrentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve report")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    // Evidence is written by the Report signed transition, not the generic aspect.
    public R<Void> approve(@PathVariable String id) {
        reportService.approveReport(id, SecurityUtils.getCurrentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject report, return to engineer")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    @AuditLog(module = "REPORT", action = "REJECT")
    public R<Void> reject(@PathVariable String id) {
        reportService.rejectReport(id, SecurityUtils.getCurrentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/revise")
    @Operation(summary = "Initiate report revision")
    @PreAuthorize("hasAnyRole('ENGINEER','MANAGER','ADMIN')")
    @AuditLog(module = "REPORT", action = "REVISE")
    public R<Report> revise(@PathVariable String id, @RequestBody Map<String, String> body) {
        return R.ok(reportService.reviseReport(id, body.get("revisionNote"), SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/{id}/revisions")
    @Operation(summary = "Get report version history")
    @PreAuthorize("isAuthenticated()")
    public R<List<Report>> revisions(@PathVariable String id) {
        return R.ok(reportService.getRevisions(id));
    }
}
