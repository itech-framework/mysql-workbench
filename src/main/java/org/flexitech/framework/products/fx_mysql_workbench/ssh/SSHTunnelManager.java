package org.flexitech.framework.products.fx_mysql_workbench.ssh;

import java.util.Map;

public interface SSHTunnelManager {
    
    /**
     * Establish SSH tunnel
     * @return true if tunnel established successfully
     */
    boolean connect();
    
    /**
     * Close SSH tunnel
     */
    void disconnect();
    
    /**
     * Check if SSH tunnel is active
     * @return true if tunnel is active
     */
    boolean isConnected();
    
    /**
     * Get the local port where MySQL is forwarded
     * @return local port number
     */
    int getLocalPort();
    
    /**
     * Test SSH connection without establishing tunnel
     * @return true if SSH connection can be established
     */
    boolean testConnection();
    
    /**
     * Get tunnel configuration
     * @return SSH configuration
     */
    SSHConfig getConfig();
    
    /**
     * Get tunnel status information
     * @return status map
     */
    Map<String, Object> getStatus();
}