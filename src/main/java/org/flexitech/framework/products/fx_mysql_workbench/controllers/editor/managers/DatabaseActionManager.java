package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.managers;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.common.QuadConsumer;
import org.flexitech.framework.products.fx_mysql_workbench.common.enums.DatabaseViewType;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseView;
import org.flexitech.framework.products.fx_mysql_workbench.models.QueryResult;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.utils.database.DatabaseActionHandler;

import javafx.application.Platform;
import javafx.beans.property.StringProperty;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.TreeItem;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

public class DatabaseActionManager implements DatabaseActionHandler {
    
    private final Logger logger = LogManager.getLogger(DatabaseActionManager.class);
    
    private final MySQLService mySQLService;
    private final StringProperty currentDatabaseName;
    private final StringProperty usedDatabaseName;
    
    private Consumer<String> statusUpdater;
    private Consumer<String> errorShower;
    private QuadConsumer<String, String, String, String> queryTabCreator;
    private BiConsumer<String, String> queryExecutor;
    private Function<TreeItem<DatabaseView>, String> databaseNameExtractor;
    
    public DatabaseActionManager(MySQLService mySQLService,
                                StringProperty currentDatabaseName,
                                StringProperty usedDatabaseName) {
        this.mySQLService = mySQLService;
        this.currentDatabaseName = currentDatabaseName;
        this.usedDatabaseName = usedDatabaseName;
    }
    
    public void setCallbacks(Consumer<String> statusUpdater,
                            Consumer<String> errorShower,
                            QuadConsumer<String, String, String, String> queryTabCreator,
                            BiConsumer<String, String> queryExecutor,
                            Function<TreeItem<DatabaseView>, String> databaseNameExtractor) {
        this.statusUpdater = statusUpdater;
        this.errorShower = errorShower;
        this.queryTabCreator = queryTabCreator;
        this.queryExecutor = queryExecutor;
        this.databaseNameExtractor = databaseNameExtractor;
    }
    
