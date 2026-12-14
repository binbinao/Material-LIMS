package com.lims.service.security;

import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;

/** Shared fail-closed policy for every scoped-query adapter. */
final class DataPermissionPolicy {

    private DataPermissionPolicy() {}

    static void failClosed(String reason) {
        throw new BusinessException(ErrorCode.DATA_PERMISSION_FILTER_FAILED, reason);
    }
}
