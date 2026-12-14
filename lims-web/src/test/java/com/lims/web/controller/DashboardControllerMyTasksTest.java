package com.lims.web.controller;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.lims.dao.mapper.AnalysisTaskMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.model.entity.AnalysisTask;
import com.lims.model.entity.Request;
import com.lims.service.EquipmentService;
import com.lims.service.dashboard.CostStatsService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Behavior of the dashboard HTTP seam: my-tasks counts belong to the
 * authenticated caller. Replaces the source-substring check that read
 * SecurityUtils from DashboardController.java.
 */
@ExtendWith(MockitoExtension.class)
class DashboardControllerMyTasksTest {

    private static final String USER_ID = "user-001";

    @Mock private RequestMapper requestMapper;
    @Mock private AnalysisTaskMapper taskMapper;
    @Mock private EquipmentService equipmentService;
    @Mock private CostStatsService costStatsService;
    @InjectMocks private DashboardController controller;

    private MockMvc mockMvc;

    @BeforeAll
    static void initLambdaMetadata() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("DashboardControllerMyTasksTest");
        TableInfoHelper.initTableInfo(assistant, Request.class);
        TableInfoHelper.initTableInfo(assistant, AnalysisTask.class);
    }

    @BeforeEach
    void setUp() {
        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setObjectMapper(new ObjectMapper().registerModule(new JavaTimeModule()));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(converter)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_ID, "n/a", List.of()));

        // Stand-in for the DB: only queries restricted to the authenticated
        // user return real counts; a query for another user returns a sentinel.
        when(requestMapper.selectCount(any())).thenAnswer(inv -> countFor(inv.getArgument(0)));
        when(taskMapper.selectCount(any())).thenAnswer(inv -> countFor(inv.getArgument(0)));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void myTasksIgnoresUserIdFromQueryString() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/my-tasks").param("userId", "other-user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.requestStats.SUBMITTED").value(2))
                .andExpect(jsonPath("$.data.pendingTasks").value(2))
                .andExpect(jsonPath("$.data.inProgressTasks").value(2));
    }

    private long countFor(Wrapper<?> wrapper) {
        LambdaQueryWrapper<?> lambda = (LambdaQueryWrapper<?>) wrapper;
        lambda.getSqlSegment(); // materialize lambda parameters like the mapper does
        boolean scopedToCurrentUser = lambda.getParamNameValuePairs().values().contains(USER_ID);
        return scopedToCurrentUser ? 2L : 99L;
    }
}
