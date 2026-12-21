package demo.keycloak.ch08;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.OAuth2AccessToken;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

class CenterClientTest {
    @Test
    void distinguishesExpiredDeniedAndInvalidDecisions() throws Exception {
        check(401, "", BusinessException.Kind.LOGIN_REQUIRED);
        check(403, "", BusinessException.Kind.DENIED);
        check(200, "", BusinessException.Kind.UPSTREAM);
        check(200, "{}", BusinessException.Kind.UPSTREAM);
        check(
                200,
                "{\"app\":\"oa\",\"tenant\":1,\"subject\":\"demo\",\"rules\":{},\"menus\":[]}",
                BusinessException.Kind.UPSTREAM);
        check(
                200,
                "{\"app\":\"erp\",\"tenant\":2,\"subject\":\"demo\",\"rules\":{},\"menus\":[]}",
                BusinessException.Kind.UPSTREAM);
    }

    private void check(int status, String body, BusinessException.Kind expected) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/internal/context",
                exchange -> {
                    try (exchange) {
                        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                        exchange.getResponseHeaders().set("Content-Type", "application/json");
                        exchange.sendResponseHeaders(status, bytes.length);
                        exchange.getResponseBody().write(bytes);
                    }
                });
        server.start();
        try {
            var settings = mock(DemoApplication.Settings.class);
            when(settings.centerUrl())
                    .thenReturn("http://127.0.0.1:" + server.getAddress().getPort());
            when(settings.appCode()).thenReturn("erp");
            var authorized = mock(OAuth2AuthorizedClient.class);
            var now = Instant.now();
            when(authorized.getAccessToken())
                    .thenReturn(
                            new OAuth2AccessToken(
                                    OAuth2AccessToken.TokenType.BEARER,
                                    "fixture",
                                    now,
                                    now.plusSeconds(60)));
            var client = new CenterClient(settings, request -> authorized);
            var auth = new TestingAuthenticationToken("demo", "unused");
            var error = assertThrows(BusinessException.class, () -> client.authorize(auth, 1L));
            assertEquals(expected, error.kind);
        } finally {
            server.stop(0);
        }
    }
}
