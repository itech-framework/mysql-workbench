package org.flexitech.framework.products.fx_mysql_workbench.utils;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.flexitech.framework.products.fx_mysql_workbench.models.TableMetadata;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import io.github.itech_framework.core.utils.validator.CommonValidator;
import javafx.scene.control.TableView;

public class SQLGenerationUtils {
    
    private static final SQLQueryGenerator sqlGenerator = new SQLQueryGenerator();
    
    /**
     * Generate UPDATE SQL for a single cell change
     * @param databaseName TODO
     */
    public static String generateUpdateSQL(String databaseName, String tableName, 
                                         String columnName, Object newValue,
                                         Map<String, Object> rowData, String primaryKey, List<String> allColumns) {
        // Build WHERE clause using primary key
        String whereClause = buildWhereClause(rowData, primaryKey, allColumns);
        
        // Create SET clause
        Map<String, Object> setValues = new HashMap<>();
        setValues.put(columnName, newValue);
        
        return sqlGenerator.update(databaseName, tableName, setValues, whereClause);
    }
    
    /**
     * Generate INSERT SQL for a new row
     */
    public static String generateInsertSQL(String tableName, Map<String, Object> rowData) {
        // Remove any metadata columns
        Map<String, Object> cleanData = new HashMap<>();
        for (Map.Entry<String, Object> entry : rowData.entrySet()) {
            if (!entry.getKey().startsWith("_")) {
                cleanData.put(entry.getKey(), entry.getValue());
            }
        }
        
        return sqlGenerator.insert(tableName, cleanData);
    }
    
    /**
     * Generate DELETE SQL for a row
     * @param databaseName TODO
     */
    public static String generateDeleteSQL(String databaseName, String tableName,
                                         Map<String, Object> rowData, String primaryKey, List<String> allColumns) {
        String whereClause = buildWhereClause(rowData, primaryKey, allColumns);
        return sqlGenerator.delete(databaseName, tableName, whereClause);
    }
    
    /**
     * Generate multiple UPDATE SQL for batch changes
     */
    @SuppressWarnings("unchecked")
	public static List<String> generateBatchUpdateSQL(String tableName, 
                                                     List<Map<String, Object>> changes,
                                                     String primaryKey, List<String> allColumns) {
        List<String> sqlList = new ArrayList<>();
        
        for (Map<String, Object> change : changes) {
            String columnName = (String) change.get("column");
            Object newValue = change.get("newValue");
            Map<String, Object> rowData = (Map<String, Object>) change.get("rowData");
            
            String sql = generateUpdateSQL(null, tableName, columnName, newValue, rowData, primaryKey, allColumns);
            sqlList.add(sql);
        }
        
        return sqlList;
    }
    
    /**
     * Generate ALTER TABLE SQL for schema changes
     */
    public static String generateAlterTableSQL(String tableName, List<ColumnChange> changes) {
        StringBuilder sql = new StringBuilder();
        
        for (ColumnChange change : changes) {
            switch (change.getChangeType()) {
                case ADD:
                    sql.append(sqlGenerator.addColumn(tableName, change.getColumnDefinition()))
                       .append("\n");
                    break;
                case MODIFY:
                    sql.append(sqlGenerator.modifyColumn(tableName, change.getColumnDefinition()))
                       .append("\n");
                    break;
                case DROP:
                    sql.append(sqlGenerator.dropColumn(tableName, change.getColumnName()))
                       .append("\n");
                    break;
                case RENAME:
                    // Note: SQLQueryGenerator doesn't have rename column, so we add it
                    sql.append(generateRenameColumnSQL(tableName, change.getOldColumnName(), 
                                                      change.getNewColumnName()))
                       .append("\n");
                    break;
            }
        }
        
        return sql.toString();
    }
    
    private static String generateRenameColumnSQL(String tableName, String oldName, String newName) {
        return "ALTER TABLE `" + tableName + "` CHANGE COLUMN `" + oldName + "` `" + newName + "`;";
    }
    
    /**
     * Build WHERE clause for UPDATE/DELETE using primary key
     */
    private static String buildWhereClause(Map<String, Object> rowData, String primaryKey, 
                                          List<String> allColumns) {
        if (primaryKey != null && !primaryKey.isEmpty() && rowData.containsKey(primaryKey)) {
            return "`" + primaryKey + "` = " + formatValueForWhere(rowData.get(primaryKey));
        }
        
        // If no single primary key, try to use all columns for unique identification
        StringBuilder where = new StringBuilder();
        if(CommonValidator.validList(allColumns))
        for (String column : allColumns) {
            if (rowData.containsKey(column) && rowData.get(column) != null) {
                if (where.length() > 0) {
                    where.append(" AND ");
                }
                where.append("`").append(column).append("` = ")
                     .append(formatValueForWhere(rowData.get(column)));
            }
        }
        
        return where.toString();
    }
    
