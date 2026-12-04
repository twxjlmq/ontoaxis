package io.ontoaxis.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 本枢应用的唯一启动与装配入口。
 *
 * <p>
 * 扫描 io.ontoaxis 下的模块配置，将所有后端模块装配为一个应用。 骨架阶段由
 * {@link io.ontoaxis.platform.config.LoginSecurityConfiguration} 提供会话登录及默认拒绝未实现接口的安全链。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@SpringBootApplication(scanBasePackages = "io.ontoaxis")
public class OntoAxisApplication {

	/**
	 * 启动模块化单体应用。
	 * @param args 传给 Spring Boot 的命令行启动参数
	 */
	public static void main(String[] args) {
		SpringApplication.run(OntoAxisApplication.class, args);
	}

}
