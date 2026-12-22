package org.example.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

@Configuration
@ConditionalOnProperty(prefix = "alerting", name = "enabled", havingValue = "true")
public class AlertingDatabaseConfiguration {

    @Bean(destroyMethod = "close")
    public HikariDataSource alertingDataSource(
            @Value("${alerting.database.url}") String jdbcUrl,
            @Value("${alerting.database.username}") String username,
            @Value("${alerting.database.password}") String password,
            @Value("${alerting.database.maximum-pool-size:4}") int maximumPoolSize) {
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("alerting.database.password must be set when alerting is enabled");
        }
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(jdbcUrl);
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        dataSource.setMaximumPoolSize(Math.max(1, Math.min(maximumPoolSize, 10)));
        dataSource.setMinimumIdle(0);
        dataSource.setPoolName("argus-alert-events");
        return dataSource;
    }

    @Bean
    @org.springframework.context.annotation.Lazy(false)
    public InitializingBean alertingSchemaInitializer(DataSource alertingDataSource) {
        return () -> new ResourceDatabasePopulator(
                new ClassPathResource("db/alert-events-schema.sql"),
                new ClassPathResource("db/assets.sql")).execute(alertingDataSource);
    }

    @Bean
    public PlatformTransactionManager alertingTransactionManager(DataSource alertingDataSource) {
        return new DataSourceTransactionManager(alertingDataSource);
    }
}
