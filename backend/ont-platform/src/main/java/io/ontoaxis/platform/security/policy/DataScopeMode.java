package io.ontoaxis.platform.security.policy;

/**
 * 定义角色的数据可见范围，不授予任何功能操作权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum DataScopeMode {

	SELF, DEPARTMENT, DEPARTMENT_AND_DESCENDANTS, ALL, CUSTOM

}
