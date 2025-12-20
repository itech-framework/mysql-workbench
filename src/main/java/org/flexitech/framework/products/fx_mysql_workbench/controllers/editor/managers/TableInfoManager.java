package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.managers;

import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.models.TableInfo;

import com.fasterxml.jackson.databind.ObjectMapper;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;

public class TableInfoManager {

	private final Logger logger = LogManager.getLogger(getClass());

	private final VBox tableInfoContainer;
	private final ObjectProperty<TableInfo> tableInfoObs;
	private final StringProperty currentDatabaseName;

	public TableInfoManager(VBox tableInfoContainer, ObjectProperty<TableInfo> tableInfoObs, StringProperty currentDatabaseName) {
		this.tableInfoContainer = tableInfoContainer;
		this.tableInfoObs = tableInfoObs;
		this.currentDatabaseName = currentDatabaseName;
		setupTableInfoListener();
	}

	private void setupTableInfoListener() {
		tableInfoObs.addListener((obs, old, newV) -> {
			if (newV != null && !newV.equals(old)) {
				tableInfoContainer.getChildren().clear();

				try {
					logger.debug("Table info:: {}", new ObjectMapper().writeValueAsString(newV));

					// Create UI components
					VBox tableInfoUI = createTableInfoUI(newV);
					tableInfoContainer.getChildren().add(tableInfoUI);

				} catch (Exception e) {
					logger.error("Error displaying table info", e);
					Label errorLabel = new Label("Error loading table information: " + e.getMessage());
					errorLabel.getStyleClass().add("error-label");
					tableInfoContainer.getChildren().add(errorLabel);
				}
			}
		});
	}

	private VBox createTableInfoUI(TableInfo tableInfo) {
		VBox mainContainer = new VBox();
		mainContainer.getStyleClass().add("table-info-container");

		// Header section
		HBox headerBox = createHeaderSection(tableInfo);

		// Columns section
		VBox columnsSection = createColumnsSection(tableInfo);

		// Indexes section
//		VBox indexesSection = createIndexesSection(tableInfo);

		// Create statement section
		VBox createStatementSection = createStatementSection(tableInfo);

		mainContainer.getChildren().addAll(headerBox, new Separator(), columnsSection,
				new Separator(), /* indexesSection, */
				new Separator(), createStatementSection);

		return mainContainer;
	}

	private HBox createHeaderSection(TableInfo tableInfo) {
		HBox headerBox = new HBox();
		headerBox.getStyleClass().add("table-header-box");

		VBox leftBox = new VBox();
		leftBox.getStyleClass().add("table-header-left");

		Label tableNameLabel = new Label(tableInfo.getTableName());
		tableNameLabel.getStyleClass().add("table-name-label");

		Label tableTypeLabel = new Label("Table");
		tableTypeLabel.getStyleClass().add("table-type-label");

		leftBox.getChildren().addAll(tableNameLabel, tableTypeLabel);

		VBox rightBox = new VBox();
		rightBox.getStyleClass().add("table-header-right");

		Label rowCountLabel = new Label("Rows: " + formatNumber(tableInfo.getRowCount()));
		rowCountLabel.getStyleClass().add("table-stat-label");

		Label sizeLabel = new Label("Size: " + formatSize(tableInfo.getSizeInBytes()));
		sizeLabel.getStyleClass().add("table-stat-label");

		rightBox.getChildren().addAll(rowCountLabel, sizeLabel);

		headerBox.getChildren().addAll(leftBox, new Region(), rightBox);
		HBox.setHgrow(headerBox.getChildren().get(1), Priority.ALWAYS);

		return headerBox;
	}

	private VBox createColumnsSection(TableInfo tableInfo) {
		VBox columnsSection = new VBox();
		columnsSection.getStyleClass().add("results-table");

		Label sectionLabel = new Label("Columns");
		sectionLabel.getStyleClass().add("section-label");

		TableView<ColumnData> columnsTable = createColumnsTable(tableInfo.getColumns());

		columnsSection.getChildren().addAll(sectionLabel, columnsTable);
		VBox.setVgrow(columnsTable, Priority.ALWAYS);

		return columnsSection;
	}

