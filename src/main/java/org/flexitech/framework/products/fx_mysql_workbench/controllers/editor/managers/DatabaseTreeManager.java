package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.managers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.apache.commons.lang3.exception.ExceptionUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.common.enums.DatabaseViewType;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseObject;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseView;
import org.flexitech.framework.products.fx_mysql_workbench.models.TableInfo;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.utils.ImageUtils;
import org.flexitech.framework.products.fx_mysql_workbench.utils.database.DatabaseContextMenuFactory;

import io.github.itech_framework.core.utils.validator.CommonValidator;
import io.github.itech_framework.java_fx.utils.concurrent.BackgroundTaskService;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.Cursor;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.paint.Color;

public class DatabaseTreeManager {
    private final Logger logger = LogManager.getLogger(DatabaseTreeManager.class);
    
    private final TreeView<DatabaseView> connectionsTreeView;
    private final MySQLService mySQLService;
    private final StringProperty usedDatabaseName;
    private final StringProperty currentDatabaseName;
    private final Map<String, DatabaseObject> databaseObjects;
    private final ObjectProperty<TableInfo> tableInfoObs;
    
    private DatabaseContextMenuFactory contextMenuFactory;
    
    public DatabaseTreeManager(TreeView<DatabaseView> connectionsTreeView,
                              MySQLService mySQLService,
                              StringProperty usedDatabaseName,
                              StringProperty currentDatabaseName, ObjectProperty<TableInfo> tableInfoObs) {
        this.connectionsTreeView = connectionsTreeView;
        this.mySQLService = mySQLService;
        this.usedDatabaseName = usedDatabaseName;
        this.currentDatabaseName = currentDatabaseName;
        this.databaseObjects = new HashMap<>();
        this.tableInfoObs = tableInfoObs;
    }
    
    public void setContextMenuFactory(DatabaseContextMenuFactory contextMenuFactory) {
        this.contextMenuFactory = contextMenuFactory;
    }
    
    public void setupTreeCellFactory() {
        connectionsTreeView.setCellFactory(tv -> createTreeCell());
    }
    
    private TreeCell<DatabaseView> createTreeCell() {
        TreeCell<DatabaseView> cell = new TreeCell<>() {
            @Override
            protected void updateItem(DatabaseView item, boolean empty) {
                super.updateItem(item, empty);
                
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    setContextMenu(null);
                    setStyle("");
                } else {
                    setText(item.getName());
                    applyIcon(item);
                    applyItemStyle(item);
                    
                    TreeItem<DatabaseView> treeItem = getTreeItem();
                    if (contextMenuFactory != null) {
                        setContextMenu(contextMenuFactory.createContextMenu(item, treeItem));
                    }
                }
            }
            
            private void applyIcon(DatabaseView item) {
                switch (item.getType()) {
                    case DATABASE:
                        setGraphic(ImageUtils.createSvgIconView("/static/icons/database-icon.svg", Color.web("#0EA5E9")));
                        break;
                    case TABLE:
                        setGraphic(ImageUtils.createSvgIconView("/static/icons/table-icon.svg", Color.ORANGE));
                        break;
                    default:
                        setGraphic(null);
                        break;
                }
            }
            
            private void applyItemStyle(DatabaseView item) {
                String style = "";
                
                if (item.getType() == DatabaseViewType.DATABASE && 
                    item.getName().equals(usedDatabaseName.get())) {
                    style += "-fx-font-weight: bold; -fx-text-fill: #2c3e50;";
                }
                
                setStyle(style);
            }
        };
        
        cell.setOnMouseClicked(event -> {
            TreeItem<DatabaseView> treeItem = cell.getTreeItem();
            if (treeItem == null || cell.isEmpty()) return;
            
            DatabaseView value = treeItem.getValue();
            if (event.getClickCount() == 2) {
                handleDoubleClick(value);
            }
        });
        
