package com.lims.model.vo;

import java.util.Map;
import java.util.Set;

/**
 * HTTP representation of a Report capability. Actions and reasons are kept as
 * stable string names so the client can render them without importing server
 * enums or re-deriving any rule.
 */
public record ReportCapabilityVO(Set<String> allowedActions,
                                 Map<String, String> reasons,
                                 EditCapability editCapability) {

    public record EditCapability(boolean enabled, String editUrl) {
    }
}
