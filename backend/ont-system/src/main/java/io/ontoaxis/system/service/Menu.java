package io.ontoaxis.system.service;

/**
 * 菜单展示配置与编辑版本。
 *
 * @param id 菜单稳定标识
 * @param parentId 父目录标识，根节点为空
 * @param kind DIRECTORY目录或ENTRY受控页面
 * @param name 显示名称
 * @param icon 受支持的图标编码
 * @param sortOrder 同级排序值
 * @param enabled 是否显示导航，不作为授权开关
 * @param entryCode 可信入口编码，目录为空
 * @param version 菜单编辑版本
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public record Menu(String id, String parentId, String kind, String name, String icon, int sortOrder, boolean enabled,
		String entryCode, int version) {
}
