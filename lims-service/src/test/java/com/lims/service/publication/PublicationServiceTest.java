package com.lims.service.publication;

import com.lims.model.entity.Report;
import com.lims.model.entity.Request;
import com.lims.service.sharepoint.SharePointClient;
import com.lims.service.sharepoint.SharePointException;
import com.lims.service.sharepoint.SharePointPath;
import com.lims.service.sharepoint.SharePointPathResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PublicationServiceTest {

    private static final String EDIT_URL = "https://editor.example.test/doc-1";

    private SharePointClient client;
    private SharePointPathResolver pathResolver;
    private PublicationService service;

    @BeforeEach
    void setUp() {
        client = mock(SharePointClient.class);
        pathResolver = mock(SharePointPathResolver.class);
        service = new PublicationService(client, pathResolver);
    }

    private Report reportWith(String fileId) {
        Report report = new Report();
        report.setId("rpt-1");
        report.setSharepointFileId(fileId);
        return report;
    }

    private Request parent() {
        Request parent = new Request();
        parent.setId("req-1");
        parent.setRequestNo("REQ-2026-0001");
        return parent;
    }

    @Test
    void capability_whenAdapterDisabled_returnsDisabledWithoutComposingUrl() {
        when(client.isEnabled()).thenReturn(false);

        PublicationCapability capability = service.capability(reportWith("file-1"));

        assertThat(capability.enabled()).isFalse();
        assertThat(capability.editUrl()).isNull();
        verify(client, never()).composeEditUrl(anyString());
    }

    @Test
    void capability_whenAdapterReturnsEditUrl_returnsEnabledCapability() {
        when(client.isEnabled()).thenReturn(true);
        when(client.composeEditUrl("file-1")).thenReturn(EDIT_URL);

        PublicationCapability capability = service.capability(reportWith("file-1"));

        assertThat(capability.enabled()).isTrue();
        assertThat(capability.editUrl()).isEqualTo(EDIT_URL);
    }

    @Test
    void capability_whenAdapterFails_returnsDisabled() {
        when(client.isEnabled()).thenReturn(true);
        when(client.composeEditUrl("file-1")).thenThrow(new SharePointException("graph down"));

        PublicationCapability capability = service.capability(reportWith("file-1"));

        assertThat(capability.enabled()).isFalse();
        assertThat(capability.editUrl()).isNull();
    }

    @Test
    void publishIfEnabled_whenAdapterDisabled_returnsDisabledWithoutUploading() {
        when(client.isEnabled()).thenReturn(false);
        Report report = reportWith(null);

        PublicationCapability capability = service.publishIfEnabled(report, parent(), Path.of("/tmp/r.docx"));

        assertThat(capability.enabled()).isFalse();
        assertThat(report.getSharepointFileId()).isNull();
        verify(client, never()).uploadDocx(anyString(), any());
    }

    @Test
    void publishIfEnabled_whenParentMissing_returnsDisabledWithoutUploading() {
        when(client.isEnabled()).thenReturn(true);
        Report report = reportWith(null);

        PublicationCapability capability = service.publishIfEnabled(report, null, Path.of("/tmp/r.docx"));

        assertThat(capability.enabled()).isFalse();
        verify(client, never()).uploadDocx(anyString(), any());
    }

    @Test
    void publishIfEnabled_whenAdapterSucceeds_returnsCapabilityAndStoresMetadata() {
        when(client.isEnabled()).thenReturn(true);
        when(pathResolver.resolve(any(), any())).thenReturn(new SharePointPath("Reports/2026/01/", "REQ-2026-0001_V1.0.docx"));
        when(client.uploadDocx(anyString(), any()))
                .thenReturn(new SharePointClient.SharePointUploadResult("file-9", EDIT_URL));
        Report report = reportWith(null);

        PublicationCapability capability = service.publishIfEnabled(report, parent(), Path.of("/tmp/r.docx"));

        assertThat(capability.enabled()).isTrue();
        assertThat(capability.editUrl()).isEqualTo(EDIT_URL);
        assertThat(report.getSharepointFileId()).isEqualTo("file-9");
        assertThat(report.getSharepointEditUrl()).isEqualTo(EDIT_URL);
    }

    @Test
    void publishIfEnabled_whenAdapterFails_returnsDisabledAndKeepsLocalMetadataEmpty() {
        when(client.isEnabled()).thenReturn(true);
        when(client.uploadDocx(anyString(), any())).thenThrow(new SharePointException("Graph 401"));
        Report report = reportWith(null);

        PublicationCapability capability = service.publishIfEnabled(report, parent(), Path.of("/tmp/r.docx"));

        assertThat(capability.enabled()).isFalse();
        assertThat(report.getSharepointFileId()).isNull();
        assertThat(report.getSharepointEditUrl()).isNull();
    }

    @Test
    void downloadIfEnabled_whenAdapterDisabled_returnsEmptyWithoutDownloading() {
        when(client.isEnabled()).thenReturn(false);

        assertThat(service.downloadIfEnabled(reportWith("file-1"))).isEmpty();
        verify(client, never()).downloadDocx(anyString());
    }

    @Test
    void downloadIfEnabled_whenNoPublicationMetadata_returnsEmpty() {
        when(client.isEnabled()).thenReturn(true);

        assertThat(service.downloadIfEnabled(reportWith(null))).isEmpty();
        verify(client, never()).downloadDocx(anyString());
    }

    @Test
    void downloadIfEnabled_whenAdapterReturnsContent_returnsBytes() {
        when(client.isEnabled()).thenReturn(true);
        byte[] body = "docx-bytes".getBytes(StandardCharsets.UTF_8);
        when(client.downloadDocx("file-1")).thenReturn(body);

        assertThat(service.downloadIfEnabled(reportWith("file-1"))).contains(body);
    }

    @Test
    void downloadIfEnabled_whenAdapterFails_returnsEmpty() {
        when(client.isEnabled()).thenReturn(true);
        when(client.downloadDocx("file-1")).thenThrow(new SharePointException("Graph 500"));

        assertThat(service.downloadIfEnabled(reportWith("file-1"))).isEmpty();
    }
}
