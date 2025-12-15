package org.flexitech.framework.products.fx_mysql_workbench.utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.DocumentSymbol;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.SemanticTokens;
import org.eclipse.lsp4j.SymbolInformation;
import org.eclipse.lsp4j.SymbolKind;
import org.flexitech.framework.products.fx_mysql_workbench.common.SQLConstants;
import org.fxmisc.richtext.model.StyleSpan;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

public class SQLHighlighter {

	// Database object collections
	private final Set<String> databaseNames = new HashSet<>();
	private final Set<String> tableNames = new HashSet<>();
	private final Set<String> columnNames = new HashSet<>();
	private final Set<String> functionNames = new HashSet<>();
	private final Set<String> enumNames = new HashSet<>();

	// Pattern cache
	private Pattern databaseObjectPattern;
	private long lastPatternUpdate = 0;

	// SQL Constants

	// Constructor
	public SQLHighlighter() {
		updateDatabaseObjectPattern();
	}

	public StyleSpans<Collection<String>> highlightSemanticTokens(String text, SemanticTokens semanticTokens,
			List<Diagnostic> diagnostics) {
		if (text == null || text.isEmpty() || semanticTokens == null || semanticTokens.getData() == null) {
			return highlight(text, diagnostics);
		}

		List<Integer> data = semanticTokens.getData();
		StyleSpansBuilder<Collection<String>> spansBuilder = new StyleSpansBuilder<>();
		int currentPosition = 0;

		// Decode semantic tokens (delta encoded)
		int prevLine = 0;
		int prevStart = 0;

		for (int i = 0; i < data.size(); i += 5) {
			int deltaLine = data.get(i);
			int deltaStart = data.get(i + 1);
			int length = data.get(i + 2);
			int tokenType = data.get(i + 3);

			int line = prevLine + deltaLine;
			int startChar = (deltaLine == 0 ? prevStart : 0) + deltaStart;

			// Convert line/character to absolute position
			int position = getOffsetFromPosition(text, line, startChar);

			// Add unstyled text before this token
			if (position > currentPosition) {
				spansBuilder.add(Collections.emptyList(), position - currentPosition);
			}

			// Get style for token type
			String styleClass = getStyleForTokenType(tokenType);

			// Add styled token
			if (!styleClass.isEmpty()) {
				spansBuilder.add(Collections.singleton(styleClass), length);
			} else {
				spansBuilder.add(Collections.emptyList(), length);
			}

			currentPosition = position + length;
			prevLine = line;
			prevStart = startChar;
		}

		// Add remaining unstyled text
		if (currentPosition < text.length()) {
			spansBuilder.add(Collections.emptyList(), text.length() - currentPosition);
		}

		StyleSpans<Collection<String>> spans = spansBuilder.create();

		// Apply diagnostic styles
		if (diagnostics != null && !diagnostics.isEmpty()) {
			spans = applyDiagnosticStyles(spans, text, diagnostics);
		}

		return spans;
	}

	// Update database objects
	public void updateDatabaseObjects(Set<String> databases, Set<String> tables, Set<String> columns) {
		databaseNames.clear();
		tableNames.clear();
		columnNames.clear();

		if (databases != null)
			databaseNames.addAll(databases);
		if (tables != null)
			tableNames.addAll(tables);
		if (columns != null)
			columnNames.addAll(columns);

		updateDatabaseObjectPattern();
	}

	public void extractFromDocumentSymbol(DocumentSymbol symbol) {
		String name = symbol.getName();
		SymbolKind kind = symbol.getKind();

		switch (kind) {
		case Module:
		case Namespace:
		case Package:
			databaseNames.add(name);
			break;
		case Class:
		case Struct:
		case Interface:
			tableNames.add(name);
			break;
		case Property:
		case Field:
		case Variable:
			columnNames.add(name);
			break;
		case Function:
		case Method:
			functionNames.add(name);
			break;
		case Enum:
		case EnumMember:
			enumNames.add(name);
			break;
		default:
			break;
		}

		// Recursively process children
		if (symbol.getChildren() != null) {
			for (DocumentSymbol child : symbol.getChildren()) {
				extractFromDocumentSymbol(child);
			}
		}
	}

