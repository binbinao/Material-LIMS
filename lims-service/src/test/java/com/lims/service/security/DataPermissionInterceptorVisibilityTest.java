package com.lims.service.security;

import com.lims.common.exception.BusinessException;
import com.lims.common.security.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for the row-level visibility policy.
 *
 * <p>Issue #1 (P0-1): the interceptor used to inject only
 * {@code requester_id = currentUser} for the {@code request} table, so an
 * engineer could not open a request that was assigned to them outside the dev
 * profile (where the interceptor is disabled). These tests pin the role-aware
 * policy so the workflow keeps working while least privilege is preserved.
 */
class DataPermissionInterceptorVisibilityTest {

    private final DataPermissionInterceptor interceptor =
            new DataPermissionInterceptor(new MockEnvironment());

    private static JwtTokenProvider.AuthPrincipal principal(String roles) {
        return new JwtTokenProvider.AuthPrincipal(
                "user-engineer-001", "engineer@lims.local", "Engineer", roles, null);
    }

    private static final String REQUEST_BY_ID =
            "SELECT * FROM request WHERE id = 'req-001' AND deleted_at IS NULL";

    @Test
    @DisplayName("engineer can read a request whose analysis task is assigned to them")
    void engineerSeesAssignedRequest() {
        String sql = interceptor.rewrite(REQUEST_BY_ID, principal("ENGINEER"));

        assertNotNull(sql);
        assertTrue(sql.contains("requester_id"), "own requests must stay visible: " + sql);
        assertTrue(sql.contains("analysis_task"), "assigned requests must be reachable: " + sql);
        assertTrue(sql.contains("assignee_id"), "assignment join key missing: " + sql);
        assertTrue(sql.contains("user-engineer-001"), "current user id missing: " + sql);
    }

    @Test
    @DisplayName("engineer scope never degrades into an unconditional predicate")
    void engineerScopeStaysRestrictive() {
        String sql = interceptor.rewrite(REQUEST_BY_ID, principal("ENGINEER"));

        assertNotNull(sql);
        assertFalse(sql.contains("1 = 1"), "policy must not become a no-op: " + sql);
        assertTrue(sql.contains("requester_id = 'user-engineer-001'"), sql);
    }

    @Test
    @DisplayName("technician sees the sample queue (ASSIGNED / SAMPLING)")
    void technicianSeesSampleQueue() {
        String sql = interceptor.rewrite(REQUEST_BY_ID, principal("TECHNICIAN"));

        assertNotNull(sql);
        assertTrue(sql.contains("status IN"), "sample queue needs a status window: " + sql);
        assertTrue(sql.contains("'ASSIGNED'"), sql);
        assertTrue(sql.contains("'SAMPLING'"), sql);
    }

    @Test
    @DisplayName("requester still sees reports and samples of their own request")
    void requesterSeesOwnReport() {
        String sql = interceptor.rewrite(
                "SELECT * FROM report WHERE id = 'rpt-001'", principal("REQUESTER"));

        assertNotNull(sql);
        assertTrue(sql.contains("author_id = 'user-engineer-001'"), sql);
        assertTrue(sql.contains("FROM request WHERE requester_id = 'user-engineer-001'"),
                "own-request subquery missing: " + sql);
    }

    @Test
    @DisplayName("individual tasks of a request stay visible to the requester")
    void requesterSeesTasksOfOwnRequest() {
        String sql = interceptor.rewrite(
                "SELECT * FROM analysis_task WHERE request_id = 'req-001'", principal("REQUESTER"));

        assertNotNull(sql);
        assertTrue(sql.contains("assignee_id = 'user-engineer-001'"), sql);
        assertTrue(sql.contains("FROM request WHERE requester_id = 'user-engineer-001'"), sql);
    }

    @Test
    @DisplayName("string literals are escaped, not concatenated raw")
    void escapesQuotesInUserId() {
        JwtTokenProvider.AuthPrincipal p = new JwtTokenProvider.AuthPrincipal(
                "o'brien", null, null, "REQUESTER", null);

        String sql = interceptor.rewrite(REQUEST_BY_ID, p);

        assertNotNull(sql);
        assertTrue(sql.contains("'o''brien'"), "single quotes must be doubled: " + sql);
    }

    @Test
    @DisplayName("unsupported shapes fail closed instead of leaking rows")
    void failsClosedOnUnsupportedShape() {
        assertThrows(BusinessException.class, () -> interceptor.rewrite(
                "SELECT * FROM (SELECT * FROM report) x", principal("ENGINEER")));
    }

    @Test
    @DisplayName("unprotected tables are left untouched")
    void leavesUnprotectedTablesAlone() {
        assertEquals(null, interceptor.rewrite(
                "SELECT * FROM equipment WHERE id = 'eq-1'", principal("ENGINEER")));
    }
}
