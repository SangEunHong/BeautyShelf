package com.beautyshelf.productimage;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import org.junit.jupiter.api.Test;

public class HttpProductImageUrlVerifierTest {

    @Test
    public void acceptsAReachableTwoHundredImageResponse() throws Exception {
        HttpProductImageUrlVerifier verifier = verifier(new FakeConnection(200, "image/jpeg", new byte[]{1, 2, 3}));

        assertThat(verifier.verify("https://images.example/product.jpg"))
            .isEqualTo(ProductImageUrlVerificationResult.VALID);
    }

    @Test
    public void distinguishesHtmlPagesFromUnreachableImages() throws Exception {
        HttpProductImageUrlVerifier nonImageVerifier = verifier(
            new FakeConnection(200, "text/html", "not an image".getBytes())
        );
        assertThat(nonImageVerifier.verify("https://images.example/product-page"))
            .isEqualTo(ProductImageUrlVerificationResult.NOT_IMAGE);

        HttpProductImageUrlVerifier unreachableVerifier = new HttpProductImageUrlVerifier(
            host -> new InetAddress[]{InetAddress.getByAddress(new byte[]{8, 8, 8, 8})},
            uri -> { throw new IOException("connection failed"); }
        );
        assertThat(unreachableVerifier.verify("https://images.example/product.jpg"))
            .isEqualTo(ProductImageUrlVerificationResult.UNREACHABLE);
    }

    @Test
    public void rejectsUnsupportedProtocols() {
        HttpProductImageUrlVerifier verifier = new HttpProductImageUrlVerifier();

        assertThat(verifier.verify("ftp://images.example/product.jpg"))
            .isEqualTo(ProductImageUrlVerificationResult.INVALID_PROTOCOL);
    }

    @Test
    public void rejectsPrivateAndMetadataDestinationsBeforeConnecting() throws Exception {
        int[] connectionAttempts = {0};
        HttpProductImageUrlVerifier verifier = new HttpProductImageUrlVerifier(
            host -> new InetAddress[]{InetAddress.getByAddress(new byte[]{127, 0, 0, 1})},
            uri -> {
                connectionAttempts[0]++;
                return new FakeConnection(200, "image/png", new byte[]{1});
            }
        );

        assertThat(verifier.verify("http://127.0.0.1/image.png"))
            .isEqualTo(ProductImageUrlVerificationResult.BLOCKED_ADDRESS);
        assertThat(verifier.verify("http://169.254.169.254/latest/meta-data"))
            .isEqualTo(ProductImageUrlVerificationResult.BLOCKED_ADDRESS);
        assertThat(connectionAttempts[0]).isZero();
    }

    @Test
    public void rejectsTooManyRedirects() throws Exception {
        FakeConnection redirect = new FakeConnection(302, "text/plain", new byte[0]);
        redirect.location = "https://images.example/next.jpg";
        HttpProductImageUrlVerifier verifier = verifier(redirect);

        assertThat(verifier.verify("https://images.example/start.jpg"))
            .isEqualTo(ProductImageUrlVerificationResult.TOO_MANY_REDIRECTS);
    }

    private HttpProductImageUrlVerifier verifier(FakeConnection connection) throws Exception {
        InetAddress publicAddress = InetAddress.getByAddress(new byte[]{8, 8, 8, 8});
        return new HttpProductImageUrlVerifier(host -> new InetAddress[]{publicAddress}, uri -> connection);
    }

    private static class FakeConnection extends HttpURLConnection {
        private final int status;
        private final String contentType;
        private final byte[] body;
        private String location;

        private FakeConnection(int status, String contentType, byte[] body) throws IOException {
            super(URI.create("https://images.example/test").toURL());
            this.status = status;
            this.contentType = contentType;
            this.body = body;
        }

        @Override public int getResponseCode() { return status; }
        @Override public String getContentType() { return contentType; }
        @Override public long getContentLengthLong() { return body.length; }
        @Override public String getHeaderField(String name) { return "Location".equalsIgnoreCase(name) ? location : null; }
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(body); }
        @Override public void disconnect() { }
        @Override public boolean usingProxy() { return false; }
        @Override public void connect() { }
    }
}
