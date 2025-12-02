package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.flexitech.framework.products.fx_mysql_workbench.common.CommonConstant;
import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseObject;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.events.EventBus;
import io.github.itech_framework.java_fx.router.Router;
import io.github.itech_framework.java_fx.router.core.Routable;
import io.github.itech_framework.java_fx.utils.concurrent.BackgroundTaskService;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

@FxController
public class EditorController implements Routable {
    
    @Use
    private Router router;
    
    @Use
    private MySQLService mySQLService;
    
    @FXML private TreeView<String> connectionsTreeView;
    @FXML private Label connectionNameLabel;
    @FXML private Label connectionHostLabel;
    @FXML private Label connectionDatabaseLabel;
    @FXML private Label connectionStatusDetailLabel;
    @FXML private VBox connectionDetailsPanel;
    @FXML private TabPane queryTabPane;
    @FXML private Label tableInfoLabel;
    @FXML private ListView<String> queryHistoryList;
    @FXML private Button refreshNavigatorBtn;
    
    private ConnectionConfig currentConnection;
    private Map<String, DatabaseObject> databaseObjects = new HashMap<>();
    private ObservableList<String> queryHistory = FXCollections.observableArrayList();
    private Map<String, Tab> queryTabs = new HashMap<>();
    
    @FXML
    public void initialize() {
        setupQueryHistory();
        queryHistoryList.setItems(queryHistory);
        updateStatus("Ready to connect");
    }
    
    @Override
    public void onNavigate(Object arg) {
        if (arg instanceof ConnectionConfig) {
            currentConnection = (ConnectionConfig) arg;
            initializeConnection();
            
            // Subscribe to execute query event
            EventBus.subscribe(CommonConstant.EVT_EXEC_QUERY, data -> {
                // Get the currently active tab
                Tab selectedTab = queryTabPane.getSelectionModel().getSelectedItem();
                if (selectedTab != null) {
                    // Get the query from the active tab
                    String query = getQueryFromTab(selectedTab);
                    String tabId = selectedTab.getId();
                    executeQuery(query, tabId);
                } else {
                    // If no tab is selected, create a new one or show message
                    updateStatus("No query tab is active");
                }
            });
        } else {
            showError("Invalid connection configuration");
        }
    }
    
    private String getQueryFromTab(Tab tab) {
        try {
            SplitPane splitPane = (SplitPane) tab.getContent();
            VBox editorContainer = (VBox) splitPane.getItems().get(0);
            TextArea queryEditor = (TextArea) editorContainer.getChildren().get(0);
            return queryEditor.getText().trim();
        } catch (Exception e) {
            System.err.println("Error getting query from tab: " + e.getMessage());
            return "";
        }
    }
    
    private void initializeConnection() {
        if (currentConnection == null) {
            showError("No connection configuration provided");
            return;
        }
        
        // Show loading state
        connectionsTreeView.setRoot(new TreeItem<>("Connecting..."));
        connectionDetailsPanel.setVisible(false);
        updateStatus("Connecting to database...");
        
        // Connect in background
        BackgroundTaskService.getInstance().executeTask(
            () -> {
                try {
                    // Test connection first
                    if (!mySQLService.testConnection(currentConnection)) {
                        throw new Exception("Connection test failed");
                    }
                    
                    // Connect
                    if (!mySQLService.connect(currentConnection)) {
                        throw new Exception("Failed to connect to database");
                    }
                    
                    return true;
                } catch (Exception e) {
                    throw new Exception("Connection failed: " + e.getMessage());
                }
            },
            success -> Platform.runLater(() -> {
                updateStatus("Connected successfully");
                setupDatabaseTree();
                createInitialQueryTab();
                showConnectionDetails();
            }),
            error -> Platform.runLater(() -> {
                showError("Connection failed: " + error.getMessage());
                connectionsTreeView.setRoot(new TreeItem<>("Connection Failed"));
            })
        );
    }
    
