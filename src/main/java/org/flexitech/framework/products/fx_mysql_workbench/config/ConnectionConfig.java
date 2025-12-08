package org.flexitech.framework.products.fx_mysql_workbench.config;

import java.io.Serializable;
import java.util.Objects;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ConnectionConfig implements Serializable {
	/**
	 * 
	 */
	private static final long serialVersionUID = 7473739059313588726L;
	private String id;
	private String name;
	private String host;
	private int port;
	private String username;
	private String password;
	private String database;
	private boolean useSSL;
	private boolean autoReconnect;
	private int timeout;

	// Constructors, getters, setters
	public ConnectionConfig() {
		this.port = 3306;
		this.useSSL = false;
		this.autoReconnect = true;
		this.timeout = 30;
	}

	public String getConnectionString() {
		if (database != null && !database.trim().isEmpty()) {
			// Connect to specific database
			return String.format("jdbc:mysql://%s:%d/%s", host, port, database);
		} else {
			// Connect to server without specific database
			return String.format("jdbc:mysql://%s:%d", host, port);
		}
	}

	public String getConnectionString(String customDatabase) {
		if (customDatabase != null && !customDatabase.trim().isEmpty()) {
			return String.format("jdbc:mysql://%s:%d/%s", host, port, customDatabase);
		} else {
			return getConnectionString();
		}
	}

	@Override
	public String toString() {
		if (database != null && !database.trim().isEmpty()) {
			return String.format("%s@%s:%d/%s", username, host, port, database);
		} else {
			return String.format("%s@%s:%d", username, host, port);
		}
	}
	
	@Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ConnectionConfig that = (ConnectionConfig) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

}