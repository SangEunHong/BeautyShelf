package com.beautyshelf.productimage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

class HttpProductImageUrlVerifierTest {

    private static final InetAddress PUBLIC_ADDRESS = address(8, 8, 8, 8);
    private static final InetAddress PRIVATE_ADDRESS = address(10, 0, 0, 1);

    @Test
    void acceptsAReachablePublicHttpsImageResponse() {
        HttpProductImageUrlVerifier verifier = verifier(new FakeResponse(200, "image/jpeg", new byte[]{1, 2, 3}));

        assertThat(verifier.verify("https://images.example/product.jpg"))
            .isEqualTo(ProductImageUrlVerificationResult.VALID);
    }

    @Test
    void distinguishesHtmlPagesFromUnreachableImages() {
        assertThat(verifier(new FakeResponse(200, "text/html", "not an image".getBytes(StandardCharsets.UTF_8)))
            .verify("https://images.example/product-page"))
            .isEqualTo(ProductImageUrlVerificationResult.NOT_IMAGE);

        HttpProductImageUrlVerifier unreachableVerifier = new HttpProductImageUrlVerifier(
            host -> new InetAddress[]{PUBLIC_ADDRESS},
            (uri, addresses) -> { throw new IOException("connection failed"); }
        );
        assertThat(unreachableVerifier.verify("https://images.example/product.jpg"))
            .isEqualTo(ProductImageUrlVerificationResult.UNREACHABLE);
    }

    @Test
    void rejectsUnsupportedProtocols() {
        HttpProductImageUrlVerifier verifier = verifier(new FakeResponse(200, "image/png", new byte[]{1}));

        for (String scheme : List.of("ftp", "file", "jar", "data", "javascript")) {
            assertThat(verifier.verify(scheme + "://images.example/product.jpg"))
                .isEqualTo(ProductImageUrlVerificationResult.INVALID_PROTOCOL);
        }
    }

    @Test
    void blocksLocalAndPrivateAddressesBeforeConnecting() throws Exception {
        List<String> attemptedHosts = new ArrayList<>();
        HttpProductImageUrlVerifier verifier = new HttpProductImageUrlVerifier(
            host -> new InetAddress[]{InetAddress.getByName(host)},
            (uri, addresses) -> {
                attemptedHosts.add(uri.getHost());
                return new FakeResponse(200, "image/png", new byte[]{1});
            }
        );

        for (String url : List.of(
            "http://localhost/image.png", "http://127.0.0.1/image.png", "http://10.0.0.1/image.png",
            "http://172.16.0.1/image.png", "http://192.168.1.1/image.png",
            "http://169.254.169.254/latest/meta-data", "http://0.0.0.0/image.png",
            "http://224.0.0.1/image.png", "http://[::]/image.png", "http://[::1]/image.png",
            "http://[fe80::1]/image.png", "http://[fc00::1]/image.png",
            "http://[::ffff:127.0.0.1]/image.png", "http://[::ffff:10.0.0.1]/image.png"
        )) {
            assertThat(verifier.verify(url)).as(url)
                .isEqualTo(ProductImageUrlVerificationResult.BLOCKED_ADDRESS);
        }
        assertThat(attemptedHosts).isEmpty();
    }

    @Test
    void blocksPublicHostnameResolvingToPrivateAddress() {
        AtomicInteger connections = new AtomicInteger();
        HttpProductImageUrlVerifier verifier = new HttpProductImageUrlVerifier(
            host -> new InetAddress[]{PUBLIC_ADDRESS, PRIVATE_ADDRESS},
            (uri, addresses) -> {
                connections.incrementAndGet();
                return new FakeResponse(200, "image/png", new byte[]{1});
            }
        );

        assertThat(verifier.verify("https://images.example/product.png"))
            .isEqualTo(ProductImageUrlVerificationResult.BLOCKED_ADDRESS);
        assertThat(connections).hasValue(0);
    }

    @Test
    void pinsValidatedAddressAgainstDnsRebinding() throws Exception {
        AtomicInteger upstreamResolves = new AtomicInteger();
        HttpProductImageUrlVerifier.HostResolver changingDns = host ->
            new InetAddress[]{upstreamResolves.incrementAndGet() == 1 ? PUBLIC_ADDRESS : PRIVATE_ADDRESS};
        List<InetAddress> connectionAddresses = new ArrayList<>();
        HttpProductImageUrlVerifier verifier = new HttpProductImageUrlVerifier(
            changingDns,
            (uri, addresses) -> {
                HttpProductImageUrlVerifier.PinnedDnsResolver pinned =
                    new HttpProductImageUrlVerifier.PinnedDnsResolver(uri.getHost(), addresses);
                connectionAddresses.add(pinned.resolve(uri.getHost())[0]);
                connectionAddresses.add(pinned.resolve(uri.getHost())[0]);
                assertThatThrownBy(() -> pinned.resolve("other.example"))
                    .isInstanceOf(UnknownHostException.class);
                return new FakeResponse(200, "image/png", new byte[]{1});
            }
        );

        assertThat(verifier.verify("https://images.example/product.png"))
            .isEqualTo(ProductImageUrlVerificationResult.VALID);
        assertThat(upstreamResolves).hasValue(1);
        assertThat(connectionAddresses).containsExactly(PUBLIC_ADDRESS, PUBLIC_ADDRESS);
        assertThat(changingDns.resolve("images.example")).containsExactly(PRIVATE_ADDRESS);
    }

