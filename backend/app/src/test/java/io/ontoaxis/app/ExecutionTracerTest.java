package io.ontoaxis.app;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.ExecutionRecorder;
import io.ontoaxis.core.trace.ExecutionTracer;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.doThrow;

/**
 * 验证观测失败不会重复执行或泄漏上下文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ExecutionTracerTest {

	@Test
	void storageUnavailable() {
		var actor = new AuthenticatedIdentity("issuer", "subject", "name");
		var sink = mock(ExecutionRecorder.class);
		var parent = new ExecutionParentDTO("trace", "parent");
		when(sink.start(any())).thenReturn(parent).thenThrow(new IllegalStateException());
		doThrow(new IllegalStateException()).when(sink).finish(any(), any(), anyLong(), anyString(), any(), any());
		var tracer = new ExecutionTracer(List.of(sink));
		var count = new AtomicInteger();
		var failure = new IllegalArgumentException();
		assertThatThrownBy(() -> tracer.call(actor, "AGENT", "id", 1, "request", () -> {
			assertThat(ExecutionTracer.current(actor)).isEqualTo(parent);
			assertThat(ExecutionTracer.current(new AuthenticatedIdentity("other", "subject", "name"))).isNull();
			return tracer.call(actor, "FUNCTION", "child", 1, "request", () -> {
				count.incrementAndGet();
				assertThat(ExecutionTracer.current(actor)).isNull();
				throw failure;
			});
		})).isSameAs(failure);
		assertThat(count.get()).isOne();
		assertThat(ExecutionTracer.current(actor)).isNull();
	}

}
