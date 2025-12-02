package org.flexitech.framework.products.fx_mysql_workbench.controllers;

import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.Main;
import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.services.data_storage.LocalDataService;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.ui.ConnectionEditor;
import org.flexitech.framework.products.fx_mysql_workbench.utils.AlertUtils;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.core.annotations.methods.OnInit;
import io.github.itech_framework.core.utils.validator.CommonValidator;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.loader.FxComponentLoader;
import io.github.itech_framework.java_fx.router.Router;
import io.github.itech_framework.java_fx.router.core.Routable;
import io.github.itech_framework.java_fx.ui.dialog.ModalDialog;
import io.github.itech_framework.java_fx.utils.concurrent.BackgroundTaskService;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.util.Duration;

@FxController
public class WelcomeController implements Routable {
	
	private final Logger logger = LogManager.getLogger(getClass());

	@Use
	private Router router;

	@Use
	private LocalDataService localDataService;

	@Use
	private MySQLService mySQLService;

	@FXML
	private HBox quickConnectionsList;

	@FXML
	private VBox quickConnectionsSection;

	@FXML
	private ScrollPane quickConnectionsScroll;

	@FXML
	private VBox recentConnectionsSection;

	@FXML
	private VBox recentConnectionsList;

	/*
	 * @FXML private Button btnNewConnection;
	 * 
	 * @FXML private Button btnManageConnections;
	 * 
	 * @FXML private Button btnConnectPublic;
	 * 
	 * @FXML private Button btnConnectCustom;
	 */

	@FXML
	private ProgressIndicator loadingIndicator;

	@FXML
	private Label lblStatus;

	@FXML
	private Label lblWelcomeTitle;

	@FXML
	private Label lblWelcomeSubtitle;

	private List<ConnectionConfig> savedConnections = new ArrayList<>();
	private List<ConnectionConfig> recentConnections = new ArrayList<>();

	@OnInit
	public void onInit() {
		logger.info("Welcome Controller Initialized");

		// Initialize UI
		initializeUI();

		// Load saved connections
		loadSavedConnections();

		// Load recent connections
		loadRecentConnections();

		// Set up tooltips
		setupTooltips();

		// Check for last used connection
		checkLastUsedConnection();
	}

	private void initializeUI() {
		// Hide loading indicator initially
		loadingIndicator.setVisible(false);
		lblStatus.setText("");

		// Set up scroll pane for quick connections
		quickConnectionsScroll.setFitToWidth(true);
		quickConnectionsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
		quickConnectionsScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

		// Set up button styles
		/*
		 * btnNewConnection.getStyleClass().add("primary-button");
		 * btnManageConnections.getStyleClass().add("secondary-button");
		 * btnConnectPublic.getStyleClass().add("success-button");
		 * btnConnectCustom.getStyleClass().add("info-button");
		 */
	}

	private void loadSavedConnections() {
		// Clear current list
		quickConnectionsList.getChildren().clear();

		// Load saved connections from local storage
		savedConnections = localDataService.getAllConnections();

		if (savedConnections.isEmpty()) {
			showNoConnectionsMessage();
			return;
		}

		// Create quick connection buttons for each saved connection
		for (ConnectionConfig connection : savedConnections) {
			System.out.println(connection.getId());
			Button connectionBtn = createConnectionButton(connection);
			quickConnectionsList.getChildren().add(connectionBtn);

			// Add spacing between buttons
			HBox.setMargin(connectionBtn, new Insets(0, 10, 0, 0));
		}

		// Update UI
		updateConnectionCount();
	}

	private void loadRecentConnections() {
		// Clear current list
		recentConnectionsList.getChildren().clear();

		// For now, we'll use saved connections as recent
		// In a real app, you might track recently used connections separately
		recentConnections = new ArrayList<>(savedConnections);

		if (recentConnections.isEmpty()) {
			Label noRecentLabel = new Label("No recent connections");
			noRecentLabel.getStyleClass().add("no-recent-label");
			recentConnectionsList.getChildren().add(noRecentLabel);
			return;
		}

		// Show only last 5 recent connections
		int count = Math.min(recentConnections.size(), 5);
		for (int i = 0; i < count; i++) {
			ConnectionConfig connection = recentConnections.get(i);
			HBox connectionItem = createRecentConnectionItem(connection);
			recentConnectionsList.getChildren().add(connectionItem);

			// Add separator except for last item
			if (i < count - 1) {
				Separator separator = new Separator();
				separator.getStyleClass().add("recent-connection-separator");
				recentConnectionsList.getChildren().add(separator);
			}
		}
	}

