package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.common.CommonConstant;
import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseObject;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.ui.components.RichQueryEditor;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.core.annotations.methods.OnInit;
import io.github.itech_framework.core.annotations.methods.PreDestroy;
import io.github.itech_framework.core.utils.validator.CommonValidator;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.events.EventBus;
import io.github.itech_framework.java_fx.router.Router;
import io.github.itech_framework.java_fx.router.core.Routable;
import io.github.itech_framework.java_fx.utils.concurrent.BackgroundTaskService;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

@FxController
public class EditorController implements Routable {

	private final Logger logger = LogManager.getLogger(getClass());

	@Use
	private Router router;

	@Use
	private MySQLService mySQLService;

	@FXML
	private TreeView<String> connectionsTreeView;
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
	private Map<String, DatabaseObject> databaseObjects = new HashMap<>();
	private ObservableList<String> queryHistory = FXCollections.observableArrayList();
	private Map<String, Tab> queryTabs = new HashMap<>();
	private Map<String, RichQueryEditor> tabEditors = new HashMap<>();

	private ObjectProperty<String> usedDataName = new SimpleObjectProperty<String>("");

	@OnInit
	public void onInit() {
		setupQueryHistory();
		queryHistoryList.setItems(queryHistory);
		updateStatus("Ready to connect");
		setUpTreeActionListener();
		// Listen for tab changes to update the active editor

		usedDataName.addListener((observable, oldValue, newValue) -> {
		    if (oldValue != newValue && CommonValidator.validString(newValue)) {
		        mySQLService.useDatabase(newValue);
		        
		        // Update connection details panel
		        if (currentConnection != null) {
		            connectionDatabaseLabel.setText("Database: " + newValue);
		        }
		        updateLSPForAllTabs(newValue);
		        // Refresh to update bold styling
		        connectionsTreeView.refresh();
		        updateStatus("Now using database: " + newValue);
		    }
		});
		queryTabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
			if (newTab != null) {
				String tabId = newTab.getId();
				RichQueryEditor editor = tabEditors.get(tabId);
				if (editor != null) {
					// Update any shared UI state
				}
			}
		});
	}

	private void setUpTreeActionListener() {
	    connectionsTreeView.setCellFactory(tv -> {
	        TreeCell<String> cell = new TreeCell<>() {
	            @Override
	            protected void updateItem(String item, boolean empty) {
	                super.updateItem(item, empty);
	                setText(empty ? null : item);
	                
	                // Clear previous style
	                setStyle("");
	                
	                if (!empty && item != null) {
	                    TreeItem<String> treeItem = getTreeItem();
	                    if (treeItem != null) {
	                        TreeItem<String> parent = treeItem.getParent();
	                        
	                        // Check if this is a database item (child of "Databases" root)
	                        if (parent != null && connectionsTreeView.getRoot() != null && 
	                            parent == connectionsTreeView.getRoot()) {
	                            // This is a database node
	                            if (item.equals(usedDataName.get())) {
	                                setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50;");
	                            } else {
	                                setStyle("-fx-font-weight: normal;");
	                            }
	                        }
	                    }
	                }
	            }
	        };

	        cell.setOnMouseClicked(event -> {
	            if (event.getClickCount() == 2 && !cell.isEmpty()) {
	                TreeItem<String> treeItem = cell.getTreeItem();
	                String value = treeItem.getValue();
	                
	                // Check if this is a database node
	                if (treeItem != null && treeItem.getParent() != null && 
	                    treeItem.getParent() == connectionsTreeView.getRoot()) {
	                    
	                    // Double-click on database node - set as current database
	                    usedDataName.set(value);
	                    
	                    // Show confirmation
	                    updateStatus("Now using database: " + value);
	                    
	                    // Refresh to update bold styling
	                    connectionsTreeView.refresh();
	                }
	            }
	        });

	        return cell;
	    });
	}

	@Override
	public void onNavigate(Object arg) {
		if (arg instanceof ConnectionConfig) {
			currentConnection = (ConnectionConfig) arg;
			initializeConnection();

			EventBus.subscribe(CommonConstant.EVT_EXEC_QUERY, data -> {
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

			// Subscribe to other toolbar actions
			EventBus.subscribe(CommonConstant.EVT_NEW_QUERY_TAB, data -> {
				createNewQueryTab();
			});

			EventBus.subscribe(CommonConstant.EVT_FORMAT_QUERY, data -> {
				Tab selectedTab = queryTabPane.getSelectionModel().getSelectedItem();
				if (selectedTab != null) {
					String tabId = selectedTab.getId();
					RichQueryEditor editor = tabEditors.get(tabId);
					if (editor != null) {
						editor.formatQuery();
					}
				}
			});

		} else {
			showError("Invalid connection configuration");
		}
	}

	private String getQueryFromTab(Tab tab) {
		if (tab == null)
			return "";

		String tabId = tab.getId();
		RichQueryEditor editor = tabEditors.get(tabId);
		if (editor != null) {
			return editor.getText();
		}

		// Fallback for legacy tabs
		try {
			SplitPane splitPane = (SplitPane) tab.getContent();
			VBox editorContainer = (VBox) splitPane.getItems().get(0);

			// Check if it's a RichQueryEditor
			BorderPane editorRoot = (BorderPane) editorContainer.getChildren().get(0);
			if (editorRoot.getUserData() instanceof RichQueryEditor) {
				return ((RichQueryEditor) editorRoot.getUserData()).getText();
			}

			// Old TextArea-based editor
			javafx.scene.control.TextArea queryEditor = (javafx.scene.control.TextArea) editorContainer.getChildren()
					.get(0);
			return queryEditor.getText().trim();
		} catch (Exception e) {
			logger.error("Error getting query from tab: " + e.getMessage());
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
		BackgroundTaskService.getInstance().executeTask(() -> {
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
		}, success -> Platform.runLater(() -> {
			updateStatus("Connected successfully");
			setupDatabaseTree();
			createInitialQueryTab();
			showConnectionDetails();
		}), error -> Platform.runLater(() -> {
			showError("Connection failed: " + error.getMessage());
			connectionsTreeView.setRoot(new TreeItem<>("Connection Failed"));
		}));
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

	    BackgroundTaskService.getInstance().executeTask(() -> mySQLService.getDatabases(),
	            databases -> Platform.runLater(() -> {
	                root.getChildren().clear();
	                for (String dbName : databases) {
	                    TreeItem<String> dbItem = new TreeItem<>(dbName);

	                    // Add placeholder children that will load on expand
	                    TreeItem<String> tablesPlaceholder = new TreeItem<>("Tables (0)");
	                    TreeItem<String> viewsPlaceholder = new TreeItem<>("Views (0)");
	                    TreeItem<String> proceduresPlaceholder = new TreeItem<>("Procedures (0)");
	                    TreeItem<String> functionsPlaceholder = new TreeItem<>("Functions (0)");

	                    dbItem.getChildren().addAll(tablesPlaceholder, viewsPlaceholder, proceduresPlaceholder,
	                            functionsPlaceholder);

	                    // Set expand listener to load data on demand
	                    // We need to store the listener reference to avoid adding multiple listeners
	                    dbItem.expandedProperty().addListener((obs, wasExpanded, isNowExpanded) -> {
	                        if (isNowExpanded && !wasExpanded) {
	                            // Check if we still have placeholder children
	                            if (!dbItem.getChildren().isEmpty() && 
	                                dbItem.getChildren().get(0).getValue().startsWith("Tables (0)")) {
	                                loadDatabaseObjects(dbItem, dbName);
	                            }
	                        }
	                    });

	                    root.getChildren().add(dbItem);
	                }

	                // Auto-select current database if available
	                String currentDb = mySQLService.getCurrentDatabase();
	                if (currentDb != null) {
	                    for (TreeItem<String> dbItem : root.getChildren()) {
	                        if (dbItem.getValue().equals(currentDb)) {
	                            connectionsTreeView.getSelectionModel().select(dbItem);
	                            usedDataName.set(currentDb);
	                            break;
	                        }
	                    }
	                }
	            }), error -> Platform.runLater(() -> {
	                root.getChildren().clear();
	                root.getChildren().add(new TreeItem<>("Error loading databases"));
	                showError("Failed to load databases: " + error.getMessage());
	            }));
	}

	@SuppressWarnings("unchecked")
	private void loadDatabaseObjects(TreeItem<String> dbItem, String databaseName) {
	    // Change cursor to wait
	    connectionsTreeView.setCursor(Cursor.WAIT);
	    
	    // Store current database to restore later
	    String currentDatabase = mySQLService.getCurrentDatabase();
	    
	    BackgroundTaskService.getInstance().executeTask(() -> {
	        try {
	            // Switch to the target database first
	            if (!mySQLService.useDatabase(databaseName)) {
	                throw new Exception("Failed to switch to database: " + databaseName);
	            }
	            
	            // Load all objects from this database
	            Map<String, List<DatabaseObject>> objects = new HashMap<>();
	            objects.put("tables", mySQLService.getTables());
	            objects.put("views", mySQLService.getViews());
	            objects.put("procedures", mySQLService.getStoredProcedures());
	            objects.put("functions", mySQLService.getFunctions());
	            
	            // Store the database name with the objects for reference
	            Map<String, Object> result = new HashMap<>();
	            result.put("database", databaseName);
	            result.put("objects", objects);
	            
	            return result;
	        } finally {
	            // Restore original database if needed
	            if (currentDatabase != null && !currentDatabase.equals(databaseName) && 
	                !databaseName.equals(usedDataName.get())) {
	                mySQLService.useDatabase(currentDatabase);
	            }
	        }
	    }, result -> Platform.runLater(() -> {
	        connectionsTreeView.setCursor(Cursor.DEFAULT);
	        
	        String loadedDatabase = (String) result.get("database");
	        Map<String, List<DatabaseObject>> objects = (Map<String, List<DatabaseObject>>) result.get("objects");
	        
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
	            
	            databaseObjects.put(loadedDatabase + "." + table.getName(), table);
	        }
	        
	        // Add views
	        TreeItem<String> viewsItem = new TreeItem<>("Views (" + objects.get("views").size() + ")");
	        for (DatabaseObject view : objects.get("views")) {
	            viewsItem.getChildren().add(new TreeItem<>(view.getName()));
	            databaseObjects.put(loadedDatabase + "." + view.getName(), view);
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
	        
	        updateStatus("Loaded objects for database: " + loadedDatabase);
	    }), error -> Platform.runLater(() -> {
	        connectionsTreeView.setCursor(Cursor.DEFAULT);
	        dbItem.getChildren().clear();
	        dbItem.getChildren().add(new TreeItem<>("Error loading objects"));
	        showError("Failed to load database objects: " + error.getMessage());
	    }));
	}
	private void handleNodeSelection(TreeItem<String> node) {
		if (node == null || node.isLeaf())
			return;

//		String nodeValue = node.getValue();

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
		BackgroundTaskService.getInstance().executeTask(() -> mySQLService.getTableInfo(tableName),
				tableInfo -> Platform.runLater(() -> {
					connectionDetailsPanel.setVisible(true);
					connectionNameLabel.setText("Table: " + tableName);
					connectionHostLabel.setText("Database: " + databaseName);
					connectionDatabaseLabel.setText("Rows: " + tableInfo.getRowCount());
					connectionStatusDetailLabel.setText(
							"Size: " + String.format("%.2f MB", tableInfo.getSizeInBytes() / (1024.0 * 1024.0)));

					tableInfoLabel.setText("Columns: " + tableInfo.getColumns().size() + " | Indexes: "
							+ tableInfo.getIndexes().size());
				}), error -> Platform.runLater(() -> {
					showError("Failed to load table info: " + error.getMessage());
				}));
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

	private void setupQueryHistory() {
		// Load recent queries from storage or keep empty
		queryHistory.clear();
		queryHistory.addAll("SELECT * FROM users;", "SHOW TABLES;", "SELECT DATABASE();");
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
		createQueryTab("");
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
            tabEditors.remove(tabId);
        });

        // Create split pane for editor and results
        SplitPane splitPane = new SplitPane();
        splitPane.setOrientation(javafx.geometry.Orientation.VERTICAL);
        splitPane.setDividerPositions(0.6);

        // Create query editor area using RichQueryEditor component
        VBox editorContainer = new VBox(4);
        editorContainer.setPadding(new Insets(4));
        editorContainer.getStyleClass().add("query-editor-container");

        try {
            // Load RichQueryEditor component
            RichQueryEditor richEditor = io.github.itech_framework.java_fx.loader.FxComponentLoader
                    .load(RichQueryEditor.class);

            // Set initial query text
            if (initialQuery != null) {
                richEditor.setText(initialQuery);
            }
            
            // IMPORTANT: Set current database connection to LSP
            if (currentConnection != null && usedDataName.get() != null) {
                richEditor.setDatabaseConnection(
                    currentConnection.getHost(),
                    currentConnection.getPort(),
                    currentConnection.getUsername(),
                    usedDataName.get(),
                    currentConnection.getPassword()
                );
            }

            // Store the editor reference
            tabEditors.put(tabId, richEditor);

            // Get the editor's root node
            BorderPane editorRoot = richEditor.getRoot();

            HBox queryControls = new HBox(6);
            queryControls.getStyleClass().add("query-controls");

            Button executeBtn = new Button("Execute (F5)");
            executeBtn.setOnAction(e -> {
                String query = richEditor.getText();
                executeQuery(query, tabId);
            });
            executeBtn.getStyleClass().add("execute-btn");

            Button explainBtn = new Button("Explain");
            explainBtn.setOnAction(e -> {
                String query = richEditor.getText();
                explainQuery(query, tabId);
            });
            explainBtn.getStyleClass().add("secondary-btn");

            Button formatBtn = new Button("Format");
            formatBtn.setOnAction(e -> richEditor.formatQuery());
            formatBtn.getStyleClass().add("secondary-btn");

            Button clearBtn = new Button("Clear");
            clearBtn.setOnAction(e -> richEditor.clear());
            clearBtn.getStyleClass().add("secondary-btn");

            Label statusLabel = new Label("");
            statusLabel.getStyleClass().add("query-status-label");

            queryControls.getChildren().addAll(executeBtn, explainBtn, formatBtn, clearBtn);
            editorContainer.getChildren().addAll(editorRoot, queryControls, statusLabel);

        } catch (Exception e) {
            logger.error("Failed to load RichQueryEditor: " + e.getMessage(), e);
            createFallbackEditor(editorContainer, initialQuery, tabId);
        }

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

	private void createFallbackEditor(VBox editorContainer, String initialQuery, String tabId) {
		// Fallback to old TextArea editor if RichQueryEditor fails to load
		javafx.scene.control.TextArea queryEditor = new javafx.scene.control.TextArea();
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
	}

	@SuppressWarnings("unchecked")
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
		if (tab == null)
			return;

		SplitPane splitPane = (SplitPane) tab.getContent();
		VBox resultsContainer = (VBox) splitPane.getItems().get(1);
		TableView<Map<String, Object>> resultsTable = (TableView<Map<String, Object>>) resultsContainer.getChildren()
				.get(0);
		Label countLabel = (Label) ((HBox) resultsContainer.getChildren().get(1)).getChildren().get(0);
		Label timeLabel = (Label) ((HBox) resultsContainer.getChildren().get(1)).getChildren().get(1);

		// Clear previous results
		resultsTable.getItems().clear();
		resultsTable.getColumns().clear();

		BackgroundTaskService.getInstance().executeTask(() -> mySQLService.executeQuery(query),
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
				}), error -> Platform.runLater(() -> {
					updateQueryStatus(tabId, "Error: " + error.getMessage(), "red");
					showError("Query execution error: " + error.getMessage());
				}));
	}

	private void explainQuery(String query, String tabId) {
		if (query == null || query.trim().isEmpty()) {
			updateStatus("No query to explain");
			return;
		}

		updateStatus("Explaining query...");

		BackgroundTaskService.getInstance().executeTask(() -> mySQLService.explainQuery(query),
				explainResult -> Platform.runLater(() -> {
					if (explainResult.isSuccess() && explainResult.hasData()) {
						// Create a new tab for explain results
						createQueryTab("EXPLAIN " + query);
						updateStatus("Explain completed");
					} else {
						showError("Failed to explain query: " + explainResult.getMessage());
					}
				}), error -> Platform.runLater(() -> {
					showError("Explain error: " + error.getMessage());
				}));
	}

	private void formatQuery(javafx.scene.control.TextArea editor) {
		String query = editor.getText().trim();
		if (query.isEmpty())
			return;

		// Simple formatting - in production, use a proper SQL formatter
		String formatted = query.replaceAll("\\s+", " ").replaceAll("(?i)SELECT", "\nSELECT")
				.replaceAll("(?i)FROM", "\nFROM").replaceAll("(?i)WHERE", "\nWHERE")
				.replaceAll("(?i)ORDER BY", "\nORDER BY").replaceAll("(?i)GROUP BY", "\nGROUP BY")
				.replaceAll("(?i)HAVING", "\nHAVING").replaceAll("(?i)LIMIT", "\nLIMIT").replaceAll(",\\s+", ",\n    ")
				.trim();

		editor.setText(formatted);
		updateStatus("Query formatted");
	}

	private void updateStatus(String message) {
		logger.debug("Editor: " + message);
	}

	private void updateQueryStatus(String tabId, String message, String color) {
		Tab tab = queryTabs.get(tabId);
		if (tab != null) {
			SplitPane splitPane = (SplitPane) tab.getContent();
			VBox editorContainer = (VBox) splitPane.getItems().get(0);

			// Find the status label (it's the last child)
			int lastIndex = editorContainer.getChildren().size() - 1;
			if (lastIndex >= 0 && editorContainer.getChildren().get(lastIndex) instanceof Label) {
				Label statusLabel = (Label) editorContainer.getChildren().get(lastIndex);
				statusLabel.setText(message);
				statusLabel.setStyle("-fx-text-fill: " + color + ";");
			}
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
			if (mySQLService.isConnected()) {
				mySQLService.disconnect();
			}
			router.to("welcome");
		}
	}

	private ContextMenu createDynamicContextMenuForTable(TreeCell<String> cell) {

		ContextMenu contextMenu = new ContextMenu();

		MenuItem selectAllItem = new MenuItem("Select All");
		selectAllItem.setOnAction(e -> {
			String tableName = cell.getItem();
			System.out.println("SELECT * FROM " + tableName);
			// TODO: Call your SQL executor here
		});

		MenuItem alterTableItem = new MenuItem("Alter Table");
		alterTableItem.setOnAction(e -> {
			String tableName = cell.getItem();
			System.out.println("ALTER TABLE " + tableName);
			// TODO: Open alter table dialog
		});

		MenuItem clearTableItem = new MenuItem("Clear Table");
		clearTableItem.setOnAction(e -> {
			String tableName = cell.getItem();
			System.out.println("TRUNCATE TABLE " + tableName);
		});

		MenuItem dropTableItem = new MenuItem("Drop Table");
		dropTableItem.setOnAction(e -> {
			String tableName = cell.getItem();
			System.out.println("DROP TABLE " + tableName);
		});

		MenuItem refreshItem = new MenuItem("Refresh");
		refreshItem.setOnAction(e -> {
			System.out.println("Refreshing table list...");
		});

		contextMenu.getItems().addAll(selectAllItem, new SeparatorMenuItem(), alterTableItem, clearTableItem,
				dropTableItem, new SeparatorMenuItem(), refreshItem);

		return contextMenu;
	}
	
	private void updateLSPForAllTabs(String databaseName) {
        if (currentConnection == null) return;
        
        // Update each open editor with the new database
        for (Map.Entry<String, RichQueryEditor> entry : tabEditors.entrySet()) {
            RichQueryEditor editor = entry.getValue();
            if (editor != null) {
                editor.setDatabaseConnection(
                    currentConnection.getHost(),
                    currentConnection.getPort(),
                    currentConnection.getUsername(),
                    databaseName,
                    currentConnection.getPassword()
                );
            }
        }
    }

	@PreDestroy
	private void dispose() {
		if (mySQLService.isConnected()) {
			mySQLService.disconnect();
		}

		// Clean up event subscriptions
		/*
		 * EventBus.unsubscribe(CommonConstant.EVT_EXEC_QUERY);
		 * EventBus.unsubscribe(CommonConstant.EVT_NEW_QUERY_TAB);
		 * EventBus.unsubscribe(CommonConstant.EVT_FORMAT_QUERY);
		 */
	}
}