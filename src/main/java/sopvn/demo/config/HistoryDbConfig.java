package sopvn.demo.config;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.jpa.EntityManagerFactoryBuilder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

/**
 * Second database for high-volume history tables (rounds/bets/results/...)
 *
 * Core DB keeps using Spring Boot auto-config (spring.datasource.*).
 * History DB is configured via app.datasource.history.*
 */
@Configuration
@EnableTransactionManagement
public class HistoryDbConfig {

    @Bean
    @ConfigurationProperties("app.datasource.history")
    public DataSourceProperties historyDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(name = "historyDataSource")
    @ConfigurationProperties("app.datasource.history.hikari")
    public HikariDataSource historyDataSource(@Qualifier("historyDataSourceProperties") DataSourceProperties props) {
        return props.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
    }

    @Bean(name = "historyEntityManagerFactory")
    public LocalContainerEntityManagerFactoryBean historyEntityManagerFactory(
            EntityManagerFactoryBuilder builder,
            @Qualifier("historyDataSource") DataSource dataSource
    ) {
        Map<String, Object> jpaProps = new HashMap<>();
        // Keep consistent with main config
        jpaProps.put("hibernate.hbm2ddl.auto", "none");
        jpaProps.put("hibernate.dialect", "org.hibernate.dialect.SQLServerDialect");

        return builder
                .dataSource(dataSource)
                // IMPORTANT: keep History persistence unit isolated.
                // We write to History DB using native SQL (EntityManager) and must NOT scan core/game entities
                // because some of them reference Core entities (e.g., BetEntity -> UserEntity), which would
                // break multi-EMF bootstrapping.
                .packages("sopvn.demo.history.entity")
                .persistenceUnit("history")
                .properties(jpaProps)
                .build();
    }

    @Bean(name = "historyTransactionManager")
    public PlatformTransactionManager historyTransactionManager(
            @Qualifier("historyEntityManagerFactory") EntityManagerFactory emf
    ) {
        return new JpaTransactionManager(emf);
    }
}