	private Button createConnectionButton(ConnectionConfig connection) {
		Button button = new Button();
		button.getStyleClass().addAll("quick-connection-btn", "connection-button");

		// Create content for button
		VBox content = new VBox(3);
		content.getStyleClass().add("quick-connection-content");
		content.setAlignment(Pos.CENTER_LEFT);

		// Connection name
		Label nameLabel = new Label(connection.getName());
		nameLabel.getStyleClass().add("quick-connection-name");
		nameLabel.setFont(Font.font("System", FontWeight.BOLD, 12));

		// Connection details
		String details = String.format("%s:%d", connection.getHost(), connection.getPort());
		if (CommonValidator.validString(connection.getDatabase())) {
			details += " | " + connection.getDatabase();
		}

		Label detailsLabel = new Label(details);
		detailsLabel.getStyleClass().add("quick-connection-details");
		detailsLabel.setFont(Font.font("System", 10));
		detailsLabel.setTextFill(Color.GRAY);

		// Username
		Label userLabel = new Label(connection.getUsername());
		userLabel.getStyleClass().add("quick-connection-user");
		userLabel.setTextFill(Color.DARKGRAY);

		content.getChildren().addAll(nameLabel, detailsLabel, userLabel);
		button.setGraphic(content);

		// Set button size
		button.setMinWidth(180);
		button.setPrefWidth(180);
		button.setMaxWidth(180);

		// Set action
		button.setOnAction(e -> connectToDatabase(connection));

		// Add context menu for quick actions
		ContextMenu contextMenu = new ContextMenu();

		MenuItem connectItem = new MenuItem("Connect");
		connectItem.setOnAction(e -> connectToDatabase(connection));

		MenuItem editItem = new MenuItem("Edit");
		editItem.setOnAction(e -> editConnection(connection));

		MenuItem deleteItem = new MenuItem("Delete");
		deleteItem.setOnAction(e -> deleteConnection(connection));

		MenuItem duplicateItem = new MenuItem("Duplicate");
		duplicateItem.setOnAction(e -> duplicateConnection(connection));

		contextMenu.getItems().addAll(connectItem, editItem, deleteItem, duplicateItem);
		button.setContextMenu(contextMenu);

		// Tooltip with full details
		Tooltip tooltip = new Tooltip();
		tooltip.setText(String.format("Name: %s\nHost: %s\nPort: %d\nDatabase: %s\nUsername: %s", connection.getName(),
				connection.getHost(), connection.getPort(), connection.getDatabase(), connection.getUsername()));
		tooltip.setShowDelay(Duration.millis(500));
		button.setTooltip(tooltip);

		return button;
	}

	private HBox createRecentConnectionItem(ConnectionConfig connection) {
		HBox item = new HBox(10);
		item.getStyleClass().add("recent-connection-item");
		item.setAlignment(Pos.CENTER_LEFT);
		item.setPadding(new Insets(5));

		// Database icon
		Label iconLabel = new Label("📊");
		iconLabel.getStyleClass().add("recent-connection-icon");

		// Connection info
		VBox infoBox = new VBox(2);

		Label nameLabel = new Label(connection.getName());
		nameLabel.getStyleClass().add("recent-connection-name");

		Label detailsLabel = new Label(
				String.format("%s:%d • %s", connection.getHost(), connection.getPort(), connection.getDatabase()));
		detailsLabel.getStyleClass().add("recent-connection-details");

		infoBox.getChildren().addAll(nameLabel, detailsLabel);

		// Connect button
		Button connectBtn = new Button("Connect");
		connectBtn.getStyleClass().add("small-connect-button");
		connectBtn.setOnAction(e -> connectToDatabase(connection));

		item.getChildren().addAll(iconLabel, infoBox, connectBtn);
		HBox.setHgrow(infoBox, Priority.ALWAYS);

		return item;
	}

