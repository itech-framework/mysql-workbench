package org.flexitech.framework.products.fx_mysql_workbench.ssh;

import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;


public class SSHTunnelManagerImpl implements SSHTunnelManager {
    
    private static final Logger logger = LogManager.getLogger(SSHTunnelManagerImpl.class);
    
    private final SSHConfig config;
    private Session session;
    private boolean connected;
    private int assignedLocalPort;
    private JSch jsch;
    private long lastActivityTime;
    
    public SSHTunnelManagerImpl(SSHConfig config) {
        this.config = config;
        this.jsch = new JSch();
        this.connected = false;
        this.assignedLocalPort = config.getLocalPort();
        this.lastActivityTime = System.currentTimeMillis();
    }
    
    @Override
    public boolean connect() {
        try {
            if (connected) {
                logger.warn("SSH tunnel already connected");
                return true;
            }
            
            // Configure JSch
            configureJSch();
            
            // Create SSH session
            session = createSession();
            
            // Connect session
            session.connect(config.getTimeout() * 1000);
            
            // Set up port forwarding
            assignedLocalPort = setupPortForwarding();
            
            // Set up keep-alive
            setupKeepAlive();
            
            connected = true;
            lastActivityTime = System.currentTimeMillis();
            
            logger.info("SSH tunnel established: localhost:{} -> {}:{} via {}@{}:{}",
                    assignedLocalPort, config.getRemoteHost(), config.getRemotePort(),
                    config.getSshUsername(), config.getSshHost(), config.getSshPort());
            
            return true;
            
        } catch (JSchException e) {
            logger.error("Failed to establish SSH tunnel", e);
            disconnect();
            return false;
        } catch (Exception e) {
            logger.error("Unexpected error establishing SSH tunnel", e);
            disconnect();
            return false;
        }
    }
    
    private void configureJSch() throws JSchException {
        // Set known hosts file if specified
        if (config.getKnownHostsFile() != null && !config.getKnownHostsFile().isEmpty()) {
            File knownHosts = new File(config.getKnownHostsFile());
            if (knownHosts.exists()) {
                jsch.setKnownHosts(config.getKnownHostsFile());
            }
        }
        
        // Add identity if using key file
        if (config.isUseKeyFile() && config.getSshKeyFile() != null && !config.getSshKeyFile().isEmpty()) {
            if (config.getSshKeyPassphrase() != null && !config.getSshKeyPassphrase().isEmpty()) {
                jsch.addIdentity(config.getSshKeyFile(), config.getSshKeyPassphrase());
            } else {
                jsch.addIdentity(config.getSshKeyFile());
            }
        }
    }
    
    private Session createSession() throws JSchException {
        Session newSession = jsch.getSession(
                config.getSshUsername(),
                config.getSshHost(),
                config.getSshPort()
        );
        
        // Configure session properties
        Properties sessionConfig = new Properties();
        sessionConfig.put("StrictHostKeyChecking", 
                config.isStrictHostKeyChecking() ? "yes" : "no");
        
        // Authentication methods
		/*
		 * if (config.isUseKeyFile()) { sessionConfig.put("PreferredAuthentications",
		 * "publickey,password"); } else { sessionConfig.put("PreferredAuthentications",
		 * "password,publickey"); }
		 */
        sessionConfig.put("PreferredAuthentications", "publickey,keyboard-interactive,password");

        
        // Compression (optional)
        sessionConfig.put("compression.s2c", "none");
        sessionConfig.put("compression.c2s", "none");
        
        // Set configuration
        newSession.setConfig(sessionConfig);
        
        // Set password if not using key file or for fallback
        if (!config.isUseKeyFile() && config.getSshPassword() != null && !config.getSshPassword().isEmpty()) {
            newSession.setPassword(config.getSshPassword());
        }
        
        // Set connection timeout
        newSession.setTimeout(config.getTimeout() * 1000);
        
        return newSession;
    }
    
    private int setupPortForwarding() throws JSchException {
        // Find available port if default is busy
        int portToUse = config.getLocalPort();
        if (!isPortAvailable(portToUse)) {
            portToUse = findAvailablePort();
            logger.warn("Port {} is busy, using port {} instead", config.getLocalPort(), portToUse);
        }
        
        // Set up local port forwarding
        int assignedPort = session.setPortForwardingL(
                portToUse,
                config.getRemoteHost(),
                config.getRemotePort()
        );
        
        return assignedPort;
    }
    
