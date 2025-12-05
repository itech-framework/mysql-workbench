package org.flexitech.framework.products.fx_mysql_workbench.models;

import org.flexitech.framework.products.fx_mysql_workbench.common.enums.DatabaseViewType;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DatabaseView {
	private DatabaseViewType type;
	private String name;
	
	public static DatabaseView placeholderView(String content) {
		return new DatabaseView(DatabaseViewType.PLACEHOLDER, content);
	}
}