	private void showNoConnectionsMessage() {
		VBox messageBox = new VBox(10);
		messageBox.setAlignment(Pos.CENTER);
		messageBox.setPadding(new Insets(20));

		Label iconLabel = new Label("📁");
		iconLabel.setFont(Font.font(24));

		Label titleLabel = new Label("No Saved Connections");
		titleLabel.getStyleClass().add("no-connections-title");

		Label descriptionLabel = new Label("Create your first connection to get started");
		descriptionLabel.getStyleClass().add("no-connections-description");

		Button createFirstBtn = new Button("Create First Connection");
		createFirstBtn.getStyleClass().add("primary-button");
		createFirstBtn.setOnAction(e -> showNewConnectionDialog());

		messageBox.getChildren().addAll(iconLabel, titleLabel, descriptionLabel, createFirstBtn);

		quickConnectionsList.getChildren().add(messageBox);
	}

	private void updateConnectionCount() {
		// Update status label with connection count
		int count = savedConnections.size();
		String message = String.format("%d saved connection%s", count, count != 1 ? "s" : "");
		lblStatus.setText(message);
	}

	private void checkLastUsedConnection() {
		ConnectionConfig lastUsed = localDataService.getLastUsedConnection();
		if (lastUsed != null) {
			// You could highlight or pre-select the last used connection
			System.out.println("Last used connection: " + lastUsed.getName());
		}
	}

	private void setupTooltips() {
		/*
		 * Tooltip.install(btnNewConnection, new
		 * Tooltip("Create a new database connection"));
		 * Tooltip.install(btnManageConnections, new
		 * Tooltip("Manage all saved connections")); Tooltip.install(btnConnectPublic,
		 * new Tooltip("Connect to public sample database"));
		 * Tooltip.install(btnConnectCustom, new
		 * Tooltip("Configure custom connection parameters"));
		 */
	}

	@FXML
	public void publicRouteClick(ActionEvent e) {
		System.out.println("Public Database connection selected");

		// Create a sample public database configuration
		ConnectionConfig publicConfig = new ConnectionConfig();
		publicConfig.setName("Public Sample Database");
		publicConfig.setHost("localhost");
		publicConfig.setPort(3306);
		publicConfig.setDatabase("sample_db");
		publicConfig.setUsername("public_user");
		publicConfig.setPassword("public_pass");

		// Save as a temporary connection
		ConnectionConfig savedConfig = localDataService.manageConnection(publicConfig);

		// Connect to the database
		connectToDatabase(savedConfig);
	}

	@FXML
	public void middlewareRouteClick(ActionEvent e) {
		System.out.println("Custom Database connection selected");
		showNewConnectionDialog();
	}

	@FXML
	public void manageConnectionsClick(ActionEvent e) {
		System.out.println("Manage connections clicked");
		// Navigate to connection management screen
		router.to("connection-manager");
	}

	@FXML
	public void newConnectionClick(ActionEvent e) {
		showNewConnectionDialog();
	}

	@FXML
	public void refreshConnectionsClick(ActionEvent e) {
		loadSavedConnections();
		loadRecentConnections();

		// Show success message
		AlertUtils.showInfo("Connections Refreshed", "Connection list has been updated.");
	}

