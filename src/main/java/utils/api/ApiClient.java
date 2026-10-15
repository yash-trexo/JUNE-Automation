package utils.api;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import utils.Log;

/**
 * Robust, lightweight HTTP Client for API Integration Testing.
 * Built on top of native Java 11 java.net.http.HttpClient with Gson support,
 * automated retry mechanism, logging, and flexible authentication.
 *
 * @author Yash Shrivastava
 */
public class ApiClient {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final HttpClient httpClient;
	private final String baseUrl;
	private final Map<String, String> defaultHeaders = new LinkedHashMap<>();
	private int defaultTimeoutSeconds = 60;
	private int maxRetries = 3;
	private long retryBackoffMillis = 1000;

	public ApiClient() {
		this("");
	}

	public ApiClient(String baseUrl) {
		this.baseUrl = baseUrl != null ? baseUrl.replaceAll("/+$", "") : "";
		this.httpClient = HttpClient.newBuilder()
				.version(HttpClient.Version.HTTP_2)
				.followRedirects(HttpClient.Redirect.NORMAL)
				.connectTimeout(Duration.ofSeconds(defaultTimeoutSeconds))
				.build();
		this.defaultHeaders.put("Accept", "application/json");
		this.defaultHeaders.put("Content-Type", "application/json");
	}

	// ─── Fluent Configuration ───────────────────────────────────

	public ApiClient setBearerToken(String token) {
		if (token != null && !token.trim().isEmpty()) {
			defaultHeaders.put("Authorization", "Bearer " + token.trim());
		}
		return this;
	}

	public ApiClient setApiKey(String headerName, String apiKey) {
		if (headerName != null && apiKey != null) {
			defaultHeaders.put(headerName, apiKey);
		}
		return this;
	}

	public ApiClient setHeader(String name, String value) {
		if (name != null && value != null) {
			defaultHeaders.put(name, value);
		}
		return this;
	}

	public ApiClient setTimeoutSeconds(int seconds) {
		this.defaultTimeoutSeconds = Math.max(seconds, 5);
		return this;
	}

	public ApiClient setMaxRetries(int retries) {
		this.maxRetries = Math.max(retries, 0);
		return this;
	}

	public String getBaseUrl() {
		return baseUrl;
	}

	// ─── HTTP Methods ───────────────────────────────────────────

	public ApiResponse get(String endpoint) throws IOException, InterruptedException {
		return get(endpoint, Collections.emptyMap(), Collections.emptyMap());
	}

	public ApiResponse get(String endpoint, Map<String, String> queryParams)
			throws IOException, InterruptedException {
		return get(endpoint, queryParams, Collections.emptyMap());
	}

	public ApiResponse get(String endpoint, Map<String, String> queryParams, Map<String, String> customHeaders)
			throws IOException, InterruptedException {
		String fullUrl = buildFullUrl(endpoint, queryParams);
		HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
				.uri(URI.create(fullUrl))
				.timeout(Duration.ofSeconds(defaultTimeoutSeconds))
				.GET();

		applyHeaders(requestBuilder, customHeaders);
		return executeWithRetry("GET", fullUrl, requestBuilder.build());
	}

	public ApiResponse post(String endpoint, Object body) throws IOException, InterruptedException {
		return post(endpoint, body, Collections.emptyMap());
	}

