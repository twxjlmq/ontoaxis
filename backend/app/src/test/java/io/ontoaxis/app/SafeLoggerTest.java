package io.ontoaxis.app;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import io.ontoaxis.app.config.LoggingInitializer;
import io.ontoaxis.core.util.SafeLogger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 在 SLF4J 事件边界核对过滤结果，包括参数数组和异常代理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class SafeLoggerTest {

	private final SafeLogger log = SafeLogger.getLogger(SafeLoggerTest.class);

	private final Logger backend = (Logger) LoggerFactory.getLogger(SafeLoggerTest.class);

	private final Level previous = backend.getLevel();

	private final ListAppender<ILoggingEvent> events = new ListAppender<>();

	/** 首个可见异常提供堆栈，不把异常消息、循环引用或被隐藏字段交给日志后端。 */
	@Test
	void includesFramesAndCausesWithoutRawMessages() {
		var root = new IllegalArgumentException("leakSample");
		var failure = new IllegalStateException("leakSample", root);
		root.initCause(failure);
		failure.addSuppressed(new java.io.IOException("leakSample"));
		this.log.error("请求失败 cause={} root={}", failure, root);
		var proxy = this.events.list.getLast().getThrowableProxy();
		assertThat(ThrowableProxyUtil.asString(proxy))
			.contains("java.lang.IllegalStateException", "SafeLoggerTest.includesFramesAndCausesWithoutRawMessages",
					"Caused by:", "java.lang.IllegalArgumentException", "Suppressed:", "java.io.IOException")
			.doesNotContain("leakSample");
		assertThat(proxy.getCause().getCause()).isNull();
		assertThat(failure.getCause()).isSameAs(root);
		this.log.warn("敏感参数 password={}", failure);
		assertThat(this.events.list.getLast().getThrowableProxy()).isNull();
	}

	@BeforeEach
	void capture() {
		this.backend.setLevel(Level.TRACE);
		this.events.start();
		this.backend.addAppender(this.events);
	}

	@AfterEach
	void restore() {
		SafeLogger.configureSensitiveFields(Set.of());
		this.backend.detachAppender(this.events);
		this.backend.setLevel(this.previous);
		this.events.stop();
		for (ILoggingEvent event : this.events.list) {
			assertThat(event.getLoggerName()).isEqualTo(SafeLoggerTest.class.getName());
			if (event.getThrowableProxy() != null)
				assertThat(ThrowableProxyUtil.asString(event.getThrowableProxy())).doesNotContain("leakSample",
						"123456", "jdbc:");
			assertThat(event.getMessage()).doesNotContain("leakSample", "123456");
			assertThat(event.getFormattedMessage()).doesNotContain("leakSample", "123456", "\r", "\n", "jdbc:");
			if (event.getArgumentArray() != null)
				assertThat(Arrays.toString(event.getArgumentArray())).doesNotContain("leakSample", "123456", "\r",
						"\n");
		}
	}

	@Test
	void protectsAllLevelsAndPreservesDiagnostics() {
		this.log.trace("分页 page={} password={} Authorization={}", 2, "leakSample", "Bearer leakSample");
		this.log.debug("认证 status={} apiKey={} sessionId={} pin={}", 401, "leakSample", "leakSample", 123456);
		this.log.info("完成 sourceId={} token={} 数据={}", "src-01", "leakSample", Map.of("password", "leakSample"));
		this.log.warn("拒绝 code={} reason={} cookie={}", "ACCESS_DENIED", "POLICY", "leakSample");
		this.log.error("远程失败 stage={} cause={}", "resource", new IllegalStateException("leakSample"));
		assertThat(this.events.list).extracting(ILoggingEvent::getLevel)
			.containsExactly(Level.TRACE, Level.DEBUG, Level.INFO, Level.WARN, Level.ERROR);
		assertThat(this.events.list).extracting(ILoggingEvent::getFormattedMessage)
			.containsExactly("分页 page=2 password=[REDACTED] Authorization=[REDACTED]",
					"认证 status=401 apiKey=[REDACTED] sessionId=[REDACTED] pin=[REDACTED]",
					"完成 sourceId=src-01 token=[REDACTED] 数据=[REDACTED]",
					"拒绝 code=ACCESS_DENIED reason=POLICY cookie=[REDACTED]",
					"远程失败 stage=resource cause=IllegalStateException");
	}

	@Test
	void masksUnknownObjectsAndUntrustedTextWithoutCallingToString() {
		Object payload = new Object() {
			@Override
			public String toString() {
				throw new AssertionError("不能格式化请求对象");
			}
		};
		Object[] params = { payload, "leakSample", "jdbc:postgresql://leakSample", "fake\r\nleakSample",
				"leakSample".repeat(50) };
		this.log.info("检查 stage={} {} catalog={} reason={} traceId={}", params);
		assertThat(params[1]).isEqualTo("leakSample");
		assertThat(this.events.list.getFirst().getFormattedMessage()).contains("[REDACTED]").doesNotContain("fake");
		this.log.error("写入失败", new RuntimeException("leakSample", new IllegalArgumentException("leakSample")));
		assertThat(this.events.list.getLast().getFormattedMessage()).contains("exceptionType=RuntimeException");
		assertThat(ThrowableProxyUtil.asString(this.events.list.getLast().getThrowableProxy()))
			.contains("java.lang.RuntimeException", "Caused by:", "java.lang.IllegalArgumentException");
		this.log.warn("用户 password=leakSample");
		this.log.warn("回调 access_code=leakSample");
		this.log.warn("回调 path?code=leakSample");
		this.log.warn("拒绝 stage=target code=INVALID_DATABASE_TARGET reason={}", "LOOPBACK_ADDRESS");
		assertThat(this.events.list.getLast().getFormattedMessage()).contains("code=INVALID_DATABASE_TARGET",
				"reason=LOOPBACK_ADDRESS");
		this.log.warn("伪造\nleakSample");
		this.log.warn("地址 origin={} code={}", "https://host.invalid/path?key=leakSample", "leakSample");
		this.log.debug("参数不匹配 stage={}", "ok", "leakSample");
		assertThat(this.events.list.getLast().getFormattedMessage()).contains("参数数量不符");
	}

	/** 新增普通字段不必修改工具类，同时保留常见复合凭据名的保护。 */
	@Test
	void logsNewFieldsAndMasksCredentials() {
		this.log.info("批处理 worker=primary batchName={} retry_count={} 进度={} committed={} rate={}", "月度 汇总", 2, "已完成",
				true, 0.75);
		assertThat(this.events.list.getLast().getFormattedMessage())
			.isEqualTo("批处理 worker=primary batchName=月度 汇总 retry_count=2 进度=已完成 committed=true rate=0.75");
		this.log.debug("请求 client_secret={} Access-Token={} X-Api-Key={} 数据库密码={} authType={} detail={}", "leakSample",
				"leakSample", "leakSample", "leakSample", "BASIC", "Bearer leakSample");
		assertThat(this.events.list.getLast().getFormattedMessage()).contains("authType=BASIC")
			.contains("client_secret=[REDACTED]", "Access-Token=[REDACTED]", "X-Api-Key=[REDACTED]",
					"数据库密码=[REDACTED]");
	}

	/** Spring Boot 自动加载注册的初始化器，环境变量通过项目配置传入。 */
	@Test
	void appliesConfiguredFieldsToExistingLoggers() {
		assertThat(new SpringApplication(SafeLoggerTest.class).getInitializers())
			.anyMatch(LoggingInitializer.class::isInstance);
		new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
			.withInitializer(new LoggingInitializer())
			.withPropertyValues("spring.config.location=classpath:/application.yaml",
					"ONTOAXIS_LOGGING_SENSITIVE_FIELDS=StaffId, customer.phone, 项目编号,stage")
			.run(context -> {
				assertThat(context).hasNotFailed();
				this.log.warn("访问 staff_id={} CUSTOMER-PHONE={} 项目编号={} password={} stage=leakSample worker={}", 123456,
						"leakSample", "leakSample", "leakSample", "reader");
				assertThat(this.events.list.getLast().getFormattedMessage()).isEqualTo(
						"访问 staff_id=[REDACTED] CUSTOMER-PHONE=[REDACTED] 项目编号=[REDACTED] password=[REDACTED] stage=[REDACTED] worker=reader");
			});
	}

	@Test
	void bindsListsAndRejectsInvalidRulesWithoutLosingExistingProtection() {
		new ApplicationContextRunner().withInitializer(new LoggingInitializer())
			.withPropertyValues("ontoaxis.logging.sensitive-fields[0]=trackingNo",
					"ontoaxis.logging.sensitive-fields[1]=orderId")
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThatThrownBy(() -> SafeLogger.configureSensitiveFields(Set.of("bad*name")))
					.isInstanceOf(IllegalArgumentException.class);
				this.log.trace("同步 tracking-no={} order.id={} orderIdCount={} token={}", "leakSample", 123456, 5,
						"leakSample");
				assertThat(this.events.list.getLast().getFormattedMessage())
					.isEqualTo("同步 tracking-no=[REDACTED] order.id=[REDACTED] orderIdCount=5 token=[REDACTED]");
			});
	}

	/** 启动开关控制现有记录器及固定标签，异常链和换行限制独立生效。 */
	@Test
	void switchesFieldMaskingForLocalDevelopment() {
		new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
			.withInitializer(new LoggingInitializer())
			.withPropertyValues("spring.config.location=classpath:/application.yaml",
					"ONTOAXIS_LOGGING_MASKING_ENABLED=false", "ontoaxis.logging.sensitive-fields=staffNo,stage")
			.run(context -> {
				assertThat(context).hasNotFailed();
				this.log.debug("调试 stage=test username={} staff_no={} cause={}", "reader", "E001",
						new IllegalStateException("leakSample"));
				assertThat(this.events.list.getLast().getFormattedMessage())
					.isEqualTo("调试 stage=test username=reader staff_no=E001 cause=IllegalStateException");
				assertThat(ThrowableProxyUtil.asString(this.events.list.getLast().getThrowableProxy()))
					.contains("java.lang.IllegalStateException", "SafeLoggerTest")
					.doesNotContain("leakSample");
				this.log.warn("输入 host={}", "localhost\r\nleakSample");
				assertThat(this.events.list.getLast().getFormattedMessage()).contains("host=[REDACTED]");
			});
		new ApplicationContextRunner().withInitializer(new LoggingInitializer())
			.withPropertyValues("ontoaxis.logging.sensitive-fields=staffNo,stage")
			.run(context -> {
				assertThat(context).hasNotFailed();
				this.log.debug("调试 stage=test username={} staff_no={}", "reader", "E001");
				assertThat(this.events.list.getLast().getFormattedMessage())
					.isEqualTo("调试 stage=[REDACTED] username=[REDACTED] staff_no=[REDACTED]");
			});
	}

	@Test
	void honorsOriginalCategoryLevel() {
		this.backend.setLevel(Level.WARN);
		this.log.debug("不输出 stage={}", "resource");
		this.log.log(org.slf4j.event.Level.WARN, "失败 status={}", 503);
		assertThat(this.events.list).singleElement()
			.extracting(ILoggingEvent::getFormattedMessage)
			.isEqualTo("失败 status=503");
	}

}
