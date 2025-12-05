package org.flexitech.framework.products.fx_mysql_workbench.utils.database;

import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseView;

//DatabaseActionHandler.java
import javafx.scene.control.TreeItem;

public interface DatabaseActionHandler {
 
 // Database Actions
 void onUseDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem);
 void onNewQuery(DatabaseView database, TreeItem<DatabaseView> treeItem);
 void onCreateTable(DatabaseView database, TreeItem<DatabaseView> treeItem);
 void onCreateView(DatabaseView database, TreeItem<DatabaseView> treeItem);
 void onCreateProcedure(DatabaseView database, TreeItem<DatabaseView> treeItem);
 void onBackupDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem);
 void onRestoreDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem);
 void onDatabaseProperties(DatabaseView database, TreeItem<DatabaseView> treeItem);
 void onRefreshDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem);
 
 // Table Actions
 void onOpenTable(DatabaseView table, TreeItem<DatabaseView> treeItem);
 void onSelectTopRows(DatabaseView table, TreeItem<DatabaseView> treeItem, int rowCount);
 void onDesignTable(DatabaseView table, TreeItem<DatabaseView> treeItem);
 void onEditTableData(DatabaseView table, TreeItem<DatabaseView> treeItem);
 void onScriptTable(DatabaseView table, TreeItem<DatabaseView> treeItem, String scriptType);
 void onRenameTable(DatabaseView table, TreeItem<DatabaseView> treeItem);
 void onDeleteTable(DatabaseView table, TreeItem<DatabaseView> treeItem);
 void onRefreshTable(DatabaseView table, TreeItem<DatabaseView> treeItem);
 void onCopyTableName(DatabaseView table, TreeItem<DatabaseView> treeItem);
 void onExportTable(DatabaseView table, TreeItem<DatabaseView> treeItem, String format);
 
 // Schema/Folder Actions
 void onCreateInSchema(DatabaseView schema, TreeItem<DatabaseView> treeItem, String itemType);
 void onRefreshSchema(DatabaseView schema, TreeItem<DatabaseView> treeItem);
 
 // Common Actions
 void onShowProperties(DatabaseView item, TreeItem<DatabaseView> treeItem);
 void onRefreshItem(DatabaseView item, TreeItem<DatabaseView> treeItem);
 void onCopyName(DatabaseView item, TreeItem<DatabaseView> treeItem);
}
