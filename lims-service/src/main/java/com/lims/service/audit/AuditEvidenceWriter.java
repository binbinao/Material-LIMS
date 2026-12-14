package com.lims.service.audit;

import com.lims.dao.mapper.AuditLogMapper;
import com.lims.model.entity.AuditLog;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * Internal adapter that owns the single Audit trail write path. Both the
 * generic AOP adapter and the Report signed transition write evidence
 * through here, so a hash is always derived from the complete entry.
 */
@Component
@RequiredArgsConstructor
public class AuditEvidenceWriter {

    private final AuditLogMapper auditLogMapper;

    /**
     * Persist one tamper-evident Audit trail entry. Failures propagate so a
     * signed transition cannot commit state without its evidence.
     */
    public void write(AuditLog evidence) {
        if (evidence.getCreatedAt() == null) {
            evidence.setCreatedAt(LocalDateTime.now());
        }
        evidence.setEntryHash(computeHash(evidence));
        auditLogMapper.insert(evidence);
    }

    private String computeHash(AuditLog entry) {
        try {
            String content = String.join("|",
                    nz(entry.getUserId()), nz(entry.getModule()), nz(entry.getAction()),
                    nz(entry.getEntityId()), nz(entry.getDetail()), nz(entry.getIp()),
                    nz(entry.getBeforeValue()), nz(entry.getAfterValue()),
                    nz(entry.getSignatureUserId()), nz(entry.getSignatureMeaning()),
                    entry.getSignedAt() != null ? entry.getSignedAt().toString() : "",
                    entry.getCreatedAt() != null ? entry.getCreatedAt().toString() : "");
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute Audit trail hash", e);
        }
    }

    private static String nz(String value) {
        return value != null ? value : "";
    }
}
