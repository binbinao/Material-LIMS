package com.lims.service.security;

import com.lims.model.entity.AnalysisTask;
import com.lims.model.entity.Report;
import com.lims.model.entity.Request;
import com.lims.model.entity.Sample;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The single place that owns the table-to-column mapping for Data permission.
 * SQL adapters use {@link #columnFor(String)}; in-memory adapters use
 * {@link #ownerOf(Object)}. No caller repeats schema knowledge.
 */
public final class TableColumnPolicy {

    private record Rule(String table, String column, Function<Object, String> owner) {}

    private static final Map<Class<?>, Rule> BY_ENTITY = Map.of(
            Request.class, new Rule("request", "requester_id", e -> ((Request) e).getRequesterId()),
            AnalysisTask.class, new Rule("analysis_task", "assignee_id", e -> ((AnalysisTask) e).getAssigneeId()),
            Report.class, new Rule("report", "author_id", e -> ((Report) e).getAuthorId()),
            Sample.class, new Rule("sample", "received_by", TableColumnPolicy::sampleOwner));

    private static final Map<String, String> COLUMN_BY_TABLE = BY_ENTITY.values().stream()
            .collect(java.util.stream.Collectors.toMap(
                    rule -> rule.table().toLowerCase(Locale.ROOT), Rule::column));

    private TableColumnPolicy() {}

    public static Set<String> controlledTables() {
        return COLUMN_BY_TABLE.keySet();
    }

    public static boolean isControlledTable(String table) {
        return table != null && COLUMN_BY_TABLE.containsKey(table.toLowerCase(Locale.ROOT));
    }

    public static String columnFor(String table) {
        return table == null ? null : COLUMN_BY_TABLE.get(table.toLowerCase(Locale.ROOT));
    }

    public static String tableFor(Class<?> entity) {
        Rule rule = entity == null ? null : BY_ENTITY.get(entity);
        return rule == null ? null : rule.table();
    }

    public static String columnFor(Class<?> entity) {
        Rule rule = entity == null ? null : BY_ENTITY.get(entity);
        return rule == null ? null : rule.column();
    }

    /** Owner id of an entity row, for evaluating the same rule without SQL. */
    public static String ownerOf(Object entity) {
        if (entity == null) return null;
        Rule rule = BY_ENTITY.get(entity.getClass());
        return rule == null ? null : rule.owner().apply(entity);
    }

    /**
     * The DB column is {@code received_by}; the current entity exposes the
     * receiving technician as {@code custodianId} (V21 sample lifecycle).
     * Prefer a real {@code receivedBy} property if a future entity adds it.
     */
    private static String sampleOwner(Object entity) {
        try {
            Method method = entity.getClass().getMethod("getReceivedBy");
            Object value = method.invoke(entity);
            if (value instanceof String s && !s.isBlank()) return s;
        } catch (ReflectiveOperationException ignored) {
            // Entity has no receivedBy property yet; fall through.
        }
        return ((Sample) entity).getCustodianId();
    }
}
