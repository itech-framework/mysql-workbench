package org.flexitech.framework.products.fx_mysql_workbench.ssh;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Manages a pool of SSH tunnels for multiple connections
 */
public class SSHTunnelPoolManager {

	private static final Logger logger = LogManager.getLogger(SSHTunnelPoolManager.class);

	private final Map<String, SSHTunnelManager> tunnelPool;
	private final ScheduledExecutorService maintenanceExecutor;
	private final long cleanupInterval = 60000;
	private final long idleTimeout = 300000;

	public SSHTunnelPoolManager() {
		this.tunnelPool = new ConcurrentHashMap<>();
		this.maintenanceExecutor = Executors.newScheduledThreadPool(1);
		startMaintenanceTask();
	}

	/**
	 * Get or create SSH tunnel for a configuration
	 */
	public SSHTunnelManager getTunnel(SSHConfig config) {
		String key = generateKey(config);

		return tunnelPool.computeIfAbsent(key, k -> {
			logger.debug("Creating new SSH tunnel for key: {}", key);
			return new SSHTunnelManagerImpl(config);
		});
	}

	/**
	 * Connect tunnel if not already connected
	 */
	public boolean ensureConnected(SSHConfig config) {
		SSHTunnelManager tunnel = getTunnel(config);
		if (!tunnel.isConnected()) {
			return tunnel.connect();
		}
		return true;
	}

	/**
	 * Disconnect and remove tunnel
	 */
	public void releaseTunnel(SSHConfig config) {
		String key = generateKey(config);
		SSHTunnelManager tunnel = tunnelPool.remove(key);
		if (tunnel != null) {
			tunnel.disconnect();
			if (tunnel instanceof SSHTunnelManagerImpl) {
				((SSHTunnelManagerImpl) tunnel).destroy();
			}
			logger.debug("Released SSH tunnel for key: {}", key);
		}
	}

	/**
	 * Generate unique key for tunnel configuration
	 */
	private String generateKey(SSHConfig config) {
		return String.format("%s@%s:%d->%s:%d", config.getSshUsername(), config.getSshHost(), config.getSshPort(),
				config.getRemoteHost(), config.getRemotePort());
	}

	/**
	 * Start maintenance task to clean up idle tunnels
	 */
	private void startMaintenanceTask() {
		maintenanceExecutor.scheduleAtFixedRate(() -> {
			try {
				cleanupIdleTunnels();
			} catch (Exception e) {
				logger.error("Error in SSH tunnel maintenance task", e);
			}
		}, cleanupInterval, cleanupInterval, TimeUnit.MILLISECONDS);
	}

	/**
	 * Clean up idle tunnels
	 */
	private void cleanupIdleTunnels() {
		long currentTime = System.currentTimeMillis();

		tunnelPool.entrySet().removeIf(entry -> {
			SSHTunnelManager tunnel = entry.getValue();

			if (!tunnel.isConnected()) {
				logger.debug("Removing disconnected tunnel: {}", entry.getKey());
				return true;
			}

			// Check idle time for connected tunnels
			Map<String, Object> status = tunnel.getStatus();
			long lastActivity = (long) status.getOrDefault("lastActivity", 0L);

			if (currentTime - lastActivity > idleTimeout) {
				logger.debug("Removing idle tunnel: {}", entry.getKey());
				tunnel.disconnect();
				return true;
			}

			return false;
		});
	}

	/**
	 * Get pool statistics
	 */
	public Map<String, Object> getPoolStats() {
		Map<String, Object> stats = new ConcurrentHashMap<>();
		stats.put("totalTunnels", tunnelPool.size());

		long connectedCount = tunnelPool.values().stream().filter(SSHTunnelManager::isConnected).count();
		stats.put("connectedTunnels", connectedCount);

		return stats;
	}

	/**
	 * Shutdown pool manager
	 */
	public void shutdown() {
		// Disconnect all tunnels
		tunnelPool.values().forEach(SSHTunnelManager::disconnect);
		tunnelPool.clear();

		// Shutdown executor
		maintenanceExecutor.shutdown();
		try {
			if (!maintenanceExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
				maintenanceExecutor.shutdownNow();
			}
		} catch (InterruptedException e) {
			maintenanceExecutor.shutdownNow();
			Thread.currentThread().interrupt();
		}
	}

	/**
	 * Test SSH connection for a configuration
	 */
	public boolean testConnection(SSHConfig config) {
		SSHTunnelManagerImpl testTunnel = new SSHTunnelManagerImpl(config);
		return testTunnel.testConnection();
	}
}