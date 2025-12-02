package org.flexitech.framework.products.fx_mysql_workbench.utils;

import java.util.UUID;

public class CommonUtils {
	public static String generateUniqueId() {
		return UUID.randomUUID().toString();
	}
}
