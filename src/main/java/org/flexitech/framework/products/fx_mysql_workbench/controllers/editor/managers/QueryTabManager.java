package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.managers;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.models.QueryResult;
import org.flexitech.framework.products.fx_mysql_workbench.models.ui.QueryTabModel;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.ui.components.RichQueryEditor;
import org.flexitech.framework.products.fx_mysql_workbench.utils.SQLUtils;

import io.github.itech_framework.core.utils.validator.CommonValidator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import lombok.Data;

@Data
public class QueryTabManager {
	private final Logger logger = LogManager.getLogger(QueryTabManager.class);

	private final TabPane queryTabPane;
	private final MySQLService mySQLService;
	private final ConnectionConfig currentConnection;
	private final StringProperty usedDatabaseName;

	/*
	 * private final ObservableMap<String, Tab> queryTabs; private final
	 * ObservableMap<String, RichQueryEditor> tabEditors;
	 */

	private final ObservableList<QueryTabModel> queryTabModels;

	private BooleanProperty isExecutingQuery = new SimpleBooleanProperty(false);

	private BiConsumer<String, String> queryExecutor;
	private Consumer<String> statusUpdater;
	private Consumer<String> errorShower;

	public QueryTabManager(TabPane queryTabPane, MySQLService mySQLService, ConnectionConfig currentConnection,
			StringProperty usedDatabaseName, ObservableList<QueryTabModel> queryTabModels) {
		this.queryTabPane = queryTabPane;
		this.mySQLService = mySQLService;
		this.currentConnection = currentConnection;
		this.usedDatabaseName = usedDatabaseName;
		this.queryTabModels = queryTabModels;
	}

	public void setCallbacks(BiConsumer<String, String> queryExecutor, Consumer<String> statusUpdater,
			Consumer<String> errorShower) {
		this.queryExecutor = queryExecutor;
		this.statusUpdater = statusUpdater;
		this.errorShower = errorShower;
	}

	public void createNewQueryTab() {
		int tabNumber = queryTabPane.getTabs().size() + 1;
		createQueryTab("Query " + tabNumber, "", null, null);
	}

	public void createInitialQueryTab() {
		int tabNumber = queryTabPane.getTabs().size() + 1;
		createQueryTab("Query " + tabNumber, "", null, null);
	}

	public void createQueryTab(String title, String initialQuery, String databaseName, String tableName) {
		QueryTabModel queryTabModel = new QueryTabModel();
		queryTabModel.setTable(tableName);
		queryTabModel.setDatabase(databaseName);

		System.out.println("Database:: " + databaseName + ", Table:: " + tableName);

		String tabId = "query_" + System.currentTimeMillis();
		Tab newTab = new Tab(title);
		newTab.setId(tabId);
		newTab.setClosable(true);

		newTab.setOnCloseRequest(event -> {
			queryTabModels.remove(queryTabModel);
		});

		SplitPane splitPane = createSplitPane(tabId, initialQuery, queryTabModel);
		newTab.setContent(splitPane);

		queryTabPane.getTabs().add(newTab);
		queryTabPane.getSelectionModel().select(newTab);
//        queryTabs.put(tabId, newTab);

		queryTabModel.setTab(newTab);
		queryTabModel.setTabId(tabId);

		queryTabModels.add(queryTabModel);
		if (statusUpdater != null) {
			statusUpdater.accept("Created new query tab");
		}
		if (CommonValidator.validString(initialQuery) && queryExecutor != null)
			queryExecutor.accept(initialQuery, tabId);
	}

	private SplitPane createSplitPane(String tabId, String initialQuery, QueryTabModel model) {
		SplitPane splitPane = new SplitPane();
		splitPane.setOrientation(Orientation.VERTICAL);
		splitPane.setDividerPositions(0.6);

		VBox editorContainer = createEditorContainer(tabId, initialQuery, model);
		VBox resultsContainer = createResultsContainer(tabId);

		splitPane.getItems().addAll(editorContainer, resultsContainer);
		return splitPane;
	}

