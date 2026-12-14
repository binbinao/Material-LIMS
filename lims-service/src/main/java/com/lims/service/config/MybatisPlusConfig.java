package com.lims.service.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.lims.service.security.DataPermissionInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class MybatisPlusConfig {

    // Dev uses InMemoryScopedQueryService and does not register the SQL
    // interceptor; admin-only direct mapper reads keep their normal behavior.
    private final ObjectProvider<DataPermissionInterceptor> dataPermissionInterceptor;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        DataPermissionInterceptor dataPermission = dataPermissionInterceptor.getIfAvailable();
        if (dataPermission != null) {
            // 1. Data permission (must run before pagination)
            interceptor.addInnerInterceptor(dataPermission);
        }
        // 2. Pagination
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.POSTGRE_SQL));
        // 3. Optimistic locking (version field)
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        return interceptor;
    }
}
