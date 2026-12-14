package com.lims.service;

import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.dao.mapper.AnalysisItemMapper;
import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.dao.mapper.RequestTypeMapper;
import com.lims.dao.mapper.ReportMapper;
import com.lims.model.entity.Request;
import com.lims.model.enums.RequestStatus;
import com.lims.workflow.WorkflowService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Behavior of the Request lifecycle command interface. These tests replace
 * source-substring checks of complete/reject guards with observable outcomes:
 * which status is persisted, which error the caller receives, and that a
 * refused transition writes nothing. Successful completion is already covered
 * by {@link RequestConsistencyPostconditionTest}.
 */
@ExtendWith(MockitoExtension.class)
class RequestCommandGuardBehaviorTest {

    @Mock private RequestMapper requestMapper;
    @Mock private AnalysisTaskMapper analysisTaskMapper;
    @Mock private AnalysisItemMapper analysisItemMapper;
    @Mock private RequestTypeMapper requestTypeMapper;
    @Mock private ReportMapper reportMapper;
    @Mock private WorkflowService workflowService;
    @Mock private HolidayService holidayService;

    @InjectMocks private RequestCommandService service;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void completeRefusesRequestBeforeApproving() {
        stubRequest(RequestStatus.REPORTING);
        grantRole("MANAGER");

        assertThatThrownBy(() -> service.completeRequest("req-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());

        verify(requestMapper, never()).updateById(any(Request.class));
        verifyNoInteractions(workflowService);
    }

    @Test
    void completeRefusesCallerWithoutManagerOrAdminRole() {
        stubRequest(RequestStatus.APPROVING);
        grantRole("ENGINEER");

        assertThatThrownBy(() -> service.completeRequest("req-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED.getCode());

        verify(requestMapper, never()).updateById(any(Request.class));
    }

    @Test
    void completeRefusesWhenNoApprovedReportExists() {
        stubRequest(RequestStatus.APPROVING);
        grantRole("MANAGER");
        when(reportMapper.selectCount(any())).thenReturn(0L);

        assertThatThrownBy(() -> service.completeRequest("req-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());

        verify(requestMapper, never()).updateById(any(Request.class));
    }

    @Test
    void rejectRefusesCompletedRequest() {
        stubRequest(RequestStatus.COMPLETED);

        assertThatThrownBy(() -> service.rejectRequest("req-1", "too late"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());

        verify(requestMapper, never()).updateById(any(Request.class));
        verifyNoInteractions(workflowService);
    }

    @Test
    void rejectRefusesAlreadyRejectedRequest() {
        stubRequest(RequestStatus.REJECTED);

        assertThatThrownBy(() -> service.rejectRequest("req-1", "again"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());

        verify(requestMapper, never()).updateById(any(Request.class));
        verifyNoInteractions(workflowService);
    }

    @Test
    void rejectRefusesCallerWithoutManagerOrAdminRole() {
        stubRequest(RequestStatus.SUBMITTED);
        grantRole("ENGINEER");

        assertThatThrownBy(() -> service.rejectRequest("req-1", "not allowed"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED.getCode());

        verify(requestMapper, never()).updateById(any(Request.class));
    }

    @Test
    void managerRejectsSubmittedRequestAndPersistsTerminalStatus() {
        stubRequest(RequestStatus.SUBMITTED);
        grantRole("MANAGER");

        service.rejectRequest("req-1", "duplicate request");

        ArgumentCaptor<Request> saved = ArgumentCaptor.forClass(Request.class);
        verify(requestMapper).updateById(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(RequestStatus.REJECTED.getValue());
    }

    private void stubRequest(RequestStatus status) {
        Request request = new Request();
        request.setId("req-1");
        request.setRequestNo("REQ-2026-00001");
        request.setRequesterId("requester-1");
        request.setStatus(status.getValue());
        when(requestMapper.selectById("req-1")).thenReturn(request);
    }

    private void grantRole(String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("manager-1", "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
