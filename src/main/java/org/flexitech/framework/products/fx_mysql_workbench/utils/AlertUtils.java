package org.flexitech.framework.products.fx_mysql_workbench.utils;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/**
 * Utility class for displaying alerts and dialogs in a consistent manner.
 */
public class AlertUtils {

	/**
	 * Show a success alert.
	 */
	public static void showSuccess(String title, String message) {
		showAlert("success", "✓ Success", title, message, Alert.AlertType.INFORMATION);
	}

	/**
	 * Show an info alert.
	 */
	public static void showInfo(String title, String message) {
		showAlert("info", "Info", title, message, Alert.AlertType.INFORMATION);
	}

	/**
	 * Show a warning alert.
	 */
	public static void showWarning(String title, String message) {
		showAlert("warning", "Warning", title, message, Alert.AlertType.WARNING);
	}

	/**
	 * Show an error alert.
	 */
	public static void showError(String title, String message) {
		showAlert("error", "Error", title, message, Alert.AlertType.ERROR);
	}

	/**
	 * Show a confirmation dialog.
	 * 
	 * @return true if user clicked OK/Yes, false otherwise
	 */
	public static boolean showConfirmation(String title, String message, String additionalText) {
		return showConfirmationDialog(title, message, additionalText);
	}

	/**
	 * Show a confirmation dialog with custom button text.
	 * 
	 * @return true if user clicked confirmButton, false otherwise
	 */
	public static boolean showConfirmation(String title, String message, String confirmButtonText,
			String cancelButtonText) {
		return showCustomConfirmationDialog(title, message, confirmButtonText, cancelButtonText);
	}

	/**
	 * Show an input dialog.
	 * 
	 * @return the input string, or null if cancelled
	 */
	public static String showInputDialog(String title, String message, String defaultValue) {
		return showInputDialogInternal(title, message, defaultValue);
	}

	/**
	 * Show a custom alert with specified type.
	 */
	private static void showAlert(String type, String header, String title, String message, Alert.AlertType alertType) {
		Platform.runLater(() -> {
			Alert alert = new Alert(alertType);
			alert.setTitle(title);
			alert.setHeaderText(header);
			alert.setContentText(message);
			alert.initStyle(StageStyle.UNDECORATED);

			// Customize the alert
			Stage stage = (Stage) alert.getDialogPane().getScene().getWindow();
			stage.getScene().getStylesheets().add(getInlineStylesheet());

			// Add custom styles based on type
			alert.getDialogPane().getStyleClass().add("alert");
			alert.getDialogPane().getStyleClass().add(type + "-alert");

			// Set icon based on type
			switch (type) {
			case "success" -> alert.setGraphic(createIconLabel("", "#2ecc71"));
			case "info" -> alert.setGraphic(createIconLabel("", "#3498db"));
			case "warning" -> alert.setGraphic(createIconLabel("", "#f39c12"));
			case "error" -> alert.setGraphic(createIconLabel("", "#e74c3c"));
			}

			alert.showAndWait();
		});
	}