	private VBox createEditorContainer(String tabId, String initialQuery, QueryTabModel model) {
		VBox editorContainer = new VBox(4);
		editorContainer.setPadding(new Insets(4));
		editorContainer.getStyleClass().add("query-editor-container");

		try {
			RichQueryEditor richEditor = io.github.itech_framework.java_fx.loader.FxComponentLoader
					.load(RichQueryEditor.class);

			if (initialQuery != null) {
				richEditor.setText(initialQuery);
			}

			if (currentConnection != null && usedDatabaseName.get() != null) {
				richEditor.setDatabaseConnection(currentConnection.getHost(), currentConnection.getPort(),
						currentConnection.getUsername(), usedDatabaseName.get(), currentConnection.getPassword());
			}

			model.setEditor(richEditor);

			BorderPane editorRoot = richEditor.getRoot();

			HBox queryControls = createQueryControls(richEditor, tabId);
			Label statusLabel = new Label("");
			statusLabel.getStyleClass().add("query-status-label");

			editorContainer.getChildren().addAll(editorRoot, queryControls, statusLabel);
			setupKeyboardShortcuts(richEditor, queryControls);

		} catch (Exception e) {
			logger.error("Failed to load RichQueryEditor: " + e.getMessage(), e);
			createFallbackEditor(editorContainer, initialQuery, tabId);
		}

		return editorContainer;
	}

	private HBox createQueryControls(RichQueryEditor editor, String tabId) {
		HBox queryControls = new HBox(6);
		queryControls.getStyleClass().add("query-controls");

		Button executeBtn = createExecuteButton(editor, tabId);
		Button executeAllBtn = createExecuteAllButton(editor, tabId);
		Button explainBtn = createExplainButton(editor, tabId);
		Button formatBtn = createFormatButton(editor);
		Button clearBtn = createClearButton(editor);

		queryControls.getChildren().addAll(executeBtn, executeAllBtn, explainBtn, formatBtn, clearBtn);
		return queryControls;
	}

	private Button createExecuteButton(RichQueryEditor editor, String tabId) {
		Button button = new Button();
		button.getStyleClass().addAll("execute-btn", "icon-button");
		button.setContentDisplay(ContentDisplay.CENTER);
		button.setGraphicTextGap(8);
		button.setTooltip(new Tooltip("Execute current query (Ctrl+Enter)"));
		button.disableProperty().bind(isExecutingQuery);

		Image executeImage = new Image(getClass().getResourceAsStream("/static/icons/run-icon.png"), 15, 15, true,
				true);
		ImageView executeImageView = new ImageView(executeImage);
		executeImageView.setFitWidth(15);
		executeImageView.setFitHeight(15);
		button.setGraphic(executeImageView);

		button.setOnAction(e -> {
			String query = editor.getText();
			if (queryExecutor != null) {
				queryExecutor.accept(query, tabId);
			}
		});

		return button;
	}

	private Button createExecuteAllButton(RichQueryEditor editor, String tabId) {
		Button button = new Button();
		button.getStyleClass().addAll("execute-all-btn", "icon-button");
		button.setContentDisplay(ContentDisplay.CENTER);
		button.setGraphicTextGap(8);
		button.setTooltip(new Tooltip("Execute all queries in the editor (Ctrl+Shift+Enter)"));
		button.disableProperty().bind(isExecutingQuery);

		Image executeAllImage = new Image(getClass().getResourceAsStream("/static/icons/play-all-icon.png"), 15, 15,
				true, true);
		ImageView executeAllImageView = new ImageView(executeAllImage);
		executeAllImageView.setFitWidth(15);
		executeAllImageView.setFitHeight(15);
		button.setGraphic(executeAllImageView);

		button.setOnAction(e -> {
			String query = CommonValidator.validString(editor.getSelectedText()) ? editor.getSelectedText()
					: editor.getText();
			executeAllQueries(query, tabId);
		});

		return button;
	}

	private Button createExplainButton(RichQueryEditor editor, String tabId) {
		Button button = new Button();
		button.getStyleClass().addAll("secondary-btn", "icon-button");
		button.setContentDisplay(ContentDisplay.CENTER);
		button.setGraphicTextGap(8);
		button.setTooltip(new Tooltip("Explain query execution plan"));

		Image explainImage = new Image(getClass().getResourceAsStream("/static/icons/info-icon.png"), 15, 15, true,
				true);
		ImageView explainImageView = new ImageView(explainImage);
		explainImageView.setFitWidth(15);
		explainImageView.setFitHeight(15);
		button.setGraphic(explainImageView);

		button.setOnAction(e -> {
			String query = editor.getText();
			explainQuery(query, tabId);
		});

		return button;
	}

	private Button createFormatButton(RichQueryEditor editor) {
		Button button = new Button();
		button.getStyleClass().addAll("secondary-btn", "icon-button");
		button.setContentDisplay(ContentDisplay.CENTER);
		button.setGraphicTextGap(8);
		button.setTooltip(new Tooltip("Format SQL code (Ctrl+Shift+F)"));

		Image formatImage = new Image(getClass().getResourceAsStream("/static/icons/format-icon.png"), 15, 15, true,
				true);
		ImageView formatImageView = new ImageView(formatImage);
		formatImageView.setFitWidth(15);
		formatImageView.setFitHeight(15);
		button.setGraphic(formatImageView);

		button.setOnAction(e -> editor.formatQuery());

		return button;
	}

