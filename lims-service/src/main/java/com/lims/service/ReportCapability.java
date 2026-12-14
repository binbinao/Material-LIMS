package com.lims.service;

import com.lims.service.publication.PublicationCapability;

import java.util.Map;
import java.util.Set;

/**
 * The single result a caller needs to render the actions available on a
 * Report. Reasons are keyed by the action they explain and are present only
 * for actions that are not allowed. Publication supplies the edit entry
 * separately so the caller never assembles or re-fetches it.
 */
public record ReportCapability(Set<Action> allowedActions,
                               Map<Action, Reason> reasons,
                               PublicationCapability editCapability) {

    public enum Action {
        SUBMIT, APPROVE, REJECT, REVISE
    }

    public enum Reason {
        ROLE_REQUIRED,
        NOT_AUTHOR,
        FOUR_EYES,
        STATUS_NOT_SUBMITTABLE,
        STATUS_NOT_REVIEWABLE,
        STATUS_NOT_APPROVED
    }

    public ReportCapability {
        allowedActions = allowedActions == null ? Set.of() : Set.copyOf(allowedActions);
        reasons = reasons == null ? Map.of() : Map.copyOf(reasons);
    }
}
