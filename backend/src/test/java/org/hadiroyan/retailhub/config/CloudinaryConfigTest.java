package org.hadiroyan.retailhub.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.cloudinary.Cloudinary;
import com.sun.net.httpserver.HttpServer;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/** Uploads to a local server that answers with Brotli, as Cloudinary does. */
@QuarkusTest
class CloudinaryConfigTest {

    // Compressed beforehand: compressing here would load the native library and hide a missing load
    static final String UPLOADED = "iwyAeyJwdWJsaWNfaWQiOiJwcm9kdWN0cy8xIn0D"; // {"public_id":"products/1"}
    static final String REFUSED = "CxSAeyJlcnJvciI6eyJtZXNzYWdlIjoiSW52YWxpZCBTaWduYXR1cmUifX0D"; // {"error":{"message":"Invalid Signature"}}

    @Inject
    CloudinaryConfig config;

    @Test
    void should_read_a_brotli_response() throws IOException {
        assertEquals("products/1", upload(200, UPLOADED).get("public_id"));
    }

    @Test
    void should_report_the_error_in_a_brotli_response() {
        RuntimeException error = assertThrows(RuntimeException.class, () -> upload(401, REFUSED));

        assertEquals("Invalid Signature", error.getMessage());
    }

    private Map<?, ?> upload(int status, String brotliBody) throws IOException {
        byte[] body = Base64.getDecoder().decode(brotliBody);
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.getResponseHeaders().set("Content-Encoding", "br");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            Cloudinary cloudinary = config.cloudinary();
            cloudinary.config.uploadPrefix = "http://localhost:" + server.getAddress().getPort();
            return cloudinary.uploader().upload(new byte[] { 1 }, Map.of());
        } finally {
            server.stop(0);
        }
    }
}
