package io.ontoaxis.app;

import java.util.Arrays;

import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.controller.ObjectGraphController;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.web.controller.ApiExceptionHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.aop.support.AopUtils;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 隔离容器中四个对象、三条当前关联组成单链，单线程、同一已授权负责人、同一三跳请求。 采样覆盖 MockMvc
 * 分派、入口授权、路径查询和响应序列化，不含网络、投影准备及客户端解析。 小样本用于观察执行通道与开销，不能作为生产容量或延迟目标的验收结论。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class GraphPerformanceFixtures {

	private static final SafeLogger LOG = SafeLogger.getLogger(GraphPerformanceFixtures.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final int WARMUPS = 5;

	private static final int SAMPLES = 40;

	/**
	 * 仅提供隔离测试的静态采样入口。
	 */
	private GraphPerformanceFixtures() {
	}

	/**
	 * 在投影追平前后分别执行，避免计入切换通道或重建投影的时间。
	 * @param context 已完成身份与权限初始化的上下文
	 * @param request 固定三跳请求
	 * @param plan 期望执行通道
	 * @param paths 已核验的 PostgreSQL 基准路径
	 */
	static void sample(AssertableApplicationContext context, GraphQueryDTO request, String plan, JsonNode paths) {
		if (!"true".equals(System.getenv("ONTOAXIS_TEST_PERFORMANCE")))
			return;
		var controller = context.getBean(ObjectGraphController.class);
		assertThat(AopUtils.isAopProxy(controller)).as("必须使用真实权限代理").isTrue();
		var mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiExceptionHandler()).build();
		assertThat(request.linkTypeIds()).hasSize(3);
		assertThat(paths.size()).isOne();
		assertThat(paths.at("/0/nodes").size()).isEqualTo(4);
		assertThat(paths.at("/0/edgeIds").size()).isEqualTo(3);
		var body = JSON.writeValueAsBytes(request);
		long[] times = new long[SAMPLES];
		for (int i = 0; i < WARMUPS; i++)
			query(mvc, body, plan, paths);
		for (int i = 0; i < SAMPLES; i++)
			times[i] = query(mvc, body, plan, paths);
		Arrays.sort(times);
		LOG.info(
				"隔离三跳查询采样 plan={} nodes={} edges={} paths={} pageSize={} concurrency={} warmups={} samples={} p50Ms={} p95Ms={} maxMs={}",
				plan, 4, 3, 1, request.pageSize(), 1, WARMUPS, SAMPLES, percentileMs(times, 50),
				percentileMs(times, 95), percentileMs(times, 100));
	}

	/**
	 * 每次都验证通道、总数和完整路径，降级或错误结果不能混入样本。
	 * @param mvc 已加载真实权限代理的测试入口
	 * @param body 固定的三跳请求正文
	 * @param plan 预期查询通道
	 * @param paths 已核验的 PostgreSQL 基准路径
	 * @return 服务端请求处理耗时，单位为纳秒
	 * @throws AssertionError 请求失败、通道变化或路径不一致
	 */
	private static long query(MockMvc mvc, byte[] body, String plan, JsonNode paths) {
		var request = post("/api/object/graph/paths").contentType(MediaType.APPLICATION_JSON).content(body);
		try {
			long start = System.nanoTime();
			var response = mvc.perform(request).andReturn().getResponse();
			long duration = System.nanoTime() - start;
			assertThat(response.getStatus()).isEqualTo(200);
			var result = JSON.readTree(response.getContentAsByteArray()).get("data");
			assertThat(result.get("plan").asString()).isEqualTo(plan);
			assertThat(result.get("total").asLong()).isOne();
			assertThat(result.get("paths")).isEqualTo(paths);
			return duration;
		}
		catch (Exception failure) {
			throw new AssertionError("三跳查询采样执行失败", failure);
		}
	}

	/**
	 * 按最近秩法取百分位数。
	 * @param sorted 按升序排列的非空纳秒样本
	 * @param percentile 从一到一百的百分位
	 * @return 对应耗时，单位为毫秒，四舍五入到微秒
	 */
	private static double percentileMs(long[] sorted, int percentile) {
		int rank = Math.ceilDiv(sorted.length * percentile, 100);
		return Math.round(sorted[rank - 1] / 1000.0) / 1000.0;
	}

}
