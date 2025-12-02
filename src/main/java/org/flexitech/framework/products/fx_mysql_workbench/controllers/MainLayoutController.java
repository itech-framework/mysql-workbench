package org.flexitech.framework.products.fx_mysql_workbench.controllers;

import org.flexitech.framework.products.fx_mysql_workbench.common.CommonConstant;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.events.EventBus;
import io.github.itech_framework.java_fx.router.Router;
import io.github.itech_framework.java_fx.ui.layout.LayoutController;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

@FxController
public class MainLayoutController extends LayoutController {
    
    @FXML
    private StackPane contentContainer;
    
    @FXML
    private Label globalStatusLabel;
    
    @FXML
    private Label connectionInfoLabel;
    
    @FXML
    private Label queryStatusLabel;
    
    @Use
    private Router router;
    
    @Override
    public void setContent(Parent content) {
        contentContainer.getChildren().clear();
        contentContainer.getChildren().add(content);
    }
    
    @Override
    public void onLayoutLoaded() {
        System.out.println("Main layout loaded successfully");
        updateStatus("Application started");
        updateConnectionInfo("Not connected");
        updateQueryStatus("Ready");
    }
    
    @Override
    public Parent getContentContainer() {
        return contentContainer;
    }
    
    // File Menu Actions
    @FXML
    private void newConnection() {
        updateStatus("Creating new connection...");
        // This would open a connection dialog
        System.out.println("New Connection clicked");
    }
    
    @FXML
    private void openLocalMySQL() {
        updateStatus("Connecting to Local MySQL...");
        System.out.println("Open Local MySQL clicked");
    }
    
    @FXML
    private void openProductionDB() {
        updateStatus("Connecting to Production DB...");
        System.out.println("Open Production DB clicked");
    }
    
    @FXML
    private void clearRecent() {
        updateStatus("Cleared recent connections");
        System.out.println("Clear Recent clicked");
    }
    
    @FXML
    private void openSettings() {
        updateStatus("Opening Settings...");
        System.out.println("Settings clicked");
    }
    
    @FXML
    private void exitApplication() {
        System.out.println("Exit application");
        System.exit(0);
    }
    
    // Edit Menu Actions
    @FXML
    private void undo() {
        updateStatus("Undo");
        System.out.println("Undo clicked");
    }
    
    @FXML
    private void redo() {
        updateStatus("Redo");
        System.out.println("Redo clicked");
    }
    
    @FXML
    private void cut() {
        updateStatus("Cut");
        System.out.println("Cut clicked");
    }
    
    @FXML
    private void copy() {
        updateStatus("Copy");
        System.out.println("Copy clicked");
    }
    
    @FXML
    private void paste() {
        updateStatus("Paste");
        System.out.println("Paste clicked");
    }
    
    // View Menu Actions
    @FXML
    private void toggleSidebar() {
        updateStatus("Toggled sidebar");
        System.out.println("Toggle Sidebar clicked");
    }
    
    @FXML
    private void toggleStatusBar() {
        updateStatus("Toggled status bar");
        System.out.println("Toggle Status Bar clicked");
    }
    
    @FXML
    private void toggleDarkMode() {
        updateStatus("Toggled dark mode");
        System.out.println("Toggle Dark Mode clicked");
    }
    
    @FXML
    private void toggleFullScreen() {
        updateStatus("Toggled full screen");
        System.out.println("Toggle Full Screen clicked");
        
        // Toggle full screen
        javafx.stage.Stage stage = (javafx.stage.Stage) contentContainer.getScene().getWindow();
        stage.setFullScreen(!stage.isFullScreen());
    }
    
    // Tools Menu Actions
    @FXML
    private void openQueryBuilder() {
        updateStatus("Opening Query Builder...");
        System.out.println("Query Builder clicked");
    }
    
    @FXML
    private void openSchemaDesigner() {
        updateStatus("Opening Schema Designer...");
        System.out.println("Schema Designer clicked");
    }
    
    @FXML
    private void openDataTools() {
        updateStatus("Opening Data Import/Export...");
        System.out.println("Data Tools clicked");
    }
    
    @FXML
    private void openPerformanceMonitor() {
        updateStatus("Opening Performance Monitor...");
        System.out.println("Performance Monitor clicked");
    }
    
    // Help Menu Actions
    @FXML
    private void openDocumentation() {
        updateStatus("Opening Documentation...");
        System.out.println("Documentation clicked");
    }
    
    @FXML
    private void openShortcuts() {
        updateStatus("Opening Keyboard Shortcuts...");
        System.out.println("Keyboard Shortcuts clicked");
    }
    
    @FXML
    private void checkUpdates() {
        updateStatus("Checking for updates...");
        System.out.println("Check Updates clicked");
    }
    
    @FXML
    private void showAbout() {
        updateStatus("Showing About dialog...");
        System.out.println("About clicked");
    }
    
    // Toolbar Actions
    @FXML
    private void refreshAll() {
        updateStatus("Refreshing all connections...");
        System.out.println("Refresh All clicked");
    }
    
    @FXML
    private void executeQuery() {
        updateStatus("Executing query...");
        System.out.println("Execute Query clicked");
        EventBus.publish(CommonConstant.EVT_EXEC_QUERY, null);
    }
    
    @FXML
    private void newQueryTab() {
        updateStatus("Creating new query tab...");
        System.out.println("New Query Tab clicked");
    }
    
    @FXML
    private void formatQuery() {
        updateStatus("Formatting query...");
        System.out.println("Format Query clicked");
    }
    
    // Status Update Methods
    private void updateStatus(String message) {
        if (globalStatusLabel != null) {
            globalStatusLabel.setText(message);
        }
    }
    
    private void updateConnectionInfo(String info) {
        if (connectionInfoLabel != null) {
            connectionInfoLabel.setText(info);
        }
    }
    
    private void updateQueryStatus(String status) {
        if (queryStatusLabel != null) {
            queryStatusLabel.setText(status);
        }
    }
    
    // Public methods to update status from other controllers
    public void setConnectionInfo(String info) {
        updateConnectionInfo(info);
    }
    
    public void setGlobalStatus(String status) {
        updateStatus(status);
    }
    
    public void setQueryStatus(String status) {
        updateQueryStatus(status);
    }
}