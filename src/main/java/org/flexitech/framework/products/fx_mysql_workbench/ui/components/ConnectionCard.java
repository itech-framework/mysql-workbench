package org.flexitech.framework.products.fx_mysql_workbench.ui.components;

import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;

import io.github.itech_framework.java_fx.annotations.components.FxComponent;
import io.github.itech_framework.java_fx.annotations.components.Root;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

@FxComponent("/views/components/connection-card.fxml")
public class ConnectionCard extends ListCell<ConnectionConfig> {
    
    @FXML
    @Root
    private HBox root;
    
    @FXML
    private Label iconLabel;
    
    @FXML
    private VBox infoBox;
    
    @FXML
    private Label nameLabel;
    
    @FXML
    private Label detailsLabel;
    
    @FXML
    private Button connectButton;
    
    private Runnable onConnectCallback;
    
    public ConnectionCard() {}
    
    public void setOnConnectCallback(Runnable callback) {
        this.onConnectCallback = callback;
    }
    
    @Override
    protected void updateItem(ConnectionConfig connection, boolean empty) {
        super.updateItem(connection, empty);
        
        if (empty || connection == null) {
            setGraphic(null);
            clearContent();
        } else {
            bindData(connection);
            setGraphic(root);
        }
        setText(null);
    }
    
    private void bindData(ConnectionConfig connection) {
        // Set connection icon
        iconLabel.setText("🔗");
        
        // Set connection name
        nameLabel.setText(connection.getName());
        
        // Set connection details
        String details = String.format("%s:%d • %s • %s", 
                connection.getHost(), 
                connection.getPort(),
                connection.getDatabase(),
                connection.getUsername());
        detailsLabel.setText(details);
        
        // Configure connect button
        connectButton.setOnAction(e -> {
            if (onConnectCallback != null) {
                onConnectCallback.run();
            }
        });
        
        // Set tooltip
        Tooltip tooltip = new Tooltip();
        tooltip.setText(String.format("Name: %s\nHost: %s\nPort: %d\nDatabase: %s\nUsername: %s",
                connection.getName(),
                connection.getHost(),
                connection.getPort(),
                connection.getDatabase(),
                connection.getUsername()));
        Tooltip.install(root, tooltip);
        
        // Apply styles
        applyCardStyles();
        
        // Add hover effects
        setupHoverEffects();
    }
    
    private void clearContent() {
        nameLabel.setText("");
        detailsLabel.setText("");
        connectButton.setOnAction(null);
        root.setStyle("");
    }
    
    private void applyCardStyles() {
        root.setStyle("-fx-background-color: white; -fx-background-radius: 8; " +
                     "-fx-border-color: #e0e0e0; -fx-border-radius: 8; " +
                     "-fx-border-width: 1; -fx-padding: 15;");
        
        nameLabel.setFont(Font.font("System", FontWeight.BOLD, 16));
        nameLabel.setTextFill(Color.web("#2c3e50"));
        
        detailsLabel.setFont(Font.font("System", 12));
        detailsLabel.setTextFill(Color.web("#7f8c8d"));
        
        connectButton.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; " +
                              "-fx-font-weight: bold; -fx-padding: 6 12;");
    }
    
    private void setupHoverEffects() {
        root.setOnMouseEntered(e -> {
            root.setStyle("-fx-background-color: #f8f9fa; -fx-background-radius: 8; " +
                         "-fx-border-color: #3498db; -fx-border-radius: 8; " +
                         "-fx-border-width: 1; -fx-padding: 15;");
        });
        
        root.setOnMouseExited(e -> {
            root.setStyle("-fx-background-color: white; -fx-background-radius: 8; " +
                         "-fx-border-color: #e0e0e0; -fx-border-radius: 8; " +
                         "-fx-border-width: 1; -fx-padding: 15;");
        });
    }
}