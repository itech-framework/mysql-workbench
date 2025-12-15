package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor;

import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.common.enums.DatabaseViewType;
import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.managers.DatabaseActionManager;
import org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.managers.DatabaseTreeManager;
import org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.managers.QueryExecutionManager;
import org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.managers.QueryTabManager;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseView;
import org.flexitech.framework.products.fx_mysql_workbench.models.ui.QueryTabModel;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.utils.database.DatabaseContextMenuFactory;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.core.annotations.methods.OnInit;
import io.github.itech_framework.core.utils.validator.CommonValidator;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.router.Router;
import io.github.itech_framework.java_fx.router.core.Routable;
import io.github.itech_framework.java_fx.utils.concurrent.BackgroundTaskService;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TabPane;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.VBox;

@FxController
public class EditorController implements Routable {

    private final Logger logger = LogManager.getLogger(getClass());

    @Use
    private Router router;

    @Use(share = false)
    private MySQLService mySQLService;

    @FXML
    private TreeView<DatabaseView> connectionsTreeView;
    @FXML
    private Label connectionNameLabel;
    @FXML
    private Label connectionHostLabel;
    @FXML
    private Label connectionDatabaseLabel;
    @FXML
    private Label connectionStatusDetailLabel;
    @FXML
    private VBox connectionDetailsPanel;
    @FXML
    private TabPane queryTabPane;
    @FXML
    private Label tableInfoLabel;
    @FXML
    private ListView<String> queryHistoryList;
    @FXML
    private Button refreshNavigatorBtn;

    private ConnectionConfig currentConnection;
    private ObservableList<String> queryHistory = FXCollections.observableArrayList();
    
    private StringProperty usedDatabaseName = new SimpleStringProperty("");
    private StringProperty currentDatabaseName = new SimpleStringProperty("");
    private StringProperty currentEventId = new SimpleStringProperty("");

	/*
	 * private final ObservableMap<String, Tab> queryTabs =
	 * FXCollections.observableHashMap(); private final ObservableMap<String,
	 * RichQueryEditor> tabEditors = FXCollections.observableHashMap();
	 */
    
    private final ObservableList<QueryTabModel> queryTabModels = FXCollections.observableArrayList();
    
    private DatabaseContextMenuFactory contextMenuFactory;
    
    private DatabaseTreeManager treeManager;
    private QueryTabManager tabManager;
    private QueryExecutionManager executionManager;
    private DatabaseActionManager actionManager;

    @OnInit
    public void onInit() {
        // Initialize managers
        initializeManagers();
        
        setupQueryHistory();
        queryHistoryList.setItems(queryHistory);
        updateStatus("Ready to connect");
        
        treeManager.setupTreeCellFactory();
        treeManager.setupTreeSelectionListener();
        
        setupDatabaseNameListener();
        
        setupTabSelectionListener();
    }
    
    private void initializeManagers() {
        treeManager = new DatabaseTreeManager(
            connectionsTreeView,
            mySQLService,
            usedDatabaseName,
            currentDatabaseName
        );
        
        tabManager = new QueryTabManager(
            queryTabPane,
            mySQLService,
            currentConnection,
            usedDatabaseName,
            queryTabModels
        );
        
        executionManager = new QueryExecutionManager(
            mySQLService,
            queryTabModels
        );
        
        actionManager = new DatabaseActionManager(
            mySQLService,
            currentDatabaseName,
            usedDatabaseName
        );
        
        setupManagerCallbacks();
        
        contextMenuFactory = new DatabaseContextMenuFactory(actionManager, currentDatabaseName, usedDatabaseName);
        treeManager.setContextMenuFactory(contextMenuFactory);
    }
    
    private void setupManagerCallbacks() {
        tabManager.setCallbacks(
            this::executeQuery,
            this::updateStatus,
            this::showError
        );
        
        executionManager.setCallbacks(
            this::updateStatus,
            this::showError,
            tabManager::createQueryTab
        );
        
        actionManager.setCallbacks(
            this::updateStatus,
            this::showError,
            tabManager::createQueryTab,
            this::executeQuery,
            this::getDatabaseNameFromTreeItem
        );
    }
    
