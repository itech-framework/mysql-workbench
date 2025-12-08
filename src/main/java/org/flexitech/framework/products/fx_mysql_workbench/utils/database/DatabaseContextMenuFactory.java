package org.flexitech.framework.products.fx_mysql_workbench.utils.database;

import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseView;

import javafx.beans.property.StringProperty;
//DatabaseContextMenuFactory.java
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TreeItem;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import lombok.Getter;

@Getter
public class DatabaseContextMenuFactory {

	private final DatabaseActionHandler actionHandler;
	private final StringProperty currentDatabaseName;
	private final StringProperty usedDatabaseName;

	public DatabaseContextMenuFactory(DatabaseActionHandler actionHandler, StringProperty currentDatabaseName, StringProperty usedDatabaseName) {
		this.actionHandler = actionHandler;
		this.currentDatabaseName = currentDatabaseName;
		this.usedDatabaseName = usedDatabaseName;
	}

	public ContextMenu createContextMenu(DatabaseView item, TreeItem<DatabaseView> treeItem) {
		if (item == null)
			return null;

		return switch (item.getType()) {
		case DATABASE -> createDatabaseContextMenu(item, treeItem);
		case TABLE -> createTableContextMenu(item, treeItem);
		case VIEW -> createViewContextMenu(item, treeItem);
		default -> createDefaultContextMenu(item, treeItem);
		};
	}

	private ContextMenu createDatabaseContextMenu(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		ContextMenu menu = new ContextMenu();

		// Use Database Menu Item (with checkmark if currently used)
		MenuItem useDatabaseItem = new MenuItem();
		if (database.getName().equals(usedDatabaseName.get())) {
			useDatabaseItem.setText("Currently Using");
			useDatabaseItem.setDisable(true);
		} else {
			useDatabaseItem.setText("Use Database");
			useDatabaseItem.setOnAction(e -> actionHandler.onUseDatabase(database, treeItem));
		}

		// New Query
		MenuItem newQueryItem = new MenuItem("New Query");
		newQueryItem.setOnAction(e -> actionHandler.onNewQuery(database, treeItem));

		// Separator
		SeparatorMenuItem separator1 = new SeparatorMenuItem();

		// Create Submenu
		Menu createMenu = new Menu("Create");
		MenuItem createTableItem = new MenuItem("Table...");
		MenuItem createViewItem = new MenuItem("View...");
		MenuItem createProcedureItem = new MenuItem("Stored Procedure...");

		createTableItem.setOnAction(e -> actionHandler.onCreateTable(database, treeItem));
		createViewItem.setOnAction(e -> actionHandler.onCreateView(database, treeItem));
		createProcedureItem.setOnAction(e -> actionHandler.onCreateProcedure(database, treeItem));

		createMenu.getItems().addAll(createTableItem, createViewItem, createProcedureItem);

		// Separator
		SeparatorMenuItem separator2 = new SeparatorMenuItem();

		// Backup/Restore
		MenuItem backupItem = new MenuItem("Backup...");
		MenuItem restoreItem = new MenuItem("Restore...");

		backupItem.setOnAction(e -> actionHandler.onBackupDatabase(database, treeItem));
		restoreItem.setOnAction(e -> actionHandler.onRestoreDatabase(database, treeItem));

		// Separator
		SeparatorMenuItem separator3 = new SeparatorMenuItem();

		// Properties
		MenuItem propertiesItem = new MenuItem("Properties");
		propertiesItem.setOnAction(e -> actionHandler.onDatabaseProperties(database, treeItem));

		// Separator
		SeparatorMenuItem separator4 = new SeparatorMenuItem();

		// Refresh
		MenuItem refreshItem = new MenuItem("Refresh");
		refreshItem.setOnAction(e -> actionHandler.onRefreshDatabase(database, treeItem));

		// Add all items to menu
		menu.getItems().addAll(useDatabaseItem, newQueryItem, separator1, createMenu, separator2, backupItem,
				restoreItem, separator3, propertiesItem, separator4, refreshItem);

		return menu;
	}

