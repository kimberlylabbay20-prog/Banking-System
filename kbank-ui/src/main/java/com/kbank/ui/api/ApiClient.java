package com.kbank.ui.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.kbank.ui.model.AccountBalance;
import com.kbank.ui.model.AdminAccount;
import com.kbank.ui.model.AdminCustomer;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.model.CustomerProfileUpdate;
import com.kbank.ui.model.KycSession;
import com.kbank.ui.model.LoginResult;
import com.kbank.ui.model.RegistrationRequest;
import com.kbank.ui.model.TransactionPage;
import com.kbank.ui.model.TransferResult;
import com.kbank.ui.model.UserSession;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Centralized HTTP client for the MERIDIAN REST backend.
 * <p>
 * All HTTP work for the UI happens here: request/response plumbing, the
 * {@code Authorization: Bearer ...} header, timeouts and safe error handling.
 * UI classes never make raw HTTP calls and never see the transport details.
 */
public final class ApiClient {

    public static final String DEFAULT_BASE_URL = "http://localhost:8080";
    private static final String ENV_BASE_URL = "MERIDIAN_API_BASE_URL";
    private static final String PROP_BASE_URL = "meridian.api.baseUrl";
    private static final String CONFIG_FILE = "meridian-client.properties";

    private static final TypeReference<List<AdminCustomer>> CUSTOMER_LIST =
            new TypeReference<>() { };
    private static final TypeReference<List<AdminAccount>> ACCOUNT_LIST =
            new TypeReference<>() { };
    private static final TypeReference<List<CustomerAccount>> MY_ACCOUNT_LIST =
            new TypeReference<>() { };

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(25);

    private final HttpClient http;
    private final String baseUrl;

    public ApiClient(String baseUrl) {
        this.baseUrl = normalizeBaseUrl(baseUrl);
        this.http = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
    }

    public static ApiClient withDefault() {
        return new ApiClient(resolveBaseUrl());
    }

    /**
     * Resolves the backend base URL without hardcoding production secrets/URLs.
     * Precedence: system property -> environment variable -> config file next to app
     * -> user-home config file -> local default.
     */
    public static String resolveBaseUrl() {
        String fromProperty = System.getProperty(PROP_BASE_URL);
        if (hasText(fromProperty)) {
            return normalizeBaseUrl(fromProperty);
        }
        String fromEnv = System.getenv(ENV_BASE_URL);
        if (hasText(fromEnv)) {
            return normalizeBaseUrl(fromEnv);
        }
        String fromFile = readBaseUrlFromConfig(Path.of(CONFIG_FILE));
        if (hasText(fromFile)) {
            return normalizeBaseUrl(fromFile);
        }
        String userHome = System.getProperty("user.home");
        if (hasText(userHome)) {
            String fromHome = readBaseUrlFromConfig(Path.of(userHome, ".meridian", CONFIG_FILE));
            if (hasText(fromHome)) {
                return normalizeBaseUrl(fromHome);
            }
        }
        return DEFAULT_BASE_URL;
    }

