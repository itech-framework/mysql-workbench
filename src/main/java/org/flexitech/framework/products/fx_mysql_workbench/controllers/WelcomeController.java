package org.flexitech.framework.products.fx_mysql_workbench.controllers;

import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.List;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.core.annotations.methods.OnInit;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.router.Router;
import io.github.itech_framework.java_fx.router.core.Routable;
import io.github.itech_framework.java_fx.utils.concurrent.BackgroundTaskService;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

@FxController
public class WelcomeController implements Routable {
    
    @Use
    private Router router;
    
    @FXML
    private HBox quickConnectionsList;
    
    @FXML
    private VBox quickConnectionsSection;
    
    // Sample quick connections data
    private List<QuickConnection> quickConnections = new ArrayList<>();
    
    public static class QuickConnection {
        private String name;
        private String host;
        private int port;
        private String database;
        
        public QuickConnection(String name, String host, int port, String database) {
            this.name = name;
            this.host = host;
            this.port = port;
            this.database = database;
        }
        
        // Getters
        public String getName() { return name; }
        public String getHost() { return host; }
        public int getPort() { return port; }
        public String getDatabase() { return database; }
    }
    
    @OnInit
    public void onInit() {
        System.out.println("Welcome Controller Initialized");
        
        // Load sample quick connections
        loadSampleQuickConnections();
        
        // Populate quick connections UI
        populateQuickConnections();
        
        // Schedule any background tasks if needed
        BackgroundTaskService.getInstance().scheduleTask(() -> {
            // Background initialization if needed
        }, 10, TimeUnit.SECONDS);
    }
    
    private void loadSampleQuickConnections() {
        // Add some sample connections
        quickConnections.add(new QuickConnection("Local Dev", "localhost", 3306, "development"));
        quickConnections.add(new QuickConnection("Test Server", "test-db.company.com", 3306, "testing"));
        quickConnections.add(new QuickConnection("Production", "prod-db.company.com", 3306, "production"));
        quickConnections.add(new QuickConnection("Backup DB", "backup-db.company.com", 3306, "backup"));
        quickConnections.add(new QuickConnection("Analytics", "analytics-db.company.com", 3306, "analytics"));
    }
    
    private void populateQuickConnections() {
        quickConnectionsList.getChildren().clear();
        
        if (quickConnections.isEmpty()) {
            Label noConnectionsLabel = new Label("No quick connections available");
            noConnectionsLabel.getStyleClass().add("no-connections-label");
            quickConnectionsList.getChildren().add(noConnectionsLabel);
            return;
        }
        
        for (QuickConnection connection : quickConnections) {
            Button connectionBtn = createQuickConnectionButton(connection);
            quickConnectionsList.getChildren().add(connectionBtn);
        }
    }
    
    private Button createQuickConnectionButton(QuickConnection connection) {
        Button button = new Button();
        button.getStyleClass().add("quick-connection-btn");
        button.setOnAction(e -> quickConnectionClick(connection));
        
        VBox content = new VBox(5);
        content.getStyleClass().add("quick-connection-content");
        
        Label nameLabel = new Label(connection.getName());
        nameLabel.getStyleClass().add("quick-connection-name");
        
        Label detailsLabel = new Label(connection.getHost() + ":" + connection.getPort());
        detailsLabel.getStyleClass().add("quick-connection-details");
        
        content.getChildren().addAll(nameLabel, detailsLabel);
        button.setGraphic(content);
        
        return button;
    }
    
    @FXML
    public void publicRouteClick(ActionEvent e) {
        System.out.println("Public Database connection selected");
        router.to("login");
    }
    
    @FXML
    public void middlewareRouteClick(ActionEvent e) {
        System.out.println("Custom Database connection selected");
        showConnectionDialog();
    }
    
    @FXML
    public void manageConnectionsClick(ActionEvent e) {
        System.out.println("Manage connections clicked");
        
    }
    
    private void quickConnectionClick(QuickConnection connection) {
        System.out.println("Quick connection clicked: " + connection.getName());
        System.out.println("Host: " + connection.getHost() + ":" + connection.getPort());
        System.out.println("Database: " + connection.getDatabase());
        
        router.to("dashboard");
    }
    
    private void showConnectionDialog() {
        System.out.println("Showing connection configuration dialog");
        // Implementation for connection dialog would go here
        router.to("dashboard");
    }
}