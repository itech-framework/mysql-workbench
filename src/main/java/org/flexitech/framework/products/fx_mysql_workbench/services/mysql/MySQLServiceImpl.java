package org.flexitech.framework.products.fx_mysql_workbench.services.mysql;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseObject;
import org.flexitech.framework.products.fx_mysql_workbench.models.QueryResult;
import org.flexitech.framework.products.fx_mysql_workbench.models.TableInfo;
import org.flexitech.framework.products.fx_mysql_workbench.ssh.SSHConfig;
import org.flexitech.framework.products.fx_mysql_workbench.ssh.SSHTunnelFactory;
import org.flexitech.framework.products.fx_mysql_workbench.ssh.SSHTunnelManager;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import io.github.itech_framework.core.annotations.components.levels.BusinessLogic;
import io.github.itech_framework.core.annotations.constructor.DefaultConstructor;
import io.github.itech_framework.core.annotations.methods.PreDestroy;

@BusinessLogic
public class MySQLServiceImpl implements MySQLService {
	
	private final Logger logger = LogManager.getLogger(getClass());

    private static final int DEFAULT_POOL_SIZE = 10;
    
    private ConnectionConfig currentConfig;
    private DataSource dataSource;
    private Connection dedicatedConnection; // For transactions
    private final ExecutorService executorService;
    private final Map<String, Connection> connectionMap;
    private final AtomicInteger activeConnections;
    private int maxConnections = DEFAULT_POOL_SIZE;
    
    // SSH Tunnel Manager
    private SSHTunnelManager sshTunnelManager;
    private final SSHTunnelFactory sshTunnelFactory;

    @DefaultConstructor
	public MySQLServiceImpl() {
        this.executorService = Executors.newFixedThreadPool(5);
        this.connectionMap = new HashMap<>();
        this.activeConnections = new AtomicInteger(0);
        this.sshTunnelFactory = SSHTunnelFactory.getInstance();
    }
    
    @Override
    public boolean connect(ConnectionConfig config) {
        try {
            if (isConnected()) {
                disconnect();
            }
            
            this.currentConfig = config;
            
            // Establish SSH tunnel if needed
            if (config.isUseSSHTunnel() && config.getSshConfig() != null) {
                logger.info("Setting up SSH tunnel for MySQL connection");
                
                // Get SSH tunnel manager from factory
                sshTunnelManager = sshTunnelFactory.getTunnelManager(config.getSshConfig());
                
                // Ensure SSH tunnel is connected
                if (!sshTunnelManager.isConnected()) {
                    if (!sshTunnelManager.connect()) {
                        logger.error("Failed to establish SSH tunnel");
                        return false;
                    }
                }
                
                // Update SSH config with the actual local port (in case it was auto-assigned)
                SSHConfig sshConfig = config.getSshConfig();
                sshConfig.setLocalPort(sshTunnelManager.getLocalPort());
                
                logger.info("SSH tunnel established on local port: {}", sshTunnelManager.getLocalPort());
            }
            
            // Setup connection pool
            HikariConfig hikariConfig = new HikariConfig();
            hikariConfig.setJdbcUrl(config.getConnectionString());
            hikariConfig.setUsername(config.getUsername());
            hikariConfig.setPassword(config.getPassword());
            hikariConfig.setDriverClassName("com.mysql.cj.jdbc.Driver");
            
            // Connection pool settings
            hikariConfig.setMaximumPoolSize(maxConnections);
            hikariConfig.setMinimumIdle(2);
            hikariConfig.setConnectionTimeout(TimeUnit.SECONDS.toMillis(config.getTimeout()));
            hikariConfig.setIdleTimeout(TimeUnit.MINUTES.toMillis(10));
            hikariConfig.setMaxLifetime(TimeUnit.MINUTES.toMillis(30));
            
            // MySQL specific settings
            hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
            hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
            hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
            hikariConfig.addDataSourceProperty("useServerPrepStmts", "true");
            hikariConfig.addDataSourceProperty("useLocalSessionState", "true");
            hikariConfig.addDataSourceProperty("rewriteBatchedStatements", "true");
            hikariConfig.addDataSourceProperty("cacheResultSetMetadata", "true");
            hikariConfig.addDataSourceProperty("cacheServerConfiguration", "true");
            hikariConfig.addDataSourceProperty("elideSetAutoCommits", "true");
            hikariConfig.addDataSourceProperty("maintainTimeStats", "false");
            
            if (config.isUseSSL()) {
                hikariConfig.addDataSourceProperty("useSSL", "true");
                hikariConfig.addDataSourceProperty("requireSSL", "true");
                hikariConfig.addDataSourceProperty("verifyServerCertificate", "false");
            } else {
                hikariConfig.addDataSourceProperty("useSSL", "false");
            }
            
            // Additional settings for better reliability
            hikariConfig.addDataSourceProperty("allowPublicKeyRetrieval", "true");
            hikariConfig.addDataSourceProperty("serverTimezone", "UTC");
            hikariConfig.addDataSourceProperty("characterEncoding", "UTF-8");
            hikariConfig.addDataSourceProperty("useUnicode", "true");
            
            this.dataSource = new HikariDataSource(hikariConfig);
            
            // Test connection
            try (Connection testConn = dataSource.getConnection()) {
                boolean isValid = testConn.isValid(5);
                if (isValid) {
                    logger.info("MySQL connection established successfully");
                    if (config.isUseSSHTunnel()) {
                        logger.info("Connected via SSH tunnel on port {}", config.getSshConfig().getLocalPort());
                    }
                }
                return isValid;
            }
            
        } catch (Exception e) {
            logger.error("Failed to connect to MySQL", e);
            
            // Clean up SSH tunnel if connection failed
            if (config.isUseSSHTunnel() && sshTunnelManager != null) {
                sshTunnelManager.disconnect();
                sshTunnelFactory.releaseTunnelManager(config.getSshConfig());
                sshTunnelManager = null;
            }
            
            return false;
        }
    }
    
