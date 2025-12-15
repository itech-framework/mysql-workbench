package org.flexitech.framework.products.fx_mysql_workbench.models;

import java.util.List;
import java.util.Map;

import lombok.Data;

@Data
public class TableMetadata {
    private List<String> columnNames;
    private Map<String, String> columnTypes;
    private String databaseName;
    private String tableName;
    private String primaryKey;
    private List<String> primaryKeyColumns;
    
    public TableMetadata(List<String> columnNames, Map<String, String> columnTypes, 
                        String tableName, String primaryKey) {
        this.columnNames = columnNames;
        this.columnTypes = columnTypes;
        this.tableName = tableName;
        this.primaryKey = primaryKey;
    }
    
    public TableMetadata(List<String> columnNames, Map<String, String> columnTypes, 
                        String tableName, List<String> primaryKeyColumns) {
        this.columnNames = columnNames;
        this.columnTypes = columnTypes;
        this.tableName = tableName;
        this.primaryKeyColumns = primaryKeyColumns;
    }
    
    public boolean hasPrimaryKey() {
        return (primaryKey != null && !primaryKey.isEmpty()) || 
               (primaryKeyColumns != null && !primaryKeyColumns.isEmpty());
    }
}