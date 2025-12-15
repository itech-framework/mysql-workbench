package org.flexitech.framework.products.fx_mysql_workbench.common;

@FunctionalInterface
public interface QuadConsumer<T, U, V, W> {
void accept(T t, U u, V v, W w);
}