	/**
	 * Show a custom confirmation dialog with nicer UI.
	 */
	private static boolean showConfirmationDialog(String title, String message, String additionalText) {
		AtomicReference<Boolean> result = new AtomicReference<>(false);
		// Create custom dialog
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle(title);
		dialog.initModality(Modality.APPLICATION_MODAL);
		dialog.initStyle(StageStyle.UNDECORATED);

		// Create custom dialog pane
		DialogPane dialogPane = new DialogPane();
		dialogPane.getStyleClass().addAll("alert", "confirm-alert");

		// Header
		VBox headerBox = new VBox(5);
		headerBox.getStyleClass().add("alert-header");
		headerBox.setPadding(new Insets(15));

		Label headerLabel = new Label("Confirm");
		headerLabel.getStyleClass().add("alert-title");
		headerLabel.setFont(Font.font("System", FontWeight.BOLD, 16));

		headerBox.getChildren().add(headerLabel);

		// Body
		VBox bodyBox = new VBox(10);
		bodyBox.getStyleClass().add("alert-body");
		bodyBox.setPadding(new Insets(20));

		Label messageLabel = new Label(message);
		messageLabel.getStyleClass().add("alert-content");
		messageLabel.setWrapText(true);

		if (additionalText != null && !additionalText.isEmpty()) {
			Label additionalLabel = new Label(additionalText);
			additionalLabel.getStyleClass().add("alert-content");
			additionalLabel.setWrapText(true);
			additionalLabel.setTextFill(Color.GRAY);
			bodyBox.getChildren().addAll(messageLabel, additionalLabel);
		} else {
			bodyBox.getChildren().add(messageLabel);
		}

		// Footer
		HBox footerBox = new HBox(10);
		footerBox.getStyleClass().add("alert-footer");
		footerBox.setPadding(new Insets(15));
		footerBox.setAlignment(Pos.CENTER_RIGHT);

		Button cancelButton = new Button("Cancel");
		cancelButton.getStyleClass().add("secondary-button");
		cancelButton.setOnAction(e -> dialog.setResult(ButtonType.CANCEL));

		Button confirmButton = new Button("Confirm");
		confirmButton.getStyleClass().add("primary-button");
		confirmButton.setOnAction(e -> dialog.setResult(ButtonType.OK));

		footerBox.getChildren().addAll(cancelButton, confirmButton);

		// Assemble dialog
		VBox contentBox = new VBox();
		contentBox.getChildren().addAll(headerBox, bodyBox, footerBox);
		dialogPane.setContent(contentBox);

		// Set dialog pane
		dialog.setDialogPane(dialogPane);

		// Apply styles
		dialogPane.getScene().getStylesheets().add(getInlineStylesheet());

		// Show and wait for result
		Optional<ButtonType> buttonType = dialog.showAndWait();
		result.set(buttonType.isPresent() && buttonType.get() == ButtonType.OK);

		return result.get();
	}

	/**
	 * Show custom confirmation dialog with custom button texts.
	 */
	private static boolean showCustomConfirmationDialog(String title, String message, String confirmText,
			String cancelText) {
		CompletableFuture<Boolean> resultFuture = new CompletableFuture<>();

		Platform.runLater(() -> {
			// Create custom dialog
			Dialog<Boolean> dialog = new Dialog<>();
			dialog.setTitle(title);
			dialog.initModality(Modality.APPLICATION_MODAL);

			// Create dialog pane
			DialogPane dialogPane = new DialogPane();
			dialogPane.getStyleClass().addAll("alert", "confirm-alert");

			// Header
			VBox headerBox = new VBox(5);
			headerBox.getStyleClass().add("alert-header");
			headerBox.setPadding(new Insets(15));

			Label headerLabel = new Label("❓ " + title);
			headerLabel.getStyleClass().add("alert-title");
			headerLabel.setFont(Font.font("System", FontWeight.BOLD, 16));

			headerBox.getChildren().add(headerLabel);

			// Body
			VBox bodyBox = new VBox(10);
			bodyBox.getStyleClass().add("alert-body");
			bodyBox.setPadding(new Insets(20));

			Label messageLabel = new Label(message);
			messageLabel.getStyleClass().add("alert-content");
			messageLabel.setWrapText(true);

			bodyBox.getChildren().add(messageLabel);

			// Footer
			HBox footerBox = new HBox(10);
			footerBox.getStyleClass().add("alert-footer");
			footerBox.setPadding(new Insets(15));
			footerBox.setAlignment(Pos.CENTER_RIGHT);

			Button cancelButton = new Button(cancelText);
			cancelButton.getStyleClass().add("secondary-button");
			cancelButton.setOnAction(e -> {
				dialog.setResult(false);
				dialog.close();
			});

			Button confirmButton = new Button(confirmText);
			confirmButton.getStyleClass().add("primary-button");
			confirmButton.setOnAction(e -> {
				dialog.setResult(true);
				dialog.close();
			});

			footerBox.getChildren().addAll(cancelButton, confirmButton);

			// Assemble dialog
			VBox contentBox = new VBox();
			contentBox.getChildren().addAll(headerBox, bodyBox, footerBox);
			dialogPane.setContent(contentBox);

			// Set dialog pane
			dialog.setDialogPane(dialogPane);

			// Apply styles
			dialogPane.getScene().getStylesheets().add(getInlineStylesheet());

			// Convert result
			dialog.setResultConverter(buttonType -> {
				if (buttonType == ButtonType.OK) {
					return true;
				}
				return false;
			});

			// Add custom button types
			dialogPane.getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

			// Show and wait
			dialog.showAndWait().ifPresent(resultFuture::complete);
		});

		// Return default false if dialog was cancelled
		return resultFuture.getNow(false);
	}

