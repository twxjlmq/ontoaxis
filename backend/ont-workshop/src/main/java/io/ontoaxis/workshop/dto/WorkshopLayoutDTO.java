package io.ontoaxis.workshop.dto;

/**
 * 分区布局。
 *
 * @param parent 同页父分区标识，根分区为空
 * @param mode 展示方式
 * @param width 宽度，0 自适应或 120 至 1600 像素
 * @param height 高度，0 自适应或 120 至 1600 像素
 * @param side 抽屉所在侧
 * @param collapsible 允许折叠
 * @param collapsed 初始折叠状态
 * @param visibleWhen 可见条件的布尔变量标识，无条件为空
 * @param stateVariable 控制折叠或浮层打开状态的可写布尔变量标识，未绑定为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopLayoutDTO(String parent, String mode, int width, int height, String side, boolean collapsible,
		boolean collapsed, String visibleWhen, String stateVariable) {

}