        return cell;
    }
    
    private void handleDoubleClick(DatabaseView value) {
        if (DatabaseViewType.DATABASE.equals(value.getType())) {
            usedDatabaseName.set(value.getName());
            currentDatabaseName.set(value.getName());
            connectionsTreeView.refresh();
        }
    }
    
    public void setupTreeSelectionListener() {
        connectionsTreeView.getFocusModel().focusedItemProperty().addListener((obs, old, newVal) -> {
            if (newVal == null) return;
            
            DatabaseView value = newVal.getValue();
            if (DatabaseViewType.DATABASE.equals(value.getType())) {
                currentDatabaseName.set(value.getName());
            } else if (DatabaseViewType.TABLE.equals(value.getType())) {
                setCurrentDatabaseFromTableNode(newVal);
                loadTableInfo(value.getName());
            }
            connectionsTreeView.refresh();
        });
    }
    
    private void loadTableInfo(String name) {
    	logger.info("Loading table info:: {},{}", currentDatabaseName.get(), name);
		BackgroundTaskService.getInstance().executeTask(
				()->mySQLService.getTableInfo(currentDatabaseName.get(), (name)), 
				(tableInfo)->{
					Platform.runLater(()->{
						tableInfoObs.set(tableInfo);
					});
				}, 
				(e)->{
					logger.error("Error on getting table info:: {}", ExceptionUtils.getStackTrace(e));
				});
	}
    
	private void setCurrentDatabaseFromTableNode(TreeItem<DatabaseView> tableNode) {
        if (tableNode.getParent() != null && 
            tableNode.getParent().getParent() != null &&
            tableNode.getParent().getParent().getValue() != null &&
            DatabaseViewType.DATABASE.equals(tableNode.getParent().getParent().getValue().getType())) {
            currentDatabaseName.set(tableNode.getParent().getParent().getValue().getName());
        }
    }
    
    public void loadDatabases(Consumer<String> statusCallback, Consumer<String> errorCallback) {
        TreeItem<DatabaseView> root = new TreeItem<>(new DatabaseView(DatabaseViewType.DATABASES_PARENT, "Databases"));
        connectionsTreeView.setRoot(root);
        connectionsTreeView.setShowRoot(true);
        
        root.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Loading...")));
        
        BackgroundTaskService.getInstance().executeTask(() -> mySQLService.getDatabases(),
                databases -> Platform.runLater(() -> {
                    root.getChildren().clear();
                    for (String dbName : databases) {
                        addDatabaseNode(root, dbName);
                    }
                    
                    String currentDb = mySQLService.getCurrentDatabase();
                    if (currentDb != null) {
                        selectDatabaseNode(currentDb);
                        usedDatabaseName.set(currentDb);
                    }
                    
                    if (statusCallback != null) {
                        statusCallback.accept("Databases loaded successfully");
                    }
                }), 
                error -> Platform.runLater(() -> {
                    root.getChildren().clear();
                    root.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Error loading databases")));
                    if (errorCallback != null) {
                        errorCallback.accept("Failed to load databases: " + error.getMessage());
                    }
                }));
    }
    
    private void addDatabaseNode(TreeItem<DatabaseView> root, String dbName) {
        TreeItem<DatabaseView> dbItem = new TreeItem<>(new DatabaseView(DatabaseViewType.DATABASE, dbName));
        
        // Add placeholder children
        TreeItem<DatabaseView> tablesPlaceholder = new TreeItem<>(
                new DatabaseView(DatabaseViewType.TABLES_PARENT, "Tables (0)"));
        TreeItem<DatabaseView> viewsPlaceholder = new TreeItem<>(
                new DatabaseView(DatabaseViewType.VIEWS_PARENT, "Views (0)"));
        TreeItem<DatabaseView> proceduresPlaceholder = new TreeItem<>(
                new DatabaseView(DatabaseViewType.PRODUCERS_PARENT, "Procedures (0)"));
        TreeItem<DatabaseView> functionsPlaceholder = new TreeItem<>(
                new DatabaseView(DatabaseViewType.FUNCTIONS_PARENT, "Functions (0)"));
        
        dbItem.getChildren().addAll(tablesPlaceholder, viewsPlaceholder, proceduresPlaceholder, functionsPlaceholder);
        
        dbItem.expandedProperty().addListener((obs, wasExpanded, isNowExpanded) -> {
            if (isNowExpanded && !wasExpanded) {
                if (!dbItem.getChildren().isEmpty() && 
                    DatabaseViewType.TABLES_PARENT.equals(dbItem.getChildren().get(0).getValue().getType())) {
                    currentDatabaseName.set(dbName);
                    loadDatabaseObjects(dbItem, dbName);
                }
            }
        });
        
        root.getChildren().add(dbItem);
    }
    
    private void selectDatabaseNode(String databaseName) {
        for (TreeItem<DatabaseView> dbItem : connectionsTreeView.getRoot().getChildren()) {
            if (dbItem.getValue().getName().equals(databaseName)) {
                connectionsTreeView.getSelectionModel().select(dbItem);
                break;
            }
        }
    }
    
    @SuppressWarnings("unchecked")
    public void loadDatabaseObjects(TreeItem<DatabaseView> dbItem, String databaseName) {
        connectionsTreeView.setCursor(Cursor.WAIT);
        String currentDatabase = mySQLService.getCurrentDatabase();
        
        BackgroundTaskService.getInstance().executeTask(() -> {
            try {
                if (!mySQLService.useDatabase(databaseName)) {
                    throw new Exception("Failed to switch to database: " + databaseName);
                }
                
                Map<String, List<DatabaseObject>> objects = new HashMap<>();
                objects.put("tables", mySQLService.getTables());
                objects.put("views", mySQLService.getViews());
                objects.put("procedures", mySQLService.getStoredProcedures());
                objects.put("functions", mySQLService.getFunctions());
                
                Map<String, Object> result = new HashMap<>();
                result.put("database", databaseName);
                result.put("objects", objects);
                return result;
            } finally {
                if (currentDatabase != null && !currentDatabase.equals(databaseName)
                        && !databaseName.equals(usedDatabaseName.get())) {
                    mySQLService.useDatabase(currentDatabase);
                }
            }
        }, 
        result -> Platform.runLater(() -> {
            connectionsTreeView.setCursor(Cursor.DEFAULT);
            updateDatabaseNode(dbItem, result);
        }), 
        error -> Platform.runLater(() -> {
            connectionsTreeView.setCursor(Cursor.DEFAULT);
            handleDatabaseObjectsError(dbItem, error);
        }));
    }
    
    @SuppressWarnings("unchecked")
    private void updateDatabaseNode(TreeItem<DatabaseView> dbItem, Map<String, Object> result) {
        String loadedDatabase = (String) result.get("database");
        Map<String, List<DatabaseObject>> objects = (Map<String, List<DatabaseObject>>) result.get("objects");
        
        dbItem.getChildren().clear();
        
        TreeItem<DatabaseView> tablesItem = createTablesNode(objects.get("tables"), loadedDatabase);
        TreeItem<DatabaseView> viewsItem = createViewsNode(objects.get("views"), loadedDatabase);
        TreeItem<DatabaseView> proceduresItem = createProceduresNode(objects.get("procedures"), loadedDatabase);
        TreeItem<DatabaseView> functionsItem = createFunctionsNode(objects.get("functions"), loadedDatabase);
        
        dbItem.getChildren().addAll(tablesItem, viewsItem, proceduresItem, functionsItem);
        tablesItem.setExpanded(true);
    }
    
    private TreeItem<DatabaseView> createTablesNode(List<DatabaseObject> tables, String databaseName) {
        TreeItem<DatabaseView> tablesItem = new TreeItem<>(
                new DatabaseView(DatabaseViewType.TABLES_PARENT, "Tables (" + tables.size() + ")"));
        
        for (DatabaseObject table : tables) {
            TreeItem<DatabaseView> tableItem = new TreeItem<>(
                    new DatabaseView(DatabaseViewType.TABLE, table.getName()));
            
            tableItem.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Columns")));
            tableItem.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Indexes")));
            tableItem.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Data")));
            
            tablesItem.getChildren().add(tableItem);
            databaseObjects.put(databaseName + "." + table.getName(), table);
        }
        
        return tablesItem;
    }
    
    private TreeItem<DatabaseView> createViewsNode(List<DatabaseObject> views, String databaseName) {
        TreeItem<DatabaseView> viewsItem = new TreeItem<>(
                new DatabaseView(DatabaseViewType.VIEWS_PARENT, "Views (" + views.size() + ")"));
        
        for (DatabaseObject view : views) {
            viewsItem.getChildren().add(new TreeItem<>(new DatabaseView(DatabaseViewType.VIEW, view.getName())));
            databaseObjects.put(databaseName + "." + view.getName(), view);
        }
        
        return viewsItem;
    }
    
    private TreeItem<DatabaseView> createProceduresNode(List<DatabaseObject> procedures, String databaseName) {
        TreeItem<DatabaseView> proceduresItem = new TreeItem<>(
                new DatabaseView(DatabaseViewType.PRODUCERS_PARENT, "Procedures (" + procedures.size() + ")"));
        
        for (DatabaseObject proc : procedures) {
            proceduresItem.getChildren().add(new TreeItem<>(new DatabaseView(DatabaseViewType.PROCEDURE, proc.getName())));
        }
        
        return proceduresItem;
    }
    
    private TreeItem<DatabaseView> createFunctionsNode(List<DatabaseObject> functions, String databaseName) {
        TreeItem<DatabaseView> functionsItem = new TreeItem<>(
                new DatabaseView(DatabaseViewType.FUNCTIONS_PARENT, "Functions (" + functions.size() + ")"));
        
        for (DatabaseObject func : functions) {
            functionsItem.getChildren().add(new TreeItem<>(new DatabaseView(DatabaseViewType.FUNCTIONS, func.getName())));
        }
        
        return functionsItem;
    }
    
    private void handleDatabaseObjectsError(TreeItem<DatabaseView> dbItem, Exception error) {
        dbItem.getChildren().clear();
        dbItem.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Error loading objects")));
        logger.error("Failed to load database objects: " + error.getMessage(), error);
    }
    
    public Map<String, DatabaseObject> getDatabaseObjects() {
        return databaseObjects;
    }
    
    public void refresh() {
        loadDatabases(null, null);
    }
}