    static String readBaseUrlFromConfig(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return null;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
            String value = props.getProperty("api.baseUrl");
            return hasText(value) ? value.trim() : null;
        } catch (Exception ignored) {
            // Config is optional; fall back safely to local default.
            return null;
        }
    }

    static String normalizeBaseUrl(String value) {
        String normalized = hasText(value) ? value.trim() : DEFAULT_BASE_URL;
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public String baseUrl() {
        return baseUrl;
    }

    // ------------------------------------------------------------------
    // Endpoints
    // ------------------------------------------------------------------

    public LoginResult login(String username, String password) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", password);
        HttpResponse<String> response = send("POST", url("/api/auth/login"), null, Json.write(body));
        if (response.statusCode() != 200) {
            throw toException(response);
        }
        LoginResult result = Json.read(response.body(), LoginResult.class);
        if (result == null || result.getToken() == null || result.getToken().isBlank()) {
            throw new ApiException(response.statusCode(), "The server returned an invalid login response.");
        }
        return result;
    }

    /**
     * Creates a CUSTOMER account through the existing public registration
     * endpoint. The returned token is validated for a well-formed response but
     * is deliberately not installed into application state: callers return to
     * the sign-in screen instead of bypassing the normal login flow.
     */
    public LoginResult register(RegistrationRequest request) {
        HttpResponse<String> response =
                send("POST", url("/api/auth/register"), null, Json.write(request));
        if (response.statusCode() != 201) {
            throw toException(response);
        }
        LoginResult result = Json.read(response.body(), LoginResult.class);
        if (result == null || result.getToken() == null || result.getToken().isBlank()) {
            throw new ApiException(response.statusCode(),
                    "The server returned an invalid registration response.");
        }
        return result;
    }

    public UserSession me(String token) {
        HttpResponse<String> response = send("GET", url("/api/me"), token, null);
        if (response.statusCode() != 200) {
            throw toException(response);
        }
        return Json.read(response.body(), UserSession.class);
    }

    // ------------------------------------------------------------------
    // Customer self-service endpoints
    // ------------------------------------------------------------------

    public CustomerProfile getMyProfile(String token) {
        HttpResponse<String> response = send("GET", url("/api/customers/me"), token, null);
        requireStatus(response, 200);
        return readBody(response, CustomerProfile.class);
    }

    public CustomerProfile updateMyProfile(String token, CustomerProfileUpdate update) {
        HttpResponse<String> response =
                send("PUT", url("/api/customers/me"), token, Json.write(update));
        requireStatus(response, 200);
        return readBody(response, CustomerProfile.class);
    }

    public List<CustomerAccount> getMyAccounts(String token) {
        HttpResponse<String> response = send("GET", url("/api/accounts"), token, null);
        requireStatus(response, 200);
        List<CustomerAccount> accounts = Json.read(response.body(), MY_ACCOUNT_LIST);
        return accounts == null ? new ArrayList<>() : accounts;
    }

    /**
     * Opens a new account for the authenticated customer. The backend returns
     * 201 Created on success; 200 is also accepted defensively.
     *
     * @param accountType backend {@code AccountType} name ({@code SAVINGS} or
     *                    {@code CHECKING})
     */
    public CustomerAccount createAccount(String token, String accountType) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("accountType", accountType);
        HttpResponse<String> response = send("POST", url("/api/accounts"), token, Json.write(body));
        requireStatus(response, 200, 201);
        return readBody(response, CustomerAccount.class);
    }

    public CustomerAccount getMyAccount(String token, long accountId) {
        HttpResponse<String> response =
                send("GET", url("/api/accounts/" + accountId), token, null);
        requireStatus(response, 200);
        return readBody(response, CustomerAccount.class);
    }

    public AccountBalance getMyAccountBalance(String token, long accountId) {
        HttpResponse<String> response =
                send("GET", url("/api/accounts/" + accountId + "/balance"), token, null);
        requireStatus(response, 200);
        return readBody(response, AccountBalance.class);
    }

    public AdminTransaction deposit(String token, long accountId,
                                    BigDecimal amount, String description) {
        return postMoneyMovement(token, accountId, "deposit", amount, description);
    }

    public AdminTransaction withdraw(String token, long accountId,
                                     BigDecimal amount, String description) {
        return postMoneyMovement(token, accountId, "withdraw", amount, description);
    }

    private AdminTransaction postMoneyMovement(String token, long accountId, String action,
                                               BigDecimal amount, String description) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", amount);
        if (description != null && !description.isBlank()) {
            body.put("description", description);
        }
        HttpResponse<String> response =
                send("POST", url("/api/accounts/" + accountId + "/" + action), token, Json.write(body));
        requireStatus(response, 200);
        return readBody(response, AdminTransaction.class);
    }

    public TransactionPage getAccountTransactions(String token, long accountId, int page, int size) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("page", String.valueOf(Math.max(0, page)));
        query.put("size", String.valueOf(Math.min(100, Math.max(1, size))));
        HttpResponse<String> response = send("GET",
                url("/api/accounts/" + accountId + "/transactions", query), token, null);
        requireStatus(response, 200);
        return readBody(response, TransactionPage.class);
    }

    public AdminTransaction getTransaction(String token, long transactionId) {
        HttpResponse<String> response =
                send("GET", url("/api/transactions/" + transactionId), token, null);
        requireStatus(response, 200);
        return readBody(response, AdminTransaction.class);
    }

    public TransferResult transfer(String token,
                                   String sourceAccountNumber,
                                   String destinationAccountNumber,
                                   BigDecimal amount,
                                   String description) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sourceAccountNumber", sourceAccountNumber);
        body.put("destinationAccountNumber", destinationAccountNumber);
        body.put("amount", amount);
        if (description != null && !description.isBlank()) {
            body.put("description", description);
        }
        HttpResponse<String> response = send("POST", url("/api/transfers"), token, Json.write(body));
        requireStatus(response, 200);
        return readBody(response, TransferResult.class);
    }

    // ------------------------------------------------------------------
    // KYC (Didit sandbox integration)
    // ------------------------------------------------------------------

    public KycSession getMyKyc(String token) {
        HttpResponse<String> response = send("GET", url("/api/kyc/me"), token, null);
        requireStatus(response, 200);
        return readBody(response, KycSession.class);
    }

    public KycSession startKyc(String token) {
        HttpResponse<String> response = send("POST", url("/api/kyc/sessions"), token, null);
        requireStatus(response, 200, 201);
        return readBody(response, KycSession.class);
    }

    // ------------------------------------------------------------------
    // Admin endpoints
    // ------------------------------------------------------------------

    public List<AdminCustomer> adminCustomers(String token) {
        HttpResponse<String> response = send("GET", url("/api/admin/customers"), token, null);
        if (response.statusCode() != 200) {
            throw toException(response);
        }
        List<AdminCustomer> list = Json.read(response.body(), CUSTOMER_LIST);
        return list == null ? new ArrayList<>() : list;
    }

    public List<AdminAccount> adminAccounts(String token) {
        HttpResponse<String> response = send("GET", url("/api/admin/accounts"), token, null);
        if (response.statusCode() != 200) {
            throw toException(response);
        }
        List<AdminAccount> list = Json.read(response.body(), ACCOUNT_LIST);
        return list == null ? new ArrayList<>() : list;
    }

    public AdminAccount adminAccount(String token, long accountId) {
        HttpResponse<String> response = send("GET", url("/api/admin/accounts/" + accountId), token, null);
        if (response.statusCode() != 200) {
            throw toException(response);
        }
        return Json.read(response.body(), AdminAccount.class);
    }

    public TransactionPage adminTransactions(String token, int page, int size) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("page", String.valueOf(Math.max(0, page)));
        query.put("size", String.valueOf(Math.min(100, Math.max(1, size))));
        HttpResponse<String> response = send("GET", url("/api/admin/transactions", query), token, null);
        if (response.statusCode() != 200) {
            throw toException(response);
        }
        return Json.read(response.body(), TransactionPage.class);
    }

    public AdminAccount adminFreeze(String token, long accountId) {
        return changeAccountStatus(token, accountId, "freeze");
    }

    public AdminAccount adminUnfreeze(String token, long accountId) {
        return changeAccountStatus(token, accountId, "unfreeze");
    }

    public AdminAccount adminClose(String token, long accountId) {
        return changeAccountStatus(token, accountId, "close");
    }

    private AdminAccount changeAccountStatus(String token, long accountId, String action) {
        HttpResponse<String> response =
                send("PUT", url("/api/admin/accounts/" + accountId + "/" + action), token, null);
        if (response.statusCode() != 200) {
            throw toException(response);
        }
        return Json.read(response.body(), AdminAccount.class);
    }

    // ------------------------------------------------------------------
    // Transport plumbing
    // ------------------------------------------------------------------

    private HttpResponse<String> send(String method, URI uri, String token, String jsonBody) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(REQUEST_TIMEOUT);
        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (jsonBody != null) {
            builder.header("Content-Type", "application/json");
        }

        HttpRequest request;
        switch (method) {
            case "POST" -> {
                if (jsonBody != null) {
                    builder.POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
                } else {
                    builder.POST(HttpRequest.BodyPublishers.noBody());
                }
            }
            case "PUT" -> {
                if (jsonBody != null) {
                    builder.PUT(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
                } else {
                    builder.PUT(HttpRequest.BodyPublishers.noBody());
                }
            }
            default -> builder.GET();
        }
        request = builder.build();

        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new ApiException(-1,
                    "Unable to reach the MERIDIAN server at " + baseUrl + ". Check that the backend is running.");
        }
    }

    /**
     * Builds a safe, user-presentable message for a non-2xx response. Prefers
     * the backend's own {@code "message"} body; falls back to fixed text per
     * status code. Never leaks headers, tokens or stack traces.
     */
    static String resolveMessage(HttpResponse<String> response) {
        return resolveMessage(response.statusCode(), response.body());
    }

    /**
     * Pure version of {@link #resolveMessage(HttpResponse)} exposed for unit
     * tests.
     */
    static String resolveMessage(int code, String body) {
        String backend = Json.messageOf(body);
        if (backend != null && !backend.isBlank()) {
            return backend;
        }
        return switch (code) {
            case 400 -> "The request could not be processed. Please check the input and try again.";
            case 401 -> "Authentication failed. Please check your credentials and try again.";
            case 403 -> "Access denied. You do not have permission to perform this action.";
            case 404 -> "The requested item could not be found.";
            case 409 -> "The operation conflicts with the current state. Please refresh and try again.";
            default -> "The server returned an error (HTTP " + code + ").";
        };
    }

    private ApiException toException(HttpResponse<String> response) {
        return new ApiException(response.statusCode(), resolveMessage(response));
    }

    private void requireStatus(HttpResponse<String> response, int... expectedStatuses) {
        for (int expected : expectedStatuses) {
            if (response.statusCode() == expected) {
                return;
            }
        }
        throw toException(response);
    }

    private static <T> T readBody(HttpResponse<String> response, Class<T> type) {
        if (response.body() == null || response.body().isBlank()) {
            throw new ApiException(response.statusCode(),
                    "The server returned an empty response.");
        }
        T value = Json.read(response.body(), type);
        if (value == null) {
            throw new ApiException(response.statusCode(),
                    "The server returned an empty response.");
        }
        return value;
    }

    public static boolean isSessionExpired(ApiException error) {
        return error != null && error.statusCode() == 401;
    }

    private URI url(String path) {
        return URI.create(baseUrl + path);
    }

    private URI url(String path, Map<String, String> query) {
        StringBuilder sb = new StringBuilder(baseUrl).append(path).append('?');
        String separator = "";
        for (Map.Entry<String, String> entry : query.entrySet()) {
            sb.append(separator)
                    .append(entry.getKey())
                    .append('=')
                    .append(URLEncoder.encode(String.valueOf(entry.getValue()), StandardCharsets.UTF_8));
            separator = "&";
        }
        return URI.create(sb.toString());
    }
}
