package utils.api;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import utils.Log;

/**
 * Client and Extractor for USPTO Open Data Portal (ODP) Patent Application API.
 * Specifically interacts with:
 * GET /api/v1/patent/applications/{applicationNumberText}/meta-data
 *
 * @author Yash Shrivastava
 */
public class UsptoPatentApiClient {

	public static final String USPTO_BASE_URL = "https://api.uspto.gov";
	public static final String METADATA_ENDPOINT_TEMPLATE = "/api/v1/patent/applications/%s/meta-data";

	private final ApiClient apiClient;
	private final String apiKey;

	public UsptoPatentApiClient() {
		this(resolveDefaultApiKey());
	}

	private static String resolveDefaultApiKey() {
		try {
			// 1. Try ClassLoader
			try (java.io.InputStream is = UsptoPatentApiClient.class.getClassLoader().getResourceAsStream("api-config.properties")) {
				if (is != null) {
					java.util.Properties props = new java.util.Properties();
					props.load(is);
					String token = props.getProperty("api.auth.token");
					if (token != null && !token.isBlank()) {
						return token.trim();
					}
				}
			} catch (Exception ignored) {}

			// 2. Try file system relative paths
			java.nio.file.Path[] candidates = new java.nio.file.Path[] {
					java.nio.file.Paths.get("src", "test", "resources", "api-config.properties"),
					java.nio.file.Paths.get("PROD_JUNE", "src", "test", "resources", "api-config.properties")
			};
			for (java.nio.file.Path p : candidates) {
				if (java.nio.file.Files.exists(p)) {
					java.util.Properties props = new java.util.Properties();
					try (java.io.InputStream is = java.nio.file.Files.newInputStream(p)) {
						props.load(is);
						String token = props.getProperty("api.auth.token");
						if (token != null && !token.isBlank()) {
							return token.trim();
						}
					}
				}
			}
		} catch (Exception ignored) {}
		return "";
	}

	public UsptoPatentApiClient(String apiKey) {
		this.apiKey = apiKey != null ? apiKey.trim() : "";
		this.apiClient = new ApiClient(USPTO_BASE_URL)
				.setTimeoutSeconds(60)
				.setMaxRetries(3);

		if (!this.apiKey.isEmpty()) {
			this.apiClient.setHeader("x-api-key", this.apiKey);
		}
	}

	private static final java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> METADATA_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

	public static void clearCache() {
		METADATA_CACHE.clear();
	}

	/**
	 * Fetches patent metadata for a given application number text.
	 * Results are cached in-memory by application number to prevent duplicate network calls across scenarios.
	 *
	 * @param applicationNumberText e.g. "16520775" or "15/834863" (non-digits are sanitized)
	 * @return Parsed Map of flattened bibliographic metadata fields
	 */
	public Map<String, Object> fetchApplicationMetadata(String applicationNumberText) throws IOException, InterruptedException {
		String cleanAppNumber = sanitizeApplicationNumber(applicationNumberText);
		if (METADATA_CACHE.containsKey(cleanAppNumber)) {
			Log.info(String.format("[USPTO Client] Cache hit for application: %s", cleanAppNumber));
			return METADATA_CACHE.get(cleanAppNumber);
		}

		String endpoint = String.format(METADATA_ENDPOINT_TEMPLATE, cleanAppNumber);

		Log.info(String.format("[USPTO Client] Fetching metadata for application: %s from %s%s",
				cleanAppNumber, USPTO_BASE_URL, endpoint));

		ApiClient.ApiResponse response = apiClient.get(endpoint);

		if (!response.isSuccess()) {
			String errorMsg = String.format("[USPTO Client] Failed to fetch metadata for %s. HTTP Status: %d. Body: %s",
					cleanAppNumber, response.getStatusCode(), response.getBody());
			Log.error(errorMsg);
			throw new IOException(errorMsg);
		}

		Map<String, Object> extracted = extractMetadataFields(response.getBody());
		Object returnedAppNum = extracted.get("applicationNumberText");
		if (returnedAppNum != null && !cleanAppNumber.isEmpty() && !cleanAppNumber.equals(returnedAppNum.toString())) {
			String errorMsg = String.format("[USPTO Client] Requested application %s but USPTO matched different application %s",
					cleanAppNumber, returnedAppNum);
			Log.warn(errorMsg);
			throw new IOException(errorMsg);
		}
		METADATA_CACHE.put(cleanAppNumber, extracted);
		return extracted;
	}

