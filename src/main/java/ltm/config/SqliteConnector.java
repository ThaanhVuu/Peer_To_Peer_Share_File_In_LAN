package ltm.config;

import lombok.extern.slf4j.Slf4j;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

@Slf4j
public class SqliteConnector implements DatabaseConnector {
    private static final String CONNECTION_STRING = "jdbc:sqlite:chat_app.db";

    @Override
    public Connection getConnection() {
        try{
            return DriverManager.getConnection(SqliteConnector.CONNECTION_STRING);
        }catch (SQLException e){
            SqliteConnector.log.error("Khoi tao ket noi that bai: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }
}
