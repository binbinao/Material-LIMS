package com.lims.service;

import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.common.security.JwtTokenProvider;
import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.model.entity.AnalysisTask;
import com.lims.service.security.ScopedQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Behavior of the Analysis task command seam: only the assignee (or a
 * MANAGER/ADMIN) may complete a task. Replaces the source-substring ownership
 * test; read-side Data permission is covered by {@link ScopedQueryServicesTest}.
 */
@ExtendWith(MockitoExtension.class)
class AnalysisTaskOwnershipBehaviorTest {

    @Mock private AnalysisTaskMapper taskMapper;
    @Mock private ScopedQueryService scopedQueries;
    @InjectMocks private AnalysisTaskService service;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void assigneeCompletesOwnTask() {
        stubTask("tech-1");
        principal("tech-1", "TECHNICIAN");

        service.updateAnalysisTask("task-1", "COMPLETED", "late", "tech-1");

        ArgumentCaptor<AnalysisTask> saved = ArgumentCaptor.forClass(AnalysisTask.class);
        verify(taskMapper).updateById(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo("COMPLETED");
        assertThat(saved.getValue().getCompletedAt()).isNotNull();
        assertThat(saved.getValue().getDelayReason()).isEqualTo("late");
    }

    @Test
    void anotherTechnicianCannotCompleteTheTask() {
        stubTask("tech-1");
        principal("tech-2", "TECHNICIAN");

        assertThatThrownBy(() -> service.updateAnalysisTask("task-1", "COMPLETED", null, "tech-2"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED.getCode());

        verify(taskMapper, never()).updateById(any());
    }

    @Test
    void managerCompletesTaskAssignedToSomeoneElse() {
        stubTask("tech-1");
        principal("manager-1", "MANAGER");

        service.updateAnalysisTask("task-1", "COMPLETED", null, "manager-1");

        ArgumentCaptor<AnalysisTask> saved = ArgumentCaptor.forClass(AnalysisTask.class);
        verify(taskMapper).updateById(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo("COMPLETED");
    }

    @Test
    void missingTaskIsReportedAsNotFound() {
        principal("tech-1", "TECHNICIAN");

        assertThatThrownBy(() -> service.updateAnalysisTask("missing", "COMPLETED", null, "tech-1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.DATA_NOT_FOUND.getCode());

        verify(taskMapper, never()).updateById(any());
    }

    private void stubTask(String assigneeId) {
        AnalysisTask task = new AnalysisTask();
        task.setId("task-1");
        task.setRequestId("req-1");
        task.setAssigneeId(assigneeId);
        task.setStatus("IN_PROGRESS");
        when(taskMapper.selectById("task-1")).thenReturn(task);
    }

    private void principal(String userId, String roles) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new JwtTokenProvider.AuthPrincipal(userId, "", userId, roles, ""),
                        "n/a", java.util.List.of()));
    }
}
