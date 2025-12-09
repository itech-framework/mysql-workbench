package org.flexitech.framework.products.fx_mysql_workbench.ssh;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SSHConfig {
    private String sshHost;
    private int sshPort = 22;
    private String sshUsername;
    private String sshPassword;
    private String sshKeyFile;
    private String sshKeyPassphrase;
    private String remoteHost;
    private int remotePort = 3306;
    private int localPort = 3307;
    private boolean useKeyFile = false;
    private int timeout = 30;
    private String knownHostsFile;
    private boolean strictHostKeyChecking = false;
    
    private int connectionPoolSize = 5;
    private long keepAliveInterval = 30000; // 30 seconds
}