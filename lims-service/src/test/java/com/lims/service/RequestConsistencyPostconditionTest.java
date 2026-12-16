package com.lims.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.dao.mapper.*;
import com.lims.model.entity.Request;
import com.lims.model.enums.RequestStatus;
import com.lims.workflow.WorkflowService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RequestConsistencyPostconditionTest {

    @Mock private RequestMapper requestMapper;
    @Mock private AnalysisTaskMapper analysisTaskMapper;
    @Mock private AnalysisItemMapper analysisItemMapper;
    @Mock private RequestTypeMapper requestTypeMapper;
    @Mock private ReportMapper reportMapper;
    @Mock private WorkflowService workflowService;
    @Mock private HolidayService holidayService;

    @InjectMocks private RequestCommandService service;

    @BeforeEach
    void stubRequest() {
        Request request = new Request();
        request.setId("req-1");
        request.setRequestNo("REQ-2026-00001");
        request.setRequesterId("requester-1");
        request.setStatus(RequestStatus.DRAFT.getValue());
        when(requestMapper.selectById("req-1")).thenReturn(request);
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void submitRefusesWhenWorkflowStageDriftsFromBusinessStatus() {
        when(workflowService.startProcess("req-1", "requester-1")).thenReturn("pi-1");
        when(workflowService.verifyConsistency(anyString(), any(WorkflowService.ProcessStage.class)))
                .thenReturn("状态不一致：Flowable 在 ASSIGN，业务为 DRAFT");

        assertThatThrownBy(() -> service.submitRequest("req-1", "requester-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());
    }

    @Test
    void completeRefusesWhenWorkflowStageDriftsFromBusinessStatus() {
        when(requestMapper.selectById("req-1")).thenReturn(requestWithStatus(RequestStatus.APPROVING));
        when(reportMapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        when(workflowService.verifyConsistency(anyString(), any(WorkflowService.ProcessStage.class)))
                .thenReturn("状态不一致：Flowable 仍在 APPROVING");
        grantRole("MANAGER");

        assertThatThrownBy(() -> service.completeRequest("req-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());
    }

    @Test
    void submitSucceedsWhenWorkflowStageMatchesBusinessStatus() {
        when(workflowService.startProcess("req-1", "requester-1")).thenReturn("pi-1");
        when(workflowService.verifyConsistency(anyString(), any(WorkflowService.ProcessStage.class))).thenReturn(null);

        service.submitRequest("req-1", "requester-1");

        verify(requestMapper, times(2)).updateById(any(Request.class));
    }

    @Test
    void completeSucceedsWhenWorkflowStageMatchesBusinessStatus() {
        when(requestMapper.selectById("req-1")).thenReturn(requestWithStatus(RequestStatus.APPROVING));
        when(reportMapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        when(workflowService.verifyConsistency(anyString(), any(WorkflowService.ProcessStage.class))).thenReturn(null);
        grantRole("MANAGER");

        service.completeRequest("req-1");

        verify(requestMapper).updateById(any(Request.class));
    }

    @Test
    void advanceToApprovingRefusesWhenWorkflowStageDrifts() {
        when(requestMapper.selectById("req-1")).thenReturn(requestWithStatus(RequestStatus.REPORTING));
        when(workflowService.verifyConsistency(anyString(), any(WorkflowService.ProcessStage.class))).thenReturn("漂移");
        grantRole("MANAGER");

        assertThatThrownBy(() -> service.advanceToApproving("req-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());
    }

    @Test
    void assignRefusesWhenWorkflowStageDrifts() {
        when(requestMapper.selectById("req-1")).thenReturn(requestWithStatus(RequestStatus.SUBMITTED));
        when(workflowService.getCurrentTask("req-1")).thenReturn(java.util.Map.of("taskId", "t-1"));
        when(workflowService.verifyConsistency(anyString(), any(WorkflowService.ProcessStage.class))).thenReturn("漂移");

        assertThatThrownBy(() -> service.assignRequest("req-1", List.of(), null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());
    }

    @Test
    void receiveSampleRefusesWhenWorkflowStageDrifts() {
        when(requestMapper.selectById("req-1")).thenReturn(requestWithStatus(RequestStatus.ASSIGNED));
        when(workflowService.getCurrentTask("req-1")).thenReturn(java.util.Map.of("taskId", "t-1"));
        when(workflowService.verifyConsistency(anyString(), any(WorkflowService.ProcessStage.class))).thenReturn("漂移");

        assertThatThrownBy(() -> service.receiveSample("req-1", "note-1", "tech-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());
    }

    @Test
    void startReportingRefusesWhenWorkflowStageDrifts() {
        when(requestMapper.selectById("req-1")).thenReturn(requestWithStatus(RequestStatus.SAMPLING));
        when(workflowService.getCurrentTask("req-1")).thenReturn(java.util.Map.of("taskId", "t-1"));
        when(workflowService.verifyConsistency(anyString(), any(WorkflowService.ProcessStage.class))).thenReturn("漂移");

        assertThatThrownBy(() -> service.startReporting("req-1", "eng-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.REQUEST_STATUS_INVALID.getCode());
    }

    private Request requestWithStatus(RequestStatus status) {
        Request request = new Request();
        request.setId("req-1");
        request.setRequestNo("REQ-2026-00001");
        request.setRequesterId("requester-1");
        request.setStatus(status.getValue());
        return request;
    }

    private void grantRole(String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("manager-1", "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}