package org.flexitech.framework.products.fx_mysql_workbench.services.data_storage;

import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.flexitech.framework.products.fx_mysql_workbench.config.ConnectionConfig;
import org.flexitech.framework.products.fx_mysql_workbench.utils.CommonUtils;

import io.github.itech_framework.core.annotations.components.levels.BusinessLogic;
import io.github.itech_framework.core.annotations.dependency.Use;
import io.github.itech_framework.core.storage.DataStorageService;
import io.github.itech_framework.core.utils.validator.CommonValidator;

@BusinessLogic
public class LocalDataStorageServiceImpl implements LocalDataService {
	
	private final Logger logger = LogManager.getLogger(getClass());
    
//    private static final String CONNECTIONS_KEY = "mysql_workbench_connections";
    private static final String CONNECTION_IDS_KEY = "mysql_workbench_connection_ids";
    
    @Use
    private DataStorageService dataStorageService;
    
    @Override
    public ConnectionConfig manageConnection(ConnectionConfig config) {
        ConnectionConfig conf;
        
        if (CommonValidator.validString(config.getId())) {
            conf = dataStorageService.load(config.getId(), ConnectionConfig.class);
            if (conf != null) {
                updateConnectionConfig(conf, config);
            } else {
                conf = config;
                if (!CommonValidator.validString(conf.getId())) {
                    conf.setId(CommonUtils.generateUniqueId());
                }
            }
        } else {
            conf = config;
            conf.setId(CommonUtils.generateUniqueId());
        }
        
        dataStorageService.save(conf.getId(), conf);
        
        updateConnectionIdsList(conf.getId());
        
        return conf;
    }
    
    @Override
    public List<ConnectionConfig> getAllConnections() {
        List<ConnectionConfig> connections = new ArrayList<>();
        
        List<String> connectionIds = getConnectionIds();
        
        if (connectionIds != null) {
            for (String id : connectionIds) {
                ConnectionConfig config = dataStorageService.load(id, ConnectionConfig.class);
                if (config != null) {
                    connections.add(config);
                }
            }
        }
        
        return connections;
    }
    
    @Override
    public void deleteConnection(String connectionId) {
    	logger.info("Deleting connection:: {}", connectionId);
        if (!CommonValidator.validString(connectionId)) {
            return;
        }
        dataStorageService.save(connectionId, null);
        logger.info("Connection deleted:: {}", connectionId);

        removeConnectionIdFromList(connectionId);
    }
    
    @Override
    public ConnectionConfig getConnectionById(String connectionId) {
        if (!CommonValidator.validString(connectionId)) {
            return null;
        }
        
        return dataStorageService.load(connectionId, ConnectionConfig.class);
    }
    
    @Override
    public void setLastUsedConnection(ConnectionConfig config) {
        if (config != null && CommonValidator.validString(config.getId())) {
            dataStorageService.save("last_used_connection_id", config.getId());
        }
    }
    
    @Override
    public ConnectionConfig getLastUsedConnection() {
        String lastUsedId = dataStorageService.load("last_used_connection_id", String.class);
        if (CommonValidator.validString(lastUsedId)) {
            return getConnectionById(lastUsedId);
        }
        return null;
    }
    
    @Override
    public void clearAllConnections() {
        // Get all connection IDs first
        List<String> connectionIds = getConnectionIds();
        
        if (connectionIds != null) {
            for (String id : connectionIds) {
                dataStorageService.save(id, null);
            }
        }
        
        dataStorageService.save(CONNECTION_IDS_KEY, null);
        dataStorageService.save("last_used_connection_id", null);
    }
    
    @Override
    public boolean connectionExists(String connectionId) {
        if (!CommonValidator.validString(connectionId)) {
            return false;
        }
        
        return dataStorageService.load(connectionId, ConnectionConfig.class) != null;
    }
    
    @Override
    public boolean connectionNameExists(String name) {
        if (!CommonValidator.validString(name)) {
            return false;
        }
        
        List<ConnectionConfig> connections = getAllConnections();
        for (ConnectionConfig config : connections) {
            if (config.getName() != null && config.getName().equalsIgnoreCase(name)) {
                return true;
            }
        }
        
        return false;
    }
    
    // Private helper methods
    
    private void updateConnectionConfig(ConnectionConfig existing, ConnectionConfig updated) {
        // Update all fields from updated to existing
        if (updated.getName() != null) {
            existing.setName(updated.getName());
        }
        if (updated.getHost() != null) {
            existing.setHost(updated.getHost());
        }
        if (updated.getPort() > 0) {
            existing.setPort(updated.getPort());
        }
        if (updated.getDatabase() != null) {
            existing.setDatabase(updated.getDatabase());
        }
        if (updated.getUsername() != null) {
            existing.setUsername(updated.getUsername());
        }
        if (updated.getPassword() != null) {
            existing.setPassword(updated.getPassword());
        }
        if (updated.getTimeout() > 0) {
            existing.setTimeout(updated.getTimeout());
        }
        existing.setUseSSL(updated.isUseSSL());
        existing.setAutoReconnect(updated.isAutoReconnect());
    }
    
    @SuppressWarnings("unchecked")
	private List<String> getConnectionIds() {
        List<String> connectionIds = dataStorageService.load(CONNECTION_IDS_KEY, List.class);
        if (connectionIds == null) {
            connectionIds = new ArrayList<>();
        }
        return connectionIds;
    }
    
    private void updateConnectionIdsList(String connectionId) {
        List<String> connectionIds = getConnectionIds();
        
        if (!connectionIds.contains(connectionId)) {
            connectionIds.add(connectionId);
            dataStorageService.save(CONNECTION_IDS_KEY, connectionIds);
        }
    }
    
    private void removeConnectionIdFromList(String connectionId) {
        List<String> connectionIds = getConnectionIds();
        
        if (connectionIds.remove(connectionId)) {
            dataStorageService.save(CONNECTION_IDS_KEY, connectionIds);
        }
    }
}