    private void setupDatabaseNameListener() {
        usedDatabaseName.addListener((observable, oldValue, newValue) -> {
            if (oldValue != newValue && CommonValidator.validString(newValue)) {
                mySQLService.useDatabase(newValue);
                
                if (currentConnection != null) {
                    connectionDatabaseLabel.setText("Database: " + newValue);
                }
                
                tabManager.updateLSPForAllTabs(newValue);
                connectionsTreeView.refresh();
                updateStatus("Now using database: " + newValue);
            }
        });
    }
    
    private void setupTabSelectionListener() {
        queryTabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            if (newTab != null) {
                // Update any shared UI state
            }
        });
    }
    
    public void initializeConnection(ConnectionConfig arg, String id) {
        if (arg instanceof ConnectionConfig) {
            currentConnection = (ConnectionConfig) arg;
            initializeConnection();
            currentEventId.set(id);
            
            initializeManagers();
            
        } else {
            showError("Invalid connection configuration");
        }
    }

    private void initializeConnection() {
        if (currentConnection == null) {
            showError("No connection configuration provided");
            return;
        }

        connectionsTreeView.setRoot(new TreeItem<>(new DatabaseView(DatabaseViewType.OTHER, "Connecting...")));
        connectionDetailsPanel.setVisible(false);
        updateStatus("Connecting to database...");

        BackgroundTaskService.getInstance().executeTask(() -> {
            try {
                if (!mySQLService.testConnection(currentConnection)) {
                    throw new Exception("Connection test failed");
                }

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
            treeManager.loadDatabases(this::updateStatus, this::showError);
            tabManager.createInitialQueryTab();
            showConnectionDetails();
        }), 
        error -> Platform.runLater(() -> {
            showError("Connection failed: " + error.getMessage());
            connectionsTreeView.setRoot(new TreeItem<>(DatabaseView.placeholderView("Connection failed!")));
        }));
    }

    @FXML
    private void refreshNavigator() {
        updateStatus("Refreshing database list...");
        treeManager.refresh();
    }

    private void setupQueryHistory() {
        queryHistory.clear();
        queryHistory.addAll("SELECT * FROM users;", "SHOW TABLES;", "SELECT DATABASE();");
    }

    private void showConnectionDetails() {
        if (currentConnection != null) {
            connectionDetailsPanel.setVisible(true);
            connectionNameLabel.setText("Connection: " + currentConnection.getName());
            connectionHostLabel.setText("Host: " + currentConnection.getHost() + ":" + currentConnection.getPort());
            connectionDatabaseLabel.setText("Database: "
                    + (currentConnection.getDatabase() != null ? currentConnection.getDatabase() : "Not selected"));
            connectionStatusDetailLabel.setText("Status: Connected");

            Map<String, String> serverInfo = mySQLService.getServerInfo();
            if (serverInfo.containsKey("MySQLVersion")) {
                connectionStatusDetailLabel.setText("Status: Connected (MySQL " + serverInfo.get("MySQLVersion") + ")");
            }
        }
    }

    private void executeQuery(String query, String tabId) {
        executionManager.executeQuery(query, tabId);
    }
    
    private String getDatabaseNameFromTreeItem(TreeItem<DatabaseView> treeItem) {
        TreeItem<DatabaseView> current = treeItem;
        while (current != null) {
            if (DatabaseViewType.DATABASE.equals(current.getValue().getType())) {
                return current.getValue().getName();
            }
            current = current.getParent();
        }
        return null;
    }

    public void showError(String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
            updateStatus("Error: " + message);
        });
    }

    @FXML
    private void navigateBack() {
        if (router != null) {
            if (mySQLService.isConnected()) {
                mySQLService.disconnect();
            }
            router.to("welcome");
        }
    }

    @Override
    public void dispose() {
        if (mySQLService.isConnected()) {
            mySQLService.disconnect();
        }
    }

    public void updateStatus(String message) {
        System.out.println("[STATUS] " + message);
        Platform.runLater(() -> {
        });
    }
}