	private void connectToDatabase(ConnectionConfig connection) {
		// Show loading indicator
		loadingIndicator.setVisible(true);
		lblStatus.setText("Connecting to " + connection.getName() + "...");
		
		logger.debug("Connectiong to {}:{} ....", connection.getHost(), connection.getPort());

		// Disable buttons during connection attempt
		setButtonsDisabled(true);

		// Create a background task for connection
		Task<Boolean> connectTask = new Task<>() {
			@Override
			protected Boolean call() throws Exception {
				// Test connection first
				boolean testSuccess = mySQLService.testConnection(connection);
				if (!testSuccess) {
					return false;
				}

				// Actually connect
				return mySQLService.connect(connection);
			}
		};

		// Handle task completion
		connectTask.setOnSucceeded(event -> {
			boolean success = connectTask.getValue();
			loadingIndicator.setVisible(false);
			setButtonsDisabled(false);

			if (success) {
				// Save as last used connection
				localDataService.setLastUsedConnection(connection);

				// Show success message
				lblStatus.setText("Connected to " + connection.getName());

				// Navigate to dashboard after short delay
				Platform.runLater(() -> {
					try {
						Thread.sleep(500); // Brief pause to show success
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
					router.to("editor", connection);
				});
			} else {
				lblStatus.setText("Connection failed");

				AlertUtils.showError("Connection Failed",
						"Failed to connect to " + connection.getName() + "\nPlease check your connection settings.");

			}
		});

		connectTask.setOnFailed(event -> {
			loadingIndicator.setVisible(false);
			setButtonsDisabled(false);
			lblStatus.setText("Connection error");

			Throwable exception = connectTask.getException();

			AlertUtils.showError("Connection Error", "An error occurred while connecting:\n"
					+ (exception != null ? exception.getMessage() : "Unknown error"));

		});

		/*
		 * // Start the connection task in a background thread Thread connectionThread =
		 * new Thread(connectTask); connectionThread.setDaemon(true);
		 * connectionThread.start();
		 */
		BackgroundTaskService.getInstance().executeRunnable(connectTask);
	}

	private void showNewConnectionDialog() {
        // Create new connection editor component
        ConnectionEditor connectionEditor = FxComponentLoader.load(ConnectionEditor.class);
        
        // Build and show modal dialog
        ModalDialog dialog = ModalDialog.builder()
                .addOwner(Main.ownerStage) // You need to get the primary stage from your application
                .customFonts("Poppins") // Optional: use custom fonts if available
                .addContent(connectionEditor.getRoot())
                .build();
        
     // Set callback for when connection is saved
        connectionEditor.setOnSaveCallback(() -> {
            // Refresh connections list
            loadSavedConnections();
            System.out.println("New connection saved!");
            dialog.close();
        });
        
        // Set callback for cancel
        connectionEditor.setOnCancelCallback(() -> {
            System.out.println("Connection creation cancelled");
            dialog.close();
        });
        
        dialog.show();
    }

	private void editConnection(ConnectionConfig connection) {
		// Navigate to connection editor with the connection to edit
		router.to("connection-editor");
	}

	private void deleteConnection(ConnectionConfig connection) {
		// Confirm deletion

		boolean confirmed = AlertUtils.showConfirmation("Delete Connection",
				"Are you sure you want to delete connection '" + connection.getName() + "'?",
				"This action cannot be undone.");
		System.out.println("Confirm:: " + confirmed);
		if (confirmed) {
			localDataService.deleteConnection(connection.getId());
			loadSavedConnections(); // Refresh the list loadRecentConnections();

			AlertUtils.showSuccess("Connection Deleted", "Connection '" + connection.getName() + "' has been deleted.");
		}

	}

	private void duplicateConnection(ConnectionConfig connection) {
		// Create a copy of the connection
		ConnectionConfig duplicate = new ConnectionConfig();
		duplicate.setName(connection.getName() + " (Copy)");
		duplicate.setHost(connection.getHost());
		duplicate.setPort(connection.getPort());
		duplicate.setDatabase(connection.getDatabase());
		duplicate.setUsername(connection.getUsername());
		duplicate.setPassword(connection.getPassword());
		duplicate.setUseSSL(connection.isUseSSL());
		duplicate.setAutoReconnect(connection.isAutoReconnect());
		duplicate.setTimeout(connection.getTimeout());

		// Save the duplicate
		localDataService.manageConnection(duplicate);

		// Refresh lists
		loadSavedConnections();
		loadRecentConnections();

		AlertUtils.showSuccess("Connection Duplicated", "Connection '" + duplicate.getName() + "' has been created.");

	}

	private void setButtonsDisabled(boolean disabled) {
		/*
		 * btnNewConnection.setDisable(disabled);
		 * btnManageConnections.setDisable(disabled);
		 * btnConnectPublic.setDisable(disabled); btnConnectCustom.setDisable(disabled);
		 */

		// Also disable all connection buttons
		for (javafx.scene.Node node : quickConnectionsList.getChildren()) {
			if (node instanceof Button) {
				((Button) node).setDisable(disabled);
			}
		}

		for (javafx.scene.Node node : recentConnectionsList.getChildren()) {
			if (node instanceof HBox) {
				for (javafx.scene.Node child : ((HBox) node).getChildren()) {
					if (child instanceof Button) {
						((Button) child).setDisable(disabled);
					}
				}
			}
		}
	}

}