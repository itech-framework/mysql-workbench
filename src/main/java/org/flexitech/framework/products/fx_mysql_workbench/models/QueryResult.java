package org.flexitech.framework.products.fx_mysql_workbench.models;

import java.util.List;
import java.util.Map;

import lombok.Data;

@Data
public class QueryResult {
	private boolean success;
	private String message;
	private List<Map<String, Object>> data;
	private List<String> columns;
	private int affectedRows;
	private long queryTime;
	private Exception error;
	private List<String> warnings;

	private String databaseName;
	private String tableName;
    private String primaryKey;
    private List<ColumnInfo> columnInfos;
    private List<String> primaryKeyColumns;

    
	public boolean hasData() {
		return data != null && !data.isEmpty();
	}

	public int getColumnCount() {
		return columns != null ? columns.size() : 0;
	}

	public int getRowCount() {
		return data != null ? data.size() : 0;
	}
}
