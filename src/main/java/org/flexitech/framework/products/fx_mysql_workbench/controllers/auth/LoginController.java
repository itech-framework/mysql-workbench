package org.flexitech.framework.products.fx_mysql_workbench.controllers.auth;

import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.core.annotations.methods.OnInit;
import io.github.itech_framework.core.utils.DataStorageUtil;
import io.github.itech_framework.java_fx.annotations.FxController;
import io.github.itech_framework.java_fx.router.Router;
import io.github.itech_framework.java_fx.router.core.Routable;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;

@FxController
public class LoginController implements Routable{
	
	@Use
	private Router router;
	
	@OnInit
	private void onInit() {
		System.out.println("Login page:: args: ");
		
	}
	
	@FXML
	public void onBack(ActionEvent e) {
		router.back();
	}
	
	@FXML
	public void onLogin(ActionEvent e) {
		DataStorageUtil.save("isUserLoggedin", true);
		router.to("dashboard");
	}
	
	@FXML
	public void onLogout(ActionEvent e) {
		DataStorageUtil.save("isUserLoggedin", false);
	}
	
	@Override
	public void onNavigate(Object arguments) {
		System.out.println("On page navigated: " + arguments);
		
	}
}