    private void setupKeepAlive() throws JSchException {
        // Enable server alive interval
        session.setServerAliveInterval((int) config.getKeepAliveInterval());
        session.setServerAliveCountMax(3);
    }
    
    @Override
    public void disconnect() {
        if (session != null && session.isConnected()) {
            try {
                session.disconnect();
                logger.info("SSH tunnel disconnected");
            } catch (Exception e) {
                logger.warn("Error while disconnecting SSH tunnel", e);
            } finally {
                session = null;
                connected = false;
            }
        }
    }
    
    @Override
    public boolean isConnected() {
        return connected && session != null && session.isConnected();
    }
    
    @Override
    public int getLocalPort() {
        return assignedLocalPort;
    }
    
    @Override
    public boolean testConnection() {
        Session testSession = null;
        try {
            configureJSch();
            testSession = createSession();
            
            testSession.connect(5000);
            
            int testPort = findAvailablePort();
            testSession.setPortForwardingL(
                    testPort,
                    config.getRemoteHost(),
                    config.getRemotePort()
            );
            
            testSession.delPortForwardingL(testPort);
            
            logger.info("SSH connection test successful to {}@{}:{}",
                    config.getSshUsername(), config.getSshHost(), config.getSshPort());
            
            return true;
            
        } catch (JSchException e) {
            logger.error("SSH connection test failed", e);
            return false;
        } finally {
            if (testSession != null && testSession.isConnected()) {
                testSession.disconnect();
            }
        }
    }
    
    @Override
    public SSHConfig getConfig() {
        return config;
    }
    
    @Override
    public Map<String, Object> getStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("connected", isConnected());
        status.put("localPort", assignedLocalPort);
        status.put("sshHost", config.getSshHost());
        status.put("sshPort", config.getSshPort());
        status.put("remoteHost", config.getRemoteHost());
        status.put("remotePort", config.getRemotePort());
        status.put("lastActivity", lastActivityTime);
        status.put("uptime", connected ? System.currentTimeMillis() - lastActivityTime : 0);
        
        if (session != null) {
            status.put("sessionTimeout", session.getTimeout());
            status.put("serverAliveInterval", session.getServerAliveInterval());
        }
        
        return status;
    }
    
    /**
     * Check if a port is available
     */
    private boolean isPortAvailable(int port) {
        try (ServerSocket socket = new ServerSocket(port)) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }
    
    /**
     * Find an available port
     */
    private int findAvailablePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            // Fallback to default if no port found
            return 3307 + (int)(Math.random() * 1000);
        }
    }
    
    /**
     * Update last activity time
     */
    public void updateActivity() {
        this.lastActivityTime = System.currentTimeMillis();
    }
    
    /**
     * Get session for custom operations
     */
    public Session getSession() {
        return session;
    }
    
    /**
     * Execute command through SSH tunnel
     */
    public String executeCommand(String command) throws JSchException, IOException {
        if (!isConnected()) {
            throw new IllegalStateException("SSH tunnel not connected");
        }
        
        ChannelExec channel = null;
        try {
            channel = (ChannelExec) session.openChannel("exec");
            channel.setCommand(command);
            channel.connect();
            
            // Read output
            java.io.InputStream in = channel.getInputStream();
            java.io.InputStream err = channel.getErrStream();
            
            StringBuilder output = new StringBuilder();
            byte[] buffer = new byte[1024];
            while (true) {
                while (in.available() > 0) {
                    int len = in.read(buffer, 0, 1024);
                    if (len < 0) break;
                    output.append(new String(buffer, 0, len));
                }
                
                while (err.available() > 0) {
                    int len = err.read(buffer, 0, 1024);
                    if (len < 0) break;
                    output.append("[ERROR] ").append(new String(buffer, 0, len));
                }
                
                if (channel.isClosed()) {
                    if (in.available() > 0 || err.available() > 0) continue;
                    break;
                }
                
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            
            channel.disconnect();
            return output.toString();
            
        } finally {
            if (channel != null && !channel.isClosed()) {
                channel.disconnect();
            }
        }
    }
    
    /**
     * Clean up resources
     */
    public void destroy() {
        disconnect();
        jsch = null;
    }
}
