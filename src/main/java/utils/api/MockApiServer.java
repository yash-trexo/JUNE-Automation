package utils.api;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import utils.Log;

/**
 * Embedded Mock HTTP Server using standard Java com.sun.net.httpserver.
 * Allows running API integration tests locally in sandbox/mock mode without
 * external backend dependencies.
 *
 * @author Yash Shrivastava
 */
public class MockApiServer {

	private HttpServer server;
	private java.util.concurrent.ExecutorService executor;
	private int port;
	private final Map<String, String> endpointResponses = new ConcurrentHashMap<>();
	private final Map<String, Integer> endpointStatusCodes = new ConcurrentHashMap<>();

	public MockApiServer() {
		this(0); // auto-assign available port
	}

	public MockApiServer(int preferredPort) {
		this.port = preferredPort;
	}

	public synchronized MockApiServer start() throws IOException {
		if (server != null) {
			return this;
		}

		server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
		this.executor = Executors.newCachedThreadPool();
		server.setExecutor(this.executor);
		this.port = server.getAddress().getPort();

		// Default catch-all handler
		server.createContext("/", new DynamicHandler());

		server.start();
		Log.info("[MockApiServer] Started local test mock API server at: " + getBaseUrl());
		return this;
	}

	public synchronized void stop() {
		if (server != null) {
			server.stop(0);
			server = null;
			Log.info("[MockApiServer] Stopped local mock API server");
		}
		if (executor != null && !executor.isShutdown()) {
			executor.shutdown();
			try {
				if (!executor.awaitTermination(2, java.util.concurrent.TimeUnit.SECONDS)) {
					executor.shutdownNow();
				}
			} catch (InterruptedException e) {
				executor.shutdownNow();
				Thread.currentThread().interrupt();
			}
			executor = null;
			Log.info("[MockApiServer] Shut down mock API server thread pool cleanly");
		}
	}

	public String getBaseUrl() {
		return "http://localhost:" + port;
	}

	public int getPort() {
		return port;
	}

	/**
	 * Registers a mock response for a given path (e.g., "/api/v1/patents/bibliographic").
	 */
	public MockApiServer stub(String path, int statusCode, String responseJson) {
		String cleanPath = path.startsWith("/") ? path : "/" + path;
		endpointStatusCodes.put(cleanPath, statusCode);
		endpointResponses.put(cleanPath, responseJson);
		return this;
	}

	private class DynamicHandler implements HttpHandler {
		@Override
		public void handle(HttpExchange exchange) throws IOException {
			String path = exchange.getRequestURI().getPath();
			String method = exchange.getRequestMethod();

			Log.info(String.format("[MockApiServer] Received %s request for %s", method, path));

			int status = endpointStatusCodes.getOrDefault(path, 200);
			String response = endpointResponses.get(path);

			if (response == null) {
				// Check for wildcard / partial path matching
				for (Map.Entry<String, String> entry : endpointResponses.entrySet()) {
					if (path.startsWith(entry.getKey())) {
						status = endpointStatusCodes.getOrDefault(entry.getKey(), 200);
						response = entry.getValue();
						break;
					}
				}
			}

			if (response == null) {
				// Default fallback JSON response
				status = 200;
				response = "{\"status\":\"SUCCESS\",\"message\":\"Mock endpoint for " + path + "\",\"data\":[]}";
			}

			byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
			exchange.sendResponseHeaders(status, bytes.length);

			try (OutputStream os = exchange.getResponseBody()) {
				os.write(bytes);
			}
		}
	}
}
