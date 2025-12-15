package org.flexitech.framework.products.fx_mysql_workbench.models.ui;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class TableChange {
 private String id;
 private String sql;
 private String tableName;
 private String databaseName;
 private String changeType; // "UPDATE", "INSERT", "DELETE"
 private Map<String, Object> originalRowData;
 private Map<String, Object> newRowData;
 private Date timestamp;
 
 public TableChange(String sql, String tableName, String databaseName, String changeType, 
                   Map<String, Object> originalRowData, Map<String, Object> newRowData) {
     this.id = UUID.randomUUID().toString();
     this.sql = sql;
     this.tableName = tableName;
     this.databaseName = databaseName;
     this.changeType = changeType;
     this.originalRowData = originalRowData != null ? new HashMap<>(originalRowData) : null;
     this.newRowData = newRowData != null ? new HashMap<>(newRowData) : null;
     this.timestamp = new Date();
 }
 
 // Getters and setters
 public String getId() { return id; }
 public String getSql() { return sql; }
 public String getTableName() { return tableName; }
 public String getDatabaseName() { return databaseName; }
 public String getChangeType() { return changeType; }
 public Map<String, Object> getOriginalRowData() { return originalRowData; }
 public Map<String, Object> getNewRowData() { return newRowData; }
 public Date getTimestamp() { return timestamp; }
 
 @Override
 public String toString() {
     return changeType + " - " + sql;
 }
}
