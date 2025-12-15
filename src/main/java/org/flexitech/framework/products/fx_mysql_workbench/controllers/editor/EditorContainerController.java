package org.flexitech.framework.products.fx_mysql_workbench.controllers.editor;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.flexitech.framework.products.fx_mysql_workbench.Main;
import org.flexitech.framework.products.fx_mysql_workbench.common.CommonConstant;
import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.services.data_storage.LocalDataService;
import org.flexitech.framework.products.fx_mysql_workbench.ui.components.ConnectionCard;
import org.flexitech.framework.products.fx_mysql_workbench.utils.AlertUtils;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.core.annotations.methods.OnInit;
import io.github.itech_framework.core.annotations.methods.PreDestroy;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.events.EventBus;
import io.github.itech_framework.java_fx.loader.FxComponentLoader;
import io.github.itech_framework.java_fx.loader.FxControllerLoader;
import io.github.itech_framework.java_fx.loader.FxControllerLoader.Result;
import io.github.itech_framework.java_fx.router.core.Routable;
import io.github.itech_framework.java_fx.ui.dialog.ModalDialog;
import io.github.itech_framework.java_fx.ui.dialog.ModalDialog.ModalDialogBuilder;
import io.github.itech_framework.java_fx.utils.concurrent.BackgroundTaskService;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TabPane.TabClosingPolicy;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.util.Duration;

@FxController
public class EditorContainerController implements Routable {

	private ConnectionConfig currentConnection;
	private final ObservableList<ConnectionConfig> openedEditors = FXCollections.observableArrayList();

	@Use
	private LocalDataService localDataService;

	@FXML
	private TabPane tabContainer;

	// Dialog components
	private ListView<ConnectionConfig> connectionsListView;
	private StackPane loadingOverlay;
	private ProgressIndicator loadingSpinner;
	private TextField searchField;
	private final ObservableList<ConnectionConfig> availableConnections = FXCollections.observableArrayList();
	private FilteredList<ConnectionConfig> filteredConnections;
	private Consumer<Object> newConnectionListener;
	
	private String eventTypeSubscriptionId = "EditorContainerNewConnection";
	
	@OnInit
	private void onInitialize() {
		tabContainer.setTabClosingPolicy(TabClosingPolicy.ALL_TABS);
		newConnectionListener = data -> {
            Platform.runLater(() -> openConnectionDialog());
        };
        // register new bus
        EventBus.subscribe(CommonConstant.EVT_NEW_CONNECTION, eventTypeSubscriptionId, newConnectionListener);
	}
	
