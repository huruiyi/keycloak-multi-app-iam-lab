package demo.keycloak.ch08;

import demo.keycloak.ch08.DemoApplication.Settings;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
@Profile("!center")
class CenterClient {
    private final RestClient client;
    private final OAuth2AuthorizedClientManager authorizedClients;

    CenterClient(Settings settings, OAuth2AuthorizedClientManager authorizedClients) {
        this.client = httpClient(settings.centerUrl());
        this.authorizedClients = authorizedClients;
    }

    Decision authorize(Authentication authentication, Long tenantId) {
        var authorized = authorizedClients.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("keycloak")
                .principal(authentication).build());
        if (authorized == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "需要重新登录");
        }
        try {
            return client.get().uri(builder -> {
                        builder.path("/internal/context");
                        if (tenantId != null) {
                            builder.queryParam("tenantId", tenantId);
                        }
                        return builder.build();
                    })
                    .headers(headers -> headers.setBearerAuth(authorized.getAccessToken().getTokenValue()))
                    .retrieve().body(Decision.class);
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 401) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "登录已过期，请重新登录");
            }
            if (error.getStatusCode().value() == 403) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "用户中心拒绝访问");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "权限中心未返回有效决策", error);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "权限中心暂时无法访问", error);
        }
    }

    static RestClient httpClient(String baseUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }
}
