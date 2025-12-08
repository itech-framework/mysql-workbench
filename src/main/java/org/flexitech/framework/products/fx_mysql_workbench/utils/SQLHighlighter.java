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

	// Public methods
	/*
	 * public StyleSpans<Collection<String>> highlight(String text, List<Diagnostic>
	 * diagnostics) { if (text == null || text.isEmpty()) { return
	 * StyleSpans.singleton(Collections.emptyList(), 0); }
	 * 
	 * // First apply database object highlighting StyleSpans<Collection<String>>
	 * dbObjectSpans = highlightDatabaseObjects(text);
	 * 
	 * // Then apply SQL syntax highlighting StyleSpans<Collection<String>>
	 * sqlSyntaxSpans = highlightSQLSyntax(text);
	 * 
	 * // Merge both spans StyleSpans<Collection<String>> mergedSpans =
	 * mergeStyleSpans(dbObjectSpans, sqlSyntaxSpans);
	 * 
	 * // Finally apply diagnostic highlighting if (diagnostics != null &&
	 * !diagnostics.isEmpty()) { mergedSpans = applyDiagnosticStyles(mergedSpans,
	 * text, diagnostics); }
	 * 
	 * return mergedSpans; }
	 */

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

	// Private helper methods
	private StyleSpans<Collection<String>> highlightDatabaseObjects(String text) {
		StyleSpansBuilder<Collection<String>> spansBuilder = new StyleSpansBuilder<>();
		int lastKwEnd = 0;

		// Highlight complex patterns: database.table, database.table.column,
		// table.column
		Matcher dbTableColMatcher = SQLConstants.DB_TABLE_COL_PATTERN.matcher(text);

		while (dbTableColMatcher.find()) {
			int start = dbTableColMatcher.start();
			int end = dbTableColMatcher.end();
			String fullMatch = text.substring(start, end);

			// Add unstyled text before this match
			spansBuilder.add(Collections.emptyList(), start - lastKwEnd);

			// Extract the parts considering backticks
			List<String> parts = new ArrayList<>();
			List<Integer> partStarts = new ArrayList<>();
			List<Integer> partEnds = new ArrayList<>();

			// Group indices for the pattern:
			// Group 1: backtick-quoted part 1
			// Group 2: unquoted part 1
			// Group 3: backtick-quoted part 2
			// Group 4: unquoted part 2
			// Group 5: backtick-quoted part 3
			// Group 6: unquoted part 3

			// Process first part
			if (dbTableColMatcher.group(1) != null) {
				parts.add(dbTableColMatcher.group(1));
				partStarts.add(dbTableColMatcher.start(1));
				partEnds.add(dbTableColMatcher.end(1));
			} else if (dbTableColMatcher.group(2) != null) {
				parts.add(dbTableColMatcher.group(2));
				partStarts.add(dbTableColMatcher.start(2));
				partEnds.add(dbTableColMatcher.end(2));
			}

			// Process second part
			if (dbTableColMatcher.group(3) != null) {
				parts.add(dbTableColMatcher.group(3));
				partStarts.add(dbTableColMatcher.start(3));
				partEnds.add(dbTableColMatcher.end(3));
			} else if (dbTableColMatcher.group(4) != null) {
				parts.add(dbTableColMatcher.group(4));
				partStarts.add(dbTableColMatcher.start(4));
				partEnds.add(dbTableColMatcher.end(4));
			}

			// Process third part (if exists)
			if (dbTableColMatcher.group(5) != null) {
				parts.add(dbTableColMatcher.group(5));
				partStarts.add(dbTableColMatcher.start(5));
				partEnds.add(dbTableColMatcher.end(5));
			} else if (dbTableColMatcher.group(6) != null) {
				parts.add(dbTableColMatcher.group(6));
				partStarts.add(dbTableColMatcher.start(6));
				partEnds.add(dbTableColMatcher.end(6));
			}

			// Determine styling based on context and known objects
			if (parts.size() == 3) {
				// database.table.column
				for (int i = 0; i < parts.size(); i++) {
					String styleClass = i == 0 ? "database" : i == 1 ? "table" : "column";
					spansBuilder.add(Collections.singleton(styleClass), partEnds.get(i) - partStarts.get(i));

					if (i < parts.size() - 1) {
						// Add the dot as operator
						int dotPos = partEnds.get(i);
						spansBuilder.add(Collections.singleton("operator"), 1);
					}
				}
			} else if (parts.size() == 2) {
				// Could be database.table OR table.column
				// Use known database/table names to decide
				String firstPart = parts.get(0);
				String secondPart = parts.get(1);

				if (isKnownDatabase(firstPart) || !isKnownTable(firstPart)) {
					// Treat as database.table if first part is a known database
					// OR if first part is not a known table
					spansBuilder.add(Collections.singleton("database"), partEnds.get(0) - partStarts.get(0));
					spansBuilder.add(Collections.singleton("operator"), 1); // dot
					spansBuilder.add(Collections.singleton("table"), partEnds.get(1) - partStarts.get(1));
				} else {
					// Treat as table.column
					spansBuilder.add(Collections.singleton("table"), partEnds.get(0) - partStarts.get(0));
					spansBuilder.add(Collections.singleton("operator"), 1); // dot
					spansBuilder.add(Collections.singleton("column"), partEnds.get(1) - partStarts.get(1));
				}
			}

			lastKwEnd = end;
		}

		// Now highlight individual identifiers that weren't part of complex patterns
		// This handles cases where we have just a table name or column name alone
		if (lastKwEnd < text.length()) {
			String remainingText = text.substring(lastKwEnd);
			Matcher identifierMatcher = SQLConstants.IDENTIFIER_PATTERN.matcher(remainingText);
			int offset = lastKwEnd;

			while (identifierMatcher.find()) {
				int start = identifierMatcher.start() + offset;
				int end = identifierMatcher.end() + offset;
				String identifier = identifierMatcher.group(1) != null ? identifierMatcher.group(1)
						: identifierMatcher.group(2);

				// Add unstyled text before this identifier
				spansBuilder.add(Collections.emptyList(), start - (offset));

				// Determine what type of identifier this is
				String styleClass = determineIdentifierType(identifier);
				if (!styleClass.isEmpty()) {
					spansBuilder.add(Collections.singleton(styleClass), end - start);
				} else {
					spansBuilder.add(Collections.emptyList(), end - start);
				}

				offset = end;
			}

			// Add any remaining unstyled text
			if (offset < text.length()) {
				spansBuilder.add(Collections.emptyList(), text.length() - offset);
			}
		}

		return spansBuilder.create();
	}

	private boolean isKnownDatabase(String name) {
		return databaseNames.contains(name.toLowerCase())
				|| databaseNames.stream().anyMatch(db -> db.equalsIgnoreCase(name));
	}

	private boolean isKnownTable(String name) {
		return tableNames.contains(name.toLowerCase())
				|| tableNames.stream().anyMatch(tbl -> tbl.equalsIgnoreCase(name));
	}

	private String determineIdentifierType(String identifier) {
		if (identifier == null || identifier.isEmpty())
			return "";

		String lowerId = identifier.toLowerCase();

		if (databaseNames.contains(lowerId) || databaseNames.stream().anyMatch(db -> db.equalsIgnoreCase(identifier))) {
			return "database";
		}

		if (tableNames.contains(lowerId) || tableNames.stream().anyMatch(tbl -> tbl.equalsIgnoreCase(identifier))) {
			return "table";
		}

		if (columnNames.contains(lowerId) || columnNames.stream().anyMatch(col -> col.equalsIgnoreCase(identifier))) {
			return "column";
		}

		return "";
	}
	
	public void extractDatabaseObjectsFromText(String sqlText) {
	    // Extract potential database/table names from SQL text
	    // This is a simple heuristic that can be expanded
	    Pattern fromPattern = Pattern.compile(
	        "(?i)\\bFROM\\s+(?:`([^`]+)`|([\\w]+))(?:\\.(?:`([^`]+)`|([\\w]+)))?",
	        Pattern.CASE_INSENSITIVE
	    );
	    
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
	    Pattern joinPattern = Pattern.compile(
	        "(?i)\\bJOIN\\s+(?:`([^`]+)`|([\\w]+))",
	        Pattern.CASE_INSENSITIVE
	    );
	    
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
	    
	    // Extract database/table names from the SQL text itself
	    extractDatabaseObjectsFromText(text);
	    
	    // First apply database object highlighting
	    StyleSpans<Collection<String>> dbObjectSpans = highlightDatabaseObjects(text);
	    
	    // Then apply SQL syntax highlighting
	    StyleSpans<Collection<String>> sqlSyntaxSpans = highlightSQLSyntax(text);
	    
	    // Merge both spans
	    StyleSpans<Collection<String>> mergedSpans = mergeStyleSpans(dbObjectSpans, sqlSyntaxSpans);
	    
	    // Finally apply diagnostic highlighting
	    if (diagnostics != null && !diagnostics.isEmpty()) {
	        mergedSpans = applyDiagnosticStyles(mergedSpans, text, diagnostics);
	    }
	    
	    return mergedSpans;
	}

	private StyleSpans<Collection<String>> highlightSQLSyntax(String text) {
		Matcher matcher = SQLConstants.SQL_PATTERN.matcher(text);
		int lastKwEnd = 0;
		StyleSpansBuilder<Collection<String>> spansBuilder = new StyleSpansBuilder<>();

		while (matcher.find()) {
			String styleClass = null;

			if (matcher.group("KEYWORD") != null) {
				styleClass = "keyword";
			} else if (matcher.group("FUNCTION") != null) {
				styleClass = "function";
			} else if (matcher.group("DATATYPE") != null) {
				styleClass = "datatype";
			} else if (matcher.group("JOIN") != null) {
				styleClass = "join";
			} else if (matcher.group("CONSTRAINT") != null) {
				styleClass = "constraint";
			} else if (matcher.group("CLAUSE") != null) {
				styleClass = "clause";
			} else if (matcher.group("OPERATOR") != null) {
				styleClass = "operator";
			} else if (matcher.group("STRING") != null) {
				styleClass = "string";
			} else if (matcher.group("NUMBER") != null) {
				styleClass = "number";
			} else if (matcher.group("COMMENT") != null) {
				styleClass = "comment";
			}

			if (styleClass != null) {
				// Add unstyled text before this match
				spansBuilder.add(Collections.emptyList(), matcher.start() - lastKwEnd);
				// Add styled text
				spansBuilder.add(Collections.singleton(styleClass), matcher.end() - matcher.start());
				lastKwEnd = matcher.end();
			}
		}

		// Add remaining unstyled text
		spansBuilder.add(Collections.emptyList(), text.length() - lastKwEnd);
		return spansBuilder.create();
	}

	private StyleSpans<Collection<String>> mergeStyleSpans(StyleSpans<Collection<String>> spans1,
			StyleSpans<Collection<String>> spans2) {

		if (spans1.length() == 0)
			return spans2;
		if (spans2.length() == 0)
			return spans1;

		// Ensure both spans cover the same text length
		int totalLength = Math.max(spans1.length(), spans2.length());

		StyleSpansBuilder<Collection<String>> builder = new StyleSpansBuilder<>();

		// Track current position and style accumulators
		int pos1 = 0, pos2 = 0;
		int index1 = 0, index2 = 0;

		while (pos1 < totalLength || pos2 < totalLength) {
			// Get current spans if available
			StyleSpan<Collection<String>> span1 = null;
			StyleSpan<Collection<String>> span2 = null;

			if (index1 < spans1.getSpanCount()) {
				span1 = spans1.getStyleSpan(index1);
			}
			if (index2 < spans2.getSpanCount()) {
				span2 = spans2.getStyleSpan(index2);
			}

			// Determine how much we can add in this iteration
			int segmentLength = Integer.MAX_VALUE;

			if (span1 != null) {
				int remaining1 = span1.getLength() - (pos1 - getSpanStartPosition(spans1, index1));
				segmentLength = Math.min(segmentLength, remaining1);
			}

			if (span2 != null) {
				int remaining2 = span2.getLength() - (pos2 - getSpanStartPosition(spans2, index2));
				segmentLength = Math.min(segmentLength, remaining2);
			}

			if (segmentLength == Integer.MAX_VALUE || segmentLength <= 0) {
				// No more content to add
				break;
			}

			// Combine styles from both spans at this position
			Set<String> combinedStyles = new HashSet<>();

			if (span1 != null && isPositionInSpan(pos1, span1, spans1, index1)) {
				combinedStyles.addAll(span1.getStyle());
			}

			if (span2 != null && isPositionInSpan(pos2, span2, spans2, index2)) {
				combinedStyles.addAll(span2.getStyle());
			}

			// Add the combined style segment
			builder.add(combinedStyles, segmentLength);

			// Advance positions
			pos1 += segmentLength;
			pos2 += segmentLength;

			// Move to next span if we've consumed the current one
			if (span1 != null && pos1 >= getSpanStartPosition(spans1, index1) + span1.getLength()) {
				index1++;
			}

			if (span2 != null && pos2 >= getSpanStartPosition(spans2, index2) + span2.getLength()) {
				index2++;
			}

			// Safety check to prevent infinite loop
			if (pos1 > totalLength && pos2 > totalLength) {
				break;
			}
		}

		return builder.create();
	}

	// Helper method to get the start position of a span at a given index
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

	private void updateDatabaseObjectPattern() {
	    long currentTime = System.currentTimeMillis();
	    if (currentTime - lastPatternUpdate < 1000) {
	        return;
	    }
	    
	    lastPatternUpdate = currentTime;
	    
	    // Build patterns for known objects
	    List<String> patterns = new ArrayList<>();
	    
	    if (!databaseNames.isEmpty()) {
	        String dbPattern = "(?<![\\w.])(" + 
	            String.join("|", quoteRegexNames(databaseNames)) + 
	            ")(?![\\w.])";
	        patterns.add(dbPattern);
	    }
	    
	    if (!tableNames.isEmpty()) {
	        String tablePattern = "(?<![\\w.])(" + 
	            String.join("|", quoteRegexNames(tableNames)) + 
	            ")(?![\\w.])";
	        patterns.add(tablePattern);
	    }
	    
	    if (!columnNames.isEmpty()) {
	        String columnPattern = "(?<![\\w.])(" + 
	            String.join("|", quoteRegexNames(columnNames)) + 
	            ")(?![\\w.])";
	        patterns.add(columnPattern);
	    }
	    
	    if (!patterns.isEmpty()) {
	        String patternString = String.join("|", patterns);
	        databaseObjectPattern = Pattern.compile(patternString, Pattern.CASE_INSENSITIVE);
	    }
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