package org.flexitech.framework.products.fx_mysql_workbench.ssh;

/**
 * Factory for creating SSH tunnel managers
 */
public class SSHTunnelFactory {

	private static SSHTunnelFactory instance;
	private final SSHTunnelPoolManager poolManager;

	private SSHTunnelFactory() {
		this.poolManager = new SSHTunnelPoolManager();
	}

	public static synchronized SSHTunnelFactory getInstance() {
		if (instance == null) {
			instance = new SSHTunnelFactory();
		}
		return instance;
	}

	/**
	 * Create a new SSH tunnel manager
	 */
	public SSHTunnelManager createTunnelManager(SSHConfig config) {
		return new SSHTunnelManagerImpl(config);
	}

	/**
	 * Get tunnel manager from pool
	 */
	public SSHTunnelManager getTunnelManager(SSHConfig config) {
		return poolManager.getTunnel(config);
	}

	/**
	 * Release tunnel manager back to pool
	 */
	public void releaseTunnelManager(SSHConfig config) {
		poolManager.releaseTunnel(config);
	}

	/**
	 * Test SSH connection
	 */
	public boolean testConnection(SSHConfig config) {
		return poolManager.testConnection(config);
	}

	/**
	 * Get pool statistics
	 */
	public java.util.Map<String, Object> getPoolStats() {
		return poolManager.getPoolStats();
	}

	/**
	 * Shutdown factory and clean up resources
	 */
	public void shutdown() {
		poolManager.shutdown();
	}
}
