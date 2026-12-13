package io.ontoaxis.app;

import io.ontoaxis.app.config.ApiCachingConfiguration;
import io.ontoaxis.web.controller.ApiExceptionHandler;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.core.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 使用实际app路径注册验证缓存策略及普通对象返回，不依赖业务数据库或身份平台。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = ApiCachingTest.TestConfiguration.class)
class ApiCachingTest {

	@Autowired
	private WebApplicationContext applicationContext;

	/**
	 * @throws Exception MVC执行失败
	 */
	@Test
	void appliesNoStoreToSuccessAndErrorWithinConfiguredPaths() throws Exception {
		var mvc = MockMvcBuilders.webAppContextSetup(this.applicationContext).build();
		for (String prefix : java.util.List.of("session", "access", "system")) {
			mvc.perform(get("/api/" + prefix + "/cache-test"))
				.andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(jsonPath("$.code").value(200));
		}
		mvc.perform(get("/api/system/cache-error"))
			.andExpect(status().isConflict())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.code").value(409));
	}

	/**
	 * @throws Exception MVC执行失败
	 */
	@Test
	void leavesOtherResourcesUntouched() throws Exception {
		var mvc = MockMvcBuilders.webAppContextSetup(this.applicationContext).build();
		mvc.perform(get("/assets/cache-test"))
			.andExpect(status().isOk())
			.andExpect(header().doesNotExist("Cache-Control"));
		mvc.perform(get("/api/other/cache-test"))
			.andExpect(status().isOk())
			.andExpect(header().doesNotExist("Cache-Control"));
	}

	/**
	 * @throws Exception MVC 框架错误映射执行失败
	 */
	@Test
	void keepsMvcStatusAndHeadersWithTheApplicationErrorFormat() throws Exception {
		var mvc = MockMvcBuilders.webAppContextSetup(this.applicationContext).build();
		mvc.perform(post("/api/system/cache-test"))
			.andExpect(status().isMethodNotAllowed())
			.andExpect(header().string("Allow", org.hamcrest.Matchers.containsString("GET")))
			.andExpect(jsonPath("$.code").value(405));
	}

	/**
	 * 独立装配实际MVC配置。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@Configuration(proxyBeanMethods = false)
	@EnableWebMvc
	@Import({ ApiCachingConfiguration.class, ApiExceptionHandler.class, TestController.class })
	static class TestConfiguration {

	}

	/**
	 * 返回普通对象及抛出业务异常的测试入口。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@RestController
	static class TestController {

		/**
		 * @return 普通成功对象
		 */
		@GetMapping({ "/api/session/cache-test", "/api/access/cache-test", "/api/system/cache-test",
				"/assets/cache-test", "/api/other/cache-test" })
		public BaseResponse success() {
			return BaseResponse.success();
		}

		/**
		 * @return 不会返回，模拟业务异常
		 */
		@GetMapping("/api/system/cache-error")
		public BaseResponse error() {
			throw new BusinessException(409, "CONFLICT", "版本冲突");
		}

	}

}