    @Test
    void apacheClientConnectsToPinnedAddressWhileKeepingOriginalHost() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        AtomicReference<String> hostHeader = new AtomicReference<>();
        server.createContext("/image", exchange -> {
            hostHeader.set(exchange.getRequestHeaders().getFirst("Host"));
            byte[] body = {1, 2, 3};
            exchange.getResponseHeaders().set("Content-Type", "image/png");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        try {
            URI fictitiousHost = URI.create("http://images.example:" + server.getAddress().getPort() + "/image");
            try (var response = new HttpProductImageUrlVerifier.ApacheConnectionFactory()
                .open(fictitiousHost, new InetAddress[]{InetAddress.getLoopbackAddress()})) {
                assertThat(response.statusCode()).isEqualTo(200);
                assertThat(response.contentType()).isEqualTo("image/png");
                assertThat(response.inputStream().read()).isEqualTo(1);
            }
            assertThat(hostHeader).hasValue("images.example:" + server.getAddress().getPort());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void blocksRedirectToPrivateDestination() {
        AtomicInteger connections = new AtomicInteger();
        FakeResponse redirect = new FakeResponse(302, "text/plain", new byte[0]);
        redirect.location = "http://127.0.0.1/private.png";
        HttpProductImageUrlVerifier verifier = new HttpProductImageUrlVerifier(
            host -> new InetAddress[]{host.equals("images.example") ? PUBLIC_ADDRESS : address(127, 0, 0, 1)},
            (uri, addresses) -> {
                connections.incrementAndGet();
                return redirect;
            }
        );

        assertThat(verifier.verify("https://images.example/start.jpg"))
            .isEqualTo(ProductImageUrlVerificationResult.BLOCKED_ADDRESS);
        assertThat(connections).hasValue(1);
    }

    @Test
    void followsPublicRedirectsButLimitsTheirNumber() {
        FakeResponse redirect = new FakeResponse(302, "text/plain", new byte[0]);
        redirect.location = "https://other.example/next.jpg";
        FakeResponse image = new FakeResponse(200, "image/jpeg", new byte[]{1});
        List<String> hosts = new ArrayList<>();
        HttpProductImageUrlVerifier verifier = new HttpProductImageUrlVerifier(
            host -> new InetAddress[]{PUBLIC_ADDRESS},
            (uri, addresses) -> {
                hosts.add(uri.getHost());
                return uri.getHost().equals("images.example") ? redirect : image;
            }
        );

        assertThat(verifier.verify("https://images.example/start.jpg"))
            .isEqualTo(ProductImageUrlVerificationResult.VALID);
        assertThat(hosts).containsExactly("images.example", "other.example");
        assertThat(verifier(redirect).verify("https://images.example/start.jpg"))
            .isEqualTo(ProductImageUrlVerificationResult.TOO_MANY_REDIRECTS);
    }

    private static HttpProductImageUrlVerifier verifier(FakeResponse response) {
        return new HttpProductImageUrlVerifier(
            host -> new InetAddress[]{PUBLIC_ADDRESS},
            (uri, addresses) -> response
        );
    }

    private static InetAddress address(int a, int b, int c, int d) {
        try {
            return InetAddress.getByAddress(new byte[]{(byte) a, (byte) b, (byte) c, (byte) d});
        } catch (UnknownHostException exception) {
            throw new IllegalArgumentException(exception);
        }
    }

    private static class FakeResponse implements HttpProductImageUrlVerifier.ImageResponse {
        private final int status;
        private final String contentType;
        private final byte[] body;
        private String location;

        private FakeResponse(int status, String contentType, byte[] body) {
            this.status = status;
            this.contentType = contentType;
            this.body = body;
        }

        @Override public int statusCode() { return status; }
        @Override public String header(String name) { return "Location".equalsIgnoreCase(name) ? location : null; }
        @Override public String contentType() { return contentType; }
        @Override public long contentLength() { return body.length; }
        @Override public InputStream inputStream() { return new ByteArrayInputStream(body); }
        @Override public void close() { }
    }
}