	/**
	 * Show input dialog with custom styling.
	 */
	private static String showInputDialogInternal(String title, String message, String defaultValue) {
		CompletableFuture<String> resultFuture = new CompletableFuture<>();

		Platform.runLater(() -> {
			// Create custom dialog
			Dialog<String> dialog = new Dialog<>();
			dialog.setTitle(title);
			dialog.initModality(Modality.APPLICATION_MODAL);

			// Create dialog pane
			DialogPane dialogPane = new DialogPane();
			dialogPane.getStyleClass().addAll("alert", "info-alert");

			// Header
			VBox headerBox = new VBox(5);
			headerBox.getStyleClass().add("alert-header");
			headerBox.setPadding(new Insets(15));

			Label headerLabel = new Label("✎ " + title);
			headerLabel.getStyleClass().add("alert-title");
			headerLabel.setFont(Font.font("System", FontWeight.BOLD, 16));

			headerBox.getChildren().add(headerLabel);

			// Body with input
			VBox bodyBox = new VBox(15);
			bodyBox.getStyleClass().add("alert-body");
			bodyBox.setPadding(new Insets(20));

			Label messageLabel = new Label(message);
			messageLabel.getStyleClass().add("alert-content");
			messageLabel.setWrapText(true);

			TextField inputField = new TextField();
			inputField.setPromptText("Enter value...");
			if (defaultValue != null) {
				inputField.setText(defaultValue);
			}
			inputField.getStyleClass().add("alert-input");

			bodyBox.getChildren().addAll(messageLabel, inputField);

			// Footer
			HBox footerBox = new HBox(10);
			footerBox.getStyleClass().add("alert-footer");
			footerBox.setPadding(new Insets(15));
			footerBox.setAlignment(Pos.CENTER_RIGHT);

			Button cancelButton = new Button("Cancel");
			cancelButton.getStyleClass().add("secondary-button");
			cancelButton.setOnAction(e -> {
				dialog.setResult(null);
				dialog.close();
			});

			Button okButton = new Button("OK");
			okButton.getStyleClass().add("primary-button");
			okButton.setOnAction(e -> {
				dialog.setResult(inputField.getText());
				dialog.close();
			});

			footerBox.getChildren().addAll(cancelButton, okButton);

			// Assemble dialog
			VBox contentBox = new VBox();
			contentBox.getChildren().addAll(headerBox, bodyBox, footerBox);
			dialogPane.setContent(contentBox);

			// Set dialog pane
			dialog.setDialogPane(dialogPane);

			// Apply styles
			dialogPane.getScene().getStylesheets().add(getInlineStylesheet());

			// Convert result
			dialog.setResultConverter(buttonType -> {
				if (buttonType == ButtonType.OK) {
					return inputField.getText();
				}
				return null;
			});

			// Add button types
			dialogPane.getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

			// Show and wait
			dialog.showAndWait().ifPresent(result -> {
				if (result != null && !result.trim().isEmpty()) {
					resultFuture.complete(result);
				} else {
					resultFuture.complete(null);
				}
			});
		});

		return resultFuture.getNow(null);
	}

