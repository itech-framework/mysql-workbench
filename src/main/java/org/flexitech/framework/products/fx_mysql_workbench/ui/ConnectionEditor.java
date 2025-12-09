package org.flexitech.framework.products.fx_mysql_workbench.ui;

import java.io.File;

import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.services.data_storage.LocalDataService;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.ssh.SSHConfig;
import org.flexitech.framework.products.fx_mysql_workbench.utils.AlertUtils;
import org.flexitech.framework.products.fx_mysql_workbench.utils.CommonUtils;

import com.google.gson.Gson;

import io.github.itech_framework.core.annotations.constructor.DefaultConstructor;
import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.core.annotations.methods.OnInit;
import io.github.itech_framework.core.utils.validator.CommonValidator;
import io.github.itech_framework.java_fx.annotations.components.FxComponent;
import io.github.itech_framework.java_fx.annotations.components.Root;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

@FxComponent("/views/components/connection-editor.fxml")
public class ConnectionEditor {

	@FXML
	@Root
	private ScrollPane root;

	@FXML

	private VBox mainWrapper;

	// Connection Type
	@FXML
	private RadioButton directRadioButton;
	@FXML
	private RadioButton sshTunnelRadioButton;
	private final ToggleGroup connectionTypeGroup = new ToggleGroup();

	// SSH Tunnel Configuration
	@FXML
	private TitledPane sshTunnelPane;
	@FXML
	private TextField sshHostField;
	@FXML
	private TextField sshPortField;
	@FXML
	private TextField sshRemoteHostField;
	@FXML
	private TextField sshRemotePortField;
	@FXML
	private TextField sshLocalPortField;
	@FXML
	private TextField sshTimeoutField;

	// SSH Authentication
	@FXML
	private RadioButton sshPasswordRadioButton;
	@FXML
	private RadioButton sshKeyFileRadioButton;
	private final ToggleGroup sshAuthTypeGroup = new ToggleGroup();

	// SSH Password Authentication
	@FXML
	private VBox sshPasswordAuthBox;
	@FXML
	private TextField sshUsernameField;
	@FXML
	private PasswordField sshPasswordField;

	// SSH Key File Authentication
	@FXML
	private VBox sshKeyAuthBox;
	@FXML
	private TextField sshKeyUsernameField;
	@FXML
	private TextField sshKeyFileField;
	@FXML
	private Button browseKeyFileButton;
	@FXML
	private PasswordField sshKeyPassphraseField;

	@FXML
	private TextField sshMysqlUsernameField;
	@FXML
	private PasswordField sshMysqlPasswordField;
	@FXML
	private TextField sshMysqlDatabaseField;
	@FXML
	private CheckBox sshUseSslCheckBox;
	@FXML
	private CheckBox sshAutoReconnectCheckBox;
	@FXML
	private TextField sshMysqlTimeoutField;

	// Direct Connection Configuration
	@FXML
	private TitledPane directConnectionPane;
	@FXML
	private TextField nameField;
	@FXML
	private TextField hostField;
	@FXML
	private TextField portField;
	@FXML
	private TextField databaseField;
	@FXML
	private TextField usernameField;
	@FXML
	private PasswordField passwordField;
	@FXML
	private CheckBox useSslCheckBox;
	@FXML
	private CheckBox autoReconnectCheckBox;
	@FXML
	private TextField timeoutField;

	// Buttons and Status
	@FXML
	private Button testButton;
	@FXML
	private Button saveButton;
	@FXML
	private Button cancelButton;
	@FXML
	private ProgressIndicator testProgress;
	@FXML
	private Label statusLabel;

	@Use
	private LocalDataService localDataService;

	@Use
	private MySQLService mySQLService;

	private ConnectionConfig currentConnection;
	private final ObjectProperty<Runnable> onSaveCallback = new SimpleObjectProperty<>();
	private final ObjectProperty<Runnable> onCancelCallback = new SimpleObjectProperty<>();

