package org.example.services;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.example.AuthorizationResult;

import java.awt.Desktop;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class SpotifyAuthService {
    private static final String POOL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~";
    private final SecureRandom random = new SecureRandom();
    private static final int CODE_VERIFIER_LENGTH = 64;
    private static final String AUTHORIZATION_ENDPOINT = "https://accounts.spotify.com/authorize";
    private static final String SCOPE_PLAYLIST_MODIFY_PRIVATE = "playlist-modify-private";
    private static final int MAX_PORT_VALUE = 65535;
    private static final int MIN_PORT_VALUE = 0;
    private static final int HTTP_RESP_STATUS_BAD_REQUEST = 400;
    private static final int HTTP_RESPONSE_STATUS_OK = 200;

    private final String clientId;
    private final int callbackPort;
    private String state;
    private String codeVerifier;
    private HttpServer callbackServer;
    private String authorizationCode;
    private CountDownLatch authorizationLatch;
    private String authorizationError;
    private final Consumer<URI> browserLauncher;

    public SpotifyAuthService(String clientId, int callbackPort) {
        this(clientId, callbackPort, SpotifyAuthService::openBrowser);
    }

    public SpotifyAuthService(
            String clientId,
            int callbackPort,
            Consumer<URI> browserLauncher
    ) {
        if (callbackPort < MIN_PORT_VALUE || callbackPort > MAX_PORT_VALUE) {
            throw new IllegalArgumentException("Nieprawidłowy port callback.");
        }
        this.clientId = Objects.requireNonNull(clientId);
        this.callbackPort = callbackPort;
        this.browserLauncher = Objects.requireNonNull(browserLauncher);
    }

    public AuthorizationResult authorize() {
        try {
            authorizationCode = null;
            authorizationError = null;
            callbackServer = null;
            authorizationLatch = new CountDownLatch(1);
            state = generateState();
            codeVerifier = generateCodeVerifier();
            String codeChallenge = generateCodeChallenge(codeVerifier);

            startCallbackServer();

            URI authorizationUri = buildAuthorizationUri(codeChallenge);

            browserLauncher.accept(authorizationUri);

            boolean authorized = authorizationLatch.await(2, TimeUnit.MINUTES);
            if (!authorized) {
                throw new RuntimeException("Przekroczono czas oczekiwania na autoryzację Spotify.");
            }
            if (authorizationError != null) {
                throw new RuntimeException(authorizationError);
            }
            return new AuthorizationResult(authorizationCode, codeVerifier);
        } catch (IOException e) {
            throw new RuntimeException("Nie udało się uruchomić serwera callback.", e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Oczekiwanie na autoryzację zostało przerwane.", e);
        }
        finally {
            if (callbackServer != null) {
                callbackServer.stop(0);
            }
        }
    }

    private String generateCodeVerifier() {
        StringBuilder codeVerifier = new StringBuilder();

        for (int i = 0; i < CODE_VERIFIER_LENGTH; i++) {
            int index = random.nextInt(POOL.length());
            codeVerifier.append(POOL.charAt(index));
        }

        return codeVerifier.toString();
    }

    private String generateCodeChallenge(String codeVerifier) {
        try {
            byte[] codeVerBytes = codeVerifier.getBytes(StandardCharsets.US_ASCII);
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            byte[] digest = messageDigest.digest(codeVerBytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    private String generateState() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    private URI buildAuthorizationUri(String codeChallenge) {
        String query = String.join("&",
                "client_id=" + encode(clientId),
                "response_type=code",
                "redirect_uri=" + encode(buildRedirectUri()),
                "code_challenge_method=S256",
                "code_challenge=" + encode(codeChallenge),
                "state=" + encode(state),
                "scope=" + encode(SCOPE_PLAYLIST_MODIFY_PRIVATE)
        );

        return URI.create(AUTHORIZATION_ENDPOINT + "?" + query);
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static void openBrowser(URI authorizationUri) {
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                throw new RuntimeException("Otwarcie przeglądarki jest niedozwoloną operacją.");
            }
            Desktop.getDesktop().browse(authorizationUri);
        } catch (IOException e) {
            throw new RuntimeException("Nie udało się otworzyć autoryzacyjnego URL w przeglądarce.", e);
        }
    }

    private void startCallbackServer() throws IOException {
        callbackServer = HttpServer.create(
                new InetSocketAddress("127.0.0.1", callbackPort),
                0
        );

        callbackServer.createContext("/callback", this::handleCallback);
        callbackServer.start();
    }

    private void handleCallback(HttpExchange httpExchange) throws IOException {
        try {
            Map<String, String> queryParams = parseQueryParams(httpExchange.getRequestURI().getRawQuery());

            String returnedState = queryParams.get("state");
            if (!Objects.equals(state, returnedState)) {
                sendResponse(httpExchange, HTTP_RESP_STATUS_BAD_REQUEST, "Nieprawidłowy parametr stanu. Autoryzacja zakończona niepowodzeniem.");
                authorizationError = "Nieprawidłowy parametr state.";
                authorizationLatch.countDown();
                return;
            }

            String error = queryParams.get("error");
            if (error != null) {
                authorizationError = error;
                sendResponse(httpExchange, HTTP_RESP_STATUS_BAD_REQUEST, "Spotify odrzuciło autoryzację: " + error);
                authorizationLatch.countDown();
                return;
            }

            authorizationCode = queryParams.get("code");
            if (authorizationCode == null || authorizationCode.isBlank()) {
                sendResponse(httpExchange, HTTP_RESP_STATUS_BAD_REQUEST, "Nie otrzymano kodu autoryzacyjnego.");
                authorizationError = "Nie otrzymano kodu autoryzacyjnego.";
                authorizationLatch.countDown();
                return;
            }

            sendResponse(httpExchange, HTTP_RESPONSE_STATUS_OK, "Autoryzacja zakończona powodzeniem. Można zamknąć to okno.");
            authorizationLatch.countDown();
        } finally {
            httpExchange.close();
        }
    }


    private Map<String, String> parseQueryParams(String query) {
        Map<String, String> paramsMap = new HashMap<>();

        if (query == null || query.isBlank()) {
            return paramsMap;
        }

        String[] params = query.split("&");

        for (String param : params) {
            String[] entry = param.split("=", 2);

            if (entry.length == 2) {
                paramsMap.put(
                        URLDecoder.decode(entry[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(entry[1], StandardCharsets.UTF_8)
                );
            }
        }

        return paramsMap;
    }

    private void sendResponse(HttpExchange httpExchange, int statusCode, String message) throws IOException {
        byte[] response = message.getBytes(StandardCharsets.UTF_8);

        httpExchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        httpExchange.sendResponseHeaders(statusCode, response.length);

        try (OutputStream responseBody = httpExchange.getResponseBody()) {
            responseBody.write(response);
        }
    }

    private String buildRedirectUri() {
        int actualPort = callbackServer.getAddress().getPort();
        return "http://127.0.0.1:" + actualPort + "/callback";
    }
}