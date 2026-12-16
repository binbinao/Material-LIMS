package com.lims.service;

import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.dao.mapper.ReportMapper;
import com.lims.model.entity.Report;
import com.lims.model.enums.ReportStatus;
import com.lims.service.publication.PublicationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * rejectReport must only demote a Report from a reviewable (IN_REVIEW) state;
 * terminal and non-reviewable states are refused without a write.
 */
class ReportServiceRejectStatusGuardTest {

    private ReportMapper reportMapper;
    private ReportService service;

    @BeforeEach
    void setUp() {
        reportMapper = mock(ReportMapper.class);
        service = new ReportService(reportMapper, null, null, null, null, null,
                mock(PublicationService.class), null,
                mock(com.lims.service.report.SignedTransitionService.class));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("manager-1", "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_MANAGER"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectReportRefusesTerminalApprovedReport() {
        Report report = report(ReportStatus.APPROVED);
        when(reportMapper.selectById("rpt-1")).thenReturn(report);

        assertThatThrownBy(() -> service.rejectReport("rpt-1", "manager-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REPORT_NOT_EDITABLE.getCode());

        verify(reportMapper, never()).updateById(any());
        assertThat(report.getStatus()).isEqualTo(ReportStatus.APPROVED.getValue());
    }

    @Test
    void rejectReportRefusesAlreadyRevisingReport() {
        assertRejectionRefused(ReportStatus.REVISING);
    }

    @Test
    void rejectReportRefusesDraftReport() {
        assertRejectionRefused(ReportStatus.DRAFT);
    }

    @Test
    void rejectReportStillTransitionsReviewableReport() {
        Report report = report(ReportStatus.IN_REVIEW);
        when(reportMapper.selectById("rpt-1")).thenReturn(report);

        service.rejectReport("rpt-1", "manager-1");

        assertThat(report.getStatus()).isEqualTo(ReportStatus.REVISING.getValue());
        assertThat(report.getRejectedBy()).isEqualTo("manager-1");
        assertThat(report.getRejectedAt()).isNotNull();
        verify(reportMapper).updateById(report);
    }

    private void assertRejectionRefused(ReportStatus status) {
        Report report = report(status);
        when(reportMapper.selectById("rpt-1")).thenReturn(report);

        assertThatThrownBy(() -> service.rejectReport("rpt-1", "manager-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REPORT_NOT_EDITABLE.getCode());

        verify(reportMapper, never()).updateById(any());
        assertThat(report.getStatus()).isEqualTo(status.getValue());
    }

    private Report report(ReportStatus status) {
        Report report = new Report();
        report.setId("rpt-1");
        report.setRequestId("req-1");
        report.setAuthorId("engineer-1");
        report.setStatus(status.getValue());
        return report;
    }
}
