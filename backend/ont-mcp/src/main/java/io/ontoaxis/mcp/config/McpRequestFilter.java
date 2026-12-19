package io.ontoaxis.mcp.config;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.access.AccessDeniedException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import io.ontoaxis.access.security.ExternalAuthentication;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 仅供外部安全链使用的 MCP 传输限制。拒绝浏览器来源、压缩正文和超长请求， 同步无状态模式不建立 GET 事件流。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class McpRequestFilter extends OncePerRequestFilter {

	private static final int MAX_BYTES = 64 * 1024;

	private final boolean enabled;

	private final AccessDeniedHandler denied;

	/**
	 * @param enabled 当前部署是否启用 MCP
	 * @param denied 应用统一的拒绝响应
	 */
	public McpRequestFilter(boolean enabled, AccessDeniedHandler denied) {
		this.denied = denied;
		this.enabled = enabled;
	}

	/** 授权匹配与请求校验都严格使用相同的原始路径。 */
	public static boolean endpoint(HttpServletRequest request) {
		return request.getRequestURI().equals(request.getContextPath() + "/mcp");
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !this.enabled || !endpoint(request);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (request.getHeader("Origin") != null) {
			denied.handle(request, response, new AccessDeniedException("MCP_ORIGIN_DENIED"));
			return;
		}
		if (!(SecurityContextHolder.getContext().getAuthentication() instanceof ExternalAuthentication external)
				|| !external.isAuthenticated()) {
			chain.doFilter(request, response);
			return;
		}
		if ("GET".equals(request.getMethod())) {
			response.setHeader("Allow", "POST");
			response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
			return;
		}
		if (!"POST".equals(request.getMethod())) {
			chain.doFilter(request, response);
			return;
		}
		if (request.getContentLengthLong() > MAX_BYTES) {
			response.setStatus(413);
			return;
		}
		String type = request.getContentType();
		if (type == null || !"application/json".equalsIgnoreCase(type.split(";", 2)[0].strip())
				|| request.getHeader("Content-Encoding") != null) {
			response.setStatus(HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE);
			return;
		}
		// 分块传输没有可靠的 Content-Length。交给 SDK 前检查实际字节数，超出即停止读取。
		byte[] body = request.getInputStream().readNBytes(MAX_BYTES + 1);
		if (body.length > MAX_BYTES) {
			response.setStatus(413);
			return;
		}
		chain.doFilter(new HttpServletRequestWrapper(request) {

			private final ServletInputStream stream = new BodyStream(body);

			@Override
			public ServletInputStream getInputStream() {
				return this.stream;
			}

			@Override
			public BufferedReader getReader() {
				return new BufferedReader(new InputStreamReader(this.stream, StandardCharsets.UTF_8));
			}

		}, response);
	}

	/** 只支持同步读取，保留 Servlet 输入流的单次消费语义。 */
	private static final class BodyStream extends ServletInputStream {

		private final ByteArrayInputStream bytes;

		private BodyStream(byte[] body) {
			this.bytes = new ByteArrayInputStream(body);
		}

		@Override
		public int read() {
			return this.bytes.read();
		}

		@Override
		public int read(byte[] buffer, int offset, int length) {
			return this.bytes.read(buffer, offset, length);
		}

		@Override
		public boolean isFinished() {
			return this.bytes.available() == 0;
		}

		@Override
		public boolean isReady() {
			return true;
		}

		@Override
		public void setReadListener(ReadListener listener) {
			throw new IllegalStateException("MCP 工具只允许同步请求");
		}

	}

}