	private ContextMenu createTableContextMenu(DatabaseView table, TreeItem<DatabaseView> treeItem) {
		ContextMenu menu = new ContextMenu();

		// Query Actions
		MenuItem openItem = new MenuItem("Open Table");
		openItem.setOnAction(e -> actionHandler.onOpenTable(table, treeItem));

		MenuItem select1000Item = new MenuItem("Select Top 1000 Rows");
		select1000Item.setOnAction(e -> actionHandler.onSelectTopRows(table, treeItem, 1000));

		MenuItem selectAllItem = new MenuItem("Select All Rows");
		selectAllItem.setOnAction(e -> actionHandler.onSelectTopRows(table, treeItem, -1));

		// Separator
		SeparatorMenuItem separator1 = new SeparatorMenuItem();

		// Design Actions
		MenuItem designItem = new MenuItem("Design");
		designItem.setOnAction(e -> actionHandler.onDesignTable(table, treeItem));

		MenuItem editDataItem = new MenuItem("Edit Data");
		editDataItem.setOnAction(e -> actionHandler.onEditTableData(table, treeItem));

		// Separator
		SeparatorMenuItem separator2 = new SeparatorMenuItem();

		// Script Menu
		Menu scriptMenu = new Menu("Script Table as");
		MenuItem scriptCreateItem = new MenuItem("CREATE To");
		MenuItem scriptSelectItem = new MenuItem("SELECT To");
		MenuItem scriptInsertItem = new MenuItem("INSERT To");
		MenuItem scriptUpdateItem = new MenuItem("UPDATE To");
		MenuItem scriptDeleteItem = new MenuItem("DELETE To");
		MenuItem scriptDropItem = new MenuItem("DROP To");

		scriptCreateItem.setOnAction(e -> actionHandler.onScriptTable(table, treeItem, "CREATE"));
		scriptSelectItem.setOnAction(e -> actionHandler.onScriptTable(table, treeItem, "SELECT"));
		scriptInsertItem.setOnAction(e -> actionHandler.onScriptTable(table, treeItem, "INSERT"));
		scriptUpdateItem.setOnAction(e -> actionHandler.onScriptTable(table, treeItem, "UPDATE"));
		scriptDeleteItem.setOnAction(e -> actionHandler.onScriptTable(table, treeItem, "DELETE"));
		scriptDropItem.setOnAction(e -> actionHandler.onScriptTable(table, treeItem, "DROP"));

		scriptMenu.getItems().addAll(scriptCreateItem, scriptSelectItem, scriptInsertItem, scriptUpdateItem,
				scriptDeleteItem, scriptDropItem);

		// Export Menu
		Menu exportMenu = new Menu("Export Data");
		MenuItem exportCSVItem = new MenuItem("Export to CSV");
		MenuItem exportExcelItem = new MenuItem("Export to Excel");
		MenuItem exportJSONItem = new MenuItem("Export to JSON");

		exportCSVItem.setOnAction(e -> actionHandler.onExportTable(table, treeItem, "CSV"));
		exportExcelItem.setOnAction(e -> actionHandler.onExportTable(table, treeItem, "Excel"));
		exportJSONItem.setOnAction(e -> actionHandler.onExportTable(table, treeItem, "JSON"));

		exportMenu.getItems().addAll(exportCSVItem, exportExcelItem, exportJSONItem);

		// Separator
		SeparatorMenuItem separator3 = new SeparatorMenuItem();

		// Copy Actions
		MenuItem copyTableNameItem = new MenuItem("Copy Table Name");
		copyTableNameItem.setOnAction(e -> {
			actionHandler.onCopyTableName(table, treeItem);

			// Also copy to clipboard
			Clipboard clipboard = Clipboard.getSystemClipboard();
			ClipboardContent content = new ClipboardContent();
			content.putString(table.getName());
			clipboard.setContent(content);
		});

		// Separator
		SeparatorMenuItem separator4 = new SeparatorMenuItem();

		// Management Actions
		MenuItem renameItem = new MenuItem("Rename...");
		renameItem.setOnAction(e -> actionHandler.onRenameTable(table, treeItem));

		MenuItem deleteItem = new MenuItem("Delete...");
		deleteItem.setOnAction(e -> actionHandler.onDeleteTable(table, treeItem));
		deleteItem.getStyleClass().add("danger-menu-item");

		// Separator
		SeparatorMenuItem separator5 = new SeparatorMenuItem();

		// Properties and Refresh
		MenuItem propertiesItem = new MenuItem("Properties");
		propertiesItem.setOnAction(e -> actionHandler.onShowProperties(table, treeItem));

		MenuItem refreshItem = new MenuItem("Refresh");
		refreshItem.setOnAction(e -> actionHandler.onRefreshTable(table, treeItem));

		// Add all items to menu
		menu.getItems().addAll(openItem, select1000Item, selectAllItem, separator1, designItem, editDataItem,
				separator2, scriptMenu, exportMenu, separator3, copyTableNameItem, separator4, renameItem, deleteItem,
				separator5, propertiesItem, refreshItem);

		return menu;
	}

