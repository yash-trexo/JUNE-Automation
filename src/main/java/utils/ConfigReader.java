package utils;

import java.io.FileInputStream;
import java.util.Properties;

public class ConfigReader {
	// Reading the config properties.
	// Author : Yash Shrivastava
	private static Properties properties;

	public static synchronized Properties loadConfig() {
		if (properties != null) {
			return properties;
		}

		Properties props = new Properties();
		try {
			String env = System.getProperty("env", "qa");

			// SEC-04: Prevent Path Traversal by sanitizing the 'env' variable
			if (env == null || !env.matches("^[a-zA-Z0-9_-]+$")) {
				throw new IllegalArgumentException("Invalid environment name: " + env);
			}

			// 1. Load the environment specific properties file
			String envConfigPath = "src/test/resources/config-" + env + ".properties";
			try (FileInputStream fis = new FileInputStream(envConfigPath)) {
				props.load(fis);
			} catch (java.io.FileNotFoundException e) {
				Log.warn("Environment config file not found: " + envConfigPath + ". Proceeding with local/system config.");
			}

			// 2. Load local properties file (git-ignored) if it exists
			java.io.File localFile = new java.io.File("src/test/resources/config-local.properties");
			if (localFile.exists()) {
				try (FileInputStream fis = new FileInputStream(localFile)) {
					props.load(fis);
				} catch (Exception e) {
					Log.error("Error loading local config: " + e.getMessage());
				}
			}

			// 3. Resolve/override with environment variables or JVM system properties
			resolveOverrides(props);

			properties = props;

		} catch (Exception e) {
			Log.error("Failed to load configuration: " + e.getMessage());
		}
		return properties;
	}

	private static void resolveOverrides(Properties props) {
		for (String key : props.stringPropertyNames()) {
			// Check JVM system properties (highest priority)
			String sysPropVal = System.getProperty(key);
			if (sysPropVal != null && !sysPropVal.isBlank()) {
				props.setProperty(key, sysPropVal);
				continue;
			}

			// Check environment variable (middle priority)
			// Map key dot-notation to uppercase env var name (e.g. workflow.downloadWaitSeconds -> WORKFLOW_DOWNLOADWAITSECONDS)
			String envVarName = key.replace(".", "_").toUpperCase();
			if (!envVarName.equals("USERNAME") && !envVarName.equals("USER")) {
				String envVarVal = System.getenv(envVarName);
				if (envVarVal != null && !envVarVal.isBlank()) {
					props.setProperty(key, envVarVal);
					continue;
				}
			}

			// Check environment variable with TREXO_ prefix (e.g. TREXO_USERNAME, TREXO_PASSWORD)
			String trexoEnvName = "TREXO_" + envVarName;
			String trexoEnvVal = System.getenv(trexoEnvName);
			if (trexoEnvVal != null && !trexoEnvVal.isBlank()) {
				props.setProperty(key, trexoEnvVal);
			}
		}

		// Resolve placeholder variables (e.g. ${TREXO_USERNAME})
		for (String key : props.stringPropertyNames()) {
			String val = props.getProperty(key);
			if (val != null && val.contains("${")) {
				props.setProperty(key, resolvePlaceholders(val, props));
			}
		}
	}

	private static String resolvePlaceholders(String value, Properties props) {
		if (value == null || !value.contains("${")) {
			return value;
		}

		StringBuilder sb = new StringBuilder();
		int cursor = 0;
		while (cursor < value.length()) {
			int startIdx = value.indexOf("${", cursor);
			if (startIdx == -1) {
				sb.append(value.substring(cursor));
				break;
			}
			sb.append(value.substring(cursor, startIdx));
			int endIdx = value.indexOf("}", startIdx);
			if (endIdx == -1) {
				sb.append(value.substring(startIdx));
				break;
			}
			String varName = value.substring(startIdx + 2, endIdx);
			String resolvedValue = null;

			// 1. Try JVM system property
			resolvedValue = System.getProperty(varName);

			// 2. Try environment variable
			if (resolvedValue == null || resolvedValue.isBlank()) {
				resolvedValue = System.getenv(varName);
			}

			// 3. Try other properties in the file
			if ((resolvedValue == null || resolvedValue.isBlank()) && props != null) {
				resolvedValue = props.getProperty(varName);
			}

			if (resolvedValue != null) {
				sb.append(resolvedValue);
			} else {
				// Keep the original placeholder if it can't be resolved
				sb.append("${").append(varName).append("}");
			}
			cursor = endIdx + 1;
		}
		return sb.toString();
	}


}
