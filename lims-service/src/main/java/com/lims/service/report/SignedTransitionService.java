package com.lims.service.report;

import com.lims.model.entity.Report;

/**
 * The Report module's signed-transition seam. A signed lifecycle step
 * persists the Report state, its E-signature and the matching Audit trail
 * evidence as one operation, so reviewers never see a signed Report with
 * divergent or missing evidence.
 */
public interface SignedTransitionService {

    /**
     * Approve a reviewable Report with the approver's E-signature and one
     * tamper-evident Audit trail entry.
     */
    void approve(Report report, String approverId, String meaning);
}