	/**
	 * Extracts and flattens USPTO JSON response into standard key-value attributes.
	 */
	public static Map<String, Object> extractMetadataFields(String jsonResponse) {
		Map<String, Object> extracted = new LinkedHashMap<>();
		if (jsonResponse == null || jsonResponse.trim().isEmpty()) {
			return extracted;
		}

		JsonElement rootElement = JsonParser.parseString(jsonResponse);
		if (!rootElement.isJsonObject()) {
			return extracted;
		}

		JsonObject rootObj = rootElement.getAsJsonObject();
		JsonObject targetObj = rootObj;

		// The response might be root-level or nested under "patentFileWrapperDataBag", "patentData", "recordList", or "applicationMetaData"
		if (rootObj.has("patentFileWrapperDataBag") && rootObj.get("patentFileWrapperDataBag").isJsonArray()) {
			JsonArray bag = rootObj.getAsJsonArray("patentFileWrapperDataBag");
			if (bag.size() > 0 && bag.get(0).isJsonObject()) {
				JsonObject wrapper = bag.get(0).getAsJsonObject();
				if (wrapper.has("applicationNumberText") && !wrapper.get("applicationNumberText").isJsonNull()) {
					extracted.put("applicationNumberText", wrapper.get("applicationNumberText").getAsString());
				}
				if (wrapper.has("applicationMetaData") && wrapper.get("applicationMetaData").isJsonObject()) {
					targetObj = wrapper.getAsJsonObject("applicationMetaData");
				} else {
					targetObj = wrapper;
				}
			}
		} else if (rootObj.has("patentData") && rootObj.get("patentData").isJsonObject()) {
			targetObj = rootObj.getAsJsonObject("patentData");
		} else if (rootObj.has("applicationMetaData") && rootObj.get("applicationMetaData").isJsonObject()) {
			targetObj = rootObj.getAsJsonObject("applicationMetaData");
		} else if (rootObj.has("recordList") && rootObj.get("recordList").isJsonArray()) {
			JsonArray array = rootObj.getAsJsonArray("recordList");
			if (array.size() > 0 && array.get(0).isJsonObject()) {
				targetObj = array.get(0).getAsJsonObject();
			}
		}

		// Extract primary scalar attributes
		extractScalar(targetObj, extracted, "applicationNumberText", "applicationNumberText");
		extractScalar(targetObj, extracted, "filingDate", "filingDate");
		extractScalar(targetObj, extracted, "docketNumber", "docketNumber");
		extractScalar(targetObj, extracted, "applicationTypeLabelName", "applicationTypeLabelName");
		extractScalar(targetObj, extracted, "inventionTitle", "inventionTitle");
		extractScalar(targetObj, extracted, "applicationStatusDescriptionText", "applicationStatusDescriptionText");
		extractScalar(targetObj, extracted, "applicationStatusDescription", "applicationStatusDescriptionText");
		extractScalar(targetObj, extracted, "applicationStatusDate", "applicationStatusDate");
		extractScalar(targetObj, extracted, "grantDocumentIdentifier", "patentNumber");
		extractScalar(targetObj, extracted, "grantDate", "grantDate");
		extractScalar(targetObj, extracted, "patentNumber", "patentNumber");
		extractScalar(targetObj, extracted, "customerNumber", "customerNumber");
		extractScalar(targetObj, extracted, "entityStatusDescription", "businessEntityStatusCategory");
		extractScalar(targetObj, extracted, "groupArtUnitNumber", "groupArtUnitNumber");
		extractScalar(targetObj, extracted, "examinerNameText", "examinerNameText");
		extractScalar(targetObj, extracted, "applicationConfirmationNumber", "applicationConfirmationNumber");
		extractScalar(targetObj, extracted, "confirmationNumber", "applicationConfirmationNumber");
		extractScalar(targetObj, extracted, "earliestPublicationNumber", "earliestPublicationNumber");
		extractScalar(targetObj, extracted, "earliestPublicationDate", "earliestPublicationDate");
		extractScalar(targetObj, extracted, "firstApplicantName", "firstApplicantName");
		extractScalar(targetObj, extracted, "firstInventorName", "firstInventorName");

		// Entity size extraction from entityStatusData
		if (targetObj.has("entityStatusData") && targetObj.get("entityStatusData").isJsonObject()) {
			JsonObject ent = targetObj.getAsJsonObject("entityStatusData");
			if (ent.has("businessEntityStatusCategory") && !ent.get("businessEntityStatusCategory").isJsonNull()) {
				extracted.put("businessEntityStatusCategory", ent.get("businessEntityStatusCategory").getAsString());
			}
		}

		// Extract nested inventors
		List<String> inventors = new ArrayList<>();
		if (targetObj.has("inventorBag")) {
			JsonElement invElem = targetObj.get("inventorBag");
			if (invElem.isJsonArray()) {
				for (JsonElement e : invElem.getAsJsonArray()) {
					if (e.isJsonObject() && e.getAsJsonObject().has("inventorNameText")) {
						inventors.add(e.getAsJsonObject().get("inventorNameText").getAsString());
					}
				}
			} else if (invElem.isJsonObject() && invElem.getAsJsonObject().has("inventorNameText")) {
				inventors.add(invElem.getAsJsonObject().get("inventorNameText").getAsString());
			}
		}
		if (inventors.isEmpty() && targetObj.has("inventorNameArrayText") && targetObj.get("inventorNameArrayText").isJsonArray()) {
			for (JsonElement inv : targetObj.getAsJsonArray("inventorNameArrayText")) {
				inventors.add(inv.getAsString());
			}
		}
		if (!inventors.isEmpty()) {
			extracted.put("inventors", String.join("\n", inventors));
		} else if (extracted.containsKey("firstInventorName")) {
			extracted.put("inventors", extracted.get("firstInventorName"));
		}

		// Extract nested applicants
		List<String> applicants = new ArrayList<>();
		if (targetObj.has("applicantBag")) {
			JsonElement appElem = targetObj.get("applicantBag");
			if (appElem.isJsonArray()) {
				for (JsonElement e : appElem.getAsJsonArray()) {
					if (e.isJsonObject() && e.getAsJsonObject().has("applicantNameText")) {
						applicants.add(e.getAsJsonObject().get("applicantNameText").getAsString());
					}
				}
			} else if (appElem.isJsonObject() && appElem.getAsJsonObject().has("applicantNameText")) {
				applicants.add(appElem.getAsJsonObject().get("applicantNameText").getAsString());
			}
		}
		if (applicants.isEmpty() && targetObj.has("applicantNameArrayText") && targetObj.get("applicantNameArrayText").isJsonArray()) {
			for (JsonElement app : targetObj.getAsJsonArray("applicantNameArrayText")) {
				applicants.add(app.getAsString());
			}
		}
		if (!applicants.isEmpty()) {
			extracted.put("applicants", String.join("\n", applicants));
		} else if (extracted.containsKey("firstApplicantName")) {
			extracted.put("applicants", extracted.get("firstApplicantName"));
		}

		extractScalar(targetObj, extracted, "patentAssigneeName", "patentAssigneeName");
		extracted.put("statusMessage", "Successful");

		// Also preserve all other top-level keys
		for (Map.Entry<String, JsonElement> entry : targetObj.entrySet()) {
			if (!extracted.containsKey(entry.getKey()) && entry.getValue().isJsonPrimitive()) {
				extracted.put(entry.getKey(), entry.getValue().getAsString());
			}
		}

		return extracted;
	}