    private static String formatValueForWhere(Object value) {
        if (value == null) {
            return "NULL";
        }
        
        if (value instanceof String) {
            return "'" + escapeSQL((String) value) + "'";
        } else if (value instanceof Number) {
            return value.toString();
        } else if (value instanceof Boolean) {
            return (Boolean) value ? "1" : "0";
        } else {
            return "'" + escapeSQL(value.toString()) + "'";
        }
    }
    
    public static String exportToCSV(TableView<Map<String, Object>> table, File file, TableMetadata metadata) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            // Write header
            writer.write(String.join(",", metadata.getColumnNames()));
            writer.newLine();
            
            // Write data
            for (Map<String, Object> row : table.getItems()) {
                List<String> values = new ArrayList<>();
                for (String column : metadata.getColumnNames()) {
                    Object value = row.get(column);
                    String strValue = value != null ? value.toString() : "";
                    // Escape commas and quotes
                    if (strValue.contains(",") || strValue.contains("\"")) {
                        strValue = "\"" + strValue.replace("\"", "\"\"") + "\"";
                    }
                    values.add(strValue);
                }
                writer.write(String.join(",", values));
                writer.newLine();
            }
        }
        return "CSV export successful";
    }

    public static String exportToJSON(TableView<Map<String, Object>> table, File file, TableMetadata metadata) throws IOException {
        List<Map<String, Object>> data = new ArrayList<>();
        
        for (Map<String, Object> row : table.getItems()) {
            Map<String, Object> cleanRow = new HashMap<>();
            for (String column : metadata.getColumnNames()) {
                cleanRow.put(column, row.get(column));
            }
            data.add(cleanRow);
        }
        
        ObjectMapper mapper = new ObjectMapper();
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        mapper.writeValue(file, data);
        
        return "JSON export successful";
    }

    public static String exportToSQL(TableView<Map<String, Object>> table, File file, TableMetadata metadata) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("-- SQL Export for table: " + metadata.getTableName());
            writer.newLine();
            writer.write("-- Exported at: " + new java.util.Date());
            writer.newLine();
            writer.newLine();
            
            for (Map<String, Object> row : table.getItems()) {
                Map<String, Object> cleanData = new HashMap<>();
                for (String column : metadata.getColumnNames()) {
                    if (row.get(column) != null && !row.get(column).toString().isEmpty()) {
                        cleanData.put(column, row.get(column));
                    }
                }
                
                if (!cleanData.isEmpty()) {
                    String insertSQL = SQLGenerationUtils.generateInsertSQL(metadata.getTableName(), cleanData);
                    writer.write(insertSQL);
                    writer.newLine();
                }
            }
        }
        return "SQL export successful";
    }
    
    private static String escapeSQL(String str) {
        return str.replace("'", "''")
                  .replace("\\", "\\\\");
    }
    
    // Supporting classes
    public static class ColumnChange {
        public enum ChangeType { ADD, MODIFY, DROP, RENAME }
        
        private ChangeType changeType;
        private SQLQueryGenerator.ColumnDefinition columnDefinition;
        private String columnName;
        private String oldColumnName;
        private String newColumnName;
        
        // Getters and setters
        public ChangeType getChangeType() { return changeType; }
        public void setChangeType(ChangeType changeType) { this.changeType = changeType; }
        
        public SQLQueryGenerator.ColumnDefinition getColumnDefinition() { return columnDefinition; }
        public void setColumnDefinition(SQLQueryGenerator.ColumnDefinition columnDefinition) { 
            this.columnDefinition = columnDefinition; 
        }
        
        public String getColumnName() { return columnName; }
        public void setColumnName(String columnName) { this.columnName = columnName; }
        
        public String getOldColumnName() { return oldColumnName; }
        public void setOldColumnName(String oldColumnName) { this.oldColumnName = oldColumnName; }
        
        public String getNewColumnName() { return newColumnName; }
        public void setNewColumnName(String newColumnName) { this.newColumnName = newColumnName; }
    }
}