	/**
	 * Show a toast notification (non-blocking).
	 */
	public static void showToast(String message, String type, int durationSeconds) {
		Platform.runLater(() -> {
			Stage toastStage = new Stage();
			toastStage.initStyle(StageStyle.UNDECORATED);
			toastStage.initModality(Modality.NONE);

			Label label = new Label(message);
			label.setStyle(getToastStyle(type));
			label.setPadding(new Insets(10, 20, 10, 20));

			StackPane pane = new StackPane(label);
			pane.setStyle("-fx-background-radius: 5; -fx-border-radius: 5;");

			Scene scene = new Scene(pane);
			scene.setFill(Color.TRANSPARENT);
			toastStage.setScene(scene);

			// Position at bottom right
			Window primaryWindow = getPrimaryWindow();
			if (primaryWindow != null) {
				toastStage.setX(primaryWindow.getX() + primaryWindow.getWidth() - 300);
				toastStage.setY(primaryWindow.getY() + primaryWindow.getHeight() - 100);
			}

			toastStage.show();

			// Auto-close after duration
			new Thread(() -> {
				try {
					Thread.sleep(durationSeconds * 1000L);
					Platform.runLater(toastStage::close);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}).start();
		});
	}

	/**
	 * Show success toast.
	 */
	public static void showSuccessToast(String message) {
		showToast(message, "success", 3);
	}

	/**
	 * Show error toast.
	 */
	public static void showErrorToast(String message) {
		showToast(message, "error", 5);
	}

	/**
	 * Show info toast.
	 */
	public static void showInfoToast(String message) {
		showToast(message, "info", 3);
	}

	/**
	 * Show warning toast.
	 */
	public static void showWarningToast(String message) {
		showToast(message, "warning", 4);
	}

	/**
	 * Get CSS style for toast based on type.
	 */
	private static String getToastStyle(String type) {
		return switch (type) {
		case "success" ->
			"-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px;";
		case "error" ->
			"-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px;";
		case "warning" ->
			"-fx-background-color: #f39c12; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px;";
		default -> "-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px;";
		};
	}

	/**
	 * Create an icon label for alerts.
	 */
	private static Label createIconLabel(String icon, String color) {
		Label label = new Label(icon);
		label.getStyleClass().add("icon-label");
		label.setTextFill(Color.web(color));
		label.setFont(Font.font("System", FontWeight.BOLD, 24));
		return label;
	}

	/**
	 * Get inline stylesheet as a string.
	 */
	private static String getInlineStylesheet() {
		return AlertUtils.class.getResource("/static/css/alert-util.css").toExternalForm();
	}

	/**
	 * Get the primary application window.
	 */
	private static Window getPrimaryWindow() {
		// This method depends on your application structure
		// You might need to store a reference to the primary stage
		for (Window window : Window.getWindows()) {
			if (window instanceof Stage stage && stage.isShowing()) {
				return stage;
			}
		}
		return null;
	}

	/**
	 * Show exception details in an error dialog.
	 */
	public static void showException(String title, Throwable exception) {
		Platform.runLater(() -> {
			Alert alert = new Alert(Alert.AlertType.ERROR);
			alert.setTitle(title);
			alert.setHeaderText("An error occurred");

			// Create expandable Exception
			String exceptionText = exception.getMessage();
			if (exceptionText == null) {
				exceptionText = exception.getClass().getName();
			}

			Label label = new Label("The exception stacktrace was:");

			TextArea textArea = new TextArea(getStackTrace(exception));
			textArea.setEditable(false);
			textArea.setWrapText(true);
			textArea.setMaxWidth(Double.MAX_VALUE);
			textArea.setMaxHeight(Double.MAX_VALUE);

			GridPane.setVgrow(textArea, Priority.ALWAYS);
			GridPane.setHgrow(textArea, Priority.ALWAYS);

			GridPane expContent = new GridPane();
			expContent.setMaxWidth(Double.MAX_VALUE);
			expContent.add(label, 0, 0);
			expContent.add(textArea, 0, 1);

			// Set expandable Exception into the dialog pane.
			alert.getDialogPane().setExpandableContent(expContent);
			alert.getDialogPane().setExpanded(true);

			// Apply styles
			Stage stage = (Stage) alert.getDialogPane().getScene().getWindow();
			stage.getScene().getStylesheets().add(getInlineStylesheet());
			alert.getDialogPane().getStyleClass().addAll("alert", "error-alert");

			alert.showAndWait();
		});
	}

	/**
	 * Get stack trace as string.
	 */
	private static String getStackTrace(Throwable exception) {
		StringBuilder sb = new StringBuilder();
		sb.append(exception.getClass().getName()).append(": ").append(exception.getMessage()).append("\n");
		for (StackTraceElement element : exception.getStackTrace()) {
			sb.append("\tat ").append(element.toString()).append("\n");
		}
		return sb.toString();
	}
}