package org.flexitech.framework.products.fx_mysql_workbench.common;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

public class SQLConstants {
	public static final String IDENTIFIER_REGEX = "(?:`[^`]*`|[a-zA-Z_][a-zA-Z0-9_]*)";

	public static final String[] SQL_KEYWORDS = { "SELECT", "FROM", "WHERE", "INSERT", "UPDATE", "DELETE", "CREATE",
			"ALTER", "DROP", "TABLE", "DATABASE", "INDEX", "VIEW", "TRIGGER", "PROCEDURE", "FUNCTION", "JOIN", "INNER",
			"LEFT", "RIGHT", "OUTER", "ON", "USING", "GROUP BY", "ORDER BY", "HAVING", "LIMIT", "OFFSET", "DISTINCT",
			"ALL", "AS", "AND", "OR", "NOT", "IN", "BETWEEN", "LIKE", "IS NULL", "IS NOT NULL", "UNION", "INTERSECT",
			"EXCEPT", "CASE", "WHEN", "THEN", "ELSE", "END", "VALUES", "SET", "INTO", "NULL", "TRUE", "FALSE",
			"PRIMARY KEY", "FOREIGN KEY", "REFERENCES", "CONSTRAINT", "UNIQUE", "CHECK", "DEFAULT", "AUTO_INCREMENT",
			"COMMENT", "ENGINE", "CHARSET", "COLLATE", "BEGIN", "COMMIT", "ROLLBACK", "SAVEPOINT", "TRANSACTION",
			"GRANT", "REVOKE", "PRIVILEGES" };

	public static final String[] SQL_FUNCTIONS = { "COUNT", "SUM", "AVG", "MIN", "MAX", "CONCAT", "UPPER", "LOWER",
			"SUBSTRING", "DATE", "NOW", "CURDATE", "CURTIME", "TIMESTAMP", "CAST", "CONVERT", "COALESCE", "IFNULL",
			"NULLIF", "ROUND", "TRUNCATE", "CEILING", "FLOOR", "ABS", "MOD", "POWER", "SQRT", "EXP", "LOG", "LOG10",
			"SIN", "COS", "TAN", "ASIN", "ACOS", "ATAN" };

	public static final String[] SQL_DATA_TYPES = { "INT", "INTEGER", "TINYINT", "SMALLINT", "MEDIUMINT", "BIGINT",
			"DECIMAL", "NUMERIC", "FLOAT", "DOUBLE", "REAL", "CHAR", "VARCHAR", "TEXT", "TINYTEXT", "MEDIUMTEXT",
			"LONGTEXT", "BINARY", "VARBINARY", "BLOB", "TINYBLOB", "MEDIUMBLOB", "LONGBLOB", "DATE", "TIME", "DATETIME",
			"TIMESTAMP", "YEAR", "ENUM", "SET", "JSON", "GEOMETRY" };

	public static final String[] SQL_CLAUSES = { "WHERE", "HAVING", "GROUP BY", "ORDER BY", "LIMIT", "OFFSET", "JOIN",
			"INNER JOIN", "LEFT JOIN", "RIGHT JOIN", "OUTER JOIN", "ON", "USING", "UNION", "INTERSECT", "EXCEPT" };

	public static final String[] SQL_JOINS = { "JOIN", "INNER", "LEFT", "RIGHT", "OUTER", "CROSS", "NATURAL", "SELF" };

	public static final String[] SQL_CONSTRAINTS = { "PRIMARY KEY", "FOREIGN KEY", "UNIQUE", "CHECK", "DEFAULT",
			"NOT NULL", "AUTO_INCREMENT", "PRIMARY", "FOREIGN", "CONSTRAINT", "REFERENCES" };

	// Operators pattern
	public static final String OPERATOR_PATTERN = "(?:<=|>=|<>|!=|<|>|=|\\+|\\-|\\*|/|%|\\|\\||&&|!|\\^|~|\\||&|<<|>>)";

	// Patterns
	public static final String KEYWORD_PATTERN = "\\b(?:" + String.join("|", SQL_KEYWORDS) + ")\\b";
	public static final String FUNCTION_PATTERN = "\\b(?:" + String.join("|", SQL_FUNCTIONS) + ")\\b";
	public static final String DATATYPE_PATTERN = "\\b(?:" + String.join("|", SQL_DATA_TYPES) + ")\\b";
	public static final String JOIN_PATTERN = "\\b(?:" + String.join("|", SQL_JOINS) + ")\\b";
	public static final String CONSTRAINT_PATTERN = "\\b(?:" + String.join("|", SQL_CONSTRAINTS) + ")\\b";
	public static final String CLAUSE_PATTERN = "\\b(?:" + String.join("|", SQL_CLAUSES) + ")\\b";
	public static final String STRING_PATTERN = "'([^'\\\\]|\\\\.)*'|\"([^\"\\\\]|\\\\.)*\"";
	public static final String NUMBER_PATTERN = "\\b\\d+\\.?\\d*\\b";
	public static final String COMMENT_PATTERN = "--[^\n]*|/\\*[^*]*\\*+(?:[^/*][^*]*\\*+)*/";

	public static final Pattern SQL_PATTERN = Pattern.compile("(?<KEYWORD>" + KEYWORD_PATTERN + ")" + "|(?<FUNCTION>"
			+ FUNCTION_PATTERN + ")" + "|(?<DATATYPE>" + DATATYPE_PATTERN + ")" + "|(?<JOIN>" + JOIN_PATTERN + ")"
			+ "|(?<CONSTRAINT>" + CONSTRAINT_PATTERN + ")" + "|(?<CLAUSE>" + CLAUSE_PATTERN + ")" + "|(?<OPERATOR>"
			+ OPERATOR_PATTERN + ")" + "|(?<STRING>" + STRING_PATTERN + ")" + "|(?<NUMBER>" + NUMBER_PATTERN + ")"
			+ "|(?<COMMENT>" + COMMENT_PATTERN + ")", Pattern.CASE_INSENSITIVE);

	public static final Pattern DB_TABLE_COL_PATTERN = Pattern.compile(
			// Matches: database.table, database.table.column, or table.column
			// Supports backticks for all parts
			"(?:`([^`]+)`|([\\w]+))(?:\\.(?:`([^`]+)`|([\\w]+)))(?:\\.(?:`([^`]+)`|([\\w]+)))?",
			Pattern.CASE_INSENSITIVE);

	// Also add a pattern for individual database/table/column detection
	public static final Pattern IDENTIFIER_PATTERN = Pattern.compile("\\b(?:`([^`]+)`|([\\w]+))\\b",
			Pattern.CASE_INSENSITIVE);

	public static final Map<String, String> STYLE_MAPPINGS;

	static {
		Map<String, String> map = new HashMap<>();
		map.put("KEYWORD", "keyword");
		map.put("FUNCTION", "function");
		map.put("DATATYPE", "datatype");
		map.put("JOIN", "join");
		map.put("CONSTRAINT", "constraint");
		map.put("CLAUSE", "clause");
		map.put("OPERATOR", "operator");
		map.put("STRING", "string");
		map.put("NUMBER", "number");
		map.put("COMMENT", "comment");
		STYLE_MAPPINGS = Collections.unmodifiableMap(map);
	}

}
