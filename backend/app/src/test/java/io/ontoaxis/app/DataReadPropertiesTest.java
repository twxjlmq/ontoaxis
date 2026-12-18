package io.ontoaxis.app;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.dataconnection.config.TrinoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证分批读取配置独立绑定和错误配置拒绝启动，避免调高总量后仍受下层旧常量限制。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class DataReadPropertiesTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withUserConfiguration(TrinoConfiguration.class);

	@Test
	void bindsAllReadBudgets() {
		this.runner
			.withPropertyValues("ontoaxis.data-read.max-rows=320000", "ontoaxis.data-read.batch-size=87",
					"ontoaxis.data-read.max-unique-values=640000", "ontoaxis.data-read.max-batch-characters=450000",
					"ontoaxis.data-read.max-pages=170", "ontoaxis.data-read.timeout-seconds=150")
			.run(context -> assertThat(context.getBean(DataReadProperties.class))
				.isEqualTo(new DataReadProperties(320000, 87, 640000, 450000, 170, 150)));
	}

	@Test
	void rejectsInvalidBoundsAndOverflowOfTruncationProbe() {
		for (var invalid : java.util.List.of("max-rows=0", "max-rows=2147483647", "batch-size=501",
				"max-unique-values=-1", "max-batch-characters=0", "max-pages=0", "timeout-seconds=0")) {
			this.runner.withPropertyValues("ontoaxis.data-read." + invalid)
				.run(context -> assertThat(context).hasFailed());
		}
	}

}
