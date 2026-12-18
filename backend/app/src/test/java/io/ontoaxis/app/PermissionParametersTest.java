package io.ontoaxis.app;

import java.lang.reflect.Method;
import java.util.List;
import java.util.stream.IntStream;

import io.ontoaxis.access.config.PermissionInterceptionConfiguration;
import io.ontoaxis.access.security.permission.PermissionParameterResolver;
import io.ontoaxis.basic.vo.MenuOperationVO;
import io.ontoaxis.basic.vo.SaveMenuVO;
import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.bind.annotation.PathVariable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证统一权限参数读取的明确命名、属性取值、边界及无操作策略注册装配。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class PermissionParametersTest {

	private final PermissionParameterResolver permissionParameterResolver = new PermissionParameterResolver();

	/** 增加无关参数或换位时仍按明确名称取目标。 */
	@Test
	void resolvesNamedParameterAndExplicitAliasWithoutPosition() throws Exception {
		Method method = Parameters.class.getMethod("reordered", String.class, String.class);
		assertThat(
				this.permissionParameterResolver.stringValue("#resourceId", method, new Object[] { "other", "target" }))
			.isEqualTo("target");
		assertThat(this.permissionParameterResolver.stringValue("#id", method, new Object[] { "other", "target" }))
			.isEqualTo("target");
	}

	/** 明确读取 record 属性与集合成员属性，不反射字段或猜测 VO 类型。 */
	@Test
	void resolvesRecordPropertiesAndBoundedCollectionPaths() throws Exception {
		Method method = Parameters.class.getMethod("nested", SaveMenuVO.class);
		var request = new SaveMenuVO("parent", "PAGE", "页面", "Menu", 1, true, "/test/page", "test:page:read",
				List.of(new MenuOperationVO("type", "删除", "test:page:delete", true, 1)));
		assertThat(this.permissionParameterResolver.stringValue("#command.parentId", method, new Object[] { request }))
			.isEqualTo("parent");
		assertThat(this.permissionParameterResolver.resolve("#command.operations[].permissionCode", method,
				new Object[] { request }))
			.containsExactly("test:page:delete");
	}

	/** 方法调用、类型访问、Bean 引用和猜测属性均拒绝。 */
	@Test
	void rejectsExecutableExpressionsAndUnknownProperties() throws Exception {
		Method method = Parameters.class.getMethod("nested", SaveMenuVO.class);
		var request = new SaveMenuVO(null, "DIRECTORY", "目录", "Menu", 0, true, null, null, List.of());
		for (String expression : List.of("#command.toString()", "T(java.lang.Runtime)", "@bean.read()", "#missing",
				"#command.class", "#command.missing")) {
			assertThatThrownBy(
					() -> this.permissionParameterResolver.resolve(expression, method, new Object[] { request }))
				.isInstanceOf(IllegalStateException.class);
		}
	}

	/** 规模、实参个数及别名歧义不能降级为猜测或放行。 */
	@Test
	void rejectsOversizedOrAmbiguousBindings() throws Exception {
		Method list = Parameters.class.getMethod("ids", List.class);
		assertThatThrownBy(() -> this.permissionParameterResolver.resolve("#ids[]", list,
				new Object[] { IntStream.range(0, 501).boxed().toList() }))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("上限");
		Method duplicate = Parameters.class.getMethod("duplicate", String.class, String.class);
		assertThatThrownBy(
				() -> this.permissionParameterResolver.stringValue("#target", duplicate, new Object[] { "a", "b" }))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("歧义");
		assertThatThrownBy(() -> this.permissionParameterResolver.resolve("#ids", list, new Object[] {}))
			.isInstanceOf(IllegalStateException.class);
	}

	/** 单独装配通用鉴权不需要预先注册所有业务操作。 */
	@Test
	void startsWithoutAnyBusinessOperationRegistry() {
		new ApplicationContextRunner().withUserConfiguration(PermissionInterceptionConfiguration.class)
			.withBean(io.ontoaxis.core.security.authorization.AuthorizationService.class,
					() -> org.mockito.Mockito.mock(io.ontoaxis.core.security.authorization.AuthorizationService.class))
			.withBean(io.ontoaxis.core.security.authorization.DataScopeService.class,
					() -> org.mockito.Mockito.mock(io.ontoaxis.core.security.authorization.DataScopeService.class))
			.run(context -> assertThat(context).hasNotFailed());
	}

	/**
	 * 仅提供具名参数元数据。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public static class Parameters {

		/**
		 * @param other 无关参数 @param id 目标
		 */
		public void reordered(String other, @PathVariable("resourceId") String id) {
		}

		/**
		 * @param command 嵌套请求
		 */
		public void nested(SaveMenuVO command) {
		}

		/**
		 * @param ids 有界集合
		 */
		public void ids(List<String> ids) {
		}

		/**
		 * @param first 错误别名 @param second 错误别名
		 */
		public void duplicate(@PathVariable("target") String first, @PathVariable("target") String second) {
		}

	}

}