	private Button createClearButton(RichQueryEditor editor) {
		Button button = new Button();
		button.getStyleClass().addAll("secondary-btn", "icon-button");
		button.setContentDisplay(ContentDisplay.CENTER);
		button.setGraphicTextGap(8);
		button.setTooltip(new Tooltip("Clear editor content"));

		Image clearImage = new Image(getClass().getResourceAsStream("/static/icons/clear-icon.png"), 15, 15, true,
				true);
		ImageView clearImageView = new ImageView(clearImage);
		clearImageView.setFitWidth(15);
		clearImageView.setFitHeight(15);
		button.setGraphic(clearImageView);

		button.setOnAction(e -> editor.clear());

		return button;
	}

	private void setupKeyboardShortcuts(RichQueryEditor editor, HBox queryControls) {
		BorderPane root = editor.getRoot();

		Button executeBtn = (Button) queryControls.getChildren().get(0);
		Button executeAllBtn = (Button) queryControls.getChildren().get(1);
		Button formatBtn = (Button) queryControls.getChildren().get(3);

		root.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
			if (event.isControlDown()) {
				switch (event.getCode()) {
				case ENTER:
					if (event.isShiftDown()) {
						if (!executeAllBtn.isDisabled()) {
							executeAllBtn.fire();
						}
					} else {
						if (!executeBtn.isDisabled()) {
							executeBtn.fire();
						}
					}
					event.consume();
					break;
				case F:
					if (event.isShiftDown()) {
						formatBtn.fire();
						event.consume();
					}
					break;
				default:
					break;
				}
			}
		});
	}

	private VBox createResultsContainer(String tabId) {
		VBox resultsContainer = new VBox(4);
		resultsContainer.setPadding(new Insets(4));
		resultsContainer.getStyleClass().add("results-container");

		TableView<Map<String, Object>> resultsTable = new TableView<>();
		resultsTable.getStyleClass().add("results-table");
		resultsTable.setId("results_" + tabId);
		resultsTable.setEditable(true);

		HBox resultsInfo = createResultsInfo(tabId);
		resultsContainer.getChildren().addAll(resultsTable, resultsInfo);

		return resultsContainer;
	}

	private HBox createResultsInfo(String tabId) {
		HBox resultsInfo = new HBox(12);
		resultsInfo.getStyleClass().add("results-info");

		Label resultsCountLabel = new Label("Results: 0 rows");
		resultsCountLabel.getStyleClass().add("results-count-label");
		resultsCountLabel.setId("count_" + tabId);

		Label executionTimeLabel = new Label("Execution time: 0ms");
		executionTimeLabel.getStyleClass().add("execution-time-label");
		executionTimeLabel.setId("time_" + tabId);

		resultsInfo.getChildren().addAll(resultsCountLabel, executionTimeLabel);
		return resultsInfo;
	}

	private void createFallbackEditor(VBox editorContainer, String initialQuery, String tabId) {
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
		executeBtn.setOnAction(e -> {
			if (queryExecutor != null) {
				queryExecutor.accept(queryEditor.getText(), tabId);
			}
		});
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

	public void executeAllQueries(String query, String tabId) {

		QueryTabModel model = queryTabModels.stream().filter(d -> d.getTabId().equals(tabId)).findFirst().orElse(null);

		if (model == null) {
			logger.error("Execute query on unknow tab!");
			return;
		}

		if (!CommonValidator.validString(query)) {
			if (statusUpdater != null)
				statusUpdater.accept("No query to execute");
			if (errorShower != null)
				errorShower.accept("No query to execute.");
			return;
		}

		List<String> queries = SQLUtils.splitQueriesIntelligently(query);

		if (queries.isEmpty()) {
			if (statusUpdater != null)
				statusUpdater.accept("No valid queries found");
			return;
		}

		if (queries.size() == 1) {
			if (queryExecutor != null) {
				queryExecutor.accept(query, tabId);
			}
			return;
		}

		isExecutingQuery.set(true);
		updateQueryStatus(tabId, "Starting execution of " + queries.size() + " queries...", "gray", model.getTab());

		// Simplified execution - in reality you'd need BackgroundTaskService
		new Thread(() -> {
			int successful = 0;
			int failed = 0;

			for (int i = 0; i < queries.size(); i++) {
				String currentQuery = queries.get(i).trim();

				if (currentQuery.isEmpty() || currentQuery.startsWith("--")) {
					continue;
				}

				try {
					QueryResult result = mySQLService.executeQuery(currentQuery);
					if (result.isSuccess()) {
						successful++;
					} else {
						failed++;
					}
				} catch (Exception e) {
					failed++;
				}
			}

			isExecutingQuery.set(false);
			final int finalSuccessful = successful;
			final int finalFailed = failed;

			javafx.application.Platform.runLater(() -> {
				String message = String.format("Execution complete: %d/%d successful, %d failed", finalSuccessful,
						queries.size(), finalFailed);
				updateQueryStatus(tabId, message, finalFailed == 0 ? "green" : "orange", model.getTab());
				if (statusUpdater != null)
					statusUpdater.accept(message);
			});
		}).start();
	}

	public void explainQuery(String query, String tabId) {
		if (query == null || query.trim().isEmpty()) {
			if (statusUpdater != null)
				statusUpdater.accept("No query to explain");
			return;
		}

		if (statusUpdater != null)
			statusUpdater.accept("Explaining query...");

		// In reality, you'd use BackgroundTaskService
		new Thread(() -> {
			try {
				QueryResult explainResult = mySQLService.explainQuery(query);
				javafx.application.Platform.runLater(() -> {
					if (explainResult.isSuccess() && explainResult.hasData()) {
						createQueryTab("EXPLAIN", "EXPLAIN " + query, null, null);
						if (statusUpdater != null)
							statusUpdater.accept("Explain completed");
					} else {
						if (errorShower != null) {
							errorShower.accept("Failed to explain query: " + explainResult.getMessage());
						}
					}
				});
			} catch (Exception e) {
				javafx.application.Platform.runLater(() -> {
					if (errorShower != null)
						errorShower.accept("Explain error: " + e.getMessage());
				});
			}
		}).start();
	}

	private void formatQuery(javafx.scene.control.TextArea editor) {
		String query = editor.getText().trim();
		if (query.isEmpty())
			return;

		String formatted = query.replaceAll("\\s+", " ").replaceAll("(?i)SELECT", "\nSELECT")
				.replaceAll("(?i)FROM", "\nFROM").replaceAll("(?i)WHERE", "\nWHERE")
				.replaceAll("(?i)ORDER BY", "\nORDER BY").replaceAll("(?i)GROUP BY", "\nGROUP BY")
				.replaceAll("(?i)HAVING", "\nHAVING").replaceAll("(?i)LIMIT", "\nLIMIT").replaceAll(",\\s+", ",\n    ")
				.trim();

		editor.setText(formatted);
		if (statusUpdater != null)
			statusUpdater.accept("Query formatted");
	}

	public void updateQueryStatus(String tabId, String message, String color, Tab tab) {
		if (tab != null) {
			SplitPane splitPane = (SplitPane) tab.getContent();
			VBox editorContainer = (VBox) splitPane.getItems().get(0);

			int lastIndex = editorContainer.getChildren().size() - 1;
			if (lastIndex >= 0 && editorContainer.getChildren().get(lastIndex) instanceof Label) {
				Label statusLabel = (Label) editorContainer.getChildren().get(lastIndex);
				statusLabel.setText(message);
				statusLabel.setStyle("-fx-text-fill: " + color + ";");
			}
		}
	}

	public void updateLSPForAllTabs(String databaseName) {
		if (currentConnection == null)
			return;

		for (QueryTabModel model : queryTabModels) {
			RichQueryEditor editor = model.getEditor();
			if (editor != null) {
				editor.setDatabaseConnection(currentConnection.getHost(), currentConnection.getPort(),
						currentConnection.getUsername(), databaseName, currentConnection.getPassword());
			}
		}
	}

	public String getQueryFromTab(Tab tab, RichQueryEditor editor) {
		if (tab == null)
			return "";

		String tabId = tab.getId();

		if (editor != null) {
			return CommonValidator.validString(editor.getSelectedText()) ? editor.getSelectedText() : editor.getText();
		}

		// Fallback for legacy tabs
		try {
			SplitPane splitPane = (SplitPane) tab.getContent();
			VBox editorContainer = (VBox) splitPane.getItems().get(0);
			BorderPane editorRoot = (BorderPane) editorContainer.getChildren().get(0);

			if (editorRoot.getUserData() instanceof RichQueryEditor) {
				return ((RichQueryEditor) editorRoot.getUserData()).getText();
			}

			javafx.scene.control.TextArea queryEditor = (javafx.scene.control.TextArea) editorContainer.getChildren()
					.get(0);
			return queryEditor.getText().trim();
		} catch (Exception e) {
			logger.error("Error getting query from tab: " + e.getMessage());
			return "";
		}
	}

	public BooleanProperty isExecutingQueryProperty() {
		return isExecutingQuery;
	}
}