	@SuppressWarnings("deprecation")
	public void extractFromSymbolInformation(SymbolInformation symbolInfo) {
		if (symbolInfo == null)
			return;

		String name = symbolInfo.getName();
		SymbolKind kind = symbolInfo.getKind();
		String containerName = symbolInfo.getContainerName();

		switch (kind) {
		case Module:
		case Namespace:
		case Package:
			if (containerName == null || containerName.isEmpty()) {
				databaseNames.add(name);
			} else {
				String fullName = containerName + "." + name;
				databaseNames.add(fullName);
				databaseNames.add(name);
			}
			break;

		case Class:
		case Struct:
		case Interface:
			if (containerName != null && !containerName.isEmpty()) {
				String fullName = containerName + "." + name;
				tableNames.add(fullName);
				tableNames.add(name);
			} else {
				tableNames.add(name);
			}
			break;

		case Property:
		case Field:
		case Variable:
			if (containerName != null && !containerName.isEmpty()) {
				String columnFullName = containerName + "." + name;
				columnNames.add(columnFullName);
				columnNames.add(name);

				if (containerName.contains(".")) {
					String[] parts = containerName.split("\\.");
					if (parts.length >= 2) {
						String dbTablePattern = parts[parts.length - 2] + "." + parts[parts.length - 1] + "." + name;
						columnNames.add(dbTablePattern);
					}
				}
			} else {
				columnNames.add(name);
			}
			break;

		case Function:
		case Method:
			if (containerName != null && !containerName.isEmpty()) {
				String fullName = containerName + "." + name;
				functionNames.add(fullName);
			} else {
				functionNames.add(name);
			}
			break;

		case Enum:
		case EnumMember:
			if (containerName != null && !containerName.isEmpty()) {
				String fullName = containerName + "." + name;
				enumNames.add(fullName);
			} else {
				enumNames.add(name);
			}
			break;
		default:
			break;
		}
	}

	public void extractDatabaseObjectsFromText(String sqlText) {
		// Extract potential database/table names from SQL text
		// This is a simple heuristic that can be expanded
		Pattern fromPattern = Pattern.compile("(?i)\\bFROM\\s+(?:`([^`]+)`|([\\w]+))(?:\\.(?:`([^`]+)`|([\\w]+)))?",
				Pattern.CASE_INSENSITIVE);

		Matcher matcher = fromPattern.matcher(sqlText);
		while (matcher.find()) {
			// Check if we have database.table pattern
			if (matcher.group(1) != null || matcher.group(2) != null) {
				String firstPart = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
				String secondPart = matcher.group(3) != null ? matcher.group(3) : matcher.group(4);

				if (secondPart != null) {
					// We have database.table
					databaseNames.add(firstPart.toLowerCase());
					tableNames.add(secondPart.toLowerCase());
				} else {
					// Just a table name
					tableNames.add(firstPart.toLowerCase());
				}
			}
		}

		// Also look for JOIN clauses
		Pattern joinPattern = Pattern.compile("(?i)\\bJOIN\\s+(?:`([^`]+)`|([\\w]+))", Pattern.CASE_INSENSITIVE);

		matcher = joinPattern.matcher(sqlText);
		while (matcher.find()) {
			String table = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
			if (table != null) {
				tableNames.add(table.toLowerCase());
			}
		}

		updateDatabaseObjectPattern();
	}

	public StyleSpans<Collection<String>> highlight(String text, List<Diagnostic> diagnostics) {
		if (text == null || text.isEmpty()) {
			return StyleSpans.singleton(Collections.emptyList(), 0);
		}

		// Combine SQL syntax and database object highlighting in one pass
		return highlightCombined(text, diagnostics);
	}

	private StyleSpans<Collection<String>> highlightCombined(String text, List<Diagnostic> diagnostics) {
		StyleSpansBuilder<Collection<String>> spansBuilder = new StyleSpansBuilder<>();
		int lastPos = 0;

		// Use a single pattern that includes all SQL syntax
		Matcher matcher = SQLConstants.SQL_PATTERN.matcher(text);

		while (matcher.find()) {
			// Add unstyled text before match
			if (matcher.start() > lastPos) {
				spansBuilder.add(Collections.emptyList(), matcher.start() - lastPos);
			}

			// Determine style class
			String styleClass = determineStyleClass(matcher);

			// Apply style
			spansBuilder.add(Collections.singleton(styleClass), matcher.end() - matcher.start());
			lastPos = matcher.end();
		}

		// Add remaining text
		if (lastPos < text.length()) {
			spansBuilder.add(Collections.emptyList(), text.length() - lastPos);
		}

		StyleSpans<Collection<String>> spans = spansBuilder.create();

		// Apply diagnostic highlighting on top
		if (diagnostics != null && !diagnostics.isEmpty()) {
			spans = applyDiagnosticStyles(spans, text, diagnostics);
		}

		return spans;
	}

