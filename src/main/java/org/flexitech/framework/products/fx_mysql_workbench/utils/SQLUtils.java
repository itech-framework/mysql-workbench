package org.flexitech.framework.products.fx_mysql_workbench.utils;

import java.util.ArrayList;
import java.util.List;

public class SQLUtils {

	public static List<String> splitQueriesIntelligently(String query) {
		List<String> queries = new ArrayList<>();
		StringBuilder currentQuery = new StringBuilder();
		boolean inString = false;
		boolean inComment = false;
		char stringChar = '\0';

		for (int i = 0; i < query.length(); i++) {
			char c = query.charAt(i);
			char nextChar = i < query.length() - 1 ? query.charAt(i + 1) : '\0';

			if (!inString && c == '-' && nextChar == '-') {
				inComment = true;
				currentQuery.append(c);
				if (nextChar != '\0') {
					currentQuery.append(nextChar);
					i++; // Skip next char
				}
				continue;
			}

			// Handle multi-line comments
			if (!inString && c == '/' && nextChar == '*') {
				inComment = true;
				currentQuery.append(c);
				if (nextChar != '\0') {
					currentQuery.append(nextChar);
					i++;
				}
				continue;
			}

			// End multi-line comment
			if (inComment && c == '*' && nextChar == '/') {
				currentQuery.append(c);
				if (nextChar != '\0') {
					currentQuery.append(nextChar);
					i++; // Skip next char
				}
				inComment = false;
				continue;
			}

			if (inComment && c == '\n') {
				inComment = false;
			}

			if (inComment) {
				currentQuery.append(c);
				continue;
			}

			if ((c == '\'' || c == '"' || c == '`') && (i == 0 || query.charAt(i - 1) != '\\')) {
				if (!inString) {
					inString = true;
					stringChar = c;
				} else if (c == stringChar) {
					inString = false;
				}
			}

			currentQuery.append(c);

			if (c == ';' && !inString && !inComment) {
				String queryStr = currentQuery.toString().trim();
				if (!queryStr.isEmpty()) {
					queries.add(queryStr);
				}
				currentQuery = new StringBuilder();
			}
		}

		String lastQuery = currentQuery.toString().trim();
		if (!lastQuery.isEmpty()) {
			queries.add(lastQuery);
		}

		return queries;
	}
}