	private ContextMenu createViewContextMenu(DatabaseView view, TreeItem<DatabaseView> treeItem) {
		ContextMenu menu = new ContextMenu();

		MenuItem openItem = new MenuItem("Open View");
		MenuItem designItem = new MenuItem("Design");
		MenuItem scriptItem = new MenuItem("Script View");
		MenuItem refreshItem = new MenuItem("Refresh");

		menu.getItems().addAll(openItem, designItem, new SeparatorMenuItem(), scriptItem, refreshItem);

		return menu;
	}

	/*
	 * private ContextMenu createSchemaContextMenu(DatabaseView schema,
	 * TreeItem<DatabaseView> treeItem) { ContextMenu menu = new ContextMenu();
	 * 
	 * MenuItem createTableItem = new MenuItem("Create Table...");
	 * createTableItem.setOnAction(e -> actionHandler.onCreateInSchema(schema,
	 * treeItem, "TABLE"));
	 * 
	 * MenuItem createViewItem = new MenuItem("Create View...");
	 * createViewItem.setOnAction(e -> actionHandler.onCreateInSchema(schema,
	 * treeItem, "VIEW"));
	 * 
	 * MenuItem refreshItem = new MenuItem("Refresh"); refreshItem.setOnAction(e ->
	 * actionHandler.onRefreshSchema(schema, treeItem));
	 * 
	 * menu.getItems().addAll(createTableItem, createViewItem, new
	 * SeparatorMenuItem(), refreshItem);
	 * 
	 * return menu; }
	 * 
	 * private ContextMenu createFolderContextMenu(DatabaseView folder,
	 * TreeItem<DatabaseView> treeItem) { ContextMenu menu = new ContextMenu();
	 * 
	 * // Determine what type of folder this is and create appropriate items String
	 * folderName = folder.getName(); if (folderName.equals("Tables") ||
	 * folderName.equals("Views") || folderName.equals("Procedures") ||
	 * folderName.equals("Functions")) {
	 * 
	 * String itemType = folderName.substring(0, folderName.length() - 1); // Remove
	 * 's' MenuItem createItem = new MenuItem("Create " + itemType + "...");
	 * createItem.setOnAction(e -> actionHandler.onCreateInSchema(folder, treeItem,
	 * itemType));
	 * 
	 * MenuItem refreshItem = new MenuItem("Refresh"); refreshItem.setOnAction(e ->
	 * actionHandler.onRefreshSchema(folder, treeItem));
	 * 
	 * menu.getItems().addAll(createItem, new SeparatorMenuItem(), refreshItem); }
	 * 
	 * return menu; }
	 */
	private ContextMenu createDefaultContextMenu(DatabaseView item, TreeItem<DatabaseView> treeItem) {
		ContextMenu menu = new ContextMenu();

		MenuItem copyNameItem = new MenuItem("Copy Name");
		copyNameItem.setOnAction(e -> {
			actionHandler.onCopyName(item, treeItem);

			Clipboard clipboard = Clipboard.getSystemClipboard();
			ClipboardContent content = new ClipboardContent();
			content.putString(item.getName());
			clipboard.setContent(content);
		});

		MenuItem propertiesItem = new MenuItem("Properties");
		propertiesItem.setOnAction(e -> actionHandler.onShowProperties(item, treeItem));

		MenuItem refreshItem = new MenuItem("Refresh");
		refreshItem.setOnAction(e -> actionHandler.onRefreshItem(item, treeItem));

		menu.getItems().addAll(copyNameItem, new SeparatorMenuItem(), propertiesItem, refreshItem);

		return menu;
	}
}