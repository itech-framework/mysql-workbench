package org.flexitech.framework.products.fx_mysql_workbench.services.data_storage;

import java.util.List;

import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;

public interface LocalDataService {

	/**
	 * Save or update a connection configuration
	 * 
	 * @param config Connection configuration to save
	 * @return The saved connection configuration with updated ID
	 */
	ConnectionConfig manageConnection(ConnectionConfig config);

	/**
	 * Get all saved connection configurations
	 * 
	 * @return List of all connection configurations
	 */
	List<ConnectionConfig> getAllConnections();

	/**
	 * Delete a connection configuration by ID
	 * 
	 * @param connectionId ID of the connection to delete
	 */
	void deleteConnection(String connectionId);

	/**
	 * Get a connection configuration by ID
	 * 
	 * @param connectionId ID of the connection
	 * @return Connection configuration or null if not found
	 */
	ConnectionConfig getConnectionById(String connectionId);

	/**
	 * Set the last used connection
	 * 
	 * @param config Connection configuration that was last used
	 */
	void setLastUsedConnection(ConnectionConfig config);

	/**
	 * Get the last used connection
	 * 
	 * @return Last used connection or null if not set
	 */
	ConnectionConfig getLastUsedConnection();

	/**
	 * Clear all saved connections
	 */
	void clearAllConnections();

	/**
	 * Check if a connection exists by ID
	 * 
	 * @param connectionId ID to check
	 * @return true if connection exists
	 */
	boolean connectionExists(String connectionId);

	/**
	 * Check if a connection with the given name already exists
	 * 
	 * @param name Connection name to check
	 * @return true if a connection with this name exists
	 */
	boolean connectionNameExists(String name);
}
