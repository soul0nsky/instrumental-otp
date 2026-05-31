package ru.mifi.otpguard.server;

import com.sun.net.httpserver.HttpExchange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class RequestRouterTest {

    private RequestRouter router;
    private AbstractEndpoint endpoint;

    @BeforeEach
    void setUp() {
        router = new RequestRouter();
        endpoint = mock(AbstractEndpoint.class);
    }

    @Test
    void resolve_exactPath_returnsEndpoint() {
        router.route("/api/login", endpoint);
        assertSame(endpoint, router.resolve("/api/login"));
    }

    @Test
    void resolve_prefixedPath_returnsEndpoint() {
        router.route("/api/admin/users", endpoint);
        assertSame(endpoint, router.resolve("/api/admin/users/42"));
    }

    @Test
    void resolve_pathWithQueryString_returnsEndpoint() {
        router.route("/api/register", endpoint);
        assertSame(endpoint, router.resolve("/api/register?foo=bar"));
    }

    @Test
    void resolve_unknownPath_returnsNull() {
        router.route("/api/login", endpoint);
        assertNull(router.resolve("/api/unknown"));
    }

    @Test
    void resolve_emptyRouter_returnsNull() {
        assertNull(router.resolve("/api/anything"));
    }

    @Test
    void resolve_multipleRoutes_matchesCorrectOne() {
        AbstractEndpoint loginEndpoint = mock(AbstractEndpoint.class);
        AbstractEndpoint usersEndpoint = mock(AbstractEndpoint.class);
        router.route("/api/login", loginEndpoint);
        router.route("/api/admin/users", usersEndpoint);

        assertSame(loginEndpoint, router.resolve("/api/login"));
        assertSame(usersEndpoint, router.resolve("/api/admin/users/5"));
    }
}
