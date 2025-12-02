package org.flexitech.framework.products.fx_mysql_workbench.ui;

import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.services.data_storage.LocalDataService;
import org.flexitech.framework.products.fx_mysql_workbench.services.mysql.MySQLService;
import org.flexitech.framework.products.fx_mysql_workbench.utils.AlertUtils;
import org.flexitech.framework.products.fx_mysql_workbench.utils.CommonUtils;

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
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;

@FxComponent("/views/components/connection-editor.fxml")
public class ConnectionEditor {
    
    @FXML
    @Root
    private VBox root;
    
    @FXML private TextField nameField;
    @FXML private TextField hostField;
    @FXML private TextField portField;
    @FXML private TextField databaseField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private CheckBox useSslCheckBox;
    @FXML private CheckBox autoReconnectCheckBox;
    @FXML private TextField timeoutField;
    @FXML private Button testButton;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;
    @FXML private ProgressIndicator testProgress;
    @FXML private Label statusLabel;
    
    @Use
    private LocalDataService localDataService;
    
    @Use
    private MySQLService mySQLService;
    
    private ConnectionConfig currentConnection;
    private final ObjectProperty<Runnable> onSaveCallback = new SimpleObjectProperty<>();
    private final ObjectProperty<Runnable> onCancelCallback = new SimpleObjectProperty<>();
    
    @DefaultConstructor
    public ConnectionEditor() {}
    
    public ConnectionEditor(ConnectionConfig connection) {
        this.currentConnection = connection;
    }
    
    @OnInit
    private void onInit() {
        initializeForm();
        setupValidation();
        setupTooltips();
        
        if (currentConnection != null) {
            populateForm(currentConnection);
        }
    }
    
    private void initializeForm() {
        // Set default values
        portField.setText("3306");
        timeoutField.setText("30");
        
        // Configure button actions
        testButton.setOnAction(this::handleTestConnection);
        saveButton.setOnAction(this::handleSave);
        cancelButton.setOnAction(this::handleCancel);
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
    }
    
    private void setupTooltips() {
        Tooltip.install(nameField, new Tooltip("A friendly name for this connection"));
        Tooltip.install(hostField, new Tooltip("MySQL server hostname or IP address"));
        Tooltip.install(portField, new Tooltip("MySQL server port (default: 3306)"));
        Tooltip.install(databaseField, new Tooltip("Default database to connect to"));
        Tooltip.install(usernameField, new Tooltip("MySQL username"));
        Tooltip.install(passwordField, new Tooltip("MySQL password"));
        Tooltip.install(timeoutField, new Tooltip("Connection timeout in seconds"));
        Tooltip.install(useSslCheckBox, new Tooltip("Use SSL for secure connection"));
        Tooltip.install(autoReconnectCheckBox, new Tooltip("Automatically reconnect if connection is lost"));
    }
    
    private void populateForm(ConnectionConfig connection) {
        nameField.setText(connection.getName());
        hostField.setText(connection.getHost());
        portField.setText(String.valueOf(connection.getPort()));
        databaseField.setText(connection.getDatabase());
        usernameField.setText(connection.getUsername());
        passwordField.setText(connection.getPassword());
        useSslCheckBox.setSelected(connection.isUseSSL());
        autoReconnectCheckBox.setSelected(connection.isAutoReconnect());
        timeoutField.setText(String.valueOf(connection.getTimeout()));
    }
    
	/*
	 * private void clearForm() { nameField.clear(); hostField.clear();
	 * portField.setText("3306"); databaseField.clear(); usernameField.clear();
	 * passwordField.clear(); useSslCheckBox.setSelected(false);
	 * autoReconnectCheckBox.setSelected(true); timeoutField.setText("30"); }
	 */
    
    private ConnectionConfig getFormData() {
        ConnectionConfig config = new ConnectionConfig();
        config.setName(nameField.getText());
        config.setHost(hostField.getText());
        
        try {
            config.setPort(Integer.parseInt(portField.getText()));
        } catch (NumberFormatException e) {
            config.setPort(3306);
        }
        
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
        
        return config;
    }
    
    private boolean validateForm() {
        if (!CommonValidator.validString(nameField.getText())) {
            AlertUtils.showError("Validation Error", "Connection name is required");
            nameField.requestFocus();
            return false;
        }
        
        if (!CommonValidator.validString(hostField.getText())) {
            AlertUtils.showError("Validation Error", "Host is required");
            hostField.requestFocus();
            return false;
        }
        
        if (!CommonValidator.validString(usernameField.getText())) {
            AlertUtils.showError("Validation Error", "Username is required");
            usernameField.requestFocus();
            return false;
        }
        
        return true;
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
				boolean success = mySQLService.testConnection(testConfig);
				Platform.runLater(() -> {
	                testProgress.setVisible(false);
	                testButton.setDisable(false);
	                if (success) {
	                    statusLabel.setText("Connection test successful!");
	                    AlertUtils.showSuccess("Connection Test", 
	                        "Successfully connected to " + testConfig.getHost() + ":" + testConfig.getPort());
	                } else {
	                    statusLabel.setText("✗ Connection failed");
	                    AlertUtils.showError("Connection Test Failed", 
	                        "Unable to connect to " + testConfig.getHost() + ":" + testConfig.getPort() + 
	                        "\nPlease check your settings and ensure the server is running.");
	                }
	            });
			} catch (Exception e) {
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
        AlertUtils.showSuccess("Connection Saved", 
            "Connection '" + savedConfig.getName() + "' has been saved successfully.");
        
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
    public VBox getRoot() {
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