	@SuppressWarnings("unchecked")
	private TableView<ColumnData> createColumnsTable(List<Map<String, Object>> columns) {
		TableView<ColumnData> table = new TableView<>();
		table.getStyleClass().add("columns-table");
		table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

		// Name column
		TableColumn<ColumnData, String> nameCol = new TableColumn<>("Name");
		nameCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getName()));
		nameCol.getStyleClass().add("column-name");

		// Type column
		TableColumn<ColumnData, String> typeCol = new TableColumn<>("Type");
		typeCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getType()));
		typeCol.getStyleClass().add("column-type");

		// Nullable column
		/*
		 * TableColumn<ColumnData, String> nullableCol = new TableColumn<>("Nullable");
		 * nullableCol.setCellValueFactory(data -> new
		 * SimpleStringProperty(data.getValue().getNullable()));
		 * nullableCol.getStyleClass().add("column-nullable");
		 * 
		 * // Key column TableColumn<ColumnData, String> keyCol = new
		 * TableColumn<>("Key"); keyCol.setCellValueFactory(data -> new
		 * SimpleStringProperty(data.getValue().getKey()));
		 * keyCol.getStyleClass().add("column-key");
		 * 
		 * // Default column TableColumn<ColumnData, String> defaultCol = new
		 * TableColumn<>("Default"); defaultCol.setCellValueFactory(data -> new
		 * SimpleStringProperty(data.getValue().getDefaultValue()));
		 * defaultCol.getStyleClass().add("column-default");
		 * 
		 * // Extra column TableColumn<ColumnData, String> extraCol = new
		 * TableColumn<>("Extra"); extraCol.setCellValueFactory(data -> new
		 * SimpleStringProperty(data.getValue().getExtra()));
		 * extraCol.getStyleClass().add("column-extra");
		 * 
		 * // Comment column TableColumn<ColumnData, String> commentCol = new
		 * TableColumn<>("Comment"); commentCol.setCellValueFactory(data -> new
		 * SimpleStringProperty(data.getValue().getComment()));
		 * commentCol.getStyleClass().add("column-comment");
		 */

		table.getColumns().addAll(nameCol, typeCol/* , nullableCol, keyCol, defaultCol, extraCol, commentCol */);

		// Add data
		ObservableList<ColumnData> data = FXCollections.observableArrayList();
		for (Map<String, Object> columnMap : columns) {
			ColumnData col = new ColumnData();
			col.setName((String) columnMap.get("COLUMN_NAME"));
			col.setType((String) columnMap.get("COLUMN_TYPE"));
			col.setNullable((String) columnMap.get("IS_NULLABLE"));
			col.setKey((String) columnMap.get("COLUMN_KEY"));
			col.setDefaultValue(
					columnMap.get("COLUMN_DEFAULT") != null ? columnMap.get("COLUMN_DEFAULT").toString() : "NULL");
			col.setExtra((String) columnMap.get("EXTRA"));
			col.setComment((String) columnMap.get("COLUMN_COMMENT"));
			data.add(col);
		}

		table.setItems(data);
		table.setPrefHeight(250);
		return table;
	}

	/*
	 * private VBox createIndexesSection(TableInfo tableInfo) { VBox indexesSection
	 * = new VBox(); indexesSection.getStyleClass().add("section-container");
	 * 
	 * if (tableInfo.getIndexes() != null && !tableInfo.getIndexes().isEmpty()) {
	 * Label sectionLabel = new Label("Indexes");
	 * sectionLabel.getStyleClass().add("section-label");
	 * 
	 * TableView<IndexData> indexesTable =
	 * createIndexesTable(tableInfo.getIndexes());
	 * 
	 * indexesSection.getChildren().addAll(sectionLabel, indexesTable);
	 * VBox.setVgrow(indexesTable, Priority.ALWAYS); }
	 * 
	 * return indexesSection; }
	 * 
	 * private TableView<IndexData> createIndexesTable(List<Map<String, Object>>
	 * indexes) { TableView<IndexData> table = new TableView<>();
	 * table.getStyleClass().add("indexes-table");
	 * table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
	 * 
	 * TableColumn<IndexData, String> nameCol = new TableColumn<>("Index Name");
	 * nameCol.setCellValueFactory(data -> new
	 * SimpleStringProperty(data.getValue().getName()));
	 * 
	 * TableColumn<IndexData, String> columnCol = new TableColumn<>("Column");
	 * columnCol.setCellValueFactory(data -> new
	 * SimpleStringProperty(data.getValue().getColumn()));
	 * 
	 * TableColumn<IndexData, String> uniqueCol = new TableColumn<>("Unique");
	 * uniqueCol.setCellValueFactory(data -> new
	 * SimpleStringProperty(data.getValue().isUnique() ? "Yes" : "No"));
	 * 
	 * TableColumn<IndexData, String> typeCol = new TableColumn<>("Type");
	 * typeCol.setCellValueFactory(data -> new
	 * SimpleStringProperty(data.getValue().getType()));
	 * 
	 * table.getColumns().addAll(nameCol, columnCol, uniqueCol, typeCol);
	 * 
	 * ObservableList<IndexData> data = FXCollections.observableArrayList(); for
	 * (Map<String, Object> indexMap : indexes) { IndexData idx = new IndexData();
	 * idx.setName((String) indexMap.get("Key_name")); idx.setColumn((String)
	 * indexMap.get("Column_name")); idx.setUnique( indexMap.get("Non_unique") !=
	 * null && Integer.parseInt(indexMap.get("Non_unique").toString()) == 0);
	 * idx.setType((String) indexMap.get("Index_type")); data.add(idx); }
	 * 
	 * table.setItems(data); table.setPrefHeight(Math.min(200, data.size() * 30 +
	 * 40));
	 * 
	 * return table; }
	 */

	private VBox createStatementSection(TableInfo tableInfo) {
		VBox statementSection = new VBox();
		statementSection.getStyleClass().add("section-container");

		Label sectionLabel = new Label("Create Statement");
		sectionLabel.getStyleClass().add("section-label");

		TextArea statementArea = new TextArea(tableInfo.getCreateStatement());
		statementArea.getStyleClass().add("create-statement");
		statementArea.setEditable(false);
		statementArea.setWrapText(true);
		statementArea.setPrefHeight(350);
		statementArea.setFont(Font.font("Monospaced", 12));

		statementSection.getChildren().addAll(sectionLabel, statementArea);
		VBox.setVgrow(statementArea, Priority.ALWAYS);

		return statementSection;
	}

	private String formatSize(long bytes) {
		if (bytes < 1024) {
			return bytes + " B";
		} else if (bytes < 1024 * 1024) {
			return String.format("%.1f KB", bytes / 1024.0);
		} else {
			return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
		}
	}

	private String formatNumber(long number) {
		if (number >= 1_000_000) {
			return String.format("%,.1fM", number / 1_000_000.0);
		} else if (number >= 1_000) {
			return String.format("%,.1fK", number / 1_000.0);
		}
		return String.format("%,d", number);
	}

	// Data model classes for table display
	public class ColumnData {
		private String name;
		private String type;
		private String nullable;
		private String key;
		private String defaultValue;
		private String extra;
		private String comment;

		// Getters and setters
		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}

		public String getNullable() {
			return nullable;
		}

		public void setNullable(String nullable) {
			this.nullable = nullable;
		}

		public String getKey() {
			return key;
		}

		public void setKey(String key) {
			this.key = key;
		}

		public String getDefaultValue() {
			return defaultValue;
		}

		public void setDefaultValue(String defaultValue) {
			this.defaultValue = defaultValue;
		}

		public String getExtra() {
			return extra;
		}

		public void setExtra(String extra) {
			this.extra = extra;
		}

		public String getComment() {
			return comment;
		}

		public void setComment(String comment) {
			this.comment = comment;
		}
	}

	public class IndexData {
		private String name;
		private String column;
		private boolean unique;
		private String type;

		// Getters and setters
		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public String getColumn() {
			return column;
		}

		public void setColumn(String column) {
			this.column = column;
		}

		public boolean isUnique() {
			return unique;
		}

		public void setUnique(boolean unique) {
			this.unique = unique;
		}

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}
	}

}