	@Override
	public void onNavigate(Object arg) {
		if (arg instanceof ConnectionConfig) {
			this.currentConnection = (ConnectionConfig) arg;

			String connectionString = currentConnection.getName();
			Optional<Tab> existingTab = tabContainer.getTabs().stream()
					.filter(tab -> connectionString.equals(tab.getText())).findFirst();

			if (existingTab.isPresent()) {
				tabContainer.getSelectionModel().select(existingTab.get());
			} else {
				openedEditors.add(currentConnection);
				try {
					Result<BorderPane, EditorController> loadResult = FxControllerLoader
							.loadWithResult(EditorController.class, "/views/editor/editor.fxml");
					String tabId = "query_" + System.currentTimeMillis();
					Tab tab = new Tab(connectionString);
					tab.setId(tabId);
					tab.setClosable(true);
					tab.setContent(loadResult.getRoot());
					tabContainer.getTabs().add(tab);

					// Handle tab close to remove from openedEditors
					tab.setOnClosed(event -> {
						openedEditors.remove(currentConnection);
						loadResult.getController().dispose();
					});

					tabContainer.getSelectionModel().select(tab);

					loadResult.getController().initializeConnection(currentConnection, tabId);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		}

		
	}

	private void openConnectionDialog() {
		VBox dialogContent = createDialogContent();

		ModalDialogBuilder dialogBuilder = ModalDialog.builder().addOwner(Main.ownerStage).addContent(dialogContent);

		ModalDialog dialog = dialogBuilder.build();
		fetchConnections();
		dialog.show();
	}

	private VBox createDialogContent() {
		VBox dialogContent = new VBox();
		dialogContent.setSpacing(5);
		dialogContent.setPrefWidth(550);

		// Header
		Label headerLabel = new Label("Open Connection");
		headerLabel.setFont(Font.font("System", FontWeight.BOLD, 16));
		headerLabel.setTextFill(Color.web("#2c3e50"));

		// Search bar
		HBox searchBox = new HBox(10);
		searchBox.setAlignment(Pos.CENTER_LEFT);

		Label searchLabel = new Label("Search:");
		searchLabel.setFont(Font.font("System", FontWeight.NORMAL, 14));

		searchField = new TextField();
		searchField.setPromptText("Type to filter connections...");
		HBox.setHgrow(searchField, Priority.ALWAYS);

		searchBox.getChildren().addAll(searchLabel, searchField);

		// Create ListView with loading overlay
		connectionsListView = new ListView<>();
		loadingOverlay = new StackPane();
		loadingSpinner = new ProgressIndicator();

		configureListView();

		// Create loading overlay
		loadingOverlay.setStyle("-fx-background-color: rgba(255, 255, 255, 0.8);");
		loadingOverlay.setAlignment(Pos.CENTER);
		loadingOverlay.getChildren().add(loadingSpinner);
		loadingOverlay.setVisible(false);

		// Wrap list view with loading overlay
		StackPane listContainer = new StackPane(connectionsListView, loadingOverlay);
		listContainer.setPrefHeight(300);

		// Action buttons
		HBox buttonBox = createActionButtons();

		// Assemble dialog content
		dialogContent.getChildren().addAll(headerLabel, searchBox, listContainer, buttonBox);

		return dialogContent;
	}

	private void configureListView() {
		// Configure cell factory
		connectionsListView.setCellFactory(listView -> {
			ConnectionCard cell = FxComponentLoader.load(ConnectionCard.class);
			cell.setOnConnectCallback(() -> {
				ConnectionConfig selected = listView.getSelectionModel().getSelectedItem();
				if (selected != null) {
					openSelectedConnection(selected);
				}
			});
			return cell;
		});

		connectionsListView.setFocusTraversable(false);

		// Handle double-click
		connectionsListView.setOnMouseClicked(event -> {
			if (event.getClickCount() == 2) {
				ConnectionConfig selected = connectionsListView.getSelectionModel().getSelectedItem();
				if (selected != null) {
					openSelectedConnection(selected);
				}
			}
		});

		// Initialize filtered list
		filteredConnections = new FilteredList<>(availableConnections);
		connectionsListView.setItems(filteredConnections);

		// Set up search functionality
		searchField.textProperty().addListener((observable, oldValue, newValue) -> {
			if (newValue == null || newValue.trim().isEmpty()) {
				filteredConnections.setPredicate(connection -> true);
			} else {
				String searchTerm = newValue.toLowerCase().trim();
				filteredConnections.setPredicate(connection -> connection.getName().toLowerCase().contains(searchTerm)
						|| connection.getHost().toLowerCase().contains(searchTerm)
						|| connection.getDatabase().toLowerCase().contains(searchTerm)
						|| connection.getUsername().toLowerCase().contains(searchTerm));
			}
		});
	}

	private HBox createActionButtons() {
		HBox buttonBox = new HBox(15);
		buttonBox.setAlignment(Pos.CENTER_RIGHT);

		Button newConnectionBtn = new Button("New Connection");
		newConnectionBtn.setStyle(
				"-fx-background-color: #3498db; -fx-text-fill: white; " + "-fx-font-weight: bold; -fx-padding: 8 16;");
		newConnectionBtn.setOnAction(e -> {
			AlertUtils.showInfo("New Connection",
					"Please use the 'New Connection' button in the welcome screen to create a new connection.");
		});

		Button cancelBtn = new Button("Cancel");
		cancelBtn.setStyle("-fx-background-color: #ecf0f1; -fx-text-fill: #2c3e50; " + "-fx-padding: 8 16;");
		cancelBtn.setOnAction(e -> {
			if (ModalDialog.getCurrentDialog() != null) {
				ModalDialog.getCurrentDialog().close();
			}
		});

		// Add spacer
		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);

		buttonBox.getChildren().addAll(newConnectionBtn, spacer, cancelBtn);
		return buttonBox;
	}

	private void fetchConnections() {
		showLoading(true);

		BackgroundTaskService.getInstance().executeTask(() -> {
			List<ConnectionConfig> allConnections = localDataService.getAllConnections();
			return allConnections.stream().filter(conn -> !openedEditors.contains(conn)).toList();
		}, data -> handleDataLoad(data), ex -> handleError(ex), progress -> updateProgress(progress));
	}

	private void handleDataLoad(List<ConnectionConfig> connections) {
		Platform.runLater(() -> {
			availableConnections.setAll(connections);
			showLoading(false);

			if (connections.isEmpty()) {
				showEmptyState();
			} else {
				playFadeAnimation(connectionsListView);
			}
			
		});
	}

	private void handleError(Throwable ex) {
		Platform.runLater(() -> {
			showLoading(false);
			AlertUtils.showError("Loading Error", "Failed to load connections: " + ex.getMessage());
		});
	}

	private void updateProgress(double progress) {
		Platform.runLater(() -> loadingSpinner.setProgress(progress));
	}

	private void showLoading(boolean show) {
		Platform.runLater(() -> {
			if (loadingOverlay == null || loadingSpinner == null)
				return;
			loadingOverlay.setVisible(show);
			loadingOverlay.setManaged(show);
			loadingSpinner.setVisible(show);
		});
	}

	private void showEmptyState() {
		// Show a message in the ListView when no connections are available
		connectionsListView.setPlaceholder(
				new Label("No available connections. All saved connections are already open or no connections exist."));
	}

	private void playFadeAnimation(ListView<ConnectionConfig> listView) {
		FadeTransition fadeIn = new FadeTransition(Duration.millis(300), listView);
		fadeIn.setFromValue(0);
		fadeIn.setToValue(1);
		fadeIn.play();
	}

	private void openSelectedConnection(ConnectionConfig connection) {
		openConnection(connection);
		if (ModalDialog.getCurrentDialog() != null) {
			ModalDialog.getCurrentDialog().close();
		}
	}

	private void openConnection(ConnectionConfig connection) {
		this.currentConnection = connection;
		openedEditors.add(connection);

		try {
			Result<BorderPane, EditorController> loadResult = FxControllerLoader.loadWithResult(EditorController.class,
					"/views/editor/editor.fxml");
			String tabId = "query_" + System.currentTimeMillis();
			Tab tab = new Tab(connection.getName());
			tab.setId(tabId);
			tab.setClosable(true);
			tab.setContent(loadResult.getRoot());
			tabContainer.getTabs().add(tab);

			tab.setOnClosed(event -> {
				openedEditors.remove(connection);
				loadResult.getController().dispose();
			});

			tabContainer.getSelectionModel().select(tab);

			loadResult.getController().initializeConnection(connection, tabId);
		} catch (Exception e) {
			e.printStackTrace();
			AlertUtils.showError("Connection Error", "Failed to open connection: " + e.getMessage());
		}
	}
	
	@Override
	public void dispose() {
		if (newConnectionListener != null) {
            newConnectionListener = null;
            EventBus.unsubscribe(CommonConstant.EVT_NEW_CONNECTION, eventTypeSubscriptionId);
        }
	}
	
	@PreDestroy
    public void cleanup() {
        if (newConnectionListener != null) {
            newConnectionListener = null;
            EventBus.unsubscribe(CommonConstant.EVT_NEW_CONNECTION, eventTypeSubscriptionId);
        }
    }
}