	private String determineStyleClass(Matcher matcher) {
		if (matcher.group("KEYWORD") != null) {
			return "keyword";
		} else if (matcher.group("FUNCTION") != null) {
			return "function";
		} else if (matcher.group("DATATYPE") != null) {
			return "datatype";
		} else if (matcher.group("JOIN") != null) {
			return "join";
		} else if (matcher.group("CONSTRAINT") != null) {
			return "constraint";
		} else if (matcher.group("CLAUSE") != null) {
			return "clause";
		} else if (matcher.group("OPERATOR") != null) {
			return "operator";
		} else if (matcher.group("STRING") != null) {
			return "string";
		} else if (matcher.group("NUMBER") != null) {
			return "number";
		} else if (matcher.group("COMMENT") != null) {
			return "comment";
		} else if (matcher.group("IDENTIFIER") != null) {
			// Try to identify if it's a database/table/column
			String identifier = matcher.group("IDENTIFIER");
			return identifyDatabaseObject(identifier);
		}

		return "";
	}

	private String identifyDatabaseObject(String identifier) {
		if (identifier == null)
			return "";

		// Remove backticks if present
		String cleanId = identifier.replace("`", "");

		// Check against known database objects
		if (databaseNames.contains(cleanId.toLowerCase())
				|| databaseNames.stream().anyMatch(db -> db.equalsIgnoreCase(cleanId))) {
			return "database";
		} else if (tableNames.contains(cleanId.toLowerCase())
				|| tableNames.stream().anyMatch(tbl -> tbl.equalsIgnoreCase(cleanId))) {
			return "table";
		} else if (columnNames.contains(cleanId.toLowerCase())
				|| columnNames.stream().anyMatch(col -> col.equalsIgnoreCase(cleanId))) {
			return "column";
		}

		// Default to just identifier styling
		return "identifier";
	}

	// Update pattern update to be immediate (remove cache delay)
	private void updateDatabaseObjectPattern() {
		// Update immediately without delay
		lastPatternUpdate = System.currentTimeMillis();

		// Build patterns for known objects
		List<String> patterns = new ArrayList<>();

		if (!databaseNames.isEmpty()) {
			patterns.add(createObjectPattern(databaseNames, "database"));
		}

		if (!tableNames.isEmpty()) {
			patterns.add(createObjectPattern(tableNames, "table"));
		}

		if (!columnNames.isEmpty()) {
			patterns.add(createObjectPattern(columnNames, "column"));
		}

		if (!patterns.isEmpty()) {
			String patternString = String.join("|", patterns);
			databaseObjectPattern = Pattern.compile(patternString, Pattern.CASE_INSENSITIVE);
		}
	}

	private String createObjectPattern(Set<String> names, String type) {
		// Create pattern that matches identifiers in SQL context
		List<String> quotedNames = quoteRegexNames(names);
		if (quotedNames.isEmpty())
			return "";

		return "(?<=\\s|^|\\()(" + String.join("|", quotedNames) + ")(?=\\s|$|,|\\))";
	}

	private int getSpanStartPosition(StyleSpans<Collection<String>> spans, int spanIndex) {
		if (spanIndex >= spans.getSpanCount()) {
			return spans.length();
		}

		int position = 0;
		for (int i = 0; i < spanIndex && i < spans.getSpanCount(); i++) {
			position += spans.getStyleSpan(i).getLength();
		}
		return position;
	}

	private boolean isPositionInSpan(int position, StyleSpan<Collection<String>> span,
			StyleSpans<Collection<String>> spans, int spanIndex) {
		int spanStart = getSpanStartPosition(spans, spanIndex);
		return position >= spanStart && position < spanStart + span.getLength();
	}

