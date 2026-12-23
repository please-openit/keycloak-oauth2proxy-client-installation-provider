package it.pleaseopen.clientinstallationprovider.oauth2proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.Set;
import java.util.stream.Stream;

import jakarta.ws.rs.core.Response;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.keycloak.authentication.ClientAuthenticator;
import org.keycloak.authentication.authenticators.client.ClientIdAndSecretAuthenticator;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.RealmModel;
import org.keycloak.protocol.ClientInstallationProvider;

class GenerateInstallationTest {

    private static final String SECRET = "my-secret";

    private final KeycloakSession session = mock(KeycloakSession.class);
    private final RealmModel realm = mock(RealmModel.class);
    private final ClientModel client = mock(ClientModel.class);

    /** Each provider with the keys it uses for the client id, the issuer URL and the client secret. */
    static Stream<Arguments> providers() {
        return Stream.of(
                Arguments.of(new Oauth2proxyClientInstallationProvider(),
                        "OAUTH2_PROXY_CLIENT_ID=", "OAUTH2_PROXY_OIDC_ISSUER_URL=", "OAUTH2_PROXY_CLIENT_SECRET="),
                Arguments.of(new Oauth2proxyConfigClientInstallationProvider(),
                        "client_id = ", "oidc_issuer_url = ", "client_secret = "));
    }

    @BeforeEach
    void setUp() {
        KeycloakSessionFactory sessionFactory = mock(KeycloakSessionFactory.class);
        when(session.getKeycloakSessionFactory()).thenReturn(sessionFactory);
        when(sessionFactory.getProviderFactory(ClientAuthenticator.class, ClientIdAndSecretAuthenticator.PROVIDER_ID))
                .thenReturn(new ClientIdAndSecretAuthenticator());

        when(realm.getName()).thenReturn("my-realm");
        when(client.getClientId()).thenReturn("my-client");
        when(client.getClientAuthenticatorType()).thenReturn(ClientIdAndSecretAuthenticator.PROVIDER_ID);
        when(client.getSecret()).thenReturn(SECRET);
        when(client.getRedirectUris()).thenReturn(Set.of());
    }

    @ParameterizedTest
    @MethodSource("providers")
    void includesSecret(ClientInstallationProvider provider, String clientId, String issuer, String secret) {
        String content = generate(provider, true);

        assertHasLine(content, clientId + "\"my-client\"");
        assertHasLine(content, issuer + "\"https://keycloak.example.com/realms/my-realm\"");
        assertHasLine(content, secret + "\"" + SECRET + "\"");
    }

    @ParameterizedTest
    @MethodSource("providers")
    void masksSecret(ClientInstallationProvider provider, String clientId, String issuer, String secret) {
        String content = generate(provider, false);

        assertFalse(content.contains(SECRET), content);
        assertHasLine(content, secret + "\"**********\"");
    }

    @ParameterizedTest
    @MethodSource("providers")
    void omitsSecretOfPublicClient(ClientInstallationProvider provider, String clientId, String issuer, String secret) {
        when(client.isPublicClient()).thenReturn(true);

        String content = generate(provider, true);

        assertTrue(content.lines().noneMatch(line -> line.startsWith(secret)), content);
    }

    private String generate(ClientInstallationProvider provider, boolean includeSecrets) {
        try (Response response = provider.generateInstallation(
                session, realm, client, URI.create("https://keycloak.example.com/"), includeSecrets)) {
            assertEquals(200, response.getStatus());
            return (String) response.getEntity();
        }
    }

    private static void assertHasLine(String content, String expected) {
        assertTrue(content.lines().anyMatch(expected::equals), () -> "Missing line " + expected + " in:\n" + content);
    }
}