    @Override
    public QueryResult executeQuery(String sql) {
        QueryResult result = new QueryResult();
        long startTime = System.currentTimeMillis();
        
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            
            activeConnections.incrementAndGet();
            
            boolean isResultSet = stmt.execute(sql);
            
            if (isResultSet) {
                try (ResultSet rs = stmt.getResultSet()) {
                    result.setData(convertResultSetToList(rs));
                    result.setColumns(getColumnNames(rs));
                }
                result.setAffectedRows(0);
            } else {
                result.setAffectedRows(stmt.getUpdateCount());
            }
            
            result.setSuccess(true);
            result.setMessage("Query executed successfully");
            
        } catch (SQLException e) {
            result.setSuccess(false);
            result.setMessage(e.getMessage());
            result.setError(e);
            
            // Check if SSH tunnel might be the issue
            if (currentConfig != null && currentConfig.isUseSSHTunnel() && 
                (sshTunnelManager == null || !sshTunnelManager.isConnected())) {
                result.setMessage("SSH tunnel connection lost: " + e.getMessage());
            }
        } finally {
            activeConnections.decrementAndGet();
            result.setQueryTime(System.currentTimeMillis() - startTime);
        }
        
        return result;
    }
    
    @Override
    public QueryResult executeQuery(String sql, List<Object> parameters) {
        QueryResult result = new QueryResult();
        long startTime = System.currentTimeMillis();
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            activeConnections.incrementAndGet();
            
            // Set parameters
            for (int i = 0; i < parameters.size(); i++) {
                pstmt.setObject(i + 1, parameters.get(i));
            }
            
            boolean isResultSet = pstmt.execute();
            
            if (isResultSet) {
                try (ResultSet rs = pstmt.getResultSet()) {
                    result.setData(convertResultSetToList(rs));
                    result.setColumns(getColumnNames(rs));
                }
                result.setAffectedRows(0);
            } else {
                result.setAffectedRows(pstmt.getUpdateCount());
            }
            
            result.setSuccess(true);
            result.setMessage("Query executed successfully");
            
        } catch (SQLException e) {
            result.setSuccess(false);
            result.setMessage(e.getMessage());
            result.setError(e);
        } finally {
            activeConnections.decrementAndGet();
            result.setQueryTime(System.currentTimeMillis() - startTime);
        }
        
        return result;
    }
    
    private List<Map<String, Object>> convertResultSetToList(ResultSet rs) throws SQLException {
        List<Map<String, Object>> result = new ArrayList<>();
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();
        
        while (rs.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= columnCount; i++) {
                String columnName = metaData.getColumnLabel(i);
                Object value = rs.getObject(i);
                row.put(columnName, value);
            }
            result.add(row);
        }
        
        return result;
    }
    
    private List<String> getColumnNames(ResultSet rs) throws SQLException {
        List<String> columns = new ArrayList<>();
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();
        
        for (int i = 1; i <= columnCount; i++) {
            columns.add(metaData.getColumnLabel(i));
        }
        
        return columns;
    }
    
    @Override
    public List<String> getDatabases() {
        List<String> databases = new ArrayList<>();
        QueryResult result = executeQuery("SHOW DATABASES");
        
        if (result.isSuccess() && result.hasData()) {
            for (Map<String, Object> row : result.getData()) {
                databases.add(row.values().iterator().next().toString());
            }
        }
        
        return databases;
    }
    
    @Override
    public boolean useDatabase(String databaseName) {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("USE `" + databaseName+ "`");
            return true;
        } catch (SQLException e) {
            logger.error("Failed to use database: {}", databaseName, e);
            return false;
        }
    }
    
    @Override
    public String getCurrentDatabase() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT DATABASE()")) {
            if (rs.next()) {
                return rs.getString(1);
            }
        } catch (SQLException e) {
            logger.error("Failed to get current database", e);
        }
        return null;
    }
    
    @Override
    public List<DatabaseObject> getTables() {
        List<DatabaseObject> tables = new ArrayList<>();
        
        String query = "SELECT TABLE_NAME, TABLE_TYPE, ENGINE, TABLE_ROWS, CREATE_TIME " +
                      "FROM information_schema.TABLES " +
                      "WHERE TABLE_SCHEMA = DATABASE() " +
                      "ORDER BY TABLE_NAME";
        
        QueryResult result = executeQuery(query);
        
        if (result.isSuccess() && result.hasData()) {
            for (Map<String, Object> row : result.getData()) {
                DatabaseObject table = new DatabaseObject();
                table.setName(row.get("TABLE_NAME").toString());
                table.setType(row.get("TABLE_TYPE").toString());
                table.setEngine(row.get("ENGINE") != null ? row.get("ENGINE").toString() : "");
                table.setRowCount(row.get("TABLE_ROWS") != null ? 
                    Long.parseLong(row.get("TABLE_ROWS").toString()) : 0);
                table.setCreateTime(row.get("CREATE_TIME") != null ? 
                    row.get("CREATE_TIME").toString() : "");
                tables.add(table);
            }
        }
        
        return tables;
    }
    
    @Override
    public List<DatabaseObject> getViews() {
        List<DatabaseObject> views = new ArrayList<>();
        
        String query = "SELECT TABLE_NAME as VIEW_NAME, VIEW_DEFINITION, CHECK_OPTION, IS_UPDATABLE, " +
                      "DEFINER, SECURITY_TYPE " +
                      "FROM information_schema.VIEWS " +
                      "WHERE TABLE_SCHEMA = DATABASE() " +
                      "ORDER BY VIEW_NAME";
        
        QueryResult result = executeQuery(query);
        
        if (result.isSuccess() && result.hasData()) {
            for (Map<String, Object> row : result.getData()) {
                DatabaseObject view = new DatabaseObject();
                view.setName(row.get("VIEW_NAME").toString());
                view.setType("VIEW");
                view.setComment(row.get("VIEW_DEFINITION") != null ? 
                    row.get("VIEW_DEFINITION").toString() : "");
                views.add(view);
            }
        }
        
        return views;
    }
    
    @Override
    public List<DatabaseObject> getStoredProcedures() {
        List<DatabaseObject> procedures = new ArrayList<>();
        
        String query = "SELECT ROUTINE_NAME, ROUTINE_TYPE, ROUTINE_DEFINITION, " +
                      "CREATED, LAST_ALTERED, SQL_MODE, ROUTINE_COMMENT, " +
                      "DEFINER, CHARACTER_SET_CLIENT, COLLATION_CONNECTION, " +
                      "DATABASE_COLLATION " +
                      "FROM information_schema.ROUTINES " +
                      "WHERE ROUTINE_SCHEMA = DATABASE() AND ROUTINE_TYPE = 'PROCEDURE' " +
                      "ORDER BY ROUTINE_NAME";
        
        QueryResult result = executeQuery(query);
        
        if (result.isSuccess() && result.hasData()) {
            for (Map<String, Object> row : result.getData()) {
                DatabaseObject procedure = new DatabaseObject();
                procedure.setName(row.get("ROUTINE_NAME").toString());
                procedure.setType("PROCEDURE");
                procedure.setComment(row.get("ROUTINE_COMMENT") != null ? 
                    row.get("ROUTINE_COMMENT").toString() : "");
                procedures.add(procedure);
            }
        }
        
        return procedures;
    }
    
    @Override
    public List<DatabaseObject> getFunctions() {
        List<DatabaseObject> functions = new ArrayList<>();
        
        String query = "SELECT ROUTINE_NAME, ROUTINE_TYPE, ROUTINE_DEFINITION, " +
                      "CREATED, LAST_ALTERED, SQL_MODE, ROUTINE_COMMENT, " +
                      "DEFINER, CHARACTER_SET_CLIENT, COLLATION_CONNECTION, " +
                      "DATABASE_COLLATION " +
                      "FROM information_schema.ROUTINES " +
                      "WHERE ROUTINE_SCHEMA = DATABASE() AND ROUTINE_TYPE = 'FUNCTION' " +
                      "ORDER BY ROUTINE_NAME";
        
        QueryResult result = executeQuery(query);
        
        if (result.isSuccess() && result.hasData()) {
            for (Map<String, Object> row : result.getData()) {
                DatabaseObject function = new DatabaseObject();
                function.setName(row.get("ROUTINE_NAME").toString());
                function.setType("FUNCTION");
                function.setComment(row.get("ROUTINE_COMMENT") != null ? 
                    row.get("ROUTINE_COMMENT").toString() : "");
                functions.add(function);
            }
        }
        
        return functions;
    }
    
    @Override
    public TableInfo getTableInfo(String tableName) {
        TableInfo tableInfo = new TableInfo();
        tableInfo.setTableName(tableName);
        
        // Get columns
        String columnsQuery = String.format(
            "SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_KEY, COLUMN_DEFAULT, EXTRA, " +
            "COLUMN_COMMENT " +
            "FROM information_schema.COLUMNS " +
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '%s' " +
            "ORDER BY ORDINAL_POSITION",
            tableName
        );
        
        QueryResult columnsResult = executeQuery(columnsQuery);
        if (columnsResult.isSuccess()) {
            tableInfo.setColumns(columnsResult.getData());
        }
        
        // Get indexes
        String indexesQuery = String.format("SHOW INDEX FROM `%s`", tableName);
        QueryResult indexesResult = executeQuery(indexesQuery);
        if (indexesResult.isSuccess()) {
            tableInfo.setIndexes(indexesResult.getData());
        }
        
        // Get create statement
        String createQuery = String.format("SHOW CREATE TABLE `%s`", tableName);
        QueryResult createResult = executeQuery(createQuery);
        if (createResult.isSuccess() && createResult.hasData()) {
            Map<String, Object> row = createResult.getData().get(0);
            if (row.containsKey("Create Table")) {
                tableInfo.setCreateStatement(row.get("Create Table").toString());
            } else if (row.containsKey("Create View")) {
                tableInfo.setCreateStatement(row.get("Create View").toString());
            }
        }
        
        // Get table size and row count
        String statsQuery = String.format(
            "SELECT TABLE_ROWS, DATA_LENGTH, INDEX_LENGTH, DATA_FREE " +
            "FROM information_schema.TABLES " +
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '%s'",
            tableName
        );
        
        QueryResult statsResult = executeQuery(statsQuery);
        if (statsResult.isSuccess() && statsResult.hasData()) {
            Map<String, Object> stats = statsResult.getData().get(0);
            tableInfo.setRowCount(stats.get("TABLE_ROWS") != null ? 
                Long.parseLong(stats.get("TABLE_ROWS").toString()) : 0);
            
            long dataLength = stats.get("DATA_LENGTH") != null ? 
                Long.parseLong(stats.get("DATA_LENGTH").toString()) : 0;
            long indexLength = stats.get("INDEX_LENGTH") != null ? 
                Long.parseLong(stats.get("INDEX_LENGTH").toString()) : 0;
            tableInfo.setSizeInBytes(dataLength + indexLength);
        }
        
        return tableInfo;
    }
    
    @Override
    public List<Map<String, Object>> getTableData(String tableName, int limit) {
        return getTableData(tableName, "", limit);
    }
    
    @Override
    public List<Map<String, Object>> getTableData(String tableName, String whereClause, int limit) {
        List<Map<String, Object>> data = new ArrayList<>();
        
        StringBuilder query = new StringBuilder("SELECT * FROM `");
        query.append(tableName).append("`");
        
        if (whereClause != null && !whereClause.trim().isEmpty()) {
            query.append(" WHERE ").append(whereClause);
        }
        
        if (limit > 0) {
            query.append(" LIMIT ").append(limit);
        }
        
        QueryResult result = executeQuery(query.toString());
        
        if (result.isSuccess() && result.hasData()) {
            data = result.getData();
        }
        
        return data;
    }
    
    @Override
    public int executeUpdate(String sql) {
        QueryResult result = executeQuery(sql);
        return result.getAffectedRows();
    }
    
    @Override
    public int executeUpdate(String sql, List<Object> parameters) {
        QueryResult result = executeQuery(sql, parameters);
        return result.getAffectedRows();
    }
    
    @Override
    public CompletableFuture<QueryResult> executeQueryAsync(String sql) {
        return CompletableFuture.supplyAsync(() -> executeQuery(sql), executorService);
    }
    
    @Override
    public void beginTransaction() {
        try {
            if (dedicatedConnection == null || dedicatedConnection.isClosed()) {
                dedicatedConnection = dataSource.getConnection();
            }
            dedicatedConnection.setAutoCommit(false);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to begin transaction", e);
        }
    }
    
    @Override
    public void commitTransaction() {
        try {
            if (dedicatedConnection != null && !dedicatedConnection.isClosed()) {
                dedicatedConnection.commit();
                dedicatedConnection.setAutoCommit(true);
                dedicatedConnection.close();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to commit transaction", e);
        }
    }
    
    @Override
    public void rollbackTransaction() {
        try {
            if (dedicatedConnection != null && !dedicatedConnection.isClosed()) {
                dedicatedConnection.rollback();
                dedicatedConnection.setAutoCommit(true);
                dedicatedConnection.close();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to rollback transaction", e);
        }
    }
    
    @Override
    public boolean isAutoCommit() {
        try (Connection conn = dataSource.getConnection()) {
            return conn.getAutoCommit();
        } catch (SQLException e) {
            logger.error("Failed to check auto-commit status", e);
            return true; // Default to auto-commit on error
        }
    }
    
    @Override
    public void setAutoCommit(boolean autoCommit) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(autoCommit);
        } catch (SQLException e) {
            logger.error("Failed to set auto-commit", e);
        }
    }
    
    @Override
    public Map<String, String> getServerInfo() {
        Map<String, String> serverInfo = new HashMap<>();
        
        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData metaData = conn.getMetaData();
            
            serverInfo.put("DatabaseProductName", metaData.getDatabaseProductName());
            serverInfo.put("DatabaseProductVersion", metaData.getDatabaseProductVersion());
            serverInfo.put("DriverName", metaData.getDriverName());
            serverInfo.put("DriverVersion", metaData.getDriverVersion());
            serverInfo.put("URL", metaData.getURL());
            serverInfo.put("UserName", metaData.getUserName());
            
            // Get additional MySQL-specific info
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT VERSION()")) {
                if (rs.next()) {
                    serverInfo.put("MySQLVersion", rs.getString(1));
                }
            }
            
            // Add SSH tunnel info if applicable
            if (currentConfig != null && currentConfig.isUseSSHTunnel() && sshTunnelManager != null) {
                serverInfo.put("SSHTunnel", "Active");
                serverInfo.put("SSHLocalPort", String.valueOf(sshTunnelManager.getLocalPort()));
                Map<String, Object> sshStatus = sshTunnelManager.getStatus();
                sshStatus.forEach((key, value) -> 
                    serverInfo.put("SSH_" + key, String.valueOf(value)));
            } else if (currentConfig != null && currentConfig.isUseSSHTunnel()) {
                serverInfo.put("SSHTunnel", "Inactive");
            }
            
        } catch (SQLException e) {
            logger.error("Failed to get server info", e);
        }
        
        return serverInfo;
    }
    
    @Override
    public List<String> getServerVariables() {
        List<String> variables = new ArrayList<>();
        
        QueryResult result = executeQuery("SHOW VARIABLES");
        
        if (result.isSuccess() && result.hasData()) {
            for (Map<String, Object> row : result.getData()) {
                String variableName = row.get("Variable_name").toString();
                String variableValue = row.get("Value").toString();
                variables.add(variableName + " = " + variableValue);
            }
        }
        
        return variables;
    }
    
    @Override
    public void setMaxConnections(int max) {
        this.maxConnections = max;
        if (dataSource instanceof HikariDataSource) {
            HikariDataSource hikariDataSource = (HikariDataSource) dataSource;
            hikariDataSource.setMaximumPoolSize(max);
        }
    }
    
    @Override
    public boolean disconnect() {
        try {
            if (dedicatedConnection != null && !dedicatedConnection.isClosed()) {
                dedicatedConnection.close();
            }
            
            if (dataSource instanceof HikariDataSource) {
                ((HikariDataSource) dataSource).close();
            }
            
            // Disconnect SSH tunnel if active
            if (sshTunnelManager != null && sshTunnelManager.isConnected()) {
                sshTunnelManager.disconnect();
                if (currentConfig != null && currentConfig.getSshConfig() != null) {
                    sshTunnelFactory.releaseTunnelManager(currentConfig.getSshConfig());
                }
                sshTunnelManager = null;
            }
            
            executorService.shutdown();
            connectionMap.clear();
            currentConfig = null;
            
            return true;
        } catch (Exception e) {
            logger.error("Error during disconnection", e);
            return false;
        }
    }
    
    @Override
    public boolean isConnected() {
        try {
            boolean dbConnected = dataSource != null && dataSource.getConnection().isValid(5);
            boolean sshConnected = true; // Assume SSH is connected if not needed
            
            if (currentConfig != null && currentConfig.isUseSSHTunnel()) {
                sshConnected = sshTunnelManager != null && sshTunnelManager.isConnected();
            }
            
            return dbConnected && sshConnected;
        } catch (SQLException e) {
            return false;
        }
    }
    
    @Override
    public Connection getConnection() {
        try {
            return dataSource.getConnection();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get connection", e);
        }
    }
    
    @Override
    public boolean testConnection(ConnectionConfig config) throws Exception {
        logger.debug("Testing connection to: {}:{} (Database: {})", 
            config.getHost(), config.getPort(), 
            config.getDatabase() != null ? config.getDatabase() : "none");
        
        // Test SSH connection first if needed
        if (config.isUseSSHTunnel() && config.getSshConfig() != null) {
            logger.debug("Testing SSH tunnel to {}@{}:{}", 
                config.getSshConfig().getSshUsername(), 
                config.getSshConfig().getSshHost(), 
                config.getSshConfig().getSshPort());
            
            // Test SSH connection using factory
            if (!sshTunnelFactory.testConnection(config.getSshConfig())) {
                throw new Exception("SSH connection test failed");
            }
            
            logger.info("SSH connection test successful");
            
            // Create a temporary SSH tunnel for testing MySQL connection
            SSHTunnelManager testTunnel = sshTunnelFactory.createTunnelManager(config.getSshConfig());
            try {
                if (!testTunnel.connect()) {
                    throw new Exception("Failed to establish SSH tunnel for testing");
                }
                
                // Test MySQL connection through the tunnel
                String testUrl = String.format("jdbc:mysql://127.0.0.1:%d", testTunnel.getLocalPort());
                if (config.getDatabase() != null && !config.getDatabase().trim().isEmpty()) {
                    testUrl += "/" + config.getDatabase();
                }
                
                Properties connectionProps = new Properties();
                connectionProps.put("user", config.getUsername());
                connectionProps.put("password", config.getPassword());
                connectionProps.put("connectTimeout", String.valueOf(config.getTimeout() * 1000));
                connectionProps.put("socketTimeout", String.valueOf(config.getTimeout() * 1000));
                
                if (config.isUseSSL()) {
                    connectionProps.put("useSSL", "true");
                } else {
                    connectionProps.put("useSSL", "false");
                }
                
                connectionProps.put("allowPublicKeyRetrieval", "true");
                connectionProps.put("serverTimezone", "UTC");
                
                try (Connection conn = DriverManager.getConnection(testUrl, connectionProps)) {
                    boolean isValid = conn.isValid(5);
                    
                    if (isValid) {
                        logger.info("MySQL connection test successful through SSH tunnel");
                        
                        // If a database was specified, verify we can access it
                        if (config.getDatabase() != null && !config.getDatabase().trim().isEmpty()) {
                            try (Statement stmt = conn.createStatement();
                                 ResultSet rs = stmt.executeQuery("SELECT DATABASE()")) {
                                if (rs.next()) {
                                    String currentDb = rs.getString(1);
                                    if (currentDb != null && currentDb.equalsIgnoreCase(config.getDatabase())) {
                                        logger.debug("Successfully connected to database: {}", config.getDatabase());
                                    } else {
                                        logger.warn("Connected but to different database. Expected: {}, Actual: {}", 
                                            config.getDatabase(), currentDb);
                                    }
                                }
                            }
                        }
                    }
                    
                    return isValid;
                }
                
            } finally {
                if (testTunnel != null) {
                    testTunnel.disconnect();
                }
            }
        } else {
            // Regular connection test without SSH
            String testUrl = config.getConnectionString();
            Properties connectionProps = new Properties();
            connectionProps.put("user", config.getUsername());
            connectionProps.put("password", config.getPassword());
            connectionProps.put("connectTimeout", String.valueOf(config.getTimeout() * 1000));
            connectionProps.put("socketTimeout", String.valueOf(config.getTimeout() * 1000));
            
            if (config.isUseSSL()) {
                connectionProps.put("useSSL", "true");
            } else {
                connectionProps.put("useSSL", "false");
            }
            
            connectionProps.put("allowPublicKeyRetrieval", "true");
            connectionProps.put("serverTimezone", "UTC");
            
            try (Connection conn = DriverManager.getConnection(testUrl, connectionProps)) {
                boolean isValid = conn.isValid(5);
                
                if (isValid) {
                    logger.info("Connection test successful to {}:{}", 
                        config.getHost(), config.getPort());
                    
                    if (config.getDatabase() != null && !config.getDatabase().trim().isEmpty()) {
                        try (Statement stmt = conn.createStatement();
                             ResultSet rs = stmt.executeQuery("SELECT DATABASE()")) {
                            if (rs.next()) {
                                String currentDb = rs.getString(1);
                                if (currentDb != null && currentDb.equalsIgnoreCase(config.getDatabase())) {
                                    logger.debug("Successfully connected to database: {}", config.getDatabase());
                                } else {
                                    logger.warn("Connected but to different database. Expected: {}, Actual: {}", 
                                        config.getDatabase(), currentDb);
                                }
                            }
                        }
                    }
                }
                
                return isValid;
            } catch (SQLException e) {
                logger.error("Connection test failed to {}:{} - {}", 
                    config.getHost(), config.getPort(), e.getMessage());
                throw e;
            }
        }
    }
    
    @Override
    public boolean testConnection() throws Exception {
        if (currentConfig == null) {
            return false;
        }
        return testConnection(currentConfig);
    }
    
    // Additional getters and setters
    @Override
    public ConnectionConfig getCurrentConfig() {
        return currentConfig;
    }
    
    @Override
    public int getActiveConnections() {
        return activeConnections.get();
    }
    
    @Override
    public int getIdleConnections() {
        if (dataSource instanceof HikariDataSource) {
            return ((HikariDataSource) dataSource).getHikariPoolMXBean().getIdleConnections();
        }
        return 0;
    }
    
    // SSH tunnel status
    public boolean isSshTunnelActive() {
        return sshTunnelManager != null && sshTunnelManager.isConnected();
    }
    
    public Map<String, Object> getSshTunnelStatus() {
        if (sshTunnelManager != null) {
            return sshTunnelManager.getStatus();
        }
        return new HashMap<>();
    }
    
    // Additional helper methods
    
    @Override
    public int[] executeBatch(List<String> sqlStatements) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            
            for (String sql : sqlStatements) {
                stmt.addBatch(sql);
            }
            
            return stmt.executeBatch();
        }
    }
    
    /**
     * Gets foreign key relationships for a table
     */
    @Override
    public List<Map<String, Object>> getForeignKeys(String tableName) {
        List<Map<String, Object>> foreignKeys = new ArrayList<>();
        
        String query = String.format(
            "SELECT CONSTRAINT_NAME, COLUMN_NAME, REFERENCED_TABLE_NAME, " +
            "REFERENCED_COLUMN_NAME " +
            "FROM information_schema.KEY_COLUMN_USAGE " +
            "WHERE TABLE_SCHEMA = DATABASE() " +
            "AND TABLE_NAME = '%s' " +
            "AND REFERENCED_TABLE_NAME IS NOT NULL " +
            "ORDER BY ORDINAL_POSITION",
            tableName
        );
        
        QueryResult result = executeQuery(query);
        
        if (result.isSuccess() && result.hasData()) {
            foreignKeys = result.getData();
        }
        
        return foreignKeys;
    }
    
    /**
     * Gets table constraints
     */
    @Override
    public List<Map<String, Object>> getConstraints(String tableName) {
        List<Map<String, Object>> constraints = new ArrayList<>();
        
        String query = String.format(
            "SELECT CONSTRAINT_NAME, CONSTRAINT_TYPE " +
            "FROM information_schema.TABLE_CONSTRAINTS " +
            "WHERE TABLE_SCHEMA = DATABASE() " +
            "AND TABLE_NAME = '%s'",
            tableName
        );
        
        QueryResult result = executeQuery(query);
        
        if (result.isSuccess() && result.hasData()) {
            constraints = result.getData();
        }
        
        return constraints;
    }
    
    /**
     * Executes a stored procedure
     */
    @Override
    public QueryResult executeStoredProcedure(String procedureName, List<Object> parameters) {
        QueryResult result = new QueryResult();
        long startTime = System.currentTimeMillis();
        
        StringBuilder sql = new StringBuilder("CALL ").append(procedureName).append("(");
        
        if (parameters != null && !parameters.isEmpty()) {
            for (int i = 0; i < parameters.size(); i++) {
                sql.append("?");
                if (i < parameters.size() - 1) {
                    sql.append(", ");
                }
            }
        }
        sql.append(")");
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql.toString())) {
            
            activeConnections.incrementAndGet();
            
            // Set parameters
            if (parameters != null) {
                for (int i = 0; i < parameters.size(); i++) {
                    pstmt.setObject(i + 1, parameters.get(i));
                }
            }
            
            boolean isResultSet = pstmt.execute();
            
            if (isResultSet) {
                try (ResultSet rs = pstmt.getResultSet()) {
                    result.setData(convertResultSetToList(rs));
                    result.setColumns(getColumnNames(rs));
                }
                result.setAffectedRows(0);
            } else {
                result.setAffectedRows(pstmt.getUpdateCount());
            }
            
            result.setSuccess(true);
            result.setMessage("Stored procedure executed successfully");
            
        } catch (SQLException e) {
            result.setSuccess(false);
            result.setMessage(e.getMessage());
            result.setError(e);
        } finally {
            activeConnections.decrementAndGet();
            result.setQueryTime(System.currentTimeMillis() - startTime);
        }
        
        return result;
    }
    
    /**
     * Gets query execution plan (EXPLAIN)
     */
    @Override
    public QueryResult explainQuery(String sql) {
        return executeQuery("EXPLAIN " + sql);
    }
    
    /**
     * Checks if a table exists
     */
    @Override
    public boolean tableExists(String tableName) {
        String query = String.format(
            "SELECT COUNT(*) as count FROM information_schema.TABLES " +
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '%s'",
            tableName
        );
        
        QueryResult result = executeQuery(query);
        
        if (result.isSuccess() && result.hasData()) {
            Map<String, Object> row = result.getData().get(0);
            return Long.parseLong(row.get("count").toString()) > 0;
        }
        
        return false;
    }
    
    /**
     * Gets database size in MB
     */
    @Override
    public double getDatabaseSize() {
        String query = "SELECT " +
                      "ROUND(SUM(data_length + index_length) / 1024 / 1024, 2) as size_mb " +
                      "FROM information_schema.TABLES " +
                      "WHERE TABLE_SCHEMA = DATABASE()";
        
        QueryResult result = executeQuery(query);
        
        if (result.isSuccess() && result.hasData()) {
            Map<String, Object> row = result.getData().get(0);
            return Double.parseDouble(row.get("size_mb").toString());
        }
        
        return 0.0;
    }
    
    /**
     * Optimizes a table
     */
    @Override
    public boolean optimizeTable(String tableName) {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("OPTIMIZE TABLE `" + tableName + "`");
            return true;
        } catch (SQLException e) {
            logger.error("Failed to optimize table: {}", tableName, e);
            return false;
        }
    }
    
    /**
     * Repairs a table
     */
    @Override
    public boolean repairTable(String tableName) {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("REPAIR TABLE `" + tableName + "`");
            return true;
        } catch (SQLException e) {
            logger.error("Failed to repair table: {}", tableName, e);
            return false;
        }
    }
    
    /**
     * Checks table status
     */
    @Override
    public Map<String, Object> getTableStatus(String tableName) {
        Map<String, Object> status = new HashMap<>();
        
        String query = String.format("SHOW TABLE STATUS LIKE '%s'", tableName);
        QueryResult result = executeQuery(query);
        
        if (result.isSuccess() && result.hasData()) {
            status = result.getData().get(0);
        }
        
        return status;
    }
    
    /**
     * Gets process list
     */
    @Override
    public List<Map<String, Object>> getProcessList() {
        List<Map<String, Object>> processList = new ArrayList<>();
        
        QueryResult result = executeQuery("SHOW PROCESSLIST");
        
        if (result.isSuccess() && result.hasData()) {
            processList = result.getData();
        }
        
        return processList;
    }
    
    /**
     * Kills a MySQL process
     */
    @Override
    public boolean killProcess(int processId) {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("KILL " + processId);
            return true;
        } catch (SQLException e) {
            logger.error("Failed to kill process: {}", processId, e);
            return false;
        }
    }
    
    /**
     * Flushes privileges
     */
    @Override
    public boolean flushPrivileges() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("FLUSH PRIVILEGES");
            return true;
        } catch (SQLException e) {
            logger.error("Failed to flush privileges", e);
            return false;
        }
    }
    
    /**
     * Gets character set and collation information
     */
    @Override
    public Map<String, String> getCharsetInfo() {
        Map<String, String> charsetInfo = new HashMap<>();
        
        QueryResult result = executeQuery("SHOW VARIABLES LIKE 'character_set_%'");
        if (result.isSuccess() && result.hasData()) {
            for (Map<String, Object> row : result.getData()) {
                charsetInfo.put(row.get("Variable_name").toString(), 
                               row.get("Value").toString());
            }
        }
        
        return charsetInfo;
    }
    
    @PreDestroy
    public void destroy() {
        disconnect();
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();
            try {
                if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                    executorService.shutdownNow();
                }
            } catch (InterruptedException e) {
                executorService.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        // Shutdown SSH tunnel factory
        if (sshTunnelFactory != null) {
            sshTunnelFactory.shutdown();
        }
    }
}