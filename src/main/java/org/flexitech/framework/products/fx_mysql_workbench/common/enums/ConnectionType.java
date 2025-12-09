package org.flexitech.framework.products.fx_mysql_workbench.common.enums;

import lombok.Getter;

@Getter
public enum ConnectionType {
	LOCALHOST(1, "Localhost"), TCP_OVER_SSH(2, "TCP/IP Over SSH");
	
	private final Integer code;
	private final String desc;
	
	ConnectionType(Integer i, String string) {
		code = i;
		desc = string;
	}
}
