package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.managers;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.common.QuadConsumer;
import org.flexitech.framework.products.fx_mysql_workbench.models.ColumnInfo;
import org.flexitech.framework.products.fx_mysql_workbench.models.QueryResult;
import org.flexitech.framework.products.fx_mysql_workbench.models.TableMetadata;
import org.flexitech.framework.products.fx_mysql_workbench.models.ui.QueryTabModel;
import org.flexitech.framework.products.fx_mysql_workbench.models.ui.TableChange;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.ui.components.RichQueryEditor;
import org.flexitech.framework.products.fx_mysql_workbench.utils.SQLGenerationUtils;
import org.flexitech.framework.products.fx_mysql_workbench.utils.SQLUtils;

import io.github.itech_framework.core.utils.validator.CommonValidator;
import io.github.itech_framework.java_fx.utils.concurrent.BackgroundTaskService;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class QueryExecutionManager {
	private final Logger logger = LogManager.getLogger(QueryExecutionManager.class);

	private final MySQLService mySQLService;
	ObservableList<QueryTabModel> queryTabModels;

	private BooleanProperty isExecutingQuery = new SimpleBooleanProperty(false);

	private Consumer<String> statusUpdater;
	private Consumer<String> errorShower;
	private QuadConsumer<String, String, String, String> queryTabCreator;
	
	private ObservableMap<String, List<TableChange>> tableChanges = FXCollections.observableHashMap();
	private ObservableMap<String, ObservableList<TableChange>> observableChanges = FXCollections.observableHashMap();

	public QueryExecutionManager(MySQLService mySQLService, ObservableList<QueryTabModel> queryTabModels) {
		this.mySQLService = mySQLService;
		this.queryTabModels = queryTabModels;
	}

	public void setCallbacks(Consumer<String> statusUpdater, Consumer<String> errorShower,
			QuadConsumer<String, String, String, String> queryTabCreator) {
		this.statusUpdater = statusUpdater;
		this.errorShower = errorShower;
		this.queryTabCreator = queryTabCreator;
	}

	public void executeQuery(String query, String tabId) {
		if (!CommonValidator.validString(query)) {
			if (statusUpdater != null)
				statusUpdater.accept("No query to execute");
			if (errorShower != null)
				errorShower.accept("No query to execute.");
			return;
		}

		if (isExecutingQuery.get()) {
			if (errorShower != null)
				errorShower.accept("A query is already running!");
			return;
		}

		isExecutingQuery.set(true);

		List<String> queries = SQLUtils.splitQueriesIntelligently(query);

		if (CommonValidator.validList(queries) && queries.size() > 1) {
			executeAllQueries(query, tabId);
			return;
		}

		if (statusUpdater != null)
			statusUpdater.accept("Executing query...");
		updateQueryStatus(tabId, "Executing...", "gray");

		Tab tab = this.getTabById(tabId);
		if (tab == null) {
			isExecutingQuery.set(false);
			System.out.println("TAB is empty!");
			return;
		}

		setupResultsTab(tab, tabId);

		BackgroundTaskService.getInstance().executeTask(() -> mySQLService.executeQuery(query),
				queryResult -> Platform.runLater(() -> {
					Platform.runLater(() -> handleQueryResult(queryResult, tab, tabId));
				}), error -> Platform.runLater(() -> {
					Platform.runLater(() -> handleQueryError(error, tabId));
				}));
	}

	private void setupResultsTab(Tab tab, String tabId) {
		SplitPane splitPane = (SplitPane) tab.getContent();
		VBox resultsContainer = (VBox) splitPane.getItems().get(1);

		resultsContainer.getChildren().clear();

		HBox tableToolbar = createTableToolbar(tabId);
		TableView<Map<String, Object>> resultsTable = new TableView<>();
		resultsTable.setId("results_" + tabId);
		resultsTable.setEditable(true);
		resultsTable.getStyleClass().add("results-table");

		tab.setUserData(resultsTable);

		HBox resultsInfo = createResultsInfo(tabId);

		VBox tableContainer = new VBox(4);
		tableContainer.getChildren().addAll(resultsTable, resultsInfo);
		VBox.setVgrow(resultsTable, Priority.ALWAYS);

		resultsContainer.getChildren().addAll(tableToolbar, tableContainer);
		VBox.setVgrow(tableContainer, Priority.ALWAYS);
	}

	private HBox createTableToolbar(String tabId) {
		HBox toolbar = new HBox(5);
		toolbar.setPadding(new Insets(5, 10, 5, 10));
		toolbar.getStyleClass().add("table-toolbar");

		Button generateSQLBtn = new Button("Generate SQL");
		generateSQLBtn.getStyleClass().addAll("toolbar-btn", "primary-btn");
		generateSQLBtn.setTooltip(new Tooltip("Generate SQL from table changes"));
		generateSQLBtn.setOnAction(e -> generateSQLFromChanges(tabId));

		Button applyChangesBtn = new Button("Apply Changes");
		applyChangesBtn.getStyleClass().addAll("toolbar-btn", "success-btn");
		applyChangesBtn.setTooltip(new Tooltip("Apply changes to database"));
		applyChangesBtn.setOnAction(e -> applyChangesToDatabase(tabId));

		Button exportBtn = new Button("Export");
		exportBtn.getStyleClass().addAll("toolbar-btn", "secondary-btn");
		exportBtn.setTooltip(new Tooltip("Export table data"));
		exportBtn.setOnAction(e -> exportTableData(tabId));

		Button refreshBtn = new Button("Refresh");
		refreshBtn.getStyleClass().addAll("toolbar-btn", "secondary-btn");
		refreshBtn.setTooltip(new Tooltip("Refresh table data"));
		refreshBtn.setOnAction(e -> refreshTableData(tabId));

		Button addRowBtn = new Button("Add Row");
		addRowBtn.getStyleClass().addAll("toolbar-btn", "info-btn");
		addRowBtn.setTooltip(new Tooltip("Add new row to table"));
		addRowBtn.setOnAction(e -> addNewRow(tabId));

		Button deleteSelectedBtn = new Button("Delete Selected");
		deleteSelectedBtn.getStyleClass().addAll("toolbar-btn", "danger-btn");
		deleteSelectedBtn.setTooltip(new Tooltip("Delete selected rows"));
		deleteSelectedBtn.setOnAction(e -> deleteSelectedRows(tabId));

		toolbar.getChildren().addAll(generateSQLBtn, applyChangesBtn, new Separator(Orientation.VERTICAL), addRowBtn,
				deleteSelectedBtn, new Separator(Orientation.VERTICAL), exportBtn, refreshBtn);

		return toolbar;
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

	private void handleQueryResult(QueryResult queryResult, Tab tab, String tabId) {
		long executionTime = queryResult.getQueryTime();

		if (queryResult.isSuccess()) {
			updateQueryStatus(tabId, "Query executed successfully", "green");

			if (queryResult.hasData()) {
				displayQueryData(queryResult, tab, tabId, executionTime);
			} else {
				updateResultsCount(tabId, "Affected rows: " + queryResult.getAffectedRows());
				updateExecutionTime(tabId, executionTime);
				if (statusUpdater != null) {
					statusUpdater.accept("Query completed in " + executionTime + "ms");
				}
				isExecutingQuery.set(false);
			}
		} else {
			updateQueryStatus(tabId, "Query failed: " + queryResult.getMessage(), "red");
			if (errorShower != null) {
				errorShower.accept("Query failed: " + queryResult.getMessage());
			}
			isExecutingQuery.set(false);
		}
	}

	@SuppressWarnings("unchecked")
	private void displayQueryData(QueryResult queryResult, Tab tab, String tabId, long executionTime) {
		SplitPane splitPane = (SplitPane) tab.getContent();
		VBox resultsContainer = (VBox) splitPane.getItems().get(1);
		VBox tableContainer = (VBox) resultsContainer.getChildren().get(1);
		TableView<Map<String, Object>> resultsTable = (TableView<Map<String, Object>>) tableContainer.getChildren()
				.get(0);

		Map<String, String> columnTypes = new HashMap<>();
		if (queryResult.getColumnInfos() != null) {
			for (ColumnInfo colInfo : queryResult.getColumnInfos()) {
				columnTypes.put(colInfo.getName(), colInfo.getType());
			}
		}

		TableMetadata metadata = new TableMetadata(queryResult.getColumns(), columnTypes, queryResult.getTableName(),
				queryResult.getPrimaryKey());

		QueryTabModel model = getQueryModelById(tabId);
		
		metadata.setDatabaseName(model.getDatabase());
		
		resultsTable.setUserData(metadata);
		setupTableColumns(resultsTable, queryResult.getColumns(), metadata, tabId);
		loadTableData(resultsTable, queryResult.getData(), tabId, executionTime);
	}

	private void setupTableColumns(TableView<Map<String, Object>> resultsTable, List<String> columns,
			TableMetadata metadata, String tabId) {
		resultsTable.getColumns().clear();

		for (String column : columns) {
			TableColumn<Map<String, Object>, String> col = new TableColumn<>(column);

			col.setCellValueFactory(data -> {
				Map<String, Object> row = data.getValue();
				Object value = row.get(column);
				return new javafx.beans.property.SimpleStringProperty(value == null ? "" : value.toString());
			});

			col.setCellFactory(TextFieldTableCell.forTableColumn());

			col.setOnEditCommit(event -> {
			    Map<String, Object> row = event.getRowValue();
			    Object oldValue = row.get(column);
			    row.put(column, event.getNewValue());

			    String updateSQL = SQLGenerationUtils.generateUpdateSQL(metadata.getDatabaseName(), 
			            metadata.getTableName(), column, event.getNewValue(), 
			            row, metadata.getPrimaryKey(), null);

			    // Create and store the change
			    Map<String, Object> originalRow = new HashMap<>(row);
			    originalRow.put(column, oldValue);
			    
			    TableChange change = new TableChange(updateSQL, metadata.getTableName(), 
			            metadata.getDatabaseName(), "UPDATE", originalRow, row);
			    addChangeToTab(tabId, change);

			    if (statusUpdater != null) {
			        statusUpdater.accept("Cell updated - change recorded");
			    }
			});

			resultsTable.getColumns().add(col);
		}
	}

	private void loadTableData(TableView<Map<String, Object>> resultsTable, List<Map<String, Object>> allData,
			String tabId, long executionTime) {
		final int chunkSize = 500;
		final int totalRows = allData.size();

		new Thread(() -> {
			for (int i = 0; i < totalRows; i += chunkSize) {
				int fromIndex = i;
				int toIndex = Math.min(i + chunkSize, totalRows);
				List<Map<String, Object>> chunk = allData.subList(fromIndex, toIndex);

				Platform.runLater(() -> {
					resultsTable.getItems().addAll(chunk);
					updateResultsCount(tabId, "Results: " + resultsTable.getItems().size() + " rows");
				});

				try {
					Thread.sleep(10);
				} catch (InterruptedException ignored) {
				}
			}

			Platform.runLater(() -> {
				updateExecutionTime(tabId, executionTime);
				if (statusUpdater != null) {
					statusUpdater.accept("Query completed in " + executionTime + "ms");
				}
				isExecutingQuery.set(false);
			});
		}).start();
	}

	private void handleQueryError(Exception error, String tabId) {
		updateQueryStatus(tabId, "Error: " + error.getMessage(), "red");
		if (errorShower != null) {
			errorShower.accept("Query execution error: " + error.getMessage());
		}
		isExecutingQuery.set(false);
	}

	private void updateQueryStatus(String tabId, String message, String color) {
		Tab tab = this.getTabById(tabId);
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

	private void updateResultsCount(String tabId, String text) {
		Tab tab = getTabById(tabId);
		if (tab != null) {
			SplitPane splitPane = (SplitPane) tab.getContent();
			VBox resultsContainer = (VBox) splitPane.getItems().get(1);
			VBox tableContainer = (VBox) resultsContainer.getChildren().get(1);
			HBox resultsInfo = (HBox) tableContainer.getChildren().get(1);

			if (resultsInfo.getChildren().size() > 0) {
				Label resultsCountLabel = (Label) resultsInfo.getChildren().get(0);
				resultsCountLabel.setText(text);
			}
		}
	}

	private void updateExecutionTime(String tabId, long executionTime) {
		Tab tab = getTabById(tabId);
		if (tab != null) {
			SplitPane splitPane = (SplitPane) tab.getContent();
			VBox resultsContainer = (VBox) splitPane.getItems().get(1);
			VBox tableContainer = (VBox) resultsContainer.getChildren().get(1);
			HBox resultsInfo = (HBox) tableContainer.getChildren().get(1);

			if (resultsInfo.getChildren().size() > 1) {
				Label executionTimeLabel = (Label) resultsInfo.getChildren().get(1);
				executionTimeLabel.setText(String.format("Execution time: %dms", executionTime));
			}
		}
	}

	public void executeAllQueries(String query, String tabId) {
	    if (!CommonValidator.validString(query)) {
	        if (errorShower != null) errorShower.accept("No queries to execute");
	        return;
	    }

	    if (isExecutingQuery.get()) {
	        if (errorShower != null) errorShower.accept("A query is already running!");
	        return;
	    }

	    isExecutingQuery.set(true);
	    
	    List<String> queries = SQLUtils.splitQueriesIntelligently(query);
	    
	    if (statusUpdater != null) {
	        statusUpdater.accept("Executing " + queries.size() + " queries...");
	    }
	    BackgroundTaskService.getInstance().executeRunnable(() -> {
	        StringBuilder resultsSummary = new StringBuilder();
	        int successfulQueries = 0;
	        int failedQueries = 0;
	        long totalExecutionTime = 0;
	        List<Map<String, Object>> allResults = new ArrayList<>();
	        
	        for (int i = 0; i < queries.size(); i++) {
	            String singleQuery = queries.get(i).trim();
	            if (singleQuery.isEmpty()) continue;
	            
	            final int queryNumber = i + 1;
	            final String queryForLog = singleQuery.length() > 100 ? 
	                singleQuery.substring(0, 100) + "..." : singleQuery;
	            
	            Platform.runLater(() -> {
	                if (statusUpdater != null) {
	                    statusUpdater.accept("Executing query " + queryNumber + "/" + queries.size() + "...");
	                }
	                updateQueryStatus(tabId, 
	                    "Executing query " + queryNumber + "/" + queries.size(), "gray");
	            });
	            
	            try {
	                long startTime = System.currentTimeMillis();
	                QueryResult result = mySQLService.executeQuery(singleQuery);
	                long executionTime = System.currentTimeMillis() - startTime;
	                totalExecutionTime += executionTime;
	                
	                // Build result summary
	                resultsSummary.append("Query ").append(queryNumber).append(": ");
	                if (result.isSuccess()) {
	                    successfulQueries++;
	                    if (result.hasData()) {
	                        resultsSummary.append("SELECT returned ")
	                            .append(result.getData() != null ? result.getData().size() : 0)
	                            .append(" rows");
	                    } else {
	                        resultsSummary.append("OK - Affected ")
	                            .append(result.getAffectedRows())
	                            .append(" rows");
	                    }
	                } else {
	                    failedQueries++;
	                    resultsSummary.append("ERROR - ").append(result.getMessage());
	                }
	                resultsSummary.append(" (").append(executionTime).append("ms)\n");
	                
	                // Add to results if it's a SELECT query with data
	                if (result.isSuccess() && result.hasData() && result.getData() != null) {
	                    Map<String, Object> resultRow = new HashMap<>();
	                    resultRow.put("query_number", queryNumber);
	                    resultRow.put("query", queryForLog);
	                    resultRow.put("type", "SELECT");
	                    resultRow.put("rows", result.getData().size());
	                    resultRow.put("execution_time", executionTime);
	                    resultRow.put("status", "Success");
	                    resultRow.put("result_data", result.getData());
	                    allResults.add(resultRow);
	                } else if (result.isSuccess()) {
	                    Map<String, Object> resultRow = new HashMap<>();
	                    resultRow.put("query_number", queryNumber);
	                    resultRow.put("query", queryForLog);
	                    resultRow.put("type", getQueryType(singleQuery));
	                    resultRow.put("rows", result.getAffectedRows());
	                    resultRow.put("execution_time", executionTime);
	                    resultRow.put("status", "Success");
	                    allResults.add(resultRow);
	                } else {
	                    Map<String, Object> resultRow = new HashMap<>();
	                    resultRow.put("query_number", queryNumber);
	                    resultRow.put("query", queryForLog);
	                    resultRow.put("type", getQueryType(singleQuery));
	                    resultRow.put("rows", 0);
	                    resultRow.put("execution_time", executionTime);
	                    resultRow.put("status", "Error");
	                    resultRow.put("error_message", result.getMessage());
	                    allResults.add(resultRow);
	                }
	                
	            } catch (Exception e) {
	                failedQueries++;
	                resultsSummary.append("Query ").append(queryNumber)
	                    .append(": EXCEPTION - ").append(e.getMessage()).append("\n");
	                
	                Map<String, Object> resultRow = new HashMap<>();
	                resultRow.put("query_number", queryNumber);
	                resultRow.put("query", queryForLog);
	                resultRow.put("type", "UNKNOWN");
	                resultRow.put("rows", 0);
	                resultRow.put("execution_time", 0);
	                resultRow.put("status", "Exception");
	                resultRow.put("error_message", e.getMessage());
	                allResults.add(resultRow);
	                
	                logger.error("Error executing query {}: {}", queryNumber, e.getMessage(), e);
	                
	            }
	        }
	        
	        // Update UI with results
	        final StringBuilder finalSummary = resultsSummary;
	        final int finalSuccessful = successfulQueries;
	        final int finalFailed = failedQueries;
	        final long finalTotalTime = totalExecutionTime;
	        
	        Platform.runLater(() -> {
	            String fullSummary = "=== Batch Execution Results ===\n" +
                        "Total queries: " + (finalSuccessful + finalFailed) + "\n" +
                        "Successful: " + finalSuccessful + "\n" +
                        "Failed: " + finalFailed + "\n" +
                        "Total execution time: " + finalTotalTime + "ms\n\n" +
                        "=== Detailed Results ===\n" + finalSummary.toString();
	            updateQueryStatus(tabId, fullSummary, "orange");
	            isExecutingQuery.set(false);
	            refreshTableData(tabId);
	        });
	    });
	}
	
	private String getQueryType(String query) {
	    String normalized = query.trim().toUpperCase();
	    if (normalized.startsWith("SELECT")) return "SELECT";
	    if (normalized.startsWith("INSERT")) return "INSERT";
	    if (normalized.startsWith("UPDATE")) return "UPDATE";
	    if (normalized.startsWith("DELETE")) return "DELETE";
	    if (normalized.startsWith("CREATE")) return "CREATE";
	    if (normalized.startsWith("ALTER")) return "ALTER";
	    if (normalized.startsWith("DROP")) return "DROP";
	    if (normalized.startsWith("TRUNCATE")) return "TRUNCATE";
	    if (normalized.startsWith("EXPLAIN")) return "EXPLAIN";
	    if (normalized.startsWith("DESCRIBE") || normalized.startsWith("DESC")) return "DESCRIBE";
	    if (normalized.startsWith("SHOW")) return "SHOW";
	    if (normalized.startsWith("USE")) return "USE";
	    return "OTHER";
	}

	@SuppressWarnings("unchecked")
	private void generateSQLFromChanges(String tabId) {
		Tab tab = getTabById(tabId);
		if (tab == null)
			return;

		SplitPane splitPane = (SplitPane) tab.getContent();
		VBox resultsContainer = (VBox) splitPane.getItems().get(1);
		VBox tableContainer = (VBox) resultsContainer.getChildren().get(1);
		TableView<Map<String, Object>> resultsTable = (TableView<Map<String, Object>>) tableContainer.getChildren()
				.get(0);

		TableMetadata metadata = (TableMetadata) resultsTable.getUserData();
		if (metadata == null) {
			if (errorShower != null)
				errorShower.accept("No table metadata available");
			return;
		}

		StringBuilder allSQL = new StringBuilder();
		allSQL.append("-- Generated SQL from table changes\n");
		allSQL.append("-- Table: ").append(metadata.getTableName()).append("\n");
		allSQL.append("-- Generated at: ").append(new Date()).append("\n\n");

		int changeCount = 0;
		for (Map<String, Object> row : resultsTable.getItems()) {
			if (row.containsKey("_generated_sql")) {
				List<String> generatedSQL = (List<String>) row.get("_generated_sql");
				for (String sql : generatedSQL) {
					allSQL.append(sql).append("\n");
					changeCount++;
				}
			}
		}

		if (changeCount == 0) {
			allSQL.append("-- No changes detected\n");
		} else {
			allSQL.append("\n-- Total changes: ").append(changeCount).append("\n");
		}

		if (queryTabCreator != null) {
			queryTabCreator.accept("Generated SQL - " + metadata.getTableName(), allSQL.toString(), metadata.getDatabaseName(), metadata.getTableName());
		}

		if (statusUpdater != null) {
			statusUpdater.accept("Generated " + changeCount + " SQL statements");
		}
	}

	private void applyChangesToDatabase(String tabId) {
	    Tab tab = getTabById(tabId);
	    if (tab == null) return;

	    List<TableChange> changes = tableChanges.get(tabId);
	    if (changes == null || changes.isEmpty()) {
	        if (errorShower != null) errorShower.accept("No changes to apply");
	        return;
	    }

	    StringBuilder allSQL = new StringBuilder();
	    allSQL.append("-- Applying changes to database\n");
	    allSQL.append("-- Total changes: ").append(changes.size()).append("\n");
	    allSQL.append("-- Generated at: ").append(new Date()).append("\n\n");
	    
	    for (TableChange change : changes) {
	        allSQL.append(change.getSql()).append("\n");
	    }

	    Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
	    alert.setTitle("Apply Changes");
	    alert.setHeaderText("Apply " + changes.size() + " changes to database?");
	    
	    TextArea textArea = new TextArea(allSQL.toString());
	    textArea.setEditable(false);
	    
	    VBox box = new VBox(textArea);
	    alert.getDialogPane().setContent(box);
	    
	    alert.showAndWait().ifPresent(response -> {
	        if (response == ButtonType.OK) {
	            applyChangesToDatabaseConfirmed(tabId, textArea.getText());
	        }
	    });
	}

	private void applyChangesToDatabaseConfirmed(String tabId, String query) {
	    // Store the changes list before execution
	    List<TableChange> changesToApply = new ArrayList<>(tableChanges.getOrDefault(tabId, new ArrayList<>()));
	    
	    // Execute the queries
	    BackgroundTaskService.getInstance().executeTask(() -> {
	        // Execute all SQL statements
	        List<String> queries = SQLUtils.splitQueriesIntelligently(query);
	        for (String singleQuery : queries) {
	            if (singleQuery.trim().isEmpty()) continue;
	            mySQLService.executeQuery(singleQuery);
	        }
	        return true; // Return success
	    }, 
	    result -> {
	        // Success callback - clear the changes that were just applied
	        Platform.runLater(() -> {
	            List<TableChange> currentChanges = tableChanges.get(tabId);
	            if (currentChanges != null) {
	                // Remove only the changes that were just applied
	                currentChanges.removeAll(changesToApply);
	                
	                // If no changes left, remove the entry
	                if (currentChanges.isEmpty()) {
	                    tableChanges.remove(tabId);
	                    observableChanges.remove(tabId);
	                }
	                
	                updateChangeIndicator(tabId);
	            }
	            
	            // Refresh the table to show updated data
	            refreshTableDataSilently(tabId);
	            
	            if (statusUpdater != null) {
	                statusUpdater.accept("Successfully applied " + changesToApply.size() + " changes");
	            }
	        });
	    }, 
	    error -> {
	        // Error callback - keep the changes since they failed
	        Platform.runLater(() -> {
	            if (errorShower != null) {
	                errorShower.accept("Failed to apply changes: " + error.getMessage());
	            }
	            updateQueryStatus(tabId, "Failed to apply changes: " + error.getMessage(), "red");
	        });
	    });
	}
	
	private void refreshTableDataSilently(String tabId) {
	    Tab tab = getTabById(tabId);
	    if (tab == null) return;

	    RichQueryEditor editor = getEditorById(tabId);
	    if (editor != null) {
	        String currentQuery = editor.getText();
	        
	        // Execute the query without showing the "discard changes" warning
	        if (statusUpdater != null)
	            statusUpdater.accept("Refreshing table data...");
	        
	        // Use a separate method to execute without checking for changes
	        executeQueryWithoutChangeCheck(currentQuery, tabId);
	    }
	}

	private void executeQueryWithoutChangeCheck(String query, String tabId) {
	    // Similar to executeQuery but without the multiple query check
	    if (!CommonValidator.validString(query)) {
	        return;
	    }

	    if (isExecutingQuery.get()) {
	        return;
	    }

	    isExecutingQuery.set(true);

	    if (statusUpdater != null)
	        statusUpdater.accept("Executing query...");
	    updateQueryStatus(tabId, "Executing...", "gray");

	    Tab tab = this.getTabById(tabId);
	    if (tab == null) {
	        isExecutingQuery.set(false);
	        return;
	    }

	    setupResultsTab(tab, tabId);

	    BackgroundTaskService.getInstance().executeTask(() -> mySQLService.executeQuery(query),
	            queryResult -> Platform.runLater(() -> {
	                handleQueryResult(queryResult, tab, tabId);
	            }), error -> Platform.runLater(() -> {
	                handleQueryError(error, tabId);
	            }));
	}

	private void exportTableData(String tabId) {
		// Implementation for exporting table data
	}

	private void refreshTableData(String tabId) {
		Tab tab = getTabById(tabId);
		if (tab == null)
			return;

		RichQueryEditor editor = getEditorById(tabId);
		if (editor != null) {
			String currentQuery = editor.getText();
			executeQuery(currentQuery, tabId);
			if (statusUpdater != null)
				statusUpdater.accept("Table data refreshed");
		}
	}

	@SuppressWarnings("unchecked")
	private void addNewRow(String tabId) {
	    Tab tab = getTabById(tabId);
	    if (tab == null) return;

	    SplitPane splitPane = (SplitPane) tab.getContent();
	    VBox resultsContainer = (VBox) splitPane.getItems().get(1);
	    VBox tableContainer = (VBox) resultsContainer.getChildren().get(1);
	    TableView<Map<String, Object>> resultsTable = (TableView<Map<String, Object>>) tableContainer.getChildren()
	            .get(0);

	    TableMetadata metadata = (TableMetadata) resultsTable.getUserData();
	    if (metadata == null) {
	        if (errorShower != null) errorShower.accept("No table metadata available");
	        return;
	    }

	    Map<String, Object> newRow = new HashMap<>();
	    for (String column : metadata.getColumnNames()) {
	        newRow.put(column, "");
	    }
	    newRow.put("_is_new", true);
	    newRow.put("_temp_id", UUID.randomUUID().toString());

	    resultsTable.getItems().add(newRow);

	    int newRowIndex = resultsTable.getItems().size() - 1;
	    resultsTable.getSelectionModel().select(newRowIndex);
	    resultsTable.scrollTo(newRowIndex);

	    if (statusUpdater != null)
	        statusUpdater.accept("New row added. Double-click cells to edit.");
	}

	@SuppressWarnings("unchecked")
	private void deleteSelectedRows(String tabId) {
	    Tab tab = getTabById(tabId);
	    if (tab == null) return;

	    SplitPane splitPane = (SplitPane) tab.getContent();
	    VBox resultsContainer = (VBox) splitPane.getItems().get(1);
	    VBox tableContainer = (VBox) resultsContainer.getChildren().get(1);
	    TableView<Map<String, Object>> resultsTable = (TableView<Map<String, Object>>) tableContainer.getChildren()
	            .get(0);

	    ObservableList<Map<String, Object>> selectedRows = resultsTable.getSelectionModel().getSelectedItems();
	    if (selectedRows.isEmpty()) {
	        if (errorShower != null) errorShower.accept("No rows selected");
	        return;
	    }

	    TableMetadata metadata = (TableMetadata) resultsTable.getUserData();
	    if (metadata == null || !metadata.hasPrimaryKey()) {
	        if (errorShower != null) errorShower.accept("Cannot delete rows: No primary key defined");
	        return;
	    }

	    Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
	    alert.setTitle("Delete Rows");
	    alert.setHeaderText("Delete " + selectedRows.size() + " selected rows?");
	    alert.setContentText("This will generate DELETE statements. Click 'Apply Changes' to execute.");

	    alert.showAndWait().ifPresent(response -> {
	        if (response == ButtonType.OK) {
	            for (Map<String, Object> row : selectedRows) {
	                // Don't generate DELETE for new rows that haven't been saved
	                if (row.containsKey("_is_new") && (Boolean) row.get("_is_new")) {
	                    continue;
	                }
	                
	                String deleteSQL = SQLGenerationUtils.generateDeleteSQL(
	                    metadata.getDatabaseName(), metadata.getTableName(),
	                    row, metadata.getPrimaryKey(), null);

	                TableChange change = new TableChange(deleteSQL, metadata.getTableName(), 
	                        metadata.getDatabaseName(), "DELETE", row, null);
	                addChangeToTab(tabId, change);
	            }

	            resultsTable.getItems().removeAll(selectedRows);
	            
	            if (statusUpdater != null) {
	                statusUpdater.accept(selectedRows.size() + " rows marked for deletion");
	            }
	        }
	    });
	}

	private Tab getTabById(String tabId) {
		QueryTabModel model = this.getQueryModelById(tabId);
		if(model == null) return null;
		return model.getTab();
	}
	
	private RichQueryEditor getEditorById(String tabId) {
		QueryTabModel model = this.getQueryModelById(tabId);
		if(model == null) return null;
		return model.getEditor();
	}
	
	private QueryTabModel getQueryModelById(String tabId) {
		return queryTabModels.stream().filter(d -> d.getTabId().equals(tabId)).findFirst().orElse(null);
	}

	public BooleanProperty isExecutingQueryProperty() {
		return isExecutingQuery;
	}
	
	private void addChangeToTab(String tabId, TableChange change) {
	    List<TableChange> changes = tableChanges.computeIfAbsent(tabId, k -> new ArrayList<>());
	    changes.add(change);
	    
	    // Also maintain observable list for UI binding if needed
	    ObservableList<TableChange> observableList = observableChanges.computeIfAbsent(tabId, 
	            k -> FXCollections.observableArrayList());
	    observableList.add(change);
	    
	    updateChangeIndicator(tabId);
	}

	private void removeChangeFromTab(String tabId, String changeId) {
	    List<TableChange> changes = tableChanges.get(tabId);
	    if (changes != null) {
	        changes.removeIf(change -> change.getId().equals(changeId));
	    }
	    
	    ObservableList<TableChange> observableList = observableChanges.get(tabId);
	    if (observableList != null) {
	        observableList.removeIf(change -> change.getId().equals(changeId));
	    }
	    
	    updateChangeIndicator(tabId);
	}

	private void clearChangesForTab(String tabId) {
	    tableChanges.remove(tabId);
	    observableChanges.remove(tabId);
	    updateChangeIndicator(tabId);
	}

	private void updateChangeIndicator(String tabId) {
	    List<TableChange> changes = tableChanges.get(tabId);
	    boolean hasChanges = changes != null && !changes.isEmpty();
	    
	    Platform.runLater(() -> {
	        Tab tab = getTabById(tabId);
	        if (tab != null) {
	            if (hasChanges) {
	                tab.setText(tab.getText().replace("*", "") + "*");
	                tab.setStyle("-fx-text-fill: red;");
	            } else {
	                tab.setText(tab.getText().replace("*", ""));
	                tab.setStyle("");
	            }
	            
	            // Update toolbar button state
	            Tab tabRef = getTabById(tabId);
	            if (tabRef != null) {
	                SplitPane splitPane = (SplitPane) tabRef.getContent();
	                VBox resultsContainer = (VBox) splitPane.getItems().get(1);
	                HBox toolbar = (HBox) resultsContainer.getChildren().get(0);
	                
	                for (javafx.scene.Node node : toolbar.getChildren()) {
	                    if (node instanceof Button) {
	                        Button btn = (Button) node;
	                        if ("Apply Changes".equals(btn.getText())) {
	                            btn.setDisable(!hasChanges);
	                            break;
	                        }
	                    }
	                }
	            }
	        }
	    });
	}
}