	@DefaultConstructor
	public ConnectionEditor() {
	}

	public ConnectionEditor(ConnectionConfig connection) {
		this.currentConnection = connection;
	}

	@OnInit
	private void onInit() {
		initializeToggleGroups();
		initializeForm();
		setupValidation();
		setupTooltips();
		setupListeners();

		if (currentConnection != null) {
			populateForm(currentConnection);
		}
	}

	private void initializeToggleGroups() {
		// Connection type toggle group
		directRadioButton.setToggleGroup(connectionTypeGroup);
		sshTunnelRadioButton.setToggleGroup(connectionTypeGroup);

		// SSH authentication type toggle group
		sshPasswordRadioButton.setToggleGroup(sshAuthTypeGroup);
		sshKeyFileRadioButton.setToggleGroup(sshAuthTypeGroup);
	}

	private void initializeForm() {
		// Set default values
		portField.setText("3306");
		timeoutField.setText("30");
		sshPortField.setText("22");
		sshRemotePortField.setText("3306");
		sshLocalPortField.setText("3307");
		sshTimeoutField.setText("30");
		sshMysqlTimeoutField.setText("30");

		// Configure button actions
		testButton.setOnAction(this::handleTestConnection);
		saveButton.setOnAction(this::handleSave);
		cancelButton.setOnAction(this::handleCancel);
		browseKeyFileButton.setOnAction(this::handleBrowseKeyFile);

		// Initially hide SSH tunnel configuration
		sshTunnelPane.setVisible(false);
		sshTunnelPane.setManaged(false);

		// Initially hide key auth box
		sshKeyAuthBox.setVisible(false);
		sshKeyAuthBox.setManaged(false);

		// Listen to connection type changes
		connectionTypeGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
			boolean useSsh = newVal == sshTunnelRadioButton;
			sshTunnelPane.setVisible(useSsh);
			sshTunnelPane.setManaged(useSsh);
			directConnectionPane.setVisible(!useSsh);
			directConnectionPane.setManaged(!useSsh);

			// Reset SSH pane expansion when switching
			if (useSsh) {
				sshTunnelPane.setExpanded(true);
			}
		});

		// Listen to SSH auth type changes
		sshAuthTypeGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
			boolean useKeyFile = newVal == sshKeyFileRadioButton;
			sshPasswordAuthBox.setVisible(!useKeyFile);
			sshPasswordAuthBox.setManaged(!useKeyFile);
			sshKeyAuthBox.setVisible(useKeyFile);
			sshKeyAuthBox.setManaged(useKeyFile);
		});

		// Configure SSH TitledPane to have a maximum height
		sshTunnelPane.setMaxHeight(Region.USE_PREF_SIZE);

		// Add listener to update SSH TitledPane height when expanded
		sshTunnelPane.expandedProperty().addListener((obs, wasExpanded, isExpanded) -> {
			if (isExpanded) {
				// Set a reasonable preferred height when expanded
				sshTunnelPane.setPrefHeight(500); // Increased for more fields
			} else {
				// Minimize height when collapsed
				sshTunnelPane.setPrefHeight(Region.USE_COMPUTED_SIZE);
			}
		});

		// Sync MySQL username/password between sections when typing
		setupFieldSynchronization();
	}

	private void setupFieldSynchronization() {
		// When typing in direct connection MySQL fields, copy to SSH section if empty
		usernameField.textProperty().addListener((obs, oldVal, newVal) -> {
			if (sshMysqlUsernameField.getText().isEmpty() && !newVal.isEmpty()) {
				sshMysqlUsernameField.setText(newVal);
			}
		});

		passwordField.textProperty().addListener((obs, oldVal, newVal) -> {
			if (sshMysqlPasswordField.getText().isEmpty() && !newVal.isEmpty()) {
				sshMysqlPasswordField.setText(newVal);
			}
		});

		databaseField.textProperty().addListener((obs, oldVal, newVal) -> {
			if (sshMysqlDatabaseField.getText().isEmpty() && !newVal.isEmpty()) {
				sshMysqlDatabaseField.setText(newVal);
			}
		});

		// When typing in SSH MySQL fields, copy to direct section if empty
		sshMysqlUsernameField.textProperty().addListener((obs, oldVal, newVal) -> {
			if (usernameField.getText().isEmpty() && !newVal.isEmpty()) {
				usernameField.setText(newVal);
			}
		});

		sshMysqlPasswordField.textProperty().addListener((obs, oldVal, newVal) -> {
			if (passwordField.getText().isEmpty() && !newVal.isEmpty()) {
				passwordField.setText(newVal);
			}
		});

		sshMysqlDatabaseField.textProperty().addListener((obs, oldVal, newVal) -> {
			if (databaseField.getText().isEmpty() && !newVal.isEmpty()) {
				databaseField.setText(newVal);
			}
		});
	}

	private void setupValidation() {
		// Port validation: only numbers
		portField.textProperty().addListener((observable, oldValue, newValue) -> {
			if (!newValue.matches("\\d*")) {
				portField.setText(newValue.replaceAll("[^\\d]", ""));
			}
		});

		// Timeout validation: only numbers
		timeoutField.textProperty().addListener((observable, oldValue, newValue) -> {
			if (!newValue.matches("\\d*")) {
				timeoutField.setText(newValue.replaceAll("[^\\d]", ""));
			}
		});

		// SSH port validation
		sshPortField.textProperty().addListener((observable, oldValue, newValue) -> {
			if (!newValue.matches("\\d*")) {
				sshPortField.setText(newValue.replaceAll("[^\\d]", ""));
			}
		});

		// SSH remote port validation
		sshRemotePortField.textProperty().addListener((observable, oldValue, newValue) -> {
			if (!newValue.matches("\\d*")) {
				sshRemotePortField.setText(newValue.replaceAll("[^\\d]", ""));
			}
		});

		// SSH local port validation
		sshLocalPortField.textProperty().addListener((observable, oldValue, newValue) -> {
			if (!newValue.matches("\\d*")) {
				sshLocalPortField.setText(newValue.replaceAll("[^\\d]", ""));
			}
		});

		// SSH timeout validation
		sshTimeoutField.textProperty().addListener((observable, oldValue, newValue) -> {
			if (!newValue.matches("\\d*")) {
				sshTimeoutField.setText(newValue.replaceAll("[^\\d]", ""));
			}
		});
	}

	private void setupTooltips() {
		// Connection Type
		Tooltip.install(directRadioButton, new Tooltip("Connect directly to MySQL server"));
		Tooltip.install(sshTunnelRadioButton, new Tooltip("Connect through SSH tunnel"));

		// SSH Configuration
		Tooltip.install(sshHostField, new Tooltip("SSH server hostname or IP address"));
		Tooltip.install(sshPortField, new Tooltip("SSH server port (default: 22)"));
		Tooltip.install(sshRemoteHostField, new Tooltip("MySQL server on the remote side (usually localhost)"));
		Tooltip.install(sshRemotePortField, new Tooltip("MySQL port on remote server (default: 3306)"));
		Tooltip.install(sshLocalPortField, new Tooltip("Local port for forwarding (default: 3307)"));
		Tooltip.install(sshTimeoutField, new Tooltip("SSH connection timeout in seconds"));
		Tooltip.install(sshUsernameField, new Tooltip("SSH username for password authentication"));
		Tooltip.install(sshPasswordField, new Tooltip("SSH password for authentication"));
		Tooltip.install(sshKeyUsernameField, new Tooltip("SSH username for key file authentication"));
		Tooltip.install(sshKeyFileField, new Tooltip("Path to SSH private key file (PEM format)"));
		Tooltip.install(sshKeyPassphraseField, new Tooltip("Passphrase for the private key (if any)"));

		// MySQL Configuration
		Tooltip.install(nameField, new Tooltip("A friendly name for this connection"));
		Tooltip.install(hostField, new Tooltip("MySQL server hostname or IP address"));
		Tooltip.install(portField, new Tooltip("MySQL server port (default: 3306)"));
		Tooltip.install(databaseField, new Tooltip("Default database to connect to"));
		Tooltip.install(usernameField, new Tooltip("MySQL username"));
		Tooltip.install(passwordField, new Tooltip("MySQL password"));
		Tooltip.install(timeoutField, new Tooltip("MySQL connection timeout in seconds"));
		Tooltip.install(useSslCheckBox, new Tooltip("Use SSL for secure MySQL connection"));
		Tooltip.install(autoReconnectCheckBox, new Tooltip("Automatically reconnect if connection is lost"));
	}

	private void setupListeners() {
		// When SSH tunnel is selected, copy MySQL host/port to SSH remote fields if
		// they're empty
		sshTunnelRadioButton.selectedProperty().addListener((obs, oldVal, newVal) -> {
			if (newVal && (sshRemoteHostField.getText().isEmpty() || sshRemotePortField.getText().isEmpty())) {
				sshRemoteHostField.setText(hostField.getText());
				sshRemotePortField.setText(portField.getText());
			}
		});

		// When direct connection is selected, copy host/port from SSH remote fields if
		// they're empty
		directRadioButton.selectedProperty().addListener((obs, oldVal, newVal) -> {
			if (newVal && (hostField.getText().isEmpty() || portField.getText().isEmpty())) {
				hostField.setText(sshRemoteHostField.getText());
				portField.setText(sshRemotePortField.getText());
			}
		});
	}

	private void populateForm(ConnectionConfig connection) {
		nameField.setText(connection.getName());

		if (connection.isUseSSHTunnel() && connection.getSshConfig() != null) {
			// SSH tunnel connection
			sshTunnelRadioButton.setSelected(true);
			SSHConfig sshConfig = connection.getSshConfig();

			// SSH server configuration
			sshHostField.setText(sshConfig.getSshHost());
			sshPortField.setText(String.valueOf(sshConfig.getSshPort()));

			// SSH authentication
			if (sshConfig.isUseKeyFile()) {
				sshKeyFileRadioButton.setSelected(true);
				sshKeyUsernameField.setText(sshConfig.getSshUsername());
				sshKeyFileField.setText(sshConfig.getSshKeyFile());
				sshKeyPassphraseField.setText(sshConfig.getSshKeyPassphrase());
			} else {
				sshPasswordRadioButton.setSelected(true);
				sshUsernameField.setText(sshConfig.getSshUsername());
				sshPasswordField.setText(sshConfig.getSshPassword());
			}

			// Remote MySQL configuration
			sshRemoteHostField.setText(sshConfig.getRemoteHost());
			sshRemotePortField.setText(String.valueOf(sshConfig.getRemotePort()));
			sshLocalPortField.setText(String.valueOf(sshConfig.getLocalPort()));
			sshTimeoutField.setText(String.valueOf(sshConfig.getTimeout()));

			// MySQL credentials for SSH tunnel
			sshMysqlUsernameField.setText(connection.getUsername());
			sshMysqlPasswordField.setText(connection.getPassword());
			sshMysqlDatabaseField.setText(connection.getDatabase());
			sshUseSslCheckBox.setSelected(connection.isUseSSL());
			sshAutoReconnectCheckBox.setSelected(connection.isAutoReconnect());
			sshMysqlTimeoutField.setText(String.valueOf(connection.getTimeout()));

			// Clear direct connection fields
			hostField.clear();
			portField.setText("3306");
			databaseField.clear();
			usernameField.clear();
			passwordField.clear();
			useSslCheckBox.setSelected(false);
			autoReconnectCheckBox.setSelected(true);
			timeoutField.setText("30");
		} else {
			// Direct connection
			directRadioButton.setSelected(true);
			hostField.setText(connection.getHost());
			portField.setText(String.valueOf(connection.getPort()));
			databaseField.setText(connection.getDatabase());
			usernameField.setText(connection.getUsername());
			passwordField.setText(connection.getPassword());
			useSslCheckBox.setSelected(connection.isUseSSL());
			autoReconnectCheckBox.setSelected(connection.isAutoReconnect());
			timeoutField.setText(String.valueOf(connection.getTimeout()));

			// Clear SSH tunnel fields
			sshHostField.clear();
			sshPortField.setText("22");
			sshUsernameField.clear();
			sshPasswordField.clear();
			sshKeyUsernameField.clear();
			sshKeyFileField.clear();
			sshKeyPassphraseField.clear();
			sshRemoteHostField.clear();
			sshRemotePortField.setText("3306");
			sshLocalPortField.setText("3307");
			sshTimeoutField.setText("30");
			sshMysqlUsernameField.clear();
			sshMysqlPasswordField.clear();
			sshMysqlDatabaseField.clear();
			sshUseSslCheckBox.setSelected(false);
			sshAutoReconnectCheckBox.setSelected(true);
			sshMysqlTimeoutField.setText("30");
		}
	}

	private ConnectionConfig getFormData() {
		ConnectionConfig config = new ConnectionConfig();
		config.setName(nameField.getText());

		boolean useSshTunnel = sshTunnelRadioButton.isSelected();
		config.setUseSSHTunnel(useSshTunnel);

		if (useSshTunnel) {
			// Create SSH configuration
			SSHConfig sshConfig = new SSHConfig();
			sshConfig.setSshHost(sshHostField.getText());

			try {
				sshConfig.setSshPort(Integer.parseInt(sshPortField.getText()));
			} catch (NumberFormatException e) {
				sshConfig.setSshPort(22);
			}

			// Set authentication method
			boolean useKeyFile = sshKeyFileRadioButton.isSelected();
			sshConfig.setUseKeyFile(useKeyFile);

			if (useKeyFile) {
				sshConfig.setSshUsername(sshKeyUsernameField.getText());
				sshConfig.setSshKeyFile(sshKeyFileField.getText());
				sshConfig.setSshKeyPassphrase(sshKeyPassphraseField.getText());
			} else {
				sshConfig.setSshUsername(sshUsernameField.getText());
				sshConfig.setSshPassword(sshPasswordField.getText());
			}

			// Set remote MySQL server details
			sshConfig.setRemoteHost(sshRemoteHostField.getText());

			try {
				
				sshConfig.setRemotePort(Integer.parseInt(sshRemotePortField.getText()));
			} catch (NumberFormatException e) {
				sshConfig.setRemotePort(3306);
			}

			try {
				sshConfig.setLocalPort(Integer.parseInt(sshLocalPortField.getText()));
			} catch (NumberFormatException e) {
				sshConfig.setLocalPort(3307);
			}

			try {
				sshConfig.setTimeout(Integer.parseInt(sshTimeoutField.getText()));
			} catch (NumberFormatException e) {
				sshConfig.setTimeout(30);
			}

			config.setSshConfig(sshConfig);

			// For SSH tunnel, MySQL connection is to localhost on the forwarded port
			config.setHost("127.0.0.1");
			config.setPort(sshConfig.getLocalPort());

			// Set MySQL credentials from SSH section
			config.setUsername(sshMysqlUsernameField.getText());
			config.setPassword(sshMysqlPasswordField.getText());
			config.setDatabase(sshMysqlDatabaseField.getText());
			config.setUseSSL(sshUseSslCheckBox.isSelected());
			config.setAutoReconnect(sshAutoReconnectCheckBox.isSelected());

			try {
				config.setTimeout(Integer.parseInt(sshMysqlTimeoutField.getText()));
			} catch (NumberFormatException e) {
				config.setTimeout(30);
			}
		} else {
			// Direct connection
			config.setHost(hostField.getText());

			try {
				config.setPort(Integer.parseInt(portField.getText()));
			} catch (NumberFormatException e) {
				config.setPort(3306);
			}

			// Set MySQL credentials from direct connection section
			config.setDatabase(databaseField.getText());
			config.setUsername(usernameField.getText());
			config.setPassword(passwordField.getText());
			config.setUseSSL(useSslCheckBox.isSelected());
			config.setAutoReconnect(autoReconnectCheckBox.isSelected());

			try {
				config.setTimeout(Integer.parseInt(timeoutField.getText()));
			} catch (NumberFormatException e) {
				config.setTimeout(30);
			}
		}

		return config;
	}

	private boolean validateForm() {
		if (!CommonValidator.validString(nameField.getText())) {
			AlertUtils.showError("Validation Error", "Connection name is required");
			nameField.requestFocus();
			return false;
		}

		if (sshTunnelRadioButton.isSelected()) {
			// Validate SSH configuration
			if (!CommonValidator.validString(sshHostField.getText())) {
				AlertUtils.showError("Validation Error", "SSH Host is required");
				sshHostField.requestFocus();
				return false;
			}

			if (sshPasswordRadioButton.isSelected()) {
				if (!CommonValidator.validString(sshUsernameField.getText())) {
					AlertUtils.showError("Validation Error", "SSH Username is required");
					sshUsernameField.requestFocus();
					return false;
				}

				if (!CommonValidator.validString(sshPasswordField.getText())) {
					AlertUtils.showError("Validation Error", "SSH Password is required");
					sshPasswordField.requestFocus();
					return false;
				}
			} else {
				if (!CommonValidator.validString(sshKeyUsernameField.getText())) {
					AlertUtils.showError("Validation Error", "SSH Username is required");
					sshKeyUsernameField.requestFocus();
					return false;
				}

				if (!CommonValidator.validString(sshKeyFileField.getText())) {
					AlertUtils.showError("Validation Error", "SSH Key File path is required");
					sshKeyFileField.requestFocus();
					return false;
				}
			}

			if (!CommonValidator.validString(sshRemoteHostField.getText())) {
				AlertUtils.showError("Validation Error", "Remote MySQL Host is required");
				sshRemoteHostField.requestFocus();
				return false;
			}

			// Validate MySQL credentials for SSH tunnel
			if (!CommonValidator.validString(sshMysqlUsernameField.getText())) {
				AlertUtils.showError("Validation Error", "MySQL Username is required");
				sshMysqlUsernameField.requestFocus();
				return false;
			}
		} else {
			// Validate direct connection
			if (!CommonValidator.validString(hostField.getText())) {
				AlertUtils.showError("Validation Error", "MySQL Host is required");
				hostField.requestFocus();
				return false;
			}

			// Validate MySQL credentials for direct connection
			if (!CommonValidator.validString(usernameField.getText())) {
				AlertUtils.showError("Validation Error", "MySQL Username is required");
				usernameField.requestFocus();
				return false;
			}
		}

		return true;
	}

	@FXML
	private void handleBrowseKeyFile(ActionEvent event) {
		FileChooser fileChooser = new FileChooser();
		fileChooser.setTitle("Select SSH Private Key File");
		fileChooser.getExtensionFilters().addAll(
				new FileChooser.ExtensionFilter("Private Key Files", "*.pem", "*.key", "*.ppk"),
				new FileChooser.ExtensionFilter("All Files", "*.*"));

		File selectedFile = fileChooser.showOpenDialog(mainWrapper.getScene().getWindow());
		if (selectedFile != null) {
			sshKeyFileField.setText(selectedFile.getAbsolutePath());
		}
	}

	@FXML
	private void handleTestConnection(ActionEvent event) {
		if (!validateForm()) {
			return;
		}

		ConnectionConfig testConfig = getFormData();

		// Show loading
		testProgress.setVisible(true);
		testButton.setDisable(true);
		statusLabel.setText("Testing connection...");

		// Run test in background
		new Thread(() -> {
			try {
				System.out.println("config:: "+ new Gson().toJson(testConfig));
				boolean success = mySQLService.testConnection(testConfig);
				Platform.runLater(() -> {
					testProgress.setVisible(false);
					testButton.setDisable(false);
					if (success) {
						String message;
						if (testConfig.isUseSSHTunnel()) {
							message = String.format(
									"SSH tunnel connection test successful!\n"
											+ "Connected to %s:%d via SSH tunnel on local port %d",
									testConfig.getSshConfig().getRemoteHost(),
									testConfig.getSshConfig().getRemotePort(),
									testConfig.getSshConfig().getLocalPort());
						} else {
							message = String.format("Direct connection test successful!\n" + "Connected to %s:%d",
									testConfig.getHost(), testConfig.getPort());
						}
						statusLabel.setText("✓ Connection test successful!");
						AlertUtils.showSuccess("Connection Test", message);
					} else {
						statusLabel.setText("Connection failed");
						String errorMsg = testConfig.isUseSSHTunnel()
								? "Failed to connect via SSH tunnel. Please check:\n" + "1. SSH server credentials\n"
										+ "2. SSH server accessibility\n" + "3. Remote MySQL server status\n"
										+ "4. Firewall settings"
								: "Unable to connect to MySQL server.\n"
										+ "Please check your settings and ensure the server is running.";
						AlertUtils.showError("Connection Test Failed", errorMsg);
					}
				});
			} catch (Exception e) {
				Platform.runLater(() -> {
					testProgress.setVisible(false);
					testButton.setDisable(false);
					statusLabel.setText("✗ Connection error");
					String errorDetails = e.getMessage();
					if (e.getCause() != null) {
						errorDetails += "\nCause: " + e.getCause().getMessage();
					}
					AlertUtils.showError("Connection Test Error", "Error during connection test:\n" + errorDetails);
				});
				e.printStackTrace();
			}
		}).start();
	}

	@FXML
	private void handleSave(ActionEvent event) {
		if (!validateForm()) {
			return;
		}

		ConnectionConfig config = getFormData();

		// If editing existing connection, preserve ID
		if (currentConnection != null && CommonValidator.validString(currentConnection.getId())) {
			config.setId(currentConnection.getId());
		} else {
			config.setId(CommonUtils.generateUniqueId());
		}

		// Save the connection
		ConnectionConfig savedConfig = localDataService.manageConnection(config);

		// Set as last used
		localDataService.setLastUsedConnection(savedConfig);

		// Show success message
		String connectionType = savedConfig.isUseSSHTunnel() ? "SSH Tunnel" : "Direct";
		AlertUtils.showSuccess("Connection Saved", String.format("%s connection '%s' has been saved successfully.",
				connectionType, savedConfig.getName()));

		// Trigger callback if set
		if (onSaveCallback.get() != null) {
			onSaveCallback.get().run();
		}
	}

	@FXML
	private void handleCancel(ActionEvent event) {
		// Trigger cancel callback if set
		if (onCancelCallback.get() != null) {
			onCancelCallback.get().run();
		}
	}

	// Getters and setters
	public javafx.scene.control.ScrollPane getRoot() {
		return root;
	}

	public void setCurrentConnection(ConnectionConfig connection) {
		this.currentConnection = connection;
		if (connection != null) {
			populateForm(connection);
		}
	}

	public Runnable getOnSaveCallback() {
		return onSaveCallback.get();
	}

	public void setOnSaveCallback(Runnable onSaveCallback) {
		this.onSaveCallback.set(onSaveCallback);
	}

	public ObjectProperty<Runnable> onSaveCallbackProperty() {
		return onSaveCallback;
	}

	public Runnable getOnCancelCallback() {
		return onCancelCallback.get();
	}

	public void setOnCancelCallback(Runnable onCancelCallback) {
		this.onCancelCallback.set(onCancelCallback);
	}

	public ObjectProperty<Runnable> onCancelCallbackProperty() {
		return onCancelCallback;
	}
}