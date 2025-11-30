package org.flexitech.framework.products.fx_mysql_workbench.controllers.dashboard;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.core.annotations.methods.OnInit;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.router.Router;
import io.github.itech_framework.java_fx.router.core.Routable;
import javafx.fxml.FXML;

@FxController
public class DashboardController implements Routable{
	
	@Use
	private Router router;

	@OnInit
	public void onInit() {
		System.out.println("Dashboard page.");
	}
	
	@FXML
	public void onBack() {
		router.back();
	}
}
