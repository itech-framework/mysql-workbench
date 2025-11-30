package org.flexitech.framework.products.fx_mysql_workbench.controllers;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.router.Router;
import io.github.itech_framework.java_fx.ui.layout.LayoutController;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;

@FxController
public class MainLayoutController extends LayoutController{
	
	@FXML
    private StackPane contentContainer;
    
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
    }
    
    @FXML
    private void navigateToHome() {
        if (router != null) {
            router.to("welcome");
        }
    }
    
    @FXML
    private void navigateToDashboard() {
        if (router != null) {
            router.to("dashboard");
        }
    }
    
    @FXML
    private void navigateToProfile() {
        if (router != null) {
            router.to("profile");
        }
    }

	@Override
	public Parent getContentContainer() {
		return contentContainer;
	}
}
