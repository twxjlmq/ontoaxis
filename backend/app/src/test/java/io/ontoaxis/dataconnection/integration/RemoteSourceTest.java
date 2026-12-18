package io.ontoaxis.dataconnection.integration;

import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Flow;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * 验证远程来源的授权回显保护、地址限制与流式接收边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class RemoteSourceTest {

	/**
	 * 禁止 JSON 转义和普通文档回显本次授权值。
	 */
	@Test
	void rejectsReflectedCredentials() {
		try (var client = new RemoteSourceClient(Set.of("docs.example"))) {
			var address = "https://docs.example/data";
			var auth = new RemoteAuthDTO(RemoteAuthType.CUSTOM, null, null, null, null,
					Map.of("X-Key", "private-value"));
			client.validateBase(address, auth);
			assertThatThrownBy(() -> client.validateBase(address + "?a=1", auth)).isInstanceOf(BusinessException.class);
			assertThatThrownBy(() -> client.validateBase("https://other.example", auth))
				.isInstanceOf(BusinessException.class);
			var request = HttpRequest.newBuilder(URI.create(address)).header("X-Key", "private-value").build();
			assertThatThrownBy(
					() -> client.rejectEcho(auth, request, "{\"value\":\"private\\u002dvalue\"}".getBytes(), true))
				.isInstanceOf(BusinessException.class);
			assertThatThrownBy(() -> client.rejectEcho(auth, request, "header private-value".getBytes(), false))
				.isInstanceOf(BusinessException.class);
			client.rejectEcho(auth, request, "{\"value\":\"example\"}".getBytes(), true);
		}
	}

	/**
	 * 不依赖长度头，在收到超限分块时即取消订阅。
	 */
	@Test
	void cancelsOversizedChunks() {
		var receiver = new RemoteBodySubscriber();
		var subscription = mock(Flow.Subscription.class);
		receiver.onSubscribe(subscription);
		receiver.onNext(List.of(ByteBuffer.allocate(4 * 1024 * 1024)));
		assertThat(receiver.exceeded()).isFalse();
		receiver.onNext(List.of(ByteBuffer.allocate(1)));
		verify(subscription).cancel();
		assertThat(receiver.exceeded()).isTrue();
		assertThat(receiver.getBody().toCompletableFuture().isCompletedExceptionally()).isTrue();
	}

}