	private StyleSpans<Collection<String>> applyDiagnosticStyles(StyleSpans<Collection<String>> baseSpans, String text,
			List<Diagnostic> diagnostics) {

		int textLength = text.length();
		List<Set<String>> diagStyles = new ArrayList<>(Collections.nCopies(textLength, new HashSet<>()));
		Map<Integer, List<Diagnostic>> diagnosticsByPosition = new HashMap<>();

		for (Diagnostic diag : diagnostics) {
			int start = getOffset(diag.getRange().getStart(), text);
			int end = getOffset(diag.getRange().getEnd(), text);
			String style = getDiagnosticStyle(diag.getSeverity());

			for (int i = start; i < Math.min(end, textLength); i++) {
				diagStyles.get(i).add(style);
				diagnosticsByPosition.computeIfAbsent(i, k -> new ArrayList<>()).add(diag);
			}
		}

		StyleSpansBuilder<Collection<String>> combinedBuilder = new StyleSpansBuilder<>();
		int pos = 0;

		for (StyleSpan<Collection<String>> span : baseSpans) {
			int spanEnd = pos + span.getLength();

			while (pos < spanEnd) {
				Set<String> styles = new HashSet<>(span.getStyle());
				styles.addAll(diagStyles.get(pos));

				int sameStyleCount = 1;
				for (int i = pos + 1; i < spanEnd; i++) {
					Set<String> nextStyles = new HashSet<>(span.getStyle());
					nextStyles.addAll(diagStyles.get(i));
					if (nextStyles.equals(styles)) {
						sameStyleCount++;
					} else {
						break;
					}
				}

				combinedBuilder.add(styles, sameStyleCount);
				pos += sameStyleCount;
			}
		}

		return combinedBuilder.create();
	}

	private List<String> quoteRegexNames(Set<String> names) {
		return names.stream().filter(name -> name != null && !name.trim().isEmpty())
				.map(name -> name.replaceAll("([\\[\\]\\\\^\\$\\.\\|\\?\\*\\+\\(\\)])", "\\\\$1"))
				.collect(Collectors.toList());
	}

	private int getOffsetFromPosition(String text, int line, int character) {
		int currentLine = 0;
		int currentChar = 0;

		for (int i = 0; i < text.length(); i++) {
			if (currentLine == line && currentChar == character) {
				return i;
			}

			if (text.charAt(i) == '\n') {
				currentLine++;
				currentChar = 0;
			} else {
				currentChar++;
			}
		}

		return text.length();
	}

	private int getOffset(Position position, String text) {
		int line = 0;
		int col = 0;

		for (int i = 0; i < text.length(); i++) {
			if (line == position.getLine() && col == position.getCharacter()) {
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

	private String getStyleForTokenType(int tokenType) {
		switch (tokenType) {
		case 0:
			return "namespace"; // namespace (database)
		case 1:
			return "datatype"; // type (data type)
		case 2:
			return "table"; // class (table)
		case 3:
			return "enum"; // enum
		case 4:
			return "interface"; // interface
		case 5:
			return "datatype"; // struct
		case 6:
			return "datatype"; // typeParameter
		case 7:
			return "parameter"; // parameter
		case 8:
			return "variable"; // variable
		case 9:
			return "column"; // property (column)
		case 10:
			return "enum"; // enumMember
		case 11:
			return "keyword"; // event
		case 12:
			return "function"; // function
		case 13:
			return "function"; // method
		case 14:
			return "keyword"; // macro
		case 15:
			return "keyword"; // keyword
		case 16:
			return "keyword"; // modifier
		case 17:
			return "comment"; // comment
		case 18:
			return "string"; // string
		case 19:
			return "number"; // number
		case 20:
			return "string"; // regexp
		case 21:
			return "operator"; // operator
		case 22:
			return "alias"; // decorator (alias)
		default:
			return "";
		}
	}

	private String getDiagnosticStyle(DiagnosticSeverity severity) {
		switch (severity) {
		case Error:
			return "error";
		case Warning:
			return "warning";
		case Information:
			return "info";
		default:
			return "";
		}
	}

	// Getters for database objects
	public Set<String> getDatabaseNames() {
		return Collections.unmodifiableSet(databaseNames);
	}

	public Set<String> getTableNames() {
		return Collections.unmodifiableSet(tableNames);
	}

	public Set<String> getColumnNames() {
		return Collections.unmodifiableSet(columnNames);
	}

	public Set<String> getFunctionNames() {
		return Collections.unmodifiableSet(functionNames);
	}

	public Set<String> getEnumNames() {
		return Collections.unmodifiableSet(enumNames);
	}
}