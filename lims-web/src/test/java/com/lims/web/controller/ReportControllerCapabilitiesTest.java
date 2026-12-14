package com.lims.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.lims.service.ReportCapability;
import com.lims.service.ReportService;
import com.lims.service.publication.PublicationCapability;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;
import java.util.Set;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Behavioral test for the HTTP seam that exposes Report capability to the UI.
 * The page must be able to render one result instead of re-deriving rules or
 * making a second edit-URL request.
 */
@ExtendWith(MockitoExtension.class)
class ReportControllerCapabilitiesTest {

    private static final String USER_ID = "user-001";
    private static final String EDIT_URL = "https://editor.example.test/report-1";

    @Mock
    private ReportService reportService;

    @InjectMocks
    private ReportController reportController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setObjectMapper(new ObjectMapper().registerModule(new JavaTimeModule()));
        mockMvc = MockMvcBuilders.standaloneSetup(reportController)
                .setMessageConverters(converter)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_ID, "n/a",
                        java.util.List.of(new SimpleGrantedAuthority("ROLE_ENGINEER"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void exposesAllowedActionsReasonsAndPublicationEditEntry() throws Exception {
        ReportCapability capability = new ReportCapability(
                Set.of(ReportCapability.Action.SUBMIT),
                Map.of(ReportCapability.Action.APPROVE, ReportCapability.Reason.FOUR_EYES),
                PublicationCapability.enabled(EDIT_URL));
        when(reportService.getCapabilities("rpt-1", USER_ID)).thenReturn(capability);

        mockMvc.perform(get("/api/v1/reports/rpt-1/capabilities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.allowedActions[0]").value("SUBMIT"))
                .andExpect(jsonPath("$.data.reasons.APPROVE").value("FOUR_EYES"))
                .andExpect(jsonPath("$.data.editCapability.enabled").value(true))
                .andExpect(jsonPath("$.data.editCapability.editUrl").value(EDIT_URL));
    }
}
