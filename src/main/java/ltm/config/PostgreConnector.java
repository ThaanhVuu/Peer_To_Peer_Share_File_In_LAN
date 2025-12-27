package ltm.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;

import java.sql.Connection;
import java.sql.SQLException;

@Slf4j
public class PostgreConnector implements DatabaseConnector{
    HikariDataSource dataSource;

    public PostgreConnector(String url, String username, String password) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);

        config.setMinimumIdle(5);
        config.setMaximumPoolSize(AppConfig.POOL_SIZE);
        config.setIdleTimeout(30000);
        config.setMaxLifetime(180000);
        String poolName = "Pool-"
                + ((url.lastIndexOf("/") > 0) ? url.substring(url.lastIndexOf("/") + 1) : "Main");
        config.setPoolName(poolName);

        this.dataSource = new HikariDataSource(config);
    }

    @Override
    public Connection getConnection() {
        try {
            return this.dataSource.getConnection();
        } catch (SQLException e) {
            PostgreConnector.log.error("Khoi tao ket noi that bai: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }
}


//'jdbc:postgresql://neondb_owner:npg_Q8SHxU1BKLoc@ep-proud-hill-a1e2d5bd-pooler.ap-southeast-1.aws.neon.tech/dispersion?sslmode=require&channel_binding=require'