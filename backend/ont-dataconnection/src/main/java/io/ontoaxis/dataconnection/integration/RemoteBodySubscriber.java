package io.ontoaxis.dataconnection.integration;

import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;

/**
 * 限制资源响应体大小，分块传输和缺失长度头时也按实际接收字节数取消超限请求。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class RemoteBodySubscriber implements HttpResponse.BodySubscriber<byte[]> {

	private final HttpResponse.BodySubscriber<byte[]> body = HttpResponse.BodySubscribers.ofByteArray();

	private Flow.Subscription subscription;

	private long remaining = 4L * 1024 * 1024;

	/**
	 * @return 是否已因累计字节数超过上限取消接收
	 */
	boolean exceeded() {
		return remaining < 0;
	}

	@Override
	public CompletionStage<byte[]> getBody() {
		return body.getBody();
	}

	@Override
	public void onSubscribe(Flow.Subscription subscription) {
		this.subscription = subscription;
		body.onSubscribe(subscription);
	}

	@Override
	public void onNext(List<ByteBuffer> buffers) {
		for (var buffer : buffers) {
			remaining -= buffer.remaining();
			if (remaining < 0) {
				subscription.cancel();
				body.onError(new java.io.IOException("SOURCE_SIZE"));
				return;
			}
		}
		body.onNext(buffers);
	}

	@Override
	public void onComplete() {
		body.onComplete();
	}

	@Override
	public void onError(Throwable failure) {
		body.onError(failure);
	}

}
