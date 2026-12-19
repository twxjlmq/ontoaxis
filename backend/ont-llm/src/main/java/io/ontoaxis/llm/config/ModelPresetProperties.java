package io.ontoaxis.llm.config;

import java.util.List;
import java.util.Map;

import io.ontoaxis.llm.integration.ModelEndpoint;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 服务端提供注册模板，运行时使用数据库中保存的连接。
 *
 * @param presets 可供管理者选择的服务商模板，不保存密钥
 * @author 乌草坡
 * @since 0.1.0
 */
@ConfigurationProperties("ontoaxis.aip")
public record ModelPresetProperties(Map<String, Preset> presets) {

	public ModelPresetProperties {
		presets = presets == null ? Map.of() : Map.copyOf(presets);
	}

	/** 模板仅用于注册与编辑，修改模板不会改变已保存的请求地址。 */
	public record Preset(String name, String endpoint, List<String> models) {
		public Preset {
			endpoint = ModelEndpoint.parse(endpoint).toASCIIString();
			models = models == null ? List.of() : List.copyOf(models);
		}
	}
}
