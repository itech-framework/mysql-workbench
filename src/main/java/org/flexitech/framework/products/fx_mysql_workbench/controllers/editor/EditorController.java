package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.common.CommonConstant;
import org.flexitech.framework.products.fx_mysql_workbench.common.enums.DatabaseViewType;
import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseObject;
import org.flexitech.framework.products.fx_mysql_workbench.models.DatabaseView;
import org.flexitech.framework.products.fx_mysql_workbench.models.QueryResult;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.ui.components.RichQueryEditor;
import org.flexitech.framework.products.fx_mysql_workbench.utils.CommonUtils;
import org.flexitech.framework.products.fx_mysql_workbench.utils.database.DatabaseActionHandler;
import org.flexitech.framework.products.fx_mysql_workbench.utils.database.DatabaseContextMenuFactory;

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
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

@FxController
public class EditorController implements Routable, DatabaseActionHandler {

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
	private Map<String, DatabaseObject> databaseObjects = new HashMap<>();
	private ObservableList<String> queryHistory = FXCollections.observableArrayList();
	private Map<String, Tab> queryTabs = new HashMap<>();
	private Map<String, RichQueryEditor> tabEditors = new HashMap<>();

	private StringProperty usedDatabaseName = new SimpleStringProperty("");
	private StringProperty currentDatabaseName = new SimpleStringProperty("");

	private DatabaseContextMenuFactory contextMenuFactory;

	private BooleanProperty isExecutingQuery = new SimpleBooleanProperty(false);

