package com.beautyshelf.productimage;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import org.apache.http.Header;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class HttpProductImageUrlVerifier implements ProductImageUrlVerifier {

    private static final int CONNECT_TIMEOUT_MILLIS = 3_000;
    private static final int READ_TIMEOUT_MILLIS = 5_000;
    private static final int MAX_REDIRECTS = 2;
    private static final int MAX_PROBE_BYTES = 4_096;
    private static final long MAX_DECLARED_IMAGE_BYTES = 10L * 1024L * 1024L;

    private final HostResolver hostResolver;
    private final ConnectionFactory connectionFactory;

    public HttpProductImageUrlVerifier() {
        this(InetAddress::getAllByName, new ApacheConnectionFactory());
    }

    HttpProductImageUrlVerifier(HostResolver hostResolver, ConnectionFactory connectionFactory) {
        this.hostResolver = hostResolver;
        this.connectionFactory = connectionFactory;
    }

    @Override
    public boolean isAccessibleImage(String imageUrl) {
        return verify(imageUrl).isValid();
    }

    @Override
    public ProductImageUrlVerificationResult verify(String imageUrl) {
        ParsedUri parsed = parseHttpUri(imageUrl);
        if (parsed.result() != ProductImageUrlVerificationResult.VALID) {
            return parsed.result();
        }
        URI current = parsed.uri();

        for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
            try {
                Destination destination = verifyPublicDestination(current);
                if (destination.result() != ProductImageUrlVerificationResult.VALID) {
                    return destination.result();
                }
                try (ImageResponse response = connectionFactory.open(current, destination.addresses())) {
                    int status = response.statusCode();

                    if (isRedirect(status)) {
                        if (redirectCount == MAX_REDIRECTS) {
                            return ProductImageUrlVerificationResult.TOO_MANY_REDIRECTS;
                        }
                        String location = response.header("Location");
                        ParsedUri redirect = parseHttpUri(StringUtils.hasText(location) ? current.resolve(location).toString() : null);
                        if (redirect.result() != ProductImageUrlVerificationResult.VALID) {
                            return ProductImageUrlVerificationResult.UNREACHABLE;
                        }
                        current = redirect.uri();
                        continue;
                    }
                    if (status < 200 || status >= 300) {
                        return ProductImageUrlVerificationResult.UNREACHABLE;
                    }

                    String contentType = response.contentType();
                    if (!StringUtils.hasText(contentType)
                        || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
                        return ProductImageUrlVerificationResult.NOT_IMAGE;
                    }
                    if (response.contentLength() > MAX_DECLARED_IMAGE_BYTES) {
                        return ProductImageUrlVerificationResult.TOO_LARGE;
                    }

                    try (InputStream input = response.inputStream()) {
                        if (input == null) {
                            return ProductImageUrlVerificationResult.UNREACHABLE;
                        }
                        byte[] buffer = new byte[1_024];
                        int totalRead = 0;
                        int read;
                        while (totalRead < MAX_PROBE_BYTES
                            && (read = input.read(buffer, 0, Math.min(buffer.length, MAX_PROBE_BYTES - totalRead))) >= 0) {
                            totalRead += read;
                        }
                        return totalRead > 0
                            ? ProductImageUrlVerificationResult.VALID
                            : ProductImageUrlVerificationResult.UNREACHABLE;
                    }
                }
            } catch (IOException | RuntimeException exception) {
                return ProductImageUrlVerificationResult.UNREACHABLE;
            }
        }
        return ProductImageUrlVerificationResult.TOO_MANY_REDIRECTS;
    }

    private ParsedUri parseHttpUri(String value) {
        if (!StringUtils.hasText(value)) {
            return new ParsedUri(null, ProductImageUrlVerificationResult.INVALID_PROTOCOL);
        }
        try {
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!(scheme.equals("http") || scheme.equals("https"))) {
                return new ParsedUri(null, ProductImageUrlVerificationResult.INVALID_PROTOCOL);
            }
            if (!StringUtils.hasText(uri.getHost()) || uri.getUserInfo() != null || !isAllowedPort(uri, scheme)) {
                return new ParsedUri(null, ProductImageUrlVerificationResult.BLOCKED_ADDRESS);
            }
            return new ParsedUri(uri, ProductImageUrlVerificationResult.VALID);
        } catch (IllegalArgumentException exception) {
            return new ParsedUri(null, ProductImageUrlVerificationResult.INVALID_PROTOCOL);
        }
    }

    private Destination verifyPublicDestination(URI uri) {
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.equals("localhost")
            || host.endsWith(".localhost")
            || host.endsWith(".local")
            || host.endsWith(".internal")
            || host.equals("metadata.google.internal")) {
            return new Destination(ProductImageUrlVerificationResult.BLOCKED_ADDRESS, null);
        }
        try {
            InetAddress[] addresses = hostResolver.resolve(host);
            if (addresses.length == 0) {
                return new Destination(ProductImageUrlVerificationResult.UNREACHABLE, null);
            }
            for (InetAddress address : addresses) {
                if (address == null
                    || address.isAnyLocalAddress()
                    || address.isLoopbackAddress()
                    || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress()
                    || address.isMulticastAddress()
                    || isUniqueLocalIpv6(address)
                    || isPrivateMappedIpv4(address)) {
                    return new Destination(ProductImageUrlVerificationResult.BLOCKED_ADDRESS, null);
                }
            }
            return new Destination(ProductImageUrlVerificationResult.VALID, addresses.clone());
        } catch (UnknownHostException exception) {
            return new Destination(ProductImageUrlVerificationResult.UNREACHABLE, null);
        }
    }

    private boolean isUniqueLocalIpv6(InetAddress address) {
        byte[] bytes = address.getAddress();
        return bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
    }

    private boolean isPrivateMappedIpv4(InetAddress address) throws UnknownHostException {
        byte[] bytes = address.getAddress();
        if (bytes.length != 16) {
            return false;
        }
        for (int i = 0; i < 10; i++) {
            if (bytes[i] != 0) {
                return false;
            }
        }
        if (bytes[10] != (byte) 0xff || bytes[11] != (byte) 0xff) {
            return false;
        }
        byte[] ipv4 = {bytes[12], bytes[13], bytes[14], bytes[15]};
        InetAddress mapped = InetAddress.getByAddress(ipv4);
        return mapped.isAnyLocalAddress() || mapped.isLoopbackAddress()
            || mapped.isLinkLocalAddress() || mapped.isSiteLocalAddress() || mapped.isMulticastAddress();
    }

    private boolean isAllowedPort(URI uri, String scheme) {
        int port = uri.getPort();
        return port == -1 || (scheme.equals("http") && port == 80) || (scheme.equals("https") && port == 443);
    }

    private boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }

    @FunctionalInterface
    interface HostResolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    @FunctionalInterface
    interface ConnectionFactory {
        ImageResponse open(URI uri, InetAddress[] addresses) throws IOException;
    }

    interface ImageResponse extends AutoCloseable {
        int statusCode();
        String header(String name);
        String contentType();
        long contentLength();
        InputStream inputStream() throws IOException;
        @Override void close() throws IOException;
    }

    static class ApacheConnectionFactory implements ConnectionFactory {
        @Override
        public ImageResponse open(URI uri, InetAddress[] addresses) throws IOException {
            RequestConfig config = RequestConfig.custom()
                .setConnectTimeout(CONNECT_TIMEOUT_MILLIS)
                .setSocketTimeout(READ_TIMEOUT_MILLIS)
                .setConnectionRequestTimeout(CONNECT_TIMEOUT_MILLIS)
                .build();
            CloseableHttpClient client = HttpClients.custom()
                .setDnsResolver(new PinnedDnsResolver(uri.getHost(), addresses))
                .setDefaultRequestConfig(config)
                .disableRedirectHandling()
                .disableAutomaticRetries()
                .disableCookieManagement()
                .disableContentCompression()
                .build();
            HttpGet request = new HttpGet(uri);
            request.setHeader("Accept", "image/*");
            request.setHeader("Range", "bytes=0-4095");
            request.setHeader("User-Agent", "BeautyShelfImageVerifier/1.0");
            try {
                return new ApacheImageResponse(client, client.execute(request));
            } catch (IOException | RuntimeException exception) {
                client.close();
                throw exception;
            }
        }
    }

    static class PinnedDnsResolver implements org.apache.http.conn.DnsResolver {
        private final String host;
        private final InetAddress[] addresses;

        PinnedDnsResolver(String host, InetAddress[] addresses) {
            this.host = host;
            this.addresses = addresses.clone();
        }

        @Override
        public InetAddress[] resolve(String requestedHost) throws UnknownHostException {
            if (!host.equalsIgnoreCase(requestedHost)) {
                throw new UnknownHostException("Unexpected image host");
            }
            return addresses.clone();
        }
    }

    private record ApacheImageResponse(CloseableHttpClient client, CloseableHttpResponse response) implements ImageResponse {
        @Override public int statusCode() { return response.getStatusLine().getStatusCode(); }
        @Override public String header(String name) {
            Header value = response.getFirstHeader(name);
            return value == null ? null : value.getValue();
        }
        @Override public String contentType() { return header("Content-Type"); }
        @Override public long contentLength() {
            return response.getEntity() == null ? -1 : response.getEntity().getContentLength();
        }
        @Override public InputStream inputStream() throws IOException {
            return response.getEntity() == null ? null : response.getEntity().getContent();
        }
        @Override public void close() throws IOException {
            try {
                response.close();
            } finally {
                client.close();
            }
        }
    }

    private record Destination(ProductImageUrlVerificationResult result, InetAddress[] addresses) {
    }

    private record ParsedUri(URI uri, ProductImageUrlVerificationResult result) {
    }
}