	/**
	 * Returns recommended mapping from USPTO API attributes to JUNE Excel Column Headers.
	 */
	public static Map<String, String> getUsptoToExcelFieldMappings() {
		Map<String, String> map = new LinkedHashMap<>();
		map.put("applicationNumberText", "Application Number");
		map.put("filingDate", "Application Filing Date");
		map.put("docketNumber", "App Attr Dock Number");
		map.put("applicationTypeLabelName", "Application Type");
		map.put("patentNumber", "Patent Number");
		map.put("grantDate", "Patent Issue Date");
		map.put("applicationStatusDescriptionText", "Application Status");
		map.put("applicationStatusDate", "Application Status Date");
		map.put("applicationConfirmationNumber", "Confirmation Number");
		map.put("groupArtUnitNumber", "Group Art Number");
		map.put("earliestPublicationNumber", "Early Publication Number");
		map.put("earliestPublicationDate", "Early Publication Date");
		map.put("examinerNameText", "Examiner Name");
		map.put("inventionTitle", "Patent Title");
		map.put("customerNumber", "Correspondence Customer Number");
		map.put("businessEntityStatusCategory", "Entity Size");
		map.put("inventors", "Inventor Names");
		map.put("applicants", "Applicant Names");
		map.put("statusMessage", "Status Message");
		return map;
	}

	private static void extractScalar(JsonObject source, Map<String, Object> target, String jsonKey, String outputKey) {
		if (source.has(jsonKey) && !source.get(jsonKey).isJsonNull()) {
			target.put(outputKey, source.get(jsonKey).getAsString());
		}
	}

	private static String sanitizeApplicationNumber(String appNum) {
		if (appNum == null) return "";
		return appNum.replaceAll("[^0-9]", "");
	}
}
