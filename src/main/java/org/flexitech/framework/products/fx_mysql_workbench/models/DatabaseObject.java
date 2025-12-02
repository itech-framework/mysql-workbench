package org.flexitech.framework.products.fx_mysql_workbench.models;

import lombok.Data;

@Data
public class DatabaseObject {
	private String name;
    private String type; // TABLE, VIEW, PROCEDURE, FUNCTION
    private String engine;
    private long rowCount;
    private String createTime;
    private String comment;
}
