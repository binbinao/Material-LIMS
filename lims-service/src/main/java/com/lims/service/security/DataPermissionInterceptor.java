package com.lims.service.security;

import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import com.baomidou.mybatisplus.core.toolkit.PluginUtils;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.common.security.JwtTokenProvider;
import com.lims.common.security.SecurityUtils;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.StringValue;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * MyBatis SQL-rewriting adapter for Data permission. It rewrites SELECTs on
 * controlled tables using the scope supplied by {@link ScopedQueryService};
 * callers never depend on this parser directly. MANAGER/ADMIN keep full
 * visibility, and unparseable controlled-table queries fail closed.
 *
 * Dev uses {@link InMemoryScopedQueryService} instead — this interceptor is
 * not registered in the dev profile, so dev no longer depends on a parser
 * bypass to see scoped results.
 *
 * @see TableColumnPolicy for the centralized table-to-column mapping
 */
@Slf4j
@Component
@Profile("!dev")
public class DataPermissionInterceptor implements InnerInterceptor {

    private static final Pattern CONTROLLED_TABLE_REFERENCE = Pattern.compile(
            "(?i)\\b(?:from|join)\\s+(?:[\\w\\\"`]+\\.)?[\\\"`]?"
                    + "(request|analysis_task|report|sample)\\b");
    private static final AtomicLong FILTER_FAILURES = new AtomicLong();

    @Override
    public void beforeQuery(Executor executor, MappedStatement ms, Object parameter,
                            RowBounds rowBounds, ResultHandler resultHandler, BoundSql boundSql)
            throws SQLException {
        if (InterceptorIgnoreHelper.willIgnoreDataPermission(ms.getId())) {
            return;
        }
        DataPermissionScope scope = ScopedQueryContext.currentOrNull();
        if (scope == null) {
            // Legacy direct-mapper reads (outside ScopedQueryService) still
            // fall back to the SecurityContext; scoped calls never do.
            JwtTokenProvider.AuthPrincipal principal = SecurityUtils.getCurrentPrincipal();
            if (principal == null) return;
            scope = DataPermissionScope.from(principal);
        }
        if (scope.privileged()) return;
        String userId = scope.userId();
        if (userId == null || userId.isBlank()) {
            failClosed("Data permission scope has no user id");
        }

        String originalSql = boundSql.getSql();
        try {
            Statement stmt = CCJSqlParserUtil.parse(originalSql);
            if (!(stmt instanceof Select)) return;
            // jsqlparser 4.9: PlainSelect implements Select; complex queries
            // (SetOperationList etc.) must prove they do not touch a controlled table.
            if (!(stmt instanceof PlainSelect ps)) {
                if (containsControlledTableReference(originalSql)) {
                    failClosed("unsupported select shape");
                }
                return;
            }
            if (!(ps.getFromItem() instanceof Table table)) {
                if (containsControlledTableReference(originalSql)) {
                    failClosed("unsupported FROM item");
                }
                return;
            }
            String tableName = stripQuotes(table.getName()).toLowerCase();

            Expression injected = buildPermissionPredicate(tableName, userId);
            if (injected == null) return;

            Expression where = ps.getWhere();
            ps.setWhere(where == null ? injected : new AndExpression(where, injected));
            String newSql = ps.toString();
            PluginUtils.mpBoundSql(boundSql).sql(newSql);
            if (log.isDebugEnabled()) {
                log.debug("Data permission injected. table={}, user={}", tableName, userId);
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[DataPermission] SQL parse failed for user={}; attempting controlled fallback. error={}",
                    userId, e.getMessage());
            String outerTable = tryRegexFallback(originalSql);
            if (outerTable != null) {
                Expression injected = buildPermissionPredicate(outerTable, userId);
                if (injected != null) {
                    String newSql = injectWhere(originalSql, injected, outerTable);
                    if (newSql != null) {
                        PluginUtils.mpBoundSql(boundSql).sql(newSql);
                        log.info("[DataPermission] Regex fallback injected permission predicate. table={}, user={}",
                                outerTable, userId);
                        return;
                    }
                }
            }
            if (containsControlledTableReference(originalSql)) {
                failClosed("unable to parse controlled-table query", e);
            }
        }
    }

    private static Expression buildPermissionPredicate(String table, String userId) {
        String column = TableColumnPolicy.columnFor(table);
        return column == null ? null : eq(column, userId);
    }

    private static EqualsTo eq(String column, String value) {
        EqualsTo eq = new EqualsTo();
        eq.setLeftExpression(new Column(column));
        eq.setRightExpression(new StringValue(value));
        return eq;
    }

    private static String stripQuotes(String s) {
        if (s == null) return "";
        return s.replace("\"", "").replace("`", "");
    }

    /**
     * Regex fallback for queries jsqlparser cannot parse (JOIN/UNION/CTE).
     * Returns the first controlled table after FROM, handling aliases.
     */
    static String tryRegexFallback(String sql) {
        if (sql == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "(?i)\\bfrom\\s+([A-Za-z_][A-Za-z0-9_]*(?:\\s+(?:as\\s+)?[A-Za-z_][A-Za-z0-9_]*)*)")
                .matcher(sql);
        if (!m.find()) return null;
        String[] tokens = m.group(1).split("\\s+");
        for (String token : tokens) {
            String cleaned = stripQuotes(token).toLowerCase();
            if (TableColumnPolicy.isControlledTable(cleaned)) {
                return cleaned;
            }
        }
        return null;
    }

    static boolean containsControlledTableReference(String sql) {
        return sql != null && CONTROLLED_TABLE_REFERENCE.matcher(sql).find();
    }

    static long filterFailureCount() {
        return FILTER_FAILURES.get();
    }

    private static void failClosed(String reason) {
        long failureCount = FILTER_FAILURES.incrementAndGet();
        log.error("[DataPermission] refusing unverified controlled-table query. reason={}, failures={}",
                reason, failureCount);
        throw new BusinessException(ErrorCode.DATA_PERMISSION_FILTER_FAILED, reason);
    }

    private static void failClosed(String reason, Exception cause) {
        long failureCount = FILTER_FAILURES.incrementAndGet();
        log.error("[DataPermission] refusing unverified controlled-table query. reason={}, failures={}, error={}",
                reason, failureCount, cause.getMessage());
        throw new BusinessException(ErrorCode.DATA_PERMISSION_FILTER_FAILED, reason);
    }

    /**
     * Naive WHERE injector for the regex fallback: append the predicate with
     * AND after WHERE, or insert it before GROUP BY / ORDER BY / HAVING / LIMIT.
     */
    private static String injectWhere(String sql, Expression injected, String outerTable) {
        String predicate = injected.toString();
        java.util.regex.Matcher whereM = java.util.regex.Pattern.compile(
                "(?i)\\bwhere\\b").matcher(sql);
        String newSql;
        if (whereM.find()) {
            int idx = whereM.end();
            newSql = sql.substring(0, idx) + " (" + predicate + ") AND" + sql.substring(idx);
        } else {
            java.util.regex.Matcher endM = java.util.regex.Pattern.compile(
                    "(?i)\\b(group\\s+by|order\\s+by|having|limit)\\b").matcher(sql);
            if (endM.find()) {
                int idx = endM.start();
                newSql = sql.substring(0, idx) + " WHERE (" + predicate + ") " + sql.substring(idx);
            } else {
                newSql = sql + " WHERE (" + predicate + ")";
            }
        }
        return newSql;
    }
}
