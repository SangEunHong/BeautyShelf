package com.beautyshelf.productimage;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class HttpProductImageUrlVerifier implements ProductImageUrlVerifier {

    private static final int CONNECT_TIMEOUT_MILLIS = 1_500;
    private static final int READ_TIMEOUT_MILLIS = 2_500;
    private static final int MAX_REDIRECTS = 2;
    private static final int MAX_PROBE_BYTES = 4_096;
    private static final long MAX_DECLARED_IMAGE_BYTES = 10L * 1024L * 1024L;

    private final HostResolver hostResolver;
    private final ConnectionFactory connectionFactory;

    public HttpProductImageUrlVerifier() {
        this(InetAddress::getAllByName, uri -> (HttpURLConnection) uri.toURL().openConnection());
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
            HttpURLConnection connection = null;
            try {
                ProductImageUrlVerificationResult destinationResult = verifyPublicDestination(current);
                if (destinationResult != ProductImageUrlVerificationResult.VALID) {
                    return destinationResult;
                }
                connection = connectionFactory.open(current);
                configure(connection);
                int status = connection.getResponseCode();

                if (isRedirect(status)) {
                    if (redirectCount == MAX_REDIRECTS) {
                        return ProductImageUrlVerificationResult.TOO_MANY_REDIRECTS;
                    }
                    String location = connection.getHeaderField("Location");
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

                String contentType = connection.getContentType();
                if (!StringUtils.hasText(contentType)
                    || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
                    return ProductImageUrlVerificationResult.NOT_IMAGE;
                }
                long contentLength = connection.getContentLengthLong();
                if (contentLength > MAX_DECLARED_IMAGE_BYTES) {
                    return ProductImageUrlVerificationResult.TOO_LARGE;
                }

                try (InputStream input = connection.getInputStream()) {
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
            } catch (IOException | RuntimeException exception) {
                return ProductImageUrlVerificationResult.UNREACHABLE;
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
        return ProductImageUrlVerificationResult.TOO_MANY_REDIRECTS;
    }

    private void configure(HttpURLConnection connection) throws IOException {
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
        connection.setReadTimeout(READ_TIMEOUT_MILLIS);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "image/*");
        connection.setRequestProperty("Range", "bytes=0-4095");
        connection.setRequestProperty("User-Agent", "BeautyShelfImageVerifier/1.0");
        connection.setUseCaches(false);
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

    private ProductImageUrlVerificationResult verifyPublicDestination(URI uri) {
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.equals("localhost")
            || host.endsWith(".localhost")
            || host.endsWith(".local")
            || host.endsWith(".internal")
            || host.equals("metadata.google.internal")) {
            return ProductImageUrlVerificationResult.BLOCKED_ADDRESS;
        }
        try {
            InetAddress[] addresses = hostResolver.resolve(host);
            if (addresses.length == 0) {
                return ProductImageUrlVerificationResult.UNREACHABLE;
            }
            for (InetAddress address : addresses) {
                if (address.isAnyLocalAddress()
                    || address.isLoopbackAddress()
                    || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress()
                    || address.isMulticastAddress()
                    || isUniqueLocalIpv6(address)) {
                    return ProductImageUrlVerificationResult.BLOCKED_ADDRESS;
                }
            }
            return ProductImageUrlVerificationResult.VALID;
        } catch (UnknownHostException exception) {
            return ProductImageUrlVerificationResult.UNREACHABLE;
        }
    }

    private boolean isUniqueLocalIpv6(InetAddress address) {
        byte[] bytes = address.getAddress();
        return bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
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
        HttpURLConnection open(URI uri) throws IOException;
    }

    private record ParsedUri(URI uri, ProductImageUrlVerificationResult result) {
    }
}
