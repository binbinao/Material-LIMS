package com.lims.service.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.annotation.DbType;
import com.lims.common.exception.BusinessException;
import com.lims.common.exception.ErrorCode;
import com.lims.common.security.JwtTokenProvider;
import com.lims.dao.mapper.RequestMapper;
import com.lims.model.entity.Request;
import org.apache.ibatis.session.SqlSessionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** SQL adapter behavior observed through the scoped-query interface. */
class SqlRewritingScopedQueryServiceTest {

    private ScopedQueryService service;
    private Connection connection;

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:scoped_query_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        connection = dataSource.getConnection();
        try (Statement st = connection.createStatement()) {
            st.execute("DROP TABLE IF EXISTS request");
            st.execute("CREATE TABLE request ("
                    + "id VARCHAR(36) PRIMARY KEY, request_no VARCHAR(64), brand_id VARCHAR(36), "
                    + "dept_id VARCHAR(36), type_id VARCHAR(36), requester_id VARCHAR(36), "
                    + "proxy_requester_id VARCHAR(36), real_requester_name VARCHAR(128), "
                    + "part_number VARCHAR(64), part_name VARCHAR(128), eco VARCHAR(64), "
                    + "supplier_code VARCHAR(64), supplier_name VARCHAR(128), request_reason TEXT, "
                    + "priority VARCHAR(32), status VARCHAR(32), due_date DATE, "
                    + "sample_delivery_note TEXT, total_cost NUMERIC(20,4), process_instance_id VARCHAR(64), "
                    + "submitted_at TIMESTAMP, assigned_at TIMESTAMP, created_by VARCHAR(36), "
                    + "updated_by VARCHAR(36), created_at TIMESTAMP, updated_at TIMESTAMP, "
                    + "deleted_at TIMESTAMP, version INTEGER)");
            st.execute("INSERT INTO request (id, requester_id, status) VALUES "
                    + "('req-1', 'u-req', 'DRAFT'), ('req-2', 'u-other', 'DRAFT')");
        }

        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfig globalConfig = new GlobalConfig();
        GlobalConfig.DbConfig dbConfig = new GlobalConfig.DbConfig();
        dbConfig.setLogicDeleteValue("NOW()");
        dbConfig.setLogicNotDeleteValue("NULL");
        globalConfig.setDbConfig(dbConfig);
        GlobalConfigUtils.setGlobalConfig(configuration, globalConfig);
        // Register the mapper only after the global config is in place:
        // MyBatis-Plus captures logic-delete values when it builds TableInfo.
        configuration.addMapper(RequestMapper.class);
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        factory.setConfiguration(configuration);
        factory.setGlobalConfig(globalConfig);
        MybatisPlusInterceptor plugins = new MybatisPlusInterceptor();
        plugins.addInnerInterceptor(new DataPermissionInterceptor());
        plugins.addInnerInterceptor(new PaginationInnerInterceptor(DbType.H2));
        factory.setPlugins(plugins);
        SqlSessionFactory sqlSessionFactory = factory.getObject();

        RequestMapper requestMapper = sqlSessionFactory.openSession(true).getMapper(RequestMapper.class);
        ScopedRowSource source = new MapperRowSource(Map.of(Request.class, requestMapper));
        service = new SqlRewritingScopedQueryService(source);
    }

    @AfterEach
    void tearDown() throws Exception {
        SecurityContextHolder.clearContext();
        connection.close();
    }

    private static void loginAs(String userId, String role) {
        JwtTokenProvider.AuthPrincipal principal =
                new JwtTokenProvider.AuthPrincipal(userId, "", "", role, "");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @Test
    void explicitScopeLimitsRowsEvenWhenSecurityContextSaysOtherwise() {
        loginAs("u-other", "REQUESTER");

        List<Request> visible = service.selectList(
                new DataPermissionScope("u-req", Set.of("REQUESTER")),
                Request.class, new LambdaQueryWrapper<>());

        assertThat(visible).extracting(Request::getId).containsExactly("req-1");
    }

    @Test
    void managerScopeSeesAllRows() {
        assertThat(service.selectList(new DataPermissionScope("u-manager", Set.of("MANAGER")),
                Request.class, new LambdaQueryWrapper<>())).hasSize(2);
    }

    @Test
    void pagedResultCountsOnlyVisibleRows() {
        Page<Request> page = service.selectPage(
                new DataPermissionScope("u-req", Set.of("REQUESTER")),
                Request.class, new LambdaQueryWrapper<>(), new Page<>(1, 10));

        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getRecords()).extracting(Request::getId).containsExactly("req-1");
    }

    @Test
    void parseFailureOnControlledTableQueryFailsClosedThroughInterface() {
        LambdaQueryWrapper<Request> wrapper = new LambdaQueryWrapper<Request>()
                .last("UNION SELECT id FROM report");

        assertThatThrownBy(() -> service.selectList(
                new DataPermissionScope("u-req", Set.of("REQUESTER")),
                Request.class, wrapper))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo(ErrorCode.DATA_PERMISSION_FILTER_FAILED.getCode());
    }

    @Test
    void missingScopeFailsClosedBeforeAnyQuery() {
        assertThatThrownBy(() -> service.selectList(null, Request.class, new LambdaQueryWrapper<>()))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo(ErrorCode.DATA_PERMISSION_FILTER_FAILED.getCode());
    }
}
