package org.flexitech.framework.products.fx_mysql_workbench.models.ui;

import org.flexitech.framework.products.fx_mysql_workbench.ui.components.RichQueryEditor;

import javafx.scene.control.Tab;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QueryTabModel {
	private String database;
	private String table;
	private String tabId;
	private Tab tab;
	private RichQueryEditor editor;
}
