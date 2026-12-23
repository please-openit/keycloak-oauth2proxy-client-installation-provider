package it.pleaseopen.clientinstallationprovider.oauth2proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.keycloak.protocol.ClientInstallationProvider;

/**
 * Checks the compiled providers against the Keycloak API on the classpath.
 * Reflection is used because the compiler does not catch an API change when Maven reuses
 * classes compiled against another Keycloak version.
 */
class ClientInstallationProviderContractTest {

    static Stream<Class<?>> providers() {
        return Stream.of(Oauth2proxyClientInstallationProvider.class, Oauth2proxyConfigClientInstallationProvider.class);
    }

    @ParameterizedTest
    @MethodSource("providers")
    void implementsEveryAbstractMethod(Class<?> provider) throws NoSuchMethodException {
        for (Method method : ClientInstallationProvider.class.getMethods()) {
            Method resolved = provider.getMethod(method.getName(), method.getParameterTypes());
            assertFalse(Modifier.isAbstract(resolved.getModifiers()), () -> "Not implemented: " + method);
        }
    }

    @Test
    void providersAreRegistered() {
        Set<Class<?>> registered = ServiceLoader.load(ClientInstallationProvider.class).stream()
                .map(ServiceLoader.Provider::type)
                .filter(type -> type.getPackage().equals(getClass().getPackage()))
                .collect(Collectors.toSet());

        assertEquals(providers().collect(Collectors.toSet()), registered);
    }
}
