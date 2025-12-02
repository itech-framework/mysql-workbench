package org.flexitech.framework.products.fx_mysql_workbench.models;

import java.util.List;
import java.util.Map;

import lombok.Data;

@Data
public class TableInfo {
	private String tableName;
    private List<Map<String, Object>> columns;
    private List<Map<String, Object>> indexes;
    private String createStatement;
    private long rowCount;
    private long sizeInBytes;
}