	@OnInit
	public void onInit() {
		contextMenuFactory = new DatabaseContextMenuFactory(this, currentDatabaseName, usedDatabaseName);
		setupQueryHistory();
		queryHistoryList.setItems(queryHistory);
		updateStatus("Ready to connect");
		setUpTreeActionListener();
		// Listen for tab changes to update the active editor

		usedDatabaseName.addListener((observable, oldValue, newValue) -> {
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

		currentDatabaseName.addListener((observable, oldValue, newValue) -> {

			System.out.println("Current db change from [" + oldValue + "] to [" + newValue + "].");
			System.out.println("Listener thread: " + Thread.currentThread().getName());

			// Also log from within the factory
			if (contextMenuFactory != null) {
				System.out
						.println("Factory sees currentDatabaseName as: " + contextMenuFactory.getCurrentDatabaseName());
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
			TreeCell<DatabaseView> cell = new TreeCell<>() {
				@Override
				protected void updateItem(DatabaseView item, boolean empty) {
					super.updateItem(item, empty);
					setText(empty ? null : item.getName());

					// Clear previous style
					setStyle("");

					if (empty || item == null) {
						setText(null);
						setGraphic(null);
						setContextMenu(null);
						setStyle("");
					} else {
						setText(item.getName());

						// Apply styling based on type and current database
						applyItemStyle(item);

						// Create context menu using factory
						TreeItem<DatabaseView> treeItem = getTreeItem();
						setContextMenu(contextMenuFactory.createContextMenu(item, treeItem));
					}
				}

				private void applyItemStyle(DatabaseView item) {
					String style = "";

					// Bold for currently used database
					if (item.getType() == DatabaseViewType.DATABASE && item.getName().equals(usedDatabaseName.get())) {
						style += "-fx-font-weight: bold; -fx-text-fill: #2c3e50;";
					}

					// Different colors for different types
					switch (item.getType()) {
					case TABLE:
						style += "-fx-text-fill: #2980b9;";
						break;
					case VIEW:
						style += "-fx-text-fill: #27ae60;";
						break;
					case PROCEDURE:
						style += "-fx-text-fill: #8e44ad;";
						break;
					case FUNCTIONS:
						style += "-fx-text-fill: #d35400;";
						break;
					default:
						break;
					}

					setStyle(style);
				}
			};

			cell.setOnMouseClicked(event -> {
				TreeItem<DatabaseView> treeItem = cell.getTreeItem();
				if(treeItem == null) return;
				DatabaseView value = treeItem.getValue();

				if (event.getClickCount() == 2 && !cell.isEmpty()) {

					// Check if this is a database node
					if (DatabaseViewType.DATABASE.equals(value.getType())) {

						// Double-click on database node - set as current database
						usedDatabaseName.set(value.getName());
						currentDatabaseName.set(value.getName());

						// Show confirmation
						updateStatus("Now using database: " + value);

						// Refresh to update bold styling
						connectionsTreeView.refresh();
					}
				}
			});

			return cell;
		});

		connectionsTreeView.getFocusModel().focusedItemProperty().addListener((obs, old, newVal) -> {
			if (newVal == null)
				return;
			if (DatabaseViewType.DATABASE.equals(newVal.getValue().getType())) {
				currentDatabaseName.set(newVal.getValue().getName());
			}
			if (DatabaseViewType.TABLE.equals(newVal.getValue().getType())) {
				if (newVal.getParent() != null && newVal.getParent().getParent() != null
						&& newVal.getParent().getParent().getValue() != null
						&& DatabaseViewType.DATABASE.equals(newVal.getParent().getParent().getValue().getType())) {
					currentDatabaseName.set(newVal.getParent().getParent().getValue().getName());
				}
			}
			connectionsTreeView.refresh();
		});
	}

	public void initializeConnection(ConnectionConfig arg, String id) {
		if (arg instanceof ConnectionConfig) {
			currentConnection = (ConnectionConfig) arg;
			initializeConnection();

			EventBus.subscribe(CommonConstant.EVT_EXEC_QUERY, id, data -> {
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
		connectionsTreeView.setRoot(new TreeItem<>(new DatabaseView(DatabaseViewType.OTHER, "Connecting...")));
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
			connectionsTreeView.setRoot(new TreeItem<>(DatabaseView.placeholderView("Connection failed!")));
		}));
	}

	private void setupDatabaseTree() {
		TreeItem<DatabaseView> root = new TreeItem<>(new DatabaseView(DatabaseViewType.DATABASES_PARENT, "Databases"));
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
	private void loadDatabases(TreeItem<DatabaseView> root) {
		root.getChildren().clear();
		root.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Loading...")));

		BackgroundTaskService.getInstance().executeTask(() -> mySQLService.getDatabases(),
				databases -> Platform.runLater(() -> {
					root.getChildren().clear();
					for (String dbName : databases) {
						TreeItem<DatabaseView> dbItem = new TreeItem<>(
								new DatabaseView(DatabaseViewType.DATABASE, dbName));

						// Add placeholder children that will load on expand
						TreeItem<DatabaseView> tablesPlaceholder = new TreeItem<>(
								new DatabaseView(DatabaseViewType.TABLES_PARENT, "Tables (0)"));
						TreeItem<DatabaseView> viewsPlaceholder = new TreeItem<>(
								new DatabaseView(DatabaseViewType.VIEWS_PARENT, "Views (0)"));
						TreeItem<DatabaseView> proceduresPlaceholder = new TreeItem<>(
								new DatabaseView(DatabaseViewType.PRODUCERS_PARENT, "Producers (0)"));
						TreeItem<DatabaseView> functionsPlaceholder = new TreeItem<>(
								new DatabaseView(DatabaseViewType.FUNCTIONS_PARENT, "Functions (0)"));

						dbItem.getChildren().addAll(tablesPlaceholder, viewsPlaceholder, proceduresPlaceholder,
								functionsPlaceholder);

						dbItem.expandedProperty().addListener((obs, wasExpanded, isNowExpanded) -> {
							if (isNowExpanded && !wasExpanded) {
								// Check if we still have placeholder children
								if (!dbItem.getChildren().isEmpty() && DatabaseViewType.TABLES_PARENT
										.equals(dbItem.getChildren().get(0).getValue().getType())) {
									currentDatabaseName.set(dbName);
									loadDatabaseObjects(dbItem, dbName);
								}
							}
						});

						root.getChildren().add(dbItem);
					}

					String currentDb = mySQLService.getCurrentDatabase();
					if (currentDb != null) {
						for (TreeItem<DatabaseView> dbItem : root.getChildren()) {
							if (dbItem.getValue().getName().equals(currentDb)) {
								connectionsTreeView.getSelectionModel().select(dbItem);
								usedDatabaseName.set(currentDb);
								break;
							}
						}
					}
				}), error -> Platform.runLater(() -> {
					root.getChildren().clear();
					root.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Error loading databases")));
					showError("Failed to load databases: " + error.getMessage());
				}));
	}

	@SuppressWarnings("unchecked")
	private void loadDatabaseObjects(TreeItem<DatabaseView> dbItem, String databaseName) {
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
				if (currentDatabase != null && !currentDatabase.equals(databaseName)
						&& !databaseName.equals(usedDatabaseName.get())) {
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
			TreeItem<DatabaseView> tablesItem = new TreeItem<>(
					new DatabaseView(DatabaseViewType.TABLES_PARENT, "Tables (" + objects.get("tables").size() + ")"));
			for (DatabaseObject table : objects.get("tables")) {
				TreeItem<DatabaseView> tableItem = new TreeItem<>(
						new DatabaseView(DatabaseViewType.TABLE, table.getName()));
				tableItem.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Columns")));
				tableItem.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Indexes")));
				tableItem.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Data")));
				tablesItem.getChildren().add(tableItem);

				databaseObjects.put(loadedDatabase + "." + table.getName(), table);
			}

			// Add views
			TreeItem<DatabaseView> viewsItem = new TreeItem<>(
					new DatabaseView(DatabaseViewType.VIEWS_PARENT, "Views (" + objects.get("views").size() + ")"));
			for (DatabaseObject view : objects.get("views")) {
				viewsItem.getChildren().add(new TreeItem<>(new DatabaseView(DatabaseViewType.VIEW, view.getName())));
				databaseObjects.put(loadedDatabase + "." + view.getName(), view);
			}

			// Add procedures
			TreeItem<DatabaseView> proceduresItem = new TreeItem<>(new DatabaseView(DatabaseViewType.PRODUCERS_PARENT,
					"Procedures (" + objects.get("procedures").size() + ")"));
			for (DatabaseObject proc : objects.get("procedures")) {
				proceduresItem.getChildren()
						.add(new TreeItem<>(new DatabaseView(DatabaseViewType.PROCEDURE, proc.getName())));
			}

			// Add functions
			TreeItem<DatabaseView> functionsItem = new TreeItem<>(new DatabaseView(DatabaseViewType.FUNCTIONS_PARENT,
					"Functions (" + objects.get("functions").size() + ")"));
			for (DatabaseObject func : objects.get("functions")) {
				functionsItem.getChildren()
						.add(new TreeItem<>(new DatabaseView(DatabaseViewType.FUNCTIONS, func.getName())));
			}

			dbItem.getChildren().addAll(tablesItem, viewsItem, proceduresItem, functionsItem);

			// Expand the first level
			tablesItem.setExpanded(true);

			updateStatus("Loaded objects for database: " + loadedDatabase);
		}), error -> Platform.runLater(() -> {
			connectionsTreeView.setCursor(Cursor.DEFAULT);
			dbItem.getChildren().clear();
			dbItem.getChildren().add(new TreeItem<>(DatabaseView.placeholderView("Error loading objects")));
			showError("Failed to load database objects: " + error.getMessage());
		}));
	}

	private void handleNodeSelection(TreeItem<DatabaseView> node) {
		if (node == null || node.isLeaf())
			return;

//		String nodeValue = node.getValue();

		if (DatabaseViewType.TABLE.equals(node.getValue().getType())) {
			String tableName = node.getValue().getName();
			String databaseName = getDatabaseNameFromNode(node);

			if (databaseName != null) {
				loadTableInfo(databaseName, tableName);
			}
		}
	}

	private String getDatabaseNameFromNode(TreeItem<DatabaseView> node) {
		TreeItem<DatabaseView> current = node;
		while (current != null) {
			if (DatabaseViewType.DATABASE.equals(current.getValue().getType())) {
				return current.getValue().getName();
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

					tableInfoLabel.setText(
							"Columns: " + CommonUtils.analyse(tableInfo.getColumns(), Collections.emptyList()).size()
									+ " | Indexes: "
									+ CommonUtils.analyse(
											CommonUtils.analyse(tableInfo.getColumns(), Collections.emptyList()),
											Collections.emptyList()).size());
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
		int tabNumber = queryTabPane.getTabs().size() + 1;
		createQueryTab("Query " + tabNumber, "");
	}

	private void createInitialQueryTab() {
		int tabNumber = queryTabPane.getTabs().size() + 1;
		createQueryTab("Query " + tabNumber, "");
	}

	private void createQueryTab(String tab, String initialQuery) {

		String tabId = "query_" + System.currentTimeMillis();
		Tab newTab = new Tab(tab);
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
			if (currentConnection != null && usedDatabaseName.get() != null) {
				richEditor.setDatabaseConnection(currentConnection.getHost(), currentConnection.getPort(),
						currentConnection.getUsername(), usedDatabaseName.get(), currentConnection.getPassword());
			}

			// Store the editor reference
			tabEditors.put(tabId, richEditor);

			// Get the editor's root node
			BorderPane editorRoot = richEditor.getRoot();

			HBox queryControls = new HBox(6);
			queryControls.getStyleClass().add("query-controls");

			Button executeBtn = new Button("Execute (F5)");
			executeBtn.getStyleClass().add("execute-btn"); // IMPORTANT

			ProgressIndicator progressIndicator = new ProgressIndicator();
			progressIndicator.setVisible(false);
			progressIndicator.setPrefSize(18, 18);
			progressIndicator.setMinSize(18, 18);
			progressIndicator.setMaxSize(18, 18);
			progressIndicator.getStyleClass().add("custom-dot-spinner");
			progressIndicator.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);

			executeBtn.setContentDisplay(ContentDisplay.CENTER);
			executeBtn.setGraphicTextGap(8);

			executeBtn.disableProperty().bind(isExecutingQuery);

			isExecutingQuery.addListener((obs, oldVal, newVal) -> {
				if (newVal) {
					progressIndicator.setVisible(true);
					executeBtn.setText("Executing...");
					executeBtn.setGraphic(progressIndicator);
				} else {
					progressIndicator.setVisible(false);
					executeBtn.setText("Execute (F5)");
					executeBtn.setGraphic(null);
				}
			});

			executeBtn.setOnAction(e -> {
				String query = richEditor.getText();
				executeQuery(query, tabId);
			});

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

		if (isExecutingQuery.get()) {
			showError("A query is already running!");
			return;
		}

		isExecutingQuery.set(true);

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
		if (tab == null) {
			isExecutingQuery.set(false);
			return;
		}

		SplitPane splitPane = (SplitPane) tab.getContent();
		VBox resultsContainer = (VBox) splitPane.getItems().get(1);
		TableView<Map<String, Object>> resultsTable = (TableView<Map<String, Object>>) resultsContainer.getChildren()
				.get(0);
		Label countLabel = (Label) ((HBox) resultsContainer.getChildren().get(1)).getChildren().get(0);
		Label timeLabel = (Label) ((HBox) resultsContainer.getChildren().get(1)).getChildren().get(1);

		// Clear previous results
		resultsTable.getItems().clear();
		resultsTable.getColumns().clear();

		// Run query in background
		BackgroundTaskService.getInstance().executeTask(() -> mySQLService.executeQuery(query),
				queryResult -> Platform.runLater(() -> {
					long executionTime = queryResult.getQueryTime();

					if (queryResult.isSuccess()) {
						updateQueryStatus(tabId, "Query executed successfully", "green");

						if (queryResult.hasData()) {
							for (String column : queryResult.getColumns()) {
								TableColumn<Map<String, Object>, Object> col = new TableColumn<>(column);
								col.setCellValueFactory(data -> {
									Map<String, Object> row = data.getValue();
									Object value = row.get(column);
									return new javafx.beans.property.SimpleObjectProperty<>(value);
								});
								resultsTable.getColumns().add(col);
							}

							final int chunkSize = 500;
							List<Map<String, Object>> allData = queryResult.getData();
							final int totalRows = allData.size();

							new Thread(() -> {
								for (int i = 0; i < totalRows; i += chunkSize) {
									int fromIndex = i;
									int toIndex = Math.min(i + chunkSize, totalRows);
									List<Map<String, Object>> chunk = allData.subList(fromIndex, toIndex);

									Platform.runLater(() -> {
										resultsTable.getItems().addAll(chunk);
										countLabel.setText("Results: " + resultsTable.getItems().size() + " rows");
									});

									try {
										Thread.sleep(10);
									} catch (InterruptedException ignored) {
									}
								}

								Platform.runLater(() -> {
									timeLabel.setText(String.format("Execution time: %dms", executionTime));
									updateStatus("Query completed in " + executionTime + "ms");
									isExecutingQuery.set(false);
								});
							}).start();

						} else {
							countLabel.setText("Affected rows: " + queryResult.getAffectedRows());
							timeLabel.setText(String.format("Execution time: %dms", executionTime));
							updateStatus("Query completed in " + executionTime + "ms");
							isExecutingQuery.set(false);
						}

					} else {
						updateQueryStatus(tabId, "Query failed: " + queryResult.getMessage(), "red");
						showError("Query failed: " + queryResult.getMessage());
						isExecutingQuery.set(false);
					}

				}), error -> Platform.runLater(() -> {
					updateQueryStatus(tabId, "Error: " + error.getMessage(), "red");
					showError("Query execution error: " + error.getMessage());
					isExecutingQuery.set(false);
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
						createQueryTab("EXPLAIN", "EXPLAIN " + query);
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

	
	private void updateLSPForAllTabs(String databaseName) {
		if (currentConnection == null)
			return;

		// Update each open editor with the new database
		for (Map.Entry<String, RichQueryEditor> entry : tabEditors.entrySet()) {
			RichQueryEditor editor = entry.getValue();
			if (editor != null) {
				editor.setDatabaseConnection(currentConnection.getHost(), currentConnection.getPort(),
						currentConnection.getUsername(), databaseName, currentConnection.getPassword());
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

	@Override
	public void onUseDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		usedDatabaseName.set(database.getName());
		updateStatus("Now using database: " + database.getName());
		connectionsTreeView.refresh();
	}

	@Override
	public void onNewQuery(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		createQueryTab("", null);
		// queryTextArea.setText(query);
		updateStatus("New query window ready for database: " + database.getName());
	}

	@Override
	public void onCreateTable(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		updateStatus("Creating new table in database: " + database.getName());
		// Show table creation dialog
		showCreateTableDialog(database);
	}

	@Override
	public void onCreateView(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		updateStatus("Creating new view in database: " + database.getName());
		// Show view creation dialog
	}

	@Override
	public void onCreateProcedure(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		updateStatus("Creating new stored procedure in database: " + database.getName());
		// Show procedure creation dialog
	}

	@Override
	public void onBackupDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		updateStatus("Starting backup for database: " + database.getName());
		// Show backup dialog
		showBackupDialog(database);
	}

	@Override
	public void onRestoreDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		updateStatus("Starting restore for database: " + database.getName());
		// Show restore dialog
		showRestoreDialog();
	}

	@Override
	public void onDatabaseProperties(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		updateStatus("Showing properties for database: " + database.getName());
		// Show database properties dialog
		showPropertiesDialog(database);
	}

	@Override
	public void onRefreshDatabase(DatabaseView database, TreeItem<DatabaseView> treeItem) {
		updateStatus("Refreshing database: " + database.getName());
		// Refresh database tree
		refreshTreeItem(treeItem);
	}

	// Table Action Implementations

	@Override
	public void onOpenTable(DatabaseView table, TreeItem<DatabaseView> treeItem) {
		String databaseName = currentDatabaseName.get();
		if (databaseName == null || databaseName.isEmpty()) {
//	        showAlert("Error", "No database selected", "Please select a database first.");
			return;
		}

		String query = "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "` LIMIT 1000";

		createQueryTab(table.getName(), query);
		EventBus.publish(CommonConstant.EVT_EXEC_QUERY, query);
		updateStatus("Opened table: " + table.getName() + " from database: " + databaseName);
	}

	@Override
	public void onSelectTopRows(DatabaseView table, TreeItem<DatabaseView> treeItem, int rowCount) {
		String databaseName = currentDatabaseName.get();
		if (databaseName == null || databaseName.isEmpty()) {
//	        showAlert("Error", "No database selected", "Please select a database first.");
			return;
		}

		String query;
		if (rowCount == -1) {
			query = "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "`";
		} else {
			query = "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "` LIMIT " + rowCount;
		}

		createQueryTab(table.getName() + " (Select)", query);
		EventBus.publish(CommonConstant.EVT_EXEC_QUERY, query);
		updateStatus("Generated SELECT query for table: " + table.getName());
	}

	@Override
	public void onDesignTable(DatabaseView table, TreeItem<DatabaseView> treeItem) {
		String databaseName = currentDatabaseName.get();
		if (databaseName == null || databaseName.isEmpty()) {
//	        showAlert("Error", "No database selected", "Please select a database first.");
			return;
		}

		updateStatus("Opening designer for table: " + table.getName());

		String query = "SHOW CREATE TABLE `" + databaseName + "`.`" + table.getName() + "`";
		createQueryTab("Design: " + table.getName(), query);
		updateStatus("Table design opened for: " + table.getName());
	}

	@Override
	public void onEditTableData(DatabaseView table, TreeItem<DatabaseView> treeItem) {
		String databaseName = currentDatabaseName.get();
		if (databaseName == null || databaseName.isEmpty()) {
//	        showAlert("Error", "No database selected", "Please select a database first.");
			return;
		}

		updateStatus("Opening data editor for table: " + table.getName());

		String query = "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "` LIMIT 1000";
		createQueryTab("Edit: " + table.getName(), query);
		updateStatus("Data editor opened for table: " + table.getName());
	}

	@Override
	public void onScriptTable(DatabaseView table, TreeItem<DatabaseView> treeItem, String scriptType) {
		String databaseName = currentDatabaseName.get();
		if (databaseName == null || databaseName.isEmpty()) {
//	        showAlert("Error", "No database selected", "Please select a database first.");
			return;
		}

		String script = "";
		switch (scriptType) {
		case "CREATE":
			script = "SHOW CREATE TABLE `" + databaseName + "`.`" + table.getName() + "`;\n";
			break;
		case "SELECT":
			script = "SELECT * FROM `" + databaseName + "`.`" + table.getName() + "`;\n";
			break;
		case "INSERT":
			script = "INSERT INTO `" + databaseName + "`.`" + table.getName() + "` (columns) VALUES (values);\n";
			break;
		case "UPDATE":
			script = "UPDATE `" + databaseName + "`.`" + table.getName() + "` SET column = value WHERE condition;\n";
			break;
		case "DELETE":
			script = "DELETE FROM `" + databaseName + "`.`" + table.getName() + "` WHERE condition;\n";
			break;
		case "DROP":
			script = "DROP TABLE `" + databaseName + "`.`" + table.getName() + "`;\n";
			break;
		}

		createQueryTab(table.getName() + " - " + scriptType, script);
		updateStatus("Generated " + scriptType + " script for table: " + table.getName());
	}

	@Override
	public void onRenameTable(DatabaseView table, TreeItem<DatabaseView> treeItem) {
		String databaseName = currentDatabaseName.get();
		if (databaseName == null || databaseName.isEmpty()) {
//	        showAlert("Error", "No database selected", "Please select a database first.");
			return;
		}

		updateStatus("Renaming table: " + table.getName());

		TextInputDialog dialog = new TextInputDialog(table.getName());
		dialog.setTitle("Rename Table");
		dialog.setHeaderText("Enter new name for table: " + table.getName());
		dialog.setContentText("New table name:");

		dialog.showAndWait().ifPresent(newName -> {
			if (!newName.trim().isEmpty() && !newName.equals(table.getName())) {
				String renameQuery = "RENAME TABLE `" + databaseName + "`.`" + table.getName() + "` TO `" + databaseName
						+ "`.`" + newName + "`";
//	            createQueryTab("Rename Table", renameQuery);
				QueryResult res = mySQLService.executeQuery(renameQuery);
				if (res.isSuccess()) {
					treeItem.getValue().setName(newName);
					connectionsTreeView.refresh();
					updateStatus("Generated rename query for table: " + table.getName());
				}
			}
		});
	}

	@Override
	public void onDeleteTable(DatabaseView table, TreeItem<DatabaseView> treeItem) {
		String databaseName = currentDatabaseName.get();
		if (databaseName == null || databaseName.isEmpty()) {
//	        showAlert("Error", "No database selected", "Please select a database first.");
			return;
		}

		updateStatus("Deleting table: " + table.getName());

		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Delete Table");
		alert.setHeaderText("Delete Table: " + table.getName());
		alert.setContentText("Are you sure you want to delete this table?\n" + "Database: " + databaseName + "\n"
				+ "This action cannot be undone!");

		alert.showAndWait().ifPresent(result -> {
			if (result == ButtonType.OK) {
				String deleteQuery = "DROP TABLE `" + databaseName + "`.`" + table.getName() + "`";
				QueryResult res = mySQLService.executeQuery(deleteQuery);
				if (res.isSuccess()) {
					if (treeItem != null) {
						TreeItem<DatabaseView> parent = treeItem.getParent();
						if (parent != null) {
							parent.getChildren().remove(treeItem);
						}
					}
					connectionsTreeView.refresh();
					updateStatus("Generated delete query for table: " + table.getName());
				}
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
		Clipboard clipboard = Clipboard.getSystemClipboard();
		ClipboardContent content = new ClipboardContent();
		content.putString(table.getName());
		clipboard.setContent(content);
		updateStatus("Copied table name: " + table.getName());
	}

	@Override
	public void onExportTable(DatabaseView table, TreeItem<DatabaseView> treeItem, String format) {
		updateStatus("Exporting table " + table.getName() + " to " + format + " format");
		// Show export dialog
		showExportDialog(table, format);
	}

	// Schema/Folder Actions

	@Override
	public void onCreateInSchema(DatabaseView schema, TreeItem<DatabaseView> treeItem, String itemType) {
		updateStatus("Creating new " + itemType + " in schema: " + schema.getName());
		// Show creation dialog based on itemType
		if (itemType.equals("TABLE")) {
			showCreateTableDialog(schema);
		} else if (itemType.equals("VIEW")) {
			showCreateViewDialog(schema);
		}
	}

	@Override
	public void onRefreshSchema(DatabaseView schema, TreeItem<DatabaseView> treeItem) {
		updateStatus("Refreshing schema: " + schema.getName());
		refreshTreeItem(treeItem);
	}

	// Common Actions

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
		Clipboard clipboard = Clipboard.getSystemClipboard();
		ClipboardContent content = new ClipboardContent();
		content.putString(item.getName());
		clipboard.setContent(content);
		updateStatus("Copied name: " + item.getName());
	}

	// Helper Methods

	private void updateStatus(String message) {
		/*
		 * if (statusLabel != null) { statusLabel.setText(message); }
		 */
		System.out.println("[STATUS] " + message);
	}

	private void refreshTreeItem(TreeItem<DatabaseView> treeItem) {
		// Implement refresh logic here
		// This might involve re-fetching children from the database
		System.out.println("Refreshing tree item: " + treeItem.getValue().getName());
	}

	/*
	 * private String generateTableScript(DatabaseView table, String scriptType) {
	 * // Generate SQL script based on scriptType switch (scriptType) { case
	 * "CREATE": return generateCreateScript(table); case "SELECT": return
	 * "SELECT * FROM " + table.getName(); case "INSERT": return
	 * generateInsertScript(table); case "UPDATE": return "UPDATE " +
	 * table.getName() + " SET column = value WHERE condition"; case "DELETE":
	 * return "DELETE FROM " + table.getName() + " WHERE condition"; case "DROP":
	 * return "DROP TABLE " + table.getName(); default: return
	 * "-- Script generation not implemented for type: " + scriptType; } }
	 */

	/*
	 * private String generateCreateScript(DatabaseView table) { // This would
	 * normally fetch the table definition from the database return "CREATE TABLE "
	 * + table.getName() + " (\n" + "    id INT PRIMARY KEY,\n" +
	 * "    name VARCHAR(100),\n" + "    created_date DATETIME DEFAULT GETDATE()\n"
	 * + ");"; }
	 * 
	 * private String generateInsertScript(DatabaseView table) { return
	 * "INSERT INTO " + table.getName() + " (id, name, created_date)\n" +
	 * "VALUES (1, 'Sample Data', GETDATE());"; }
	 */

	// Dialog methods (stubs - you would implement these)

	private void showCreateTableDialog(DatabaseView parent) {
		System.out.println("Showing create table dialog for: " + parent.getName());
		// Implementation
	}

	private void showBackupDialog(DatabaseView database) {
		System.out.println("Showing backup dialog for: " + database.getName());
		// Implementation
	}

	private void showRestoreDialog() {
		System.out.println("Showing restore dialog");
		// Implementation
	}

	private void showPropertiesDialog(DatabaseView item) {
		System.out.println("Showing properties dialog for: " + item.getName());
		// Implementation
	}

	/*
	 * private void openTableDesigner(DatabaseView table) {
	 * System.out.println("Opening table designer for: " + table.getName()); //
	 * Implementation }
	 * 
	 * private void openDataEditor(DatabaseView table) {
	 * System.out.println("Opening data editor for: " + table.getName()); //
	 * Implementation }
	 * 
	 * private void showRenameDialog(DatabaseView table, TreeItem<DatabaseView>
	 * treeItem) { System.out.println("Showing rename dialog for: " +
	 * table.getName()); // Implementation }
	 * 
	 * private void showDeleteConfirmation(DatabaseView table,
	 * TreeItem<DatabaseView> treeItem) {
	 * System.out.println("Showing delete confirmation for: " + table.getName()); //
	 * Implementation }
	 */

	private void showExportDialog(DatabaseView table, String format) {
		System.out.println("Showing export dialog for table: " + table.getName() + ", format: " + format);
		// Implementation
	}

	private void showCreateViewDialog(DatabaseView schema) {
		System.out.println("Showing create view dialog for schema: " + schema.getName());
		// Implementation
	}

	/*
	 * private void executeQueryAndShowInNewTab(String databaseName, String query,
	 * String tabTitle) { String fullQuery; if (usedDatabaseName.get() != null &&
	 * !usedDatabaseName.get().isEmpty()) { fullQuery = "USE " +
	 * usedDatabaseName.get() + ";\n" + query; } else { fullQuery = "USE " +
	 * databaseName + ";\n" + query; }
	 * 
	 * createQueryTab(tabTitle, fullQuery); Tab newTab =
	 * queryTabPane.getSelectionModel().getSelectedItem(); if (newTab != null) {
	 * executeQuery(fullQuery, newTab.getId()); } }
	 */
}