package com.lims.service.publication;

import com.lims.model.entity.Report;
import com.lims.model.entity.Request;
import com.lims.service.sharepoint.SharePointClient;
import com.lims.service.sharepoint.SharePointException;
import com.lims.service.sharepoint.SharePointPath;
import com.lims.service.sharepoint.SharePointPathResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Publication module facade. Report operations consume the small capability
 * result; the concrete SharePoint adapter, its paths and its failure policy
 * are private to this class.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PublicationService {

    private final SharePointClient sharePointClient;
    private final SharePointPathResolver sharePointPathResolver;

    /**
     * Whether this Report currently has an online edit entry. A disabled
     * adapter, missing publication metadata or an adapter failure all yield
     * the same disabled result.
     */
    public PublicationCapability capability(Report report) {
        if (report == null || report.getSharepointFileId() == null || !sharePointClient.isEnabled()) {
            return PublicationCapability.disabled();
        }
        try {
            return PublicationCapability.enabled(sharePointClient.composeEditUrl(report.getSharepointFileId()));
        } catch (SharePointException e) {
            log.warn("Publication edit-url unavailable for report {}: {}", report.getId(), e.getMessage());
            return PublicationCapability.disabled();
        }
    }

    /**
     * Best-effort upload of the local docx. Publishes the capability while
     * keeping publication metadata on the Report so the same column is
     * persisted as before; adapter failures never escape to the caller.
     */
    public PublicationCapability publishIfEnabled(Report report, Request parent, Path docx) {
        if (report == null || parent == null || !sharePointClient.isEnabled()) {
            return PublicationCapability.disabled();
        }
        try {
            SharePointPath path = sharePointPathResolver.resolve(parent, report);
            SharePointClient.SharePointUploadResult result = sharePointClient.uploadDocx(docx.toString(), path);
            report.setSharepointFileId(result.fileId());
            report.setSharepointEditUrl(result.editUrl());
            return PublicationCapability.enabled(result.editUrl());
        } catch (SharePointException e) {
            log.warn("Publication upload failed for report {} (local report kept): {}",
                    report.getId(), e.getMessage());
            return PublicationCapability.disabled();
        }
    }

    /**
     * Returns external content for a Report sync when publication is
     * available. Disabled adapters, missing metadata and adapter failures
     * are all reported as an empty result.
     */
    public Optional<byte[]> downloadIfEnabled(Report report) {
        if (report == null || report.getSharepointFileId() == null || !sharePointClient.isEnabled()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(sharePointClient.downloadDocx(report.getSharepointFileId()));
        } catch (SharePointException e) {
            log.warn("Publication download failed for report {}: {}", report.getId(), e.getMessage());
            return Optional.empty();
        }
    }
}
