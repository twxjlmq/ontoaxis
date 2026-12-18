package io.ontoaxis.aip.integration;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;

import io.ontoaxis.core.exception.BusinessException;
import org.apache.hc.client5.http.DnsResolver;

/**
 * 页面登记的地址限定到公网 HTTPS 服务和本机模型端口。连接时直接使用校验过的地址，避免 DNS 二次解析。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class ModelEndpoint implements DnsResolver {

	/** 仅做语法和静态地址校验，保存事务中不发起网络请求。 */
	public static URI parse(String value) {
		URI uri;
		try {
			uri = URI.create(value);
		}
		catch (IllegalArgumentException ex) {
			throw invalid();
		}
		if ("localhost".equalsIgnoreCase(uri.getHost()) && uri.getRawUserInfo() == null)
			uri = URI.create(value.replaceFirst("(?i)://localhost:", "://127.0.0.1:"));
		String host = uri.getHost();
		if (host == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
				|| !uri.toString().equals(uri.toASCIIString()) || !uri.normalize().equals(uri)
				|| !uri.getRawPath().matches("[A-Za-z0-9_./~-]*"))
			throw invalid();
		String base = uri.toString().replaceFirst("/+$", "");
		String path = uri.getPath().replaceFirst("/+$", "");
		if (path.isEmpty())
			uri = URI.create(base + "/v1/chat/completions");
		else if (path.endsWith("/v1"))
			uri = URI.create(base + "/chat/completions");
		else if (!path.endsWith("/chat/completions"))
			throw invalid();
		else
			uri = URI.create(base);
		if (uri.toASCIIString().length() > 1024)
			throw invalid();
		if ("127.0.0.1".equals(host) && "http".equalsIgnoreCase(uri.getScheme())
				&& (uri.getPort() == 11434 || uri.getPort() == 1234) && "/v1/chat/completions".equals(uri.getRawPath()))
			return uri;
		if (!"https".equalsIgnoreCase(uri.getScheme()) || (uri.getPort() != -1 && uri.getPort() != 443)
				|| host.startsWith("[") || !host.matches("(?i)[a-z0-9.-]+[.][a-z]{2,63}")
				|| host.toLowerCase(Locale.ROOT).endsWith(".localhost"))
			throw invalid();
		return uri;
	}

	private static BusinessException invalid() {
		return new BusinessException(422, "MODEL_ENDPOINT", "请使用完整的公网 HTTPS 模型接口地址，禁止包含凭据、查询参数或片段");
	}

	@Override
	public InetAddress[] resolve(String host) throws UnknownHostException {
		InetAddress[] addresses = InetAddress.getAllByName(host);
		if (!"127.0.0.1".equals(host)) {
			for (var address : addresses) {
				if (!isPublic(address))
					throw new UnknownHostException("模型服务解析到受限网络");
			}
		}
		return addresses;
	}

	@Override
	public String resolveCanonicalHostname(String host) {
		return host;
	}

	/** 排除保留、共享、回环、链路本地、元数据服务、文档网段和非全球单播地址。 */
	private boolean isPublic(InetAddress address) {
		if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
				|| address.isSiteLocalAddress() || address.isMulticastAddress())
			return false;
		byte[] ip = address.getAddress();
		int a = ip[0] & 255, b = ip[1] & 255, c = ip[2] & 255;
		if (ip.length == 16)
			return (a & 224) == 32 && !(a == 32 && (b == 2 || b == 1 && (c <= 1 || c == 13 && (ip[3] & 255) == 184)));
		return a > 0 && a < 224 && !(a == 100 && b >= 64 && b <= 127) && !(a == 192 && (b == 0 || b == 88 && c == 99))
				&& !(a == 198 && (b == 18 || b == 19 || b == 51 && c == 100)) && !(a == 203 && b == 0 && c == 113)
				&& !"168.63.129.16".equals(address.getHostAddress());
	}

}