    @Override
    public void onUseDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem) {
        usedDatabaseName.set(database.getName());
        updateStatus("Now using database: " + database.getName());
    }
    
    @Override
    public void onNewQuery(DatabaseView database, TreeItem<DatabaseView> treeItem) {
        if (queryTabCreator != null) {
            queryTabCreator.accept("New Query", "", "","");
        }
        updateStatus("New query window ready for database: " + database.getName());
    }
    
    @Override
    public void onCreateTable(DatabaseView database, TreeItem<DatabaseView> treeItem) {
        updateStatus("Creating new table in database: " + database.getName());
        showCreateTableDialog(database);
    }
    
    @Override
    public void onCreateView(DatabaseView database, TreeItem<DatabaseView> treeItem) {
        updateStatus("Creating new view in database: " + database.getName());
        showCreateViewDialog(database);
    }
    
    @Override
    public void onCreateProcedure(DatabaseView database, TreeItem<DatabaseView> treeItem) {
        updateStatus("Creating new stored procedure in database: " + database.getName());
        showCreateProcedureDialog(database);
    }
    
    @Override
    public void onBackupDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem) {
        updateStatus("Starting backup for database: " + database.getName());
        showBackupDialog(database);
    }
    
    @Override
    public void onRestoreDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem) {
        updateStatus("Starting restore for database: " + database.getName());
        showRestoreDialog();
    }
    
    @Override
    public void onDatabaseProperties(DatabaseView database, TreeItem<DatabaseView> treeItem) {
        updateStatus("Showing properties for database: " + database.getName());
        showDatabasePropertiesDialog(database);
    }
    
    @Override
    public void onRefreshDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem) {
        updateStatus("Refreshing database: " + database.getName());
        refreshTreeItem(treeItem);
    }
    
    @Override
    public void onOpenTable(DatabaseView table, TreeItem<DatabaseView> treeItem) {
        String databaseName = getDatabaseNameFromTreeItem(treeItem);
        if (!validateDatabaseSelected(databaseName)) {
            return;
        }
        
        String query = "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "` LIMIT 1000";
        
        if (queryTabCreator != null) {
            queryTabCreator.accept(table.getName(), query, databaseName, table.getName());
        }
        
		/*
		 * if (queryExecutor != null) { queryExecutor.accept(query, ""); }
		 */
        
        updateStatus("Opened table: " + table.getName() + " from database: " + databaseName);
    }
    
    @Override
    public void onSelectTopRows(DatabaseView table, TreeItem<DatabaseView> treeItem, int rowCount) {
        String databaseName = getDatabaseNameFromTreeItem(treeItem);
        if (!validateDatabaseSelected(databaseName)) {
            return;
        }
        
        String query;
        if (rowCount == -1) {
            query = "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "`";
        } else {
            query = "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "` LIMIT " + rowCount;
        }
        
        if (queryTabCreator != null) {
            queryTabCreator.accept(table.getName() + " (Select)", query, databaseName, table.getName());
        }
        
        if (queryExecutor != null) {
            queryExecutor.accept(query, "");
        }
        
        updateStatus("Generated SELECT query for table: " + table.getName());
    }
    
    @Override
    public void onDesignTable(DatabaseView table, TreeItem<DatabaseView> treeItem) {
        String databaseName = getDatabaseNameFromTreeItem(treeItem);
        if (!validateDatabaseSelected(databaseName)) {
            return;
        }
        
        updateStatus("Opening designer for table: " + table.getName());
        
        String query = "SHOW CREATE TABLE `" + databaseName + "`.`" + table.getName() + "`";
        if (queryTabCreator != null) {
            queryTabCreator.accept("Design: " + table.getName(), query, databaseName, table.getName());
        }
        
        updateStatus("Table design opened for: " + table.getName());
    }
    
    @Override
    public void onEditTableData(DatabaseView table, TreeItem<DatabaseView> treeItem) {
        String databaseName = getDatabaseNameFromTreeItem(treeItem);
        if (!validateDatabaseSelected(databaseName)) {
            return;
        }
        
        updateStatus("Opening data editor for table: " + table.getName());
        
        String query = "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "` LIMIT 1000";
        if (queryTabCreator != null) {
            queryTabCreator.accept("Edit: " + table.getName(), query, databaseName, table.getName());
        }
        
        updateStatus("Data editor opened for table: " + table.getName());
    }
    
    @Override
    public void onScriptTable(DatabaseView table, TreeItem<DatabaseView> treeItem, String scriptType) {
        String databaseName = getDatabaseNameFromTreeItem(treeItem);
        if (!validateDatabaseSelected(databaseName)) {
            return;
        }
        
        String script = generateTableScript(table, databaseName, scriptType);
        
        if (queryTabCreator != null) {
            queryTabCreator.accept(table.getName() + " - " + scriptType, script, databaseName, table.getName());
        }
        
        updateStatus("Generated " + scriptType + " script for table: " + table.getName());
    }
    
    @Override
    public void onRenameTable(DatabaseView table, TreeItem<DatabaseView> treeItem) {
        String databaseName = getDatabaseNameFromTreeItem(treeItem);
        if (!validateDatabaseSelected(databaseName)) {
            return;
        }
        
        updateStatus("Renaming table: " + table.getName());
        
        TextInputDialog dialog = new TextInputDialog(table.getName());
        dialog.setTitle("Rename Table");
        dialog.setHeaderText("Enter new name for table: " + table.getName());
        dialog.setContentText("New table name:");
        
        dialog.showAndWait().ifPresent(newName -> {
            if (!newName.trim().isEmpty() && !newName.equals(table.getName())) {
                String renameQuery = "RENAME TABLE `" + databaseName + "`.`" + table.getName() + 
                                    "` TO `" + databaseName + "`.`" + newName + "`";
                
                // Execute rename query
                new Thread(() -> {
                    QueryResult result = mySQLService.executeQuery(renameQuery);
                    Platform.runLater(() -> {
                        if (result.isSuccess()) {
                            treeItem.getValue().setName(newName);
                            updateStatus("Table renamed successfully: " + newName);
                        } else {
                            if (errorShower != null) {
                                errorShower.accept("Failed to rename table: " + result.getMessage());
                            }
                        }
                    });
                }).start();
            }
        });
    }
    
    @Override
    public void onDeleteTable(DatabaseView table, TreeItem<DatabaseView> treeItem) {
        String databaseName = getDatabaseNameFromTreeItem(treeItem);
        if (!validateDatabaseSelected(databaseName)) {
            return;
        }
        
        updateStatus("Deleting table: " + table.getName());
        
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Delete Table");
        alert.setHeaderText("Delete Table: " + table.getName());
        alert.setContentText("Are you sure you want to delete this table?\n" + 
                            "Database: " + databaseName + "\n" + 
                            "This action cannot be undone!");
        
        alert.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                String deleteQuery = "DROP TABLE `" + databaseName + "`.`" + table.getName() + "`";
                
                new Thread(() -> {
                    QueryResult res = mySQLService.executeQuery(deleteQuery);
                    Platform.runLater(() -> {
                        if (res.isSuccess()) {
                            if (treeItem != null) {
                                TreeItem<DatabaseView> parent = treeItem.getParent();
                                if (parent != null) {
                                    parent.getChildren().remove(treeItem);
                                }
                            }
                            updateStatus("Table deleted successfully: " + table.getName());
                        } else {
                            if (errorShower != null) {
                                errorShower.accept("Failed to delete table: " + res.getMessage());
                            }
                        }
                    });
                }).start();
            }
        });
    }
    
    @Override
    public void onRefreshTable(DatabaseView table, TreeItem<DatabaseView> treeItem) {
        updateStatus("Refreshing table: " + table.getName());
        refreshTreeItem(treeItem);
    }
    
    @Override
    public void onCopyTableName(DatabaseView table, TreeItem<DatabaseView> treeItem) {
        copyToClipboard(table.getName());
        updateStatus("Copied table name: " + table.getName());
    }
    
    @Override
    public void onExportTable(DatabaseView table, TreeItem<DatabaseView> treeItem, String format) {
        updateStatus("Exporting table " + table.getName() + " to " + format + " format");
        showExportDialog(table, format);
    }
    
    @Override
    public void onCreateInSchema(DatabaseView schema, TreeItem<DatabaseView> treeItem, String itemType) {
        updateStatus("Creating new " + itemType + " in schema: " + schema.getName());
        
        if ("TABLE".equals(itemType)) {
            showCreateTableDialog(schema);
        } else if ("VIEW".equals(itemType)) {
            showCreateViewDialog(schema);
        }
    }
    
    @Override
    public void onRefreshSchema(DatabaseView schema, TreeItem<DatabaseView> treeItem) {
        updateStatus("Refreshing schema: " + schema.getName());
        refreshTreeItem(treeItem);
    }
    
    @Override
    public void onShowProperties(DatabaseView item, TreeItem<DatabaseView> treeItem) {
        updateStatus("Showing properties for: " + item.getName());
        showPropertiesDialog(item);
    }
    
    @Override
    public void onRefreshItem(DatabaseView item, TreeItem<DatabaseView> treeItem) {
        updateStatus("Refreshing: " + item.getName());
        refreshTreeItem(treeItem);
    }
    
    @Override
    public void onCopyName(DatabaseView item, TreeItem<DatabaseView> treeItem) {
        copyToClipboard(item.getName());
        updateStatus("Copied name: " + item.getName());
    }
    
    // Helper Methods
    
    private String getDatabaseNameFromTreeItem(TreeItem<DatabaseView> treeItem) {
        if (databaseNameExtractor != null) {
            return databaseNameExtractor.apply(treeItem);
        }
        
        // Fallback implementation
        TreeItem<DatabaseView> current = treeItem;
        while (current != null) {
            if (DatabaseViewType.DATABASE.equals(current.getValue().getType())) {
                return current.getValue().getName();
            }
            current = current.getParent();
        }
        return null;
    }
    
    private boolean validateDatabaseSelected(String databaseName) {
        if (databaseName == null || databaseName.isEmpty()) {
            if (errorShower != null) {
                errorShower.accept("No database selected. Please select a database first.");
            }
            return false;
        }
        return true;
    }
    
    private String generateTableScript(DatabaseView table, String databaseName, String scriptType) {
        switch (scriptType) {
            case "CREATE":
                return "SHOW CREATE TABLE `" + databaseName + "`.`" + table.getName() + "`;\n";
            case "SELECT":
                return "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "`;\n";
            case "INSERT":
                return "INSERT INTO `" + databaseName + "`.`" + table.getName() + "` (columns) VALUES (values);\n";
            case "UPDATE":
                return "UPDATE `" + databaseName + "`.`" + table.getName() + "` SET column = value WHERE condition;\n";
            case "DELETE":
                return "DELETE FROM `" + databaseName + "`.`" + table.getName() + "` WHERE condition;\n";
            case "DROP":
                return "DROP TABLE `" + databaseName + "`.`" + table.getName() + "`;\n";
            default:
                return "-- Script generation not implemented for type: " + scriptType;
        }
    }
    
    private void copyToClipboard(String text) {
        Clipboard clipboard = Clipboard.getSystemClipboard();
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        clipboard.setContent(content);
    }
    
    private void updateStatus(String message) {
        if (statusUpdater != null) {
            statusUpdater.accept(message);
        }
    }
    
    // Dialog methods (stubs - you would implement these)
    
    private void showCreateTableDialog(DatabaseView parent) {
        System.out.println("Showing create table dialog for: " + parent.getName());
        // Implementation would go here
    }
    
    private void showCreateViewDialog(DatabaseView parent) {
        System.out.println("Showing create view dialog for: " + parent.getName());
        // Implementation would go here
    }
    
    private void showCreateProcedureDialog(DatabaseView parent) {
        System.out.println("Showing create procedure dialog for: " + parent.getName());
        // Implementation would go here
    }
    
    private void showBackupDialog(DatabaseView database) {
        System.out.println("Showing backup dialog for: " + database.getName());
        // Implementation would go here
    }
    
    private void showRestoreDialog() {
        System.out.println("Showing restore dialog");
    }
    
    private void showDatabasePropertiesDialog(DatabaseView database) {
        System.out.println("Showing database properties dialog for: " + database.getName());
    }
    
    private void refreshTreeItem(TreeItem<DatabaseView> treeItem) {
        System.out.println("Refreshing tree item: " + treeItem.getValue().getName());
    }
    
    private void showPropertiesDialog(DatabaseView item) {
        System.out.println("Showing properties dialog for: " + item.getName());
    }
    
    private void showExportDialog(DatabaseView table, String format) {
        System.out.println("Showing export dialog for table: " + table.getName() + ", format: " + format);
    }
}
