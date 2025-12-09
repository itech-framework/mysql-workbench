package org.flexitech.framework.products.fx_mysql_workbench.config;

import java.util.Objects;

import org.flexitech.framework.products.fx_mysql_workbench.ssh.SSHConfig;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ConnectionConfig {
    private String id;
    private String name;
    private String host;
    private int port = 3306;
    private String username;
    private String password;
    private String database;
    private boolean useSSL = false;
    private boolean autoReconnect = true;
    private int timeout = 30;
    
    // SSH Tunneling
    private boolean useSSHTunnel = false;
    private SSHConfig sshConfig;
    
    // Constructors
    public ConnectionConfig() {
        // Default constructor
    }
    
    // Copy constructor
    public ConnectionConfig(ConnectionConfig other) {
        this.id = other.id;
        this.name = other.name;
        this.host = other.host;
        this.port = other.port;
        this.username = other.username;
        this.password = other.password;
        this.database = other.database;
        this.useSSL = other.useSSL;
        this.autoReconnect = other.autoReconnect;
        this.timeout = other.timeout;
        this.useSSHTunnel = other.useSSHTunnel;
        if (other.sshConfig != null) {
            this.sshConfig = new SSHConfig();
            this.sshConfig.setSshHost(other.sshConfig.getSshHost());
            this.sshConfig.setSshPort(other.sshConfig.getSshPort());
            this.sshConfig.setSshUsername(other.sshConfig.getSshUsername());
            this.sshConfig.setSshPassword(other.sshConfig.getSshPassword());
            this.sshConfig.setSshKeyFile(other.sshConfig.getSshKeyFile());
            this.sshConfig.setSshKeyPassphrase(other.sshConfig.getSshKeyPassphrase());
            this.sshConfig.setRemoteHost(other.sshConfig.getRemoteHost());
            this.sshConfig.setRemotePort(other.sshConfig.getRemotePort());
            this.sshConfig.setLocalPort(other.sshConfig.getLocalPort());
            this.sshConfig.setUseKeyFile(other.sshConfig.isUseKeyFile());
            this.sshConfig.setTimeout(other.sshConfig.getTimeout());
        }
    }
    
    /**
     * Get MySQL connection host based on SSH tunnel configuration
     */
    public String getConnectionHost() {
        if (useSSHTunnel && sshConfig != null) {
            return "127.0.0.1";
        }
        return host;
    }
    
    /**
     * Get MySQL connection port based on SSH tunnel configuration
     */
    public int getConnectionPort() {
        if (useSSHTunnel && sshConfig != null) {
            return sshConfig.getLocalPort();
        }
        return port;
    }
    
    public String getConnectionString() {
        String connectionHost = getConnectionHost();
        int connectionPort = getConnectionPort();
        
        if (database != null && !database.trim().isEmpty()) {
            return String.format("jdbc:mysql://%s:%d/%s", connectionHost, connectionPort, database);
        } else {
            return String.format("jdbc:mysql://%s:%d", connectionHost, connectionPort);
        }
    }
    
    public String getConnectionString(String customDatabase) {
        String connectionHost = getConnectionHost();
        int connectionPort = getConnectionPort();
        
        if (customDatabase != null && !customDatabase.trim().isEmpty()) {
            return String.format("jdbc:mysql://%s:%d/%s", connectionHost, connectionPort, customDatabase);
        } else {
            return getConnectionString();
        }
    }
    
    @Override
    public String toString() {
        String connectionHost = getConnectionHost();
        int connectionPort = getConnectionPort();
        
        if (database != null && !database.trim().isEmpty()) {
            return String.format("%s@%s:%d/%s", username, connectionHost, connectionPort, database);
        } else {
            return String.format("%s@%s:%d", username, connectionHost, connectionPort);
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
    
    /**
     * Create SSH configuration from connection properties
     */
    public SSHConfig createSSHConfig() {
        SSHConfig sshConfig = new SSHConfig();
        sshConfig.setSshHost(this.host);
        sshConfig.setSshPort(22);
        sshConfig.setSshUsername(this.username);
        sshConfig.setSshPassword(this.password);
        sshConfig.setRemoteHost(this.host);
        sshConfig.setRemotePort(this.port);
        sshConfig.setLocalPort(3307);
        return sshConfig;
    }
}