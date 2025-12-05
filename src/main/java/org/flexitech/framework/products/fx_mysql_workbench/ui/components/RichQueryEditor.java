package org.flexitech.framework.products.fx_mysql_workbench.ui.components;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.eclipse.lsp4j.CompletionItem;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.SignatureHelp;
import org.eclipse.lsp4j.SignatureInformation;
import org.flexitech.framework.products.fx_mysql_workbench.utils.SQLHighlighter;
import org.flexitech.framework.products.lsp.AdvanceSQLLanguageServerClient;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;
import org.fxmisc.richtext.model.StyleSpans;
import org.reactfx.Subscription;

import io.github.itech_framework.core.annotations.methods.OnInit;
import io.github.itech_framework.core.annotations.methods.PreDestroy;
import io.github.itech_framework.core.utils.validator.CommonValidator;
import io.github.itech_framework.java_fx.annotations.components.FxComponent;
import io.github.itech_framework.java_fx.annotations.components.Root;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Separator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;

@FxComponent("/views/components/rich-query-editor.fxml")
public class RichQueryEditor {

	@FXML
	@Root
	private BorderPane root;

	@FXML
	private StackPane editorContainer;

	// RichTextFX components
	private CodeArea codeArea;
	private VirtualizedScrollPane<CodeArea> scrollPane;
	private Subscription syntaxHighlightSubscription;

	// LSP Integration
	private AdvanceSQLLanguageServerClient lspClient;
	private Popup completionPopup;
	private ListView<String> completionListView;
	private List<CompletionItem> currentCompletionItems = new ArrayList<>();
	private ExecutorService lspExecutor = Executors.newSingleThreadExecutor();

	// Highlighting helper
	private SQLHighlighter sqlHighlighter;

	// Hover tooltip for errors and LSP hover
	private Tooltip errorTooltip;
	private Tooltip hoverTooltip;
	private long lastTooltipShowTime = 0;
	private static final long TOOLTIP_HIDE_DELAY = 3000; // 3 seconds

	// Signature help
	private Popup signaturePopup;
	private VBox signatureContent;

	// Event properties
	private final ObjectProperty<Runnable> onTextChanged = new SimpleObjectProperty<>();
	private final ObjectProperty<Runnable> onFormat = new SimpleObjectProperty<>();
	private final StringProperty editorText = new SimpleStringProperty("");

	// Store current diagnostics for combining with syntax highlighting
	private List<Diagnostic> currentDiagnostics = new ArrayList<>();

	// Current database connection
	private String currentDatabase;
	private boolean isDatabaseConnected = false;

	// Store original and processed text for logging
	private String lastOriginalText = "";
	private String lastProcessedText = "";

	@OnInit
	private void onInit() {
		sqlHighlighter = new SQLHighlighter();
		initializeEditor();
		initializeLSP();
		initializeTooltips();
		setupEnhancedFeatures();

		System.out.println("SQL Editor initialized with enhanced error filtering");
	}

	@PreDestroy
	private void onDestroy() {
		if (syntaxHighlightSubscription != null) {
			syntaxHighlightSubscription.unsubscribe();
		}
		if (lspClient != null) {
			lspExecutor.submit(() -> lspClient.shutdown());
		}
		lspExecutor.shutdown();
	}

	public void setDatabaseConnection(String host, int port, String user, String database, String password) {
		this.currentDatabase = database;
		this.isDatabaseConnected = true;

		if (lspClient != null) {
			lspClient.setDatabaseConnection(host, port, user, database, password);
		}
	}