    private void setupDatabaseTree() {
        TreeItem<String> root = new TreeItem<>("Databases");
        connectionsTreeView.setRoot(root);
        connectionsTreeView.setShowRoot(true);
        
        // Load databases in background
        loadDatabases(root);
        
        // Handle tree selection
        connectionsTreeView.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                handleNodeSelection(newValue);
            }
        });
    }
    
    @SuppressWarnings("unchecked")
	private void loadDatabases(TreeItem<String> root) {
        root.getChildren().clear();
        root.getChildren().add(new TreeItem<>("Loading..."));
        
        BackgroundTaskService.getInstance().executeTask(
            () -> mySQLService.getDatabases(),
            databases -> Platform.runLater(() -> {
                root.getChildren().clear();
                for (String dbName : databases) {
                    TreeItem<String> dbItem = new TreeItem<>(dbName);
                    
                    // Add placeholder children that will load on expand
                    TreeItem<String> tablesPlaceholder = new TreeItem<>("Tables (0)");
                    TreeItem<String> viewsPlaceholder = new TreeItem<>("Views (0)");
                    TreeItem<String> proceduresPlaceholder = new TreeItem<>("Procedures (0)");
                    TreeItem<String> functionsPlaceholder = new TreeItem<>("Functions (0)");
                    
                    dbItem.getChildren().addAll(tablesPlaceholder, viewsPlaceholder, proceduresPlaceholder, functionsPlaceholder);
                    
                    // Set expand listener to load data on demand
                    dbItem.expandedProperty().addListener((obs, wasExpanded, isNowExpanded) -> {
                        if (isNowExpanded && !wasExpanded) {
                            loadDatabaseObjects(dbItem, dbName);
                        }
                    });
                    
                    root.getChildren().add(dbItem);
                }
                
                // Auto-select current database if available
                String currentDb = mySQLService.getCurrentDatabase();
                if (currentDb != null) {
                    for (TreeItem<String> dbItem : root.getChildren()) {
                        if (dbItem.getValue().equals(currentDb)) {
                            dbItem.setExpanded(true);
                            connectionsTreeView.getSelectionModel().select(dbItem);
                            break;
                        }
                    }
                }
            }),
            error -> Platform.runLater(() -> {
                root.getChildren().clear();
                root.getChildren().add(new TreeItem<>("Error loading databases"));
                showError("Failed to load databases: " + error.getMessage());
            })
        );
    }
    
    @SuppressWarnings("unchecked")
	private void loadDatabaseObjects(TreeItem<String> dbItem, String databaseName) {
        // Change cursor to wait
        connectionsTreeView.setCursor(Cursor.WAIT);
        
        BackgroundTaskService.getInstance().executeTask(
            () -> {
                // Switch to this database
                mySQLService.useDatabase(databaseName);
                
                // Load all objects
                Map<String, List<DatabaseObject>> objects = new HashMap<>();
                objects.put("tables", mySQLService.getTables());
                objects.put("views", mySQLService.getViews());
                objects.put("procedures", mySQLService.getStoredProcedures());
                objects.put("functions", mySQLService.getFunctions());
                return objects;
            },
            objects -> Platform.runLater(() -> {
                connectionsTreeView.setCursor(Cursor.DEFAULT);
                
                // Clear placeholder items
                dbItem.getChildren().clear();
                
                // Add tables
                TreeItem<String> tablesItem = new TreeItem<>("Tables (" + objects.get("tables").size() + ")");
                for (DatabaseObject table : objects.get("tables")) {
                    TreeItem<String> tableItem = new TreeItem<>(table.getName());
                    tableItem.getChildren().add(new TreeItem<>("Columns"));
                    tableItem.getChildren().add(new TreeItem<>("Indexes"));
                    tableItem.getChildren().add(new TreeItem<>("Data"));
                    tablesItem.getChildren().add(tableItem);
                    databaseObjects.put(databaseName + "." + table.getName(), table);
                }
                
                // Add views
                TreeItem<String> viewsItem = new TreeItem<>("Views (" + objects.get("views").size() + ")");
                for (DatabaseObject view : objects.get("views")) {
                    viewsItem.getChildren().add(new TreeItem<>(view.getName()));
                    databaseObjects.put(databaseName + "." + view.getName(), view);
                }
                
                // Add procedures
                TreeItem<String> proceduresItem = new TreeItem<>("Procedures (" + objects.get("procedures").size() + ")");
                for (DatabaseObject proc : objects.get("procedures")) {
                    proceduresItem.getChildren().add(new TreeItem<>(proc.getName()));
                }
                
                // Add functions
                TreeItem<String> functionsItem = new TreeItem<>("Functions (" + objects.get("functions").size() + ")");
                for (DatabaseObject func : objects.get("functions")) {
                    functionsItem.getChildren().add(new TreeItem<>(func.getName()));
                }
                
                dbItem.getChildren().addAll(tablesItem, viewsItem, proceduresItem, functionsItem);
                
                // Expand the first level
                tablesItem.setExpanded(true);
            }),
            error -> Platform.runLater(() -> {
                connectionsTreeView.setCursor(Cursor.DEFAULT);
                dbItem.getChildren().clear();
                dbItem.getChildren().add(new TreeItem<>("Error loading objects"));
                showError("Failed to load database objects: " + error.getMessage());
            })
        );
    }
    
    private void handleNodeSelection(TreeItem<String> node) {
        if (node == null || node.isLeaf()) return;
        
        String nodeValue = node.getValue();
        
        // If it's a table item (child of Tables)
        if (node.getParent() != null && node.getParent().getValue().startsWith("Tables")) {
            String tableName = node.getValue();
            String databaseName = getDatabaseNameFromNode(node);
            
            if (databaseName != null) {
                loadTableInfo(databaseName, tableName);
            }
        }
    }
    
    private String getDatabaseNameFromNode(TreeItem<String> node) {
        TreeItem<String> current = node;
        while (current != null) {
            if (current.getParent() == connectionsTreeView.getRoot()) {
                return current.getValue();
            }
            current = current.getParent();
        }
        return null;
    }
    
    private void loadTableInfo(String databaseName, String tableName) {
        BackgroundTaskService.getInstance().executeTask(
            () -> mySQLService.getTableInfo(tableName),
            tableInfo -> Platform.runLater(() -> {
                connectionDetailsPanel.setVisible(true);
                connectionNameLabel.setText("Table: " + tableName);
                connectionHostLabel.setText("Database: " + databaseName);
                connectionDatabaseLabel.setText("Rows: " + tableInfo.getRowCount());
                connectionStatusDetailLabel.setText("Size: " + 
                    String.format("%.2f MB", tableInfo.getSizeInBytes() / (1024.0 * 1024.0)));
                
                tableInfoLabel.setText("Columns: " + tableInfo.getColumns().size() + 
                    " | Indexes: " + tableInfo.getIndexes().size());
            }),
            error -> Platform.runLater(() -> {
                showError("Failed to load table info: " + error.getMessage());
            })
        );
    }
    
    private void showConnectionDetails() {
        if (currentConnection != null) {
            connectionDetailsPanel.setVisible(true);
            connectionNameLabel.setText("Connection: " + currentConnection.getName());
            connectionHostLabel.setText("Host: " + currentConnection.getHost() + ":" + currentConnection.getPort());
            connectionDatabaseLabel.setText("Database: " + 
                (currentConnection.getDatabase() != null ? currentConnection.getDatabase() : "Not selected"));
            connectionStatusDetailLabel.setText("Status: Connected");
            
            Map<String, String> serverInfo = mySQLService.getServerInfo();
            if (serverInfo.containsKey("MySQLVersion")) {
                connectionStatusDetailLabel.setText("Status: Connected (MySQL " + serverInfo.get("MySQLVersion") + ")");
            }
        }
    }
    
    private void setupQueryHistory() {
        // Load recent queries from storage or keep empty
        queryHistory.clear();
        queryHistory.addAll(
            "SELECT * FROM users;",
            "SHOW TABLES;",
            "SELECT DATABASE();"
        );
    }
    
    @FXML
    private void refreshNavigator() {
        updateStatus("Refreshing database list...");
        if (connectionsTreeView.getRoot() != null) {
            loadDatabases(connectionsTreeView.getRoot());
        }
    }
    
    @FXML
    private void createNewQueryTab() {
        createQueryTab(null);
    }
    
    private void createInitialQueryTab() {
        createQueryTab("SELECT * FROM information_schema.tables WHERE table_schema = DATABASE()");
    }
    
    private void createQueryTab(String initialQuery) {
        int tabNumber = queryTabPane.getTabs().size() + 1;
        String tabId = "query_" + System.currentTimeMillis();
        Tab newTab = new Tab("Query " + tabNumber);
        newTab.setId(tabId);
        newTab.setClosable(true);
        
        // Handle tab close
        newTab.setOnCloseRequest(event -> {
            queryTabs.remove(tabId);
        });
        
        // Create split pane for editor and results
        SplitPane splitPane = new SplitPane();
        splitPane.setOrientation(javafx.geometry.Orientation.VERTICAL);
        splitPane.setDividerPositions(0.6);
        
        // Create query editor area
        VBox editorContainer = new VBox(4);
        editorContainer.setPadding(new Insets(4));
        editorContainer.getStyleClass().add("query-editor-container");
        
        TextArea queryEditor = new TextArea();
        if (initialQuery != null) {
            queryEditor.setText(initialQuery);
        } else {
            queryEditor.setPromptText("Enter your SQL query here...");
        }
        queryEditor.setWrapText(true);
        queryEditor.getStyleClass().add("query-editor");
        
        HBox queryControls = new HBox(6);
        queryControls.getStyleClass().add("query-controls");
        
        Button executeBtn = new Button("Execute (F5)");
        executeBtn.setOnAction(e -> executeQuery(queryEditor.getText(), tabId));
        executeBtn.getStyleClass().add("execute-btn");
        
        Button explainBtn = new Button("Explain");
        explainBtn.setOnAction(e -> explainQuery(queryEditor.getText(), tabId));
        explainBtn.getStyleClass().add("secondary-btn");
        
        Button formatBtn = new Button("Format");
        formatBtn.setOnAction(e -> formatQuery(queryEditor));
        formatBtn.getStyleClass().add("secondary-btn");
        
        Button clearBtn = new Button("Clear");
        clearBtn.setOnAction(e -> queryEditor.clear());
        clearBtn.getStyleClass().add("secondary-btn");
        
        Label statusLabel = new Label("");
        statusLabel.getStyleClass().add("query-status-label");
        
        queryControls.getChildren().addAll(executeBtn, explainBtn, formatBtn, clearBtn);
        editorContainer.getChildren().addAll(queryEditor, queryControls, statusLabel);
        
        // Create results area
        VBox resultsContainer = new VBox(4);
        resultsContainer.setPadding(new Insets(4));
        resultsContainer.getStyleClass().add("results-container");
        
        TableView<Map<String, Object>> resultsTable = new TableView<>();
        resultsTable.getStyleClass().add("results-table");
        resultsTable.setId("results_" + tabId);
        
        HBox resultsInfo = new HBox(12);
        resultsInfo.getStyleClass().add("results-info");
        
        Label resultsCountLabel = new Label("Results: 0 rows");
        resultsCountLabel.getStyleClass().add("results-count-label");
        resultsCountLabel.setId("count_" + tabId);
        
        Label executionTimeLabel = new Label("Execution time: 0ms");
        executionTimeLabel.getStyleClass().add("execution-time-label");
        executionTimeLabel.setId("time_" + tabId);
        
        resultsInfo.getChildren().addAll(resultsCountLabel, executionTimeLabel);
        resultsContainer.getChildren().addAll(resultsTable, resultsInfo);
        
        splitPane.getItems().addAll(editorContainer, resultsContainer);
        newTab.setContent(splitPane);
        
        queryTabPane.getTabs().add(newTab);
        queryTabPane.getSelectionModel().select(newTab);
        queryTabs.put(tabId, newTab);
        
        updateStatus("Created new query tab");
    }
    
    private void executeQuery(String query, String tabId) {
        if (query == null || query.trim().isEmpty()) {
            updateStatus("No query to execute");
            return;
        }
        
        // Add to history
        if (!queryHistory.contains(query)) {
            queryHistory.add(0, query);
            if (queryHistory.size() > 100) {
                queryHistory.remove(queryHistory.size() - 1);
            }
        }
        
        updateStatus("Executing query...");
        updateQueryStatus(tabId, "Executing...", "gray");
        
        // Get the results table for this tab
        Tab tab = queryTabs.get(tabId);
        if (tab == null) return;
        
        SplitPane splitPane = (SplitPane) tab.getContent();
        VBox resultsContainer = (VBox) splitPane.getItems().get(1);
        TableView<Map<String, Object>> resultsTable = (TableView<Map<String, Object>>) resultsContainer.getChildren().get(0);
        Label countLabel = (Label) ((HBox) resultsContainer.getChildren().get(1)).getChildren().get(0);
        Label timeLabel = (Label) ((HBox) resultsContainer.getChildren().get(1)).getChildren().get(1);
        
        // Clear previous results
        resultsTable.getItems().clear();
        resultsTable.getColumns().clear();
        
        BackgroundTaskService.getInstance().executeTask(
            () -> mySQLService.executeQuery(query),
            queryResult -> Platform.runLater(() -> {
                long executionTime = queryResult.getQueryTime();
                
                if (queryResult.isSuccess()) {
                    updateQueryStatus(tabId, "Query executed successfully", "green");
                    
                    if (queryResult.hasData()) {
                        // Set up columns
                        for (String column : queryResult.getColumns()) {
                            TableColumn<Map<String, Object>, Object> col = new TableColumn<>(column);
                            col.setCellValueFactory(data -> {
                                Map<String, Object> row = data.getValue();
                                Object value = row.get(column);
                                return new javafx.beans.property.SimpleObjectProperty<>(value);
                            });
                            resultsTable.getColumns().add(col);
                        }
                        
                        // Add data
                        resultsTable.getItems().addAll(queryResult.getData());
                        
                        countLabel.setText("Results: " + queryResult.getData().size() + " rows");
                        timeLabel.setText(String.format("Execution time: %dms", executionTime));
                    } else {
                        countLabel.setText("Affected rows: " + queryResult.getAffectedRows());
                        timeLabel.setText(String.format("Execution time: %dms", executionTime));
                    }
                    
                    updateStatus("Query completed in " + executionTime + "ms");
                } else {
                    updateQueryStatus(tabId, "Query failed: " + queryResult.getMessage(), "red");
                    showError("Query failed: " + queryResult.getMessage());
                }
            }),
            error -> Platform.runLater(() -> {
                updateQueryStatus(tabId, "Error: " + error.getMessage(), "red");
                showError("Query execution error: " + error.getMessage());
            })
        );
    }
    
    private void explainQuery(String query, String tabId) {
        if (query == null || query.trim().isEmpty()) {
            updateStatus("No query to explain");
            return;
        }
        
        updateStatus("Explaining query...");
        
        BackgroundTaskService.getInstance().executeTask(
            () -> mySQLService.explainQuery(query),
            explainResult -> Platform.runLater(() -> {
                if (explainResult.isSuccess() && explainResult.hasData()) {
                    // Create a new tab for explain results
                    createQueryTab("EXPLAIN " + query);
                    updateStatus("Explain completed");
                } else {
                    showError("Failed to explain query: " + explainResult.getMessage());
                }
            }),
            error -> Platform.runLater(() -> {
                showError("Explain error: " + error.getMessage());
            })
        );
    }
    
    private void formatQuery(TextArea editor) {
        String query = editor.getText().trim();
        if (query.isEmpty()) return;
        
        // Simple formatting - in production, use a proper SQL formatter
        String formatted = query
            .replaceAll("\\s+", " ")
            .replaceAll("(?i)SELECT", "\nSELECT")
            .replaceAll("(?i)FROM", "\nFROM")
            .replaceAll("(?i)WHERE", "\nWHERE")
            .replaceAll("(?i)ORDER BY", "\nORDER BY")
            .replaceAll("(?i)GROUP BY", "\nGROUP BY")
            .replaceAll("(?i)HAVING", "\nHAVING")
            .replaceAll("(?i)LIMIT", "\nLIMIT")
            .replaceAll(",\\s+", ",\n    ")
            .trim();
        
        editor.setText(formatted);
        updateStatus("Query formatted");
    }
    
    private void updateStatus(String message) {
        System.out.println("Editor: " + message);
        // You could update a status bar here if you have one
    }
    
    private void updateQueryStatus(String tabId, String message, String color) {
        Tab tab = queryTabs.get(tabId);
        if (tab != null) {
            SplitPane splitPane = (SplitPane) tab.getContent();
            VBox editorContainer = (VBox) splitPane.getItems().get(0);
            HBox controls = (HBox) editorContainer.getChildren().get(1);
            Label statusLabel = (Label) editorContainer.getChildren().get(2);
            statusLabel.setText(message);
            statusLabel.setStyle("-fx-text-fill: " + color + ";");
        }
    }
    
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
        updateStatus("Error: " + message);
    }
    
    @FXML
    private void navigateBack() {
        if (router != null) {
            // Disconnect before leaving
            if (mySQLService.isConnected()) {
                mySQLService.disconnect();
            }
            router.to("welcome");
        }
    }
}