	public ApiResponse post(String endpoint, Object body, Map<String, String> customHeaders)
			throws IOException, InterruptedException {
		String fullUrl = buildFullUrl(endpoint, Collections.emptyMap());
		String jsonBody = body instanceof String ? (String) body : GSON.toJson(body);

		HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
				.uri(URI.create(fullUrl))
				.timeout(Duration.ofSeconds(defaultTimeoutSeconds))
				.POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));

		applyHeaders(requestBuilder, customHeaders);
		return executeWithRetry("POST", fullUrl, requestBuilder.build());
	}

	public ApiResponse put(String endpoint, Object body, Map<String, String> customHeaders)
			throws IOException, InterruptedException {
		String fullUrl = buildFullUrl(endpoint, Collections.emptyMap());
		String jsonBody = body instanceof String ? (String) body : GSON.toJson(body);

		HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
				.uri(URI.create(fullUrl))
				.timeout(Duration.ofSeconds(defaultTimeoutSeconds))
				.PUT(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));

		applyHeaders(requestBuilder, customHeaders);
		return executeWithRetry("PUT", fullUrl, requestBuilder.build());
	}

	public ApiResponse delete(String endpoint, Map<String, String> customHeaders)
			throws IOException, InterruptedException {
		String fullUrl = buildFullUrl(endpoint, Collections.emptyMap());
		HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
				.uri(URI.create(fullUrl))
				.timeout(Duration.ofSeconds(defaultTimeoutSeconds))
				.DELETE();

		applyHeaders(requestBuilder, customHeaders);
		return executeWithRetry("DELETE", fullUrl, requestBuilder.build());
	}

	// ─── Execution & Resilience ─────────────────────────────────

	private ApiResponse executeWithRetry(String method, String url, HttpRequest request)
			throws IOException, InterruptedException {
		int attempts = 0;
		long backoff = retryBackoffMillis;

		while (true) {
			attempts++;
			long startTime = System.currentTimeMillis();
			Log.info(String.format("[ApiClient] %s %s (Attempt %d/%d)", method, url, attempts, maxRetries + 1));

			try {
				HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
				long duration = System.currentTimeMillis() - startTime;
				int status = response.statusCode();

				Log.info(String.format("[ApiClient] Response %d for %s in %d ms", status, url, duration));

				// Check if retry is needed for transient status codes (429, 502, 503, 504)
				if (isRetryableStatus(status) && attempts <= maxRetries) {
					Log.warn(String.format("[ApiClient] Received HTTP %d. Retrying after %d ms...", status, backoff));
					Thread.sleep(backoff);
					backoff *= 2;
					continue;
				}

				return new ApiResponse(status, response.headers().map(), response.body(), duration);

			} catch (IOException e) {
				if (attempts <= maxRetries) {
					Log.warn(String.format("[ApiClient] Request failed with %s: %s. Retrying after %d ms...",
							e.getClass().getSimpleName(), e.getMessage(), backoff));
					Thread.sleep(backoff);
					backoff *= 2;
				} else {
					Log.error(String.format("[ApiClient] All %d attempts failed for %s %s: %s",
							attempts, method, url, e.getMessage()));
					throw e;
				}
			}
		}
	}

	private boolean isRetryableStatus(int status) {
		return status == 429 || status == 502 || status == 503 || status == 504;
	}

	private void applyHeaders(HttpRequest.Builder builder, Map<String, String> customHeaders) {
		Map<String, String> merged = new LinkedHashMap<>(defaultHeaders);
		if (customHeaders != null) {
			merged.putAll(customHeaders);
		}
		for (Map.Entry<String, String> header : merged.entrySet()) {
			if (header.getKey() != null && header.getValue() != null) {
				builder.header(header.getKey(), header.getValue());
			}
		}
	}

	private String buildFullUrl(String endpoint, Map<String, String> queryParams) {
		String url;
		if (endpoint.startsWith("http://") || endpoint.startsWith("https://")) {
			url = endpoint;
		} else {
			String cleanEndpoint = endpoint.startsWith("/") ? endpoint : "/" + endpoint;
			url = baseUrl + cleanEndpoint;
		}

		if (queryParams == null || queryParams.isEmpty()) {
			return url;
		}

		StringBuilder queryString = new StringBuilder();
		for (Map.Entry<String, String> entry : queryParams.entrySet()) {
			if (queryString.length() > 0) {
				queryString.append("&");
			} else {
				queryString.append(url.contains("?") ? "&" : "?");
			}
			queryString.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8));
			queryString.append("=");
			queryString.append(URLEncoder.encode(entry.getValue() != null ? entry.getValue() : "", StandardCharsets.UTF_8));
		}

		return url + queryString.toString();
	}

	// ─── Response Model ─────────────────────────────────────────

	public static class ApiResponse {
		private final int statusCode;
		private final Map<String, List<String>> headers;
		private final String body;
		private final long responseTimeMillis;

		public ApiResponse(int statusCode, Map<String, List<String>> headers, String body, long responseTimeMillis) {
			this.statusCode = statusCode;
			this.headers = headers != null ? headers : Collections.emptyMap();
			this.body = body != null ? body : "";
			this.responseTimeMillis = responseTimeMillis;
		}

		public int getStatusCode() {
			return statusCode;
		}

		public Map<String, List<String>> getHeaders() {
			return headers;
		}

		public String getBody() {
			return body;
		}

		public long getResponseTimeMillis() {
			return responseTimeMillis;
		}

		public boolean isSuccess() {
			return statusCode >= 200 && statusCode < 300;
		}

		public JsonElement asJsonElement() {
			if (body.trim().isEmpty()) {
				return new JsonObject();
			}
			return JsonParser.parseString(body);
		}

		public JsonObject asJsonObject() {
			JsonElement el = asJsonElement();
			if (el.isJsonObject()) {
				return el.getAsJsonObject();
			}
			throw new IllegalStateException("Response body is not a JSON Object: " + body);
		}

		public JsonArray asJsonArray() {
			JsonElement el = asJsonElement();
			if (el.isJsonArray()) {
				return el.getAsJsonArray();
			}
			throw new IllegalStateException("Response body is not a JSON Array: " + body);
		}

		/**
		 * Parses the response body or nested data array into a list of key-value maps.
		 * Automatically checks for standard container keys like "data", "records", "items", "results".
		 */
		public List<Map<String, Object>> asRecordList() {
			return asRecordList(null);
		}

		/**
		 * Parses a specific JSON key path into a list of records.
		 */
		public List<Map<String, Object>> asRecordList(String arrayKey) {
			if (body.trim().isEmpty()) {
				return Collections.emptyList();
			}

			JsonElement root = JsonParser.parseString(body);
			JsonArray targetArray = null;

			if (arrayKey != null && root.isJsonObject() && root.getAsJsonObject().has(arrayKey)) {
				JsonElement nested = root.getAsJsonObject().get(arrayKey);
				if (nested.isJsonArray()) {
					targetArray = nested.getAsJsonArray();
				}
			} else if (root.isJsonArray()) {
				targetArray = root.getAsJsonArray();
			} else if (root.isJsonObject()) {
				JsonObject obj = root.getAsJsonObject();
				for (String key : new String[]{"data", "records", "items", "results", "patents", "trademarks"}) {
					if (obj.has(key) && obj.get(key).isJsonArray()) {
						targetArray = obj.getAsJsonArray(key);
						break;
					}
				}
				if (targetArray == null) {
					// Single object - wrap in single-item list
					Map<String, Object> singleMap = GSON.fromJson(root, new TypeToken<Map<String, Object>>() {}.getType());
					return Collections.singletonList(singleMap);
				}
			}

			if (targetArray == null) {
				return Collections.emptyList();
			}

			List<Map<String, Object>> records = new ArrayList<>();
			for (JsonElement element : targetArray) {
				if (element.isJsonObject()) {
					Map<String, Object> map = GSON.fromJson(element, new TypeToken<Map<String, Object>>() {}.getType());
					records.add(map);
				}
			}
			return records;
		}

		public String getHeader(String name) {
			for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
				if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
					List<String> values = entry.getValue();
					return (values != null && !values.isEmpty()) ? values.get(0) : null;
				}
			}
			return null;
		}

		@Override
		public String toString() {
			return "ApiResponse [status=" + statusCode + ", time=" + responseTimeMillis + "ms, bodyLength=" + body.length() + "]";
		}
	}
}