	private void initializeEditor() {
		codeArea = new CodeArea();
		codeArea.setParagraphGraphicFactory(LineNumberFactory.get(codeArea));
		codeArea.setWrapText(false);

		// Apply enhanced styling
		applyEnhancedStyles();

		// Wrap in scroll pane
		scrollPane = new VirtualizedScrollPane<>(codeArea);
		editorContainer.getChildren().add(scrollPane);
		StackPane.setAlignment(scrollPane, Pos.CENTER);

		// Text change listener with debounce for LSP updates
		codeArea.textProperty().addListener((obs, oldVal, newVal) -> {
			editorText.set(newVal);
			fireTextChanged(newVal);

			// Store original text
			lastOriginalText = newVal;

			// Update LSP document
			if (lspClient != null) {
				lspExecutor.submit(() -> {
					lspClient.updateDocument("file:///query.sql", newVal);
				});
			}

			// Extract symbols from SQL (our own parsing since LSP doesn't support document
			// symbols)
			extractAndUpdateSymbols(newVal);

			// Apply syntax highlighting
			applyEnhancedHighlighting(newVal);
		});

		// Setup context menu
		setupContextMenu();

		// Setup key handlers for completion and signature help
		setupKeyHandlers();

		// Setup mouse hover for error tooltips and LSP hover
		setupMouseHover();

		// Initialize popups
		setupCompletionPopup();
		setupSignaturePopup();
	}

	private void applyEnhancedStyles() {
		codeArea.getStyleClass().add("sql-editor");
	}

	private void initializeTooltips() {
		errorTooltip = new Tooltip();
		errorTooltip.setStyle("-fx-font-family: 'Segoe UI', sans-serif; " + "-fx-font-size: 12px; "
				+ "-fx-background-color: #ffebee; " + "-fx-text-fill: #d32f2f; " + "-fx-border-color: #d32f2f; "
				+ "-fx-border-width: 1px; " + "-fx-padding: 8px; " + "-fx-max-width: 400px; " + "-fx-wrap-text: true;");

		hoverTooltip = new Tooltip();
		hoverTooltip.setStyle("-fx-font-family: 'Monaco', 'Consolas', monospace; " + "-fx-font-size: 12px; "
				+ "-fx-background-color: #f5f5f5; " + "-fx-text-fill: #333; " + "-fx-border-color: #ccc; "
				+ "-fx-border-width: 1px; " + "-fx-padding: 8px; " + "-fx-max-width: 500px; " + "-fx-wrap-text: true;");

		// Auto-hide tooltips after delay
		startTooltipAutoHideThread();
	}

