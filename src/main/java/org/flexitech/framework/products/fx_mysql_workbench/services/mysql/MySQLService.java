package org.flexitech.framework.products.fx_mysql_workbench.services.mysql;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseObject;
import org.flexitech.framework.products.fx_mysql_workbench.models.QueryResult;
import org.flexitech.framework.products.fx_mysql_workbench.models.TableInfo;

public interface MySQLService {
    
    // Connection Management
    boolean connect(ConnectionConfig config);
    boolean disconnect();
    boolean isConnected();
    ConnectionConfig getCurrentConfig();
    Connection getConnection();
    
    // Database Operations
    List<String> getDatabases();
    boolean useDatabase(String databaseName);
    String getCurrentDatabase();
    
    // Query Execution
    QueryResult executeQuery(String sql);
    QueryResult executeQuery(String sql, List<Object> parameters);
    int executeUpdate(String sql);
    int executeUpdate(String sql, List<Object> parameters);
    CompletableFuture<QueryResult> executeQueryAsync(String sql);
    
    // Metadata Operations
    List<DatabaseObject> getTables();
    List<DatabaseObject> getViews();
    List<DatabaseObject> getStoredProcedures();
    List<DatabaseObject> getFunctions();
    
    // Table Operations
    TableInfo getTableInfo(String databaseName, String tableName);
    List<Map<String, Object>> getTableData(String tableName, int limit);
    List<Map<String, Object>> getTableData(String tableName, String whereClause, int limit);
    
    // Transaction Management
    void beginTransaction();
    void commitTransaction();
    void rollbackTransaction();
    boolean isAutoCommit();
    void setAutoCommit(boolean autoCommit);
    
    // Server Info
    Map<String, String> getServerInfo();
    List<String> getServerVariables();
    
    // Connection Pool Management
    void setMaxConnections(int max);
    int getActiveConnections();
    int getIdleConnections();
    
    // Connection Testing
    boolean testConnection(ConnectionConfig config) throws Exception;
    boolean testConnection() throws Exception;
    
    int[] executeBatch(List<String> sqlStatements) throws SQLException;

    List<Map<String, Object>> getForeignKeys(String tableName);

    List<Map<String, Object>> getConstraints(String tableName);

    QueryResult executeStoredProcedure(String procedureName, List<Object> parameters);

    QueryResult explainQuery(String sql);

    boolean tableExists(String tableName);

    double getDatabaseSize();

    boolean optimizeTable(String tableName);

    boolean repairTable(String tableName);

    Map<String, Object> getTableStatus(String tableName);

    List<Map<String, Object>> getProcessList();

    boolean killProcess(int processId);

    boolean flushPrivileges();

    Map<String, String> getCharsetInfo();

}