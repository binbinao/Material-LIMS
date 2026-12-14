package com.lims.service;

import com.lims.dao.mapper.ReportMapper;
import com.lims.dao.mapper.RequestMapper;
import com.lims.model.entity.Report;
import com.lims.model.entity.Request;
import com.lims.model.enums.ReportStatus;
import com.lims.service.publication.PublicationCapability;
import com.lims.service.publication.PublicationService;
import com.lims.service.report.ReportTemplateService;
import com.lims.service.report.WordToPdfConverter;
import com.lims.service.storage.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReportServiceSharePointTest {

    private static final String EDIT_URL = "https://editor.example.test/report-1";

    private ReportMapper reportMapper;
    private RequestMapper requestMapper;
    private ReportTemplateService tpl;
    private WordToPdfConverter conv;
    private FileStorageService storage;
    private PublicationService publicationService;
    private ReportService svc;

    @BeforeEach
    void setUp() {
        reportMapper = mock(ReportMapper.class);
        requestMapper = mock(RequestMapper.class);
        tpl = mock(ReportTemplateService.class);
        conv = mock(WordToPdfConverter.class);
        storage = mock(FileStorageService.class);
        publicationService = mock(PublicationService.class);

        svc = new ReportService(reportMapper, null, requestMapper, tpl, conv, storage,
            publicationService, mock(com.lims.service.security.ScopedQueryService.class),
            mock(com.lims.service.report.SignedTransitionService.class));
        ReflectionTestUtils.setField(svc, "demoEnabled", true);
    }

    private Request parent(String status) {
        Request r = new Request();
        r.setId("req-1");
        r.setRequestNo("REQ-2026-0001");
        r.setStatus(status);
        r.setCreatedAt(LocalDateTime.of(2026, 1, 15, 0, 0));
        return r;
    }

    private void stubGeneration(long number) throws Exception {
        when(requestMapper.selectById("req-1")).thenReturn(parent("REPORTING"));
        when(reportMapper.nextReportNumber()).thenReturn(number);
        when(tpl.generate(any(), any(), any(), any()))
                .thenReturn(java.nio.file.Files.createTempFile("r", ".docx"));
        when(storage.upload(any(), anyString())).thenReturn("minio:reports/req-1/r.docx");
        when(conv.convert(any())).thenReturn(null);
    }

    @Test
    void createReport_delegatesPublicationAndKeepsLocalRecordWhenDisabled() throws Exception {
        stubGeneration(1L);
        when(publicationService.publishIfEnabled(any(), any(), any()))
                .thenReturn(PublicationCapability.disabled());

        Report created = svc.createReport("req-1", "user-1");

        assertThat(created.getFileUrl()).isEqualTo("minio:reports/req-1/r.docx");
        assertThat(created.getSharepointFileId()).isNull();
        assertThat(created.getSharepointEditUrl()).isNull();
        verify(publicationService).publishIfEnabled(any(), any(), any());
    }

    @Test
    void createReport_passesGeneratedReportAndParentToPublication() throws Exception {
        stubGeneration(2L);
        when(publicationService.publishIfEnabled(any(), any(), any()))
                .thenReturn(PublicationCapability.enabled(EDIT_URL));

        svc.createReport("req-1", "user-1");

        ArgumentCaptor<Report> reportCaptor = ArgumentCaptor.forClass(Report.class);
        ArgumentCaptor<Request> parentCaptor = ArgumentCaptor.forClass(Request.class);
        verify(publicationService).publishIfEnabled(reportCaptor.capture(), parentCaptor.capture(), any());
        assertThat(reportCaptor.getValue().getRequestId()).isEqualTo("req-1");
        assertThat(reportCaptor.getValue().getAuthorId()).isEqualTo("user-1");
        assertThat(reportCaptor.getValue().getVersionNumber()).isEqualTo("V1.0");
        assertThat(parentCaptor.getValue().getId()).isEqualTo("req-1");
    }

    @Test
    void reviseReport_delegatesPublicationThroughCapability() throws Exception {
        Report approved = new Report();
        approved.setId("rpt-1");
        approved.setRequestId("req-1");
        approved.setStatus(ReportStatus.APPROVED.getValue());
        approved.setVersionNumber("V1.0");
        when(reportMapper.selectById("rpt-1")).thenReturn(approved);
        when(tpl.generate(any(), any(), any(), any()))
                .thenReturn(java.nio.file.Files.createTempFile("r", ".docx"));
        when(storage.upload(any(), anyString())).thenReturn("minio:reports/req-1/v2.docx");
        when(conv.convert(any())).thenReturn(null);
        when(publicationService.publishIfEnabled(any(), any(), any()))
                .thenReturn(PublicationCapability.enabled(EDIT_URL));

        Report revised = svc.reviseReport("rpt-1", "fix", "user-1");

        assertThat(revised.getVersionNumber()).isEqualTo("V2.0");
        verify(publicationService).publishIfEnabled(any(), any(), any());
    }

    @Test
    void getEditUrl_returnsCapabilityEditUrlOrNull() {
        Report report = new Report();
        report.setId("rpt-1");
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
        when(publicationService.capability(report))
                .thenReturn(PublicationCapability.enabled(EDIT_URL))
                .thenReturn(PublicationCapability.disabled());

        assertThat(svc.getEditUrl("rpt-1")).isEqualTo(EDIT_URL);
        assertThat(svc.getEditUrl("rpt-1")).isNull();
    }

    @Test
    void syncFromSharePoint_whenNoContent_keepsLocalFile() {
        Report report = new Report();
        report.setId("rpt-1");
        report.setRequestId("req-1");
        report.setFileUrl("minio:reports/req-1/r.docx");
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
        when(publicationService.downloadIfEnabled(report)).thenReturn(Optional.empty());

        svc.syncFromSharePoint("rpt-1");

        assertThat(report.getFileUrl()).isEqualTo("minio:reports/req-1/r.docx");
        verify(storage, never()).upload(any(), anyString());
    }

    @Test
    void syncFromSharePoint_whenCapabilityProvidesContent_updatesLocalFile() {
        Report report = new Report();
        report.setId("rpt-1");
        report.setRequestId("req-1");
        when(reportMapper.selectById("rpt-1")).thenReturn(report);
        when(publicationService.downloadIfEnabled(report))
                .thenReturn(Optional.of("docx".getBytes(StandardCharsets.UTF_8)));
        when(storage.upload(any(), anyString())).thenReturn("minio:reports/req-1/synced.docx");
        when(conv.convert(any())).thenReturn(null);

        svc.syncFromSharePoint("rpt-1");

        assertThat(report.getFileUrl()).isEqualTo("minio:reports/req-1/synced.docx");
        verify(reportMapper).updateById(report);
    }
}