	private void startTooltipAutoHideThread() {
		Thread tooltipThread = new Thread(() -> {
			while (!Thread.currentThread().isInterrupted()) {
				try {
					Thread.sleep(100);
					long currentTime = System.currentTimeMillis();
					if (currentTime - lastTooltipShowTime > TOOLTIP_HIDE_DELAY) {
						Platform.runLater(() -> {
							if (errorTooltip.isShowing()) {
								errorTooltip.hide();
							}
							if (hoverTooltip.isShowing()) {
								hoverTooltip.hide();
							}
						});
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					break;
				}
			}
		});
		tooltipThread.setDaemon(true);
		tooltipThread.start();
	}

	private void setupEnhancedFeatures() {
		// Setup subscription for syntax highlighting
		syntaxHighlightSubscription = codeArea.multiPlainChanges().successionEnds(java.time.Duration.ofMillis(100))
				.subscribe(ignore -> {
					applyEnhancedHighlighting(codeArea.getText());
				});
	}

	private void setupMouseHover() {
		codeArea.addEventHandler(MouseEvent.MOUSE_MOVED, event -> {
			int position = getOffsetFromMouseEvent(event);

			// Check for diagnostics first
			List<Diagnostic> diagsAtPos = findDiagnosticsAtPosition(position);
			if (!diagsAtPos.isEmpty()) {
				showErrorTooltip(diagsAtPos, event);
				return;
			}
		});

		codeArea.addEventHandler(MouseEvent.MOUSE_EXITED, event -> {
			hideAllTooltips();
		});

		codeArea.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
			hideAllTooltips();
		});
	}

	private int getOffsetFromMouseEvent(MouseEvent event) {
		return codeArea.hit(event.getX(), event.getY()).getInsertionIndex();
	}

	private List<Diagnostic> findDiagnosticsAtPosition(int position) {
		return currentDiagnostics.stream().filter(d -> {
			int start = getOffset(d.getRange().getStart());
			int end = getOffset(d.getRange().getEnd());
			return position >= start && position <= end;
		}).collect(Collectors.toList());
	}

	private void showErrorTooltip(List<Diagnostic> diagnostics, MouseEvent event) {
		StringBuilder tooltipText = new StringBuilder();
		for (int i = 0; i < diagnostics.size(); i++) {
			Diagnostic diag = diagnostics.get(i);

			switch (diag.getSeverity()) {
			case Error:
				tooltipText.append("❌ ");
				break;
			case Warning:
				tooltipText.append("⚠️ ");
				break;
			case Information:
				tooltipText.append("ℹ️ ");
				break;
			default:
				tooltipText.append("• ");
			}

			tooltipText.append(diag.getMessage());

			Position start = diag.getRange().getStart();
			tooltipText.append(" [Line ").append(start.getLine() + 1).append("]");

			if (i < diagnostics.size() - 1) {
				tooltipText.append("\n\n");
			}
		}

		errorTooltip.setText(tooltipText.toString());
		showTooltipAtPosition(errorTooltip, event);
		lastTooltipShowTime = System.currentTimeMillis();
	}

	private void showTooltipAtPosition(Tooltip tooltip, MouseEvent event) {
		if (tooltip.isShowing()) {
			tooltip.hide();
		}

		Bounds bounds = codeArea.localToScreen(codeArea.getBoundsInLocal());
		tooltip.show(codeArea.getScene().getWindow(), bounds.getMinX() + event.getX() + 20,
				bounds.getMinY() + event.getY() + 20);
	}

	private void hideAllTooltips() {
		if (errorTooltip.isShowing())
			errorTooltip.hide();
		if (hoverTooltip.isShowing())
			hoverTooltip.hide();
		if (signaturePopup.isShowing())
			signaturePopup.hide();
	}

	private void applyEnhancedHighlighting(String text) {
		if (text == null || text.isEmpty()) {
			return;
		}

		applyBasicHighlighting(text);
	}

	private void applyBasicHighlighting(String text) {
		StyleSpans<Collection<String>> spans = sqlHighlighter.highlight(text, currentDiagnostics);
		codeArea.setStyleSpans(0, spans);
	}

	private int getOffset(Position pos) {
		String text = codeArea.getText();
		int line = 0;
		int col = 0;

		for (int i = 0; i < text.length(); i++) {
			if (line == pos.getLine() && col == pos.getCharacter()) {
				return i;
			}

			if (text.charAt(i) == '\n') {
				line++;
				col = 0;
			} else {
				col++;
			}
		}

		return text.length();
	}

	private void initializeLSP() {
		lspExecutor.submit(() -> {
			try {
				lspClient = new AdvanceSQLLanguageServerClient();

				// Set database connection if available
				if (currentDatabase != null) {
					// We'll set the connection details when setDatabaseConnection is called
					// The host, port, user, password will be set via setDatabaseConnection method
				}

				// Start LSP with diagnostics listener
				lspClient.start(System.getProperty("user.dir"), (uri, diagnostics) -> {
					Platform.runLater(() -> {
						displayDiagnostics(diagnostics);
					});
				});

				// Open initial document
				String initialText = codeArea.getText();
				lspClient.openDocument("file:///query.sql", initialText);

				System.out.println("Enhanced SQL Language Server initialized");

			} catch (Exception e) {
				System.err.println("Failed to initialize LSP: " + e.getMessage());
				e.printStackTrace();
			}
		});
	}

	// Method to extract symbols from SQL text (since LSP doesn't support document
	// symbols)
	private void extractAndUpdateSymbols(String sql) {
		if (sql == null || sql.isEmpty())
			return;

		// Parse SQL to extract tables and columns
		Set<String> tables = new HashSet<>();
		Set<String> columns = new HashSet<>();

		// Extract from FROM and JOIN clauses
		Pattern fromPattern = Pattern.compile(
				"(?i)\\bFROM\\s+(?:(?:`(.*?)`)|(?:\\b(\\w+)\\b))(?:\\s+(?:AS\\s+)?(\\w+))?",
				Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);

		Pattern joinPattern = Pattern.compile(
				"(?i)\\b(?:INNER\\s+)?JOIN\\s+(?:(?:`(.*?)`)|(?:\\b(\\w+)\\b))(?:\\s+(?:AS\\s+)?(\\w+))?",
				Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);

		// Find tables in FROM
		Matcher fromMatcher = fromPattern.matcher(sql);
		while (fromMatcher.find()) {
			String table = fromMatcher.group(1) != null ? fromMatcher.group(1) : fromMatcher.group(2);
			String alias = fromMatcher.group(3);

			if (table != null && !table.trim().isEmpty()) {
				tables.add(table.trim());
			}

			if (alias != null && !alias.trim().isEmpty()) {
				tables.add(alias.trim());
			}
		}

		// Find tables in JOIN
		Matcher joinMatcher = joinPattern.matcher(sql);
		while (joinMatcher.find()) {
			String table = joinMatcher.group(1) != null ? joinMatcher.group(1) : joinMatcher.group(2);
			String alias = joinMatcher.group(3);

			if (table != null && !table.trim().isEmpty()) {
				tables.add(table.trim());
			}

			if (alias != null && !alias.trim().isEmpty()) {
				tables.add(alias.trim());
			}
		}

		// Extract columns from SELECT
		Pattern selectPattern = Pattern.compile("(?i)SELECT\\s+(.*?)\\s+FROM",
				Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

		Matcher selectMatcher = selectPattern.matcher(sql);
		if (selectMatcher.find()) {
			String selectClause = selectMatcher.group(1);
			if (selectClause != null) {
				// Split by commas
				String[] columnParts = selectClause.split(",");
				for (String part : columnParts) {
					// Remove aliases (AS keyword)
					part = part.replaceAll("(?i)\\s+AS\\s+\\w+", "");

					// Extract column name (last word before any operator)
					String[] words = part.trim().split("\\s+");
					if (words.length > 0) {
						String lastWord = words[words.length - 1];
						// Check if it's a column reference (table.column or just column)
						if (lastWord.contains(".")) {
							String[] parts = lastWord.split("\\.");
							if (parts.length == 2) {
								columns.add(parts[1]);
							}
						} else if (!isSQLKeyword(lastWord) && !lastWord.equals("*")) {
							columns.add(lastWord);
						}
					}
				}
			}
		}

		// Update the highlighter with extracted symbols
		if (sqlHighlighter != null) {
			sqlHighlighter.updateDatabaseObjects(new HashSet<>(), tables, columns);

			// Update highlighting
			applyEnhancedHighlighting(sql);
		}
	}

	private boolean isSQLKeyword(String word) {
		if (word == null || word.trim().isEmpty()) {
			return false;
		}

		word = word.trim().toUpperCase();

		// Common SQL keywords
		String[] keywords = { "SELECT", "FROM", "WHERE", "INSERT", "UPDATE", "DELETE", "CREATE", "ALTER", "DROP",
				"TABLE", "DATABASE", "INDEX", "VIEW", "TRIGGER", "PROCEDURE", "FUNCTION", "JOIN", "INNER", "LEFT",
				"RIGHT", "OUTER", "ON", "USING", "GROUP", "BY", "ORDER", "HAVING", "LIMIT", "OFFSET", "DISTINCT", "ALL",
				"AS", "AND", "OR", "NOT", "IN", "BETWEEN", "LIKE", "IS", "NULL", "UNION", "INTERSECT", "EXCEPT", "CASE",
				"WHEN", "THEN", "ELSE", "END", "VALUES", "SET", "INTO", "TRUE", "FALSE", "PRIMARY", "KEY", "FOREIGN",
				"REFERENCES", "CONSTRAINT", "UNIQUE", "CHECK", "DEFAULT", "AUTO_INCREMENT", "COMMENT", "ENGINE",
				"CHARSET", "COLLATE", "BEGIN", "COMMIT", "ROLLBACK", "SAVEPOINT", "TRANSACTION", "GRANT", "REVOKE",
				"PRIVILEGES", "COUNT", "SUM", "AVG", "MIN", "MAX", "CONCAT", "UPPER", "LOWER", "SUBSTRING", "DATE",
				"NOW", "CURDATE", "CURTIME", "TIMESTAMP", "CAST", "CONVERT", "COALESCE", "IFNULL", "NULLIF", "ROUND",
				"TRUNCATE", "CEILING", "FLOOR", "ABS", "MOD", "POWER", "SQRT", "EXP", "LOG", "LOG10", "SIN", "COS",
				"TAN", "ASIN", "ACOS", "ATAN", "DESC", "ASC" };

		for (String keyword : keywords) {
			if (keyword.equals(word)) {
				return true;
			}
		}

		return false;
	}

	private void setupCompletionPopup() {
		completionPopup = new Popup();
		completionListView = new ListView<>();
		completionListView.setPrefSize(400, 200);
		completionListView.setStyle("-fx-font-family: 'Monaco', 'Consolas', monospace; " + "-fx-font-size: 12px;");
		completionPopup.getContent().add(completionListView);

		completionListView.setOnMouseClicked(e -> {
			if (e.getClickCount() == 2) {
				insertSelectedCompletion();
			}
		});
	}

	private void setupSignaturePopup() {
		signaturePopup = new Popup();
		signatureContent = new VBox();
		signatureContent.setStyle("-fx-background-color: #f5f5f5; " + "-fx-border-color: #ccc; "
				+ "-fx-border-width: 1px; " + "-fx-padding: 8px; " + "-fx-spacing: 4px;");
		signaturePopup.getContent().add(signatureContent);
	}

	private void setupKeyHandlers() {
		codeArea.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
			if (event.getCode() == KeyCode.SPACE && event.isControlDown()) {
				// Ctrl+Space for completions
				requestCompletions();
				event.consume();
			} else if (event.getCode() == KeyCode.PERIOD) {
				// Auto-trigger on period
				Platform.runLater(this::requestCompletions);
			} else if (completionPopup.isShowing()) {
				handleCompletionNavigation(event);
			} else if (event.getCode() == KeyCode.TAB) {
				handleTabKey(event);
				event.consume();
			} else if (event.getCode() == KeyCode.F5) {
				fireTextChanged(codeArea.getText());
				event.consume();
			}
		});

		// Signature help on '('
		codeArea.addEventHandler(KeyEvent.KEY_TYPED, event -> {
			if (event.getCharacter().equals("(")) {
				Platform.runLater(this::requestSignatureHelp);
			} else if (event.getCharacter().equals(")")) {
				Platform.runLater(() -> signaturePopup.hide());
			}
		});
	}

	private void handleTabKey(KeyEvent event) {
		if (event.isShiftDown()) {
			unindentSelection();
		} else {
			if (CommonValidator.validString(codeArea.getSelectedText())) {
				indentSelection();
			} else {
				codeArea.insertText(codeArea.getCaretPosition(), "    ");
			}
		}
	}

	private void handleCompletionNavigation(KeyEvent event) {
		switch (event.getCode()) {
		case UP:
			moveCompletionSelection(-1);
			event.consume();
			break;
		case DOWN:
			moveCompletionSelection(1);
			event.consume();
			break;
		case ENTER:
		case TAB:
			insertSelectedCompletion();
			event.consume();
			break;
		case ESCAPE:
			completionPopup.hide();
			event.consume();
			break;
		default:
			break;
		}
	}

	private void requestCompletions() {
		if (lspClient == null)
			return;

		Position pos = getCurrentPosition();
		String uri = "file:///query.sql";

		lspExecutor.submit(() -> {
			try {
				CompletableFuture<List<CompletionItem>> future = lspClient.getCompletions(uri, pos);

				future.thenAccept(items -> {
					Platform.runLater(() -> {
						if (!items.isEmpty()) {
							showCompletions(items);
						}
					});
				});
			} catch (Exception e) {
				e.printStackTrace();
			}
		});
	}

	private void requestSignatureHelp() {
		if (lspClient == null)
			return;

		Position pos = getCurrentPosition();

		lspExecutor.submit(() -> {
			CompletableFuture<SignatureHelp> future = lspClient.getSignatureHelp("file:///query.sql", pos);

			future.thenAccept(signatureHelp -> {
				Platform.runLater(() -> {
					if (signatureHelp != null && signatureHelp.getSignatures() != null
							&& !signatureHelp.getSignatures().isEmpty()) {
						showSignatureHelp(signatureHelp);
					}
				});
			});
		});
	}

	private Position getCurrentPosition() {
		String text = codeArea.getText().substring(0, codeArea.getCaretPosition());
		int line = 0;
		int column = 0;

		for (char c : text.toCharArray()) {
			if (c == '\n') {
				line++;
				column = 0;
			} else {
				column++;
			}
		}

		return new Position(line, column);
	}

	private void showCompletions(List<CompletionItem> items) {
		currentCompletionItems = items;
		completionListView.getItems().clear();

		for (CompletionItem item : items) {
			String displayText = formatCompletionItem(item);
			completionListView.getItems().add(displayText);
		}

		if (!items.isEmpty()) {
			completionListView.getSelectionModel().selectFirst();

			Bounds bounds = codeArea.getCaretBounds().orElse(null);
			if (bounds != null) {
				completionPopup.show(codeArea.getScene().getWindow(), bounds.getMaxX() + 5, bounds.getMaxY() + 5);
			}
		}
	}

	private String formatCompletionItem(CompletionItem item) {
		StringBuilder sb = new StringBuilder(item.getLabel());

		if (item.getDetail() != null && !item.getDetail().isEmpty()) {
			sb.append(" - ").append(item.getDetail());
		}

		if (item.getKind() != null) {
			switch (item.getKind()) {
			case Function:
				sb.append(" (function)");
				break;
			case Variable:
				sb.append(" (variable)");
				break;
			case Class:
				sb.append(" (table)");
				break;
			case Keyword:
				sb.append(" (keyword)");
				break;
			case Method:
				sb.append(" (method)");
				break;
			default:
				break;
			}
		}

		return sb.toString();
	}

	private void showSignatureHelp(SignatureHelp signatureHelp) {
		signatureContent.getChildren().clear();

		for (SignatureInformation sig : signatureHelp.getSignatures()) {
			Label signatureLabel = new Label(sig.getLabel());
			signatureLabel.setStyle("-fx-font-family: 'Monaco', 'Consolas', monospace; -fx-font-weight: bold;");

			if (sig.getDocumentation() != null) {
				Label docLabel = new Label(sig.getDocumentation().toString());
				docLabel.setWrapText(true);
				docLabel.setMaxWidth(300);
				docLabel.setStyle("-fx-font-family: 'Segoe UI', sans-serif; -fx-font-size: 11px;");
				signatureContent.getChildren().addAll(signatureLabel, docLabel);
			} else {
				signatureContent.getChildren().add(signatureLabel);
			}

			// Add separator if not last
			if (signatureHelp.getSignatures().indexOf(sig) < signatureHelp.getSignatures().size() - 1) {
				signatureContent.getChildren().add(new Separator());
			}
		}

		Bounds bounds = codeArea.getCaretBounds().orElse(null);
		if (bounds != null) {
			signaturePopup.show(codeArea.getScene().getWindow(), bounds.getMinX(), bounds.getMaxY() + 5);

			// Auto-hide after 5 seconds
			new Timer().schedule(new TimerTask() {
				@Override
				public void run() {
					Platform.runLater(() -> signaturePopup.hide());
				}
			}, 5000);
		}
	}

	private void insertSelectedCompletion() {
		int index = completionListView.getSelectionModel().getSelectedIndex();
		if (index >= 0 && index < currentCompletionItems.size()) {
			CompletionItem item = currentCompletionItems.get(index);
			String insertText = item.getInsertText() != null ? item.getInsertText() : item.getLabel();

			int caret = codeArea.getCaretPosition();
			String text = codeArea.getText();

			int start = caret;
			while (start > 0 && isWordChar(text.charAt(start - 1)))
				start--;

			int end = caret;
			while (end < text.length() && isWordChar(text.charAt(end)))
				end++;

			codeArea.replaceText(start, end, insertText);
			codeArea.moveTo(start + insertText.length());

			completionPopup.hide();
		}
	}

	private boolean isWordChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_' || c == '.';
	}

	private void moveCompletionSelection(int delta) {
		int current = completionListView.getSelectionModel().getSelectedIndex();
		int newIndex = current + delta;
		int size = completionListView.getItems().size();

		if (newIndex >= 0 && newIndex < size) {
			completionListView.getSelectionModel().select(newIndex);
			completionListView.scrollTo(newIndex);
		}
	}

	private void displayDiagnostics(List<Diagnostic> diagnostics) {
		if (diagnostics == null)
			diagnostics = new ArrayList<>();

		System.out.println("\n=== Raw LSP Diagnostics (" + diagnostics.size() + " items) ===");
		for (Diagnostic d : diagnostics) {
			Position start = d.getRange().getStart();
			System.out.println(d.getSeverity() + " at line " + (start.getLine() + 1) + ": " + d.getMessage());
		}

		// Filter out unnecessary errors
		List<Diagnostic> filteredDiagnostics = filterDiagnostics(diagnostics);

		System.out.println("\n=== Filtered Diagnostics (" + filteredDiagnostics.size() + " items) ===");
		for (Diagnostic d : filteredDiagnostics) {
			Position start = d.getRange().getStart();
			System.out.println("✓ " + d.getSeverity() + " at line " + (start.getLine() + 1) + ": " + d.getMessage());
		}

		// Store diagnostics
		currentDiagnostics = filteredDiagnostics;

		// Re-apply highlighting
		applyEnhancedHighlighting(codeArea.getText());
	}

	private List<Diagnostic> filterDiagnostics(List<Diagnostic> diagnostics) {
		List<Diagnostic> filtered = new ArrayList<>();

		for (Diagnostic d : diagnostics) {
			String message = d.getMessage();
			if (message == null)
				continue;

			String lowerMsg = message.toLowerCase();

			// Filter out common false positives
			boolean shouldSkip = lowerMsg.contains("but \".\" found") || lowerMsg.contains("unexpected '.'")
					|| (lowerMsg.contains("expected") && lowerMsg.contains("'.'")) || lowerMsg.contains("inside string")
					|| lowerMsg.contains("string literal")
					|| (!isDatabaseConnected && lowerMsg.contains("table")
							&& (lowerMsg.contains("not found") || lowerMsg.contains("doesn't exist")))
					|| (currentDatabase == null && lowerMsg.contains("database")
							&& (lowerMsg.contains("not selected") || lowerMsg.contains("doesn't exist")))
					|| lowerMsg.contains("you have an error in your sql syntax")
					|| (lowerMsg.contains("syntax error") && lowerMsg.contains("near")) ||
					// Add these new conditions for formatting/linting messages
					lowerMsg.contains("linebreak") || lowerMsg.contains("line break") || lowerMsg.contains("indent")
					|| lowerMsg.contains("whitespace") || lowerMsg.contains("formatting") || lowerMsg.contains("style")
					|| (lowerMsg.contains("required") && lowerMsg.contains("after") && (lowerMsg.contains("select")
							|| lowerMsg.contains("from") || lowerMsg.contains("where") || lowerMsg.contains("join")))
					||
					// Also filter out any messages about code style rather than syntax
					(d.getSeverity() != null && d.getSeverity().name().equals("Warning") && lowerMsg.contains("code"));

			if (!shouldSkip) {
				filtered.add(d);
			}
		}

		return filtered;
	}

	private void setupContextMenu() {
		ContextMenu menu = new ContextMenu();

		MenuItem format = new MenuItem("Format SQL");
		format.setOnAction(e -> formatQuery());

		MenuItem clear = new MenuItem("Clear");
		clear.setOnAction(e -> clear());

		MenuItem completions = new MenuItem("Show Completions");
		completions.setOnAction(e -> requestCompletions());

		codeArea.caretPositionProperty().addListener((obs, oldPos, newPos) -> {
			updateContextMenuForErrors(menu, newPos.intValue());
		});

		menu.getItems().addAll(completions, new SeparatorMenuItem(), format, new SeparatorMenuItem(),
				new MenuItem("Cut"), new MenuItem("Copy"), new MenuItem("Paste"), new SeparatorMenuItem(),
				new MenuItem("Select All"), new SeparatorMenuItem(), clear);

		codeArea.setContextMenu(menu);
	}

	private void updateContextMenuForErrors(ContextMenu menu, int cursorPos) {
		menu.getItems().removeIf(item -> item.getText() != null && item.getText().startsWith("Quick Fix:"));

		List<Diagnostic> diagsAtCursor = findDiagnosticsAtPosition(cursorPos);

		if (!diagsAtCursor.isEmpty()) {
			int insertIndex = 0;

			for (Diagnostic diag : diagsAtCursor) {
				MenuItem quickFix = new MenuItem("Quick Fix: " + diag.getMessage());
				quickFix.setOnAction(e -> {
					System.out.println("Applying quick fix for: " + diag.getMessage());
				});
				menu.getItems().add(insertIndex, quickFix);
				insertIndex++;
			}

			if (!diagsAtCursor.isEmpty()) {
				menu.getItems().add(insertIndex, new SeparatorMenuItem());
			}
		}
	}

	// Public methods
	public void formatQuery() {
		String text = codeArea.getText();
		if (text.trim().isEmpty())
			return;

		// Simple formatting - you might want to use a proper SQL formatter
		String formatted = text.replaceAll("(?i)\\bSELECT\\b", "\nSELECT").replaceAll("(?i)\\bFROM\\b", "\nFROM")
				.replaceAll("(?i)\\bWHERE\\b", "\nWHERE").replaceAll("(?i)\\bJOIN\\b", "\nJOIN")
				.replaceAll("(?i)\\bGROUP BY\\b", "\nGROUP BY").replaceAll("(?i)\\bORDER BY\\b", "\nORDER BY")
				.replaceAll("(?i)\\bHAVING\\b", "\nHAVING").replaceAll(",\\s+", ",\n    ").replaceAll("\\)\\s+", ")\n")
				.trim();

		codeArea.replaceText(formatted);
		fireFormatted(formatted);
	}

	private void indentSelection() {
		String selected = codeArea.getSelectedText();
		if (!CommonValidator.validString(selected))
			return;

		String indented = Arrays.stream(selected.split("\n")).map(line -> "    " + line)
				.collect(Collectors.joining("\n"));

		int start = codeArea.getSelection().getStart();
		int end = codeArea.getSelection().getEnd();
		codeArea.replaceText(start, end, indented);
	}

	private void unindentSelection() {
		String selected = codeArea.getSelectedText();
		if (!CommonValidator.validString(selected))
			return;

		String unindented = Arrays.stream(selected.split("\n")).map(line -> line.replaceFirst("^    ", ""))
				.collect(Collectors.joining("\n"));

		int start = codeArea.getSelection().getStart();
		int end = codeArea.getSelection().getEnd();
		codeArea.replaceText(start, end, unindented);
	}

	public void clear() {
		codeArea.clear();
		currentDiagnostics.clear();
		hideAllTooltips();
	}

	public BorderPane getRoot() {
		return root;
	}

	public String getText() {
		return codeArea.getText();
	}

	public void setText(String text) {
		codeArea.replaceText(text);
		extractAndUpdateSymbols(text);
		applyEnhancedHighlighting(text);
	}

	// Event firing methods
	private void fireTextChanged(String text) {
		root.fireEvent(new RichQueryEditorEvent(RichQueryEditorEvent.TEXT_CHANGED, text));
		if (onTextChanged.get() != null)
			onTextChanged.get().run();
	}

	private void fireFormatted(String text) {
		root.fireEvent(new RichQueryEditorEvent(RichQueryEditorEvent.FORMATTED, text));
		if (onFormat.get() != null)
			onFormat.get().run();
	}

	// Getters and setters for properties
	public StringProperty textProperty() {
		return editorText;
	}

	public ObjectProperty<Runnable> onTextChangedProperty() {
		return onTextChanged;
	}

	public ObjectProperty<Runnable> onFormatProperty() {
		return onFormat;
	}

	// Event class
	public static class RichQueryEditorEvent extends Event {
		private static final long serialVersionUID = 3308338430415779813L;
		public static final EventType<RichQueryEditorEvent> ANY = new EventType<>(Event.ANY, "ANY");
		public static final EventType<RichQueryEditorEvent> TEXT_CHANGED = new EventType<>(ANY, "TEXT_CHANGED");
		public static final EventType<RichQueryEditorEvent> FORMATTED = new EventType<>(ANY, "FORMATTED");

		private final Object data;

		public RichQueryEditorEvent(EventType<? extends Event> eventType, Object data) {
			super(eventType);
			this.data = data;
		}

		public Object getData() {
			return data;
		}
	}
}