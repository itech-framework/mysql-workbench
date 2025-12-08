package org.flexitech.framework.products.fx_mysql_workbench;

import java.util.Objects;

import org.flexitech.framework.products.fx_mysql_workbench.controllers.WelcomeController;
import org.flexitech.framework.products.fx_mysql_workbench.controllers.auth.LoginController;
import org.flexitech.framework.products.fx_mysql_workbench.controllers.dashboard.DashboardController;
import org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.EditorContainerController;
import org.flexitech.framework.products.fx_mysql_workbench.controllers.editor.EditorController;

import io.github.itech_framework.core.annotations.ComponentScan;
import io.github.itech_framework.core.annotations.jfx.EnableJavaFx;
import io.github.itech_framework.core.annotations.properties.Property;
import io.github.itech_framework.core.utils.DataStorageUtil;
import io.github.itech_framework.java_fx.ITechJavaFxApplication;
import io.github.itech_framework.java_fx.router.config.RouterConfig;
import io.github.itech_framework.java_fx.router.core.MiddlewareResult;
import io.github.itech_framework.java_fx.ui.layout.LayoutConfig;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import javafx.util.Duration;

@ComponentScan(basePackage = "org.flexitech.framework.products.fx_mysql_workbench")
@EnableJavaFx
public class Main extends ITechJavaFxApplication {
	
	public static Stage ownerStage;

	@Property(key = "chat.app.name")
	private String appName;

	public static void main(String[] args) throws Exception {
		ITechJavaFxApplication.run(Main.class, args);
	}

	@Override
	protected void onInit() throws Exception {
		RouterConfig.setDarkModeKey("isDarkMode");
		router.getConfig().addTransition("fade", root -> {
			FadeTransition ft = new FadeTransition(Duration.millis(300), root);
			ft.setFromValue(0);
			ft.setToValue(1);
			ft.play();
		});

		router.getConfig()
				.addStyleSheets(Objects.requireNonNull(getClass().getResource("/static/css/app.css")).toExternalForm());

		router.getConfig().addLayoutConfig("main-layout", new LayoutConfig("/views/layouts/main-layout.fxml"));
		
		router.registerRoute("welcome", "/views/welcome.fxml", WelcomeController.class, "fade");
		router.registerRoute("login", "/views/auth/login.fxml", LoginController.class, "fade");
		router.registerRoute("dashboard", "/views/dashboard/dashboard.fxml", DashboardController.class, "fade", "main-layout");
		router.registerRoute("editor", "/views/editor/editor-container.fxml", EditorContainerController.class, "fade", "main-layout");
		router.getConfig().addRouteMiddleware((currentRoute, nextRoute, arguments) -> {
			Boolean isUserLoggedin = DataStorageUtil.load("isUserLoggedin", Boolean.class);

			if (nextRoute.name().equals("dashboard")) {
				if (!isUserLoggedin) {
					return MiddlewareResult.abortWithCallback(() -> {
						Platform.runLater(() -> {
							Alert alert = new Alert(AlertType.ERROR);
							alert.setTitle("User is not logged!");
							alert.setContentText("Please login and try again.");
							alert.show();
						});
					});
				}
			}

			return MiddlewareResult.proceed();
		});
	}

	@Override
	public void start(Stage stage) throws Exception {
		router.initialize(Main.class, stage);
		router.to("welcome");

		stage.setTitle(appName);
		stage.setWidth(600);
		stage.setHeight(500);
		Platform.runLater(() -> {
			stage.getScene().getRoot().setFocusTraversable(true);
			stage.getScene().getRoot().requestFocus();
		});
		stage.setMaximized(true);
		stage.getIcons()
				.add(new Image(Objects.requireNonNull(getClass().getResourceAsStream("/static/images/app-icon.png"))));
		stage.show();
		ownerStage = stage;
	}

}
