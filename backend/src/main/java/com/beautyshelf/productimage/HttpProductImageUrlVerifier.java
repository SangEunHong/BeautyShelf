package com.beautyshelf.productimage;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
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
        URI current = parsePublicHttpUri(imageUrl);
        if (current == null) {
            return false;
        }

        for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
            HttpURLConnection connection = null;
            try {
                if (!isPublicDestination(current)) {
                    return false;
                }
                connection = connectionFactory.open(current);
                configure(connection);
                int status = connection.getResponseCode();

                if (isRedirect(status)) {
                    if (redirectCount == MAX_REDIRECTS) {
                        return false;
                    }
                    String location = connection.getHeaderField("Location");
                    current = parsePublicHttpUri(StringUtils.hasText(location) ? current.resolve(location).toString() : null);
                    if (current == null) {
                        return false;
                    }
                    continue;
                }
                if (status < 200 || status >= 300) {
                    return false;
                }

                String contentType = connection.getContentType();
                if (!StringUtils.hasText(contentType)
                    || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
                    return false;
                }
                long contentLength = connection.getContentLengthLong();
                if (contentLength > MAX_DECLARED_IMAGE_BYTES) {
                    return false;
                }

                try (InputStream input = connection.getInputStream()) {
                    byte[] buffer = new byte[1_024];
                    int totalRead = 0;
                    int read;
                    while (totalRead < MAX_PROBE_BYTES
                        && (read = input.read(buffer, 0, Math.min(buffer.length, MAX_PROBE_BYTES - totalRead))) >= 0) {
                        totalRead += read;
                    }
                    return totalRead > 0;
                }
            } catch (IOException | RuntimeException exception) {
                return false;
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
        return false;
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

    private URI parsePublicHttpUri(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!(scheme.equals("http") || scheme.equals("https"))
                || !StringUtils.hasText(uri.getHost())
                || uri.getUserInfo() != null
                || !isAllowedPort(uri, scheme)) {
                return null;
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private boolean isAllowedPort(URI uri, String scheme) {
        int port = uri.getPort();
        return port == -1 || (scheme.equals("http") && port == 80) || (scheme.equals("https") && port == 443);
    }

    private boolean isPublicDestination(URI uri) {
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.equals("localhost")
            || host.endsWith(".localhost")
            || host.endsWith(".local")
            || host.endsWith(".internal")
            || host.equals("metadata.google.internal")) {
            return false;
        }

        try {
            InetAddress[] addresses = hostResolver.resolve(host);
            if (addresses.length == 0) {
                return false;
            }
            for (InetAddress address : addresses) {
                if (!isPublicAddress(address)) {
                    return false;
                }
            }
            return true;
        } catch (UnknownHostException exception) {
            return false;
        }
    }

    private boolean isPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
            || address.isLoopbackAddress()
            || address.isLinkLocalAddress()
            || address.isSiteLocalAddress()
            || address.isMulticastAddress()) {
            return false;
        }
        byte[] bytes = address.getAddress();
        return bytes.length != 16 || (bytes[0] & 0xFE) != 0xFC;
    }

    private boolean isRedirect(int status) {
        return status == HttpURLConnection.HTTP_MOVED_PERM
            || status == HttpURLConnection.HTTP_MOVED_TEMP
            || status == HttpURLConnection.HTTP_SEE_OTHER
            || status == 307
            || status == 308;
    }

    @FunctionalInterface
    interface HostResolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    @FunctionalInterface
    interface ConnectionFactory {
        HttpURLConnection open(URI uri) throws IOException;
    }
}