package com.lims.service.publication;

/**
 * The single result consumers of Publication use to decide whether a Report
 * can enter online editing. Adapter choice, path resolution and best-effort
 * failure handling stay inside the Publication module.
 */
public record PublicationCapability(boolean enabled, String editUrl) {

    public static PublicationCapability disabled() {
        return new PublicationCapability(false, null);
    }

    public static PublicationCapability enabled(String editUrl) {
        return editUrl == null || editUrl.isBlank()
                ? disabled()
                : new PublicationCapability(true, editUrl);
    }
}
