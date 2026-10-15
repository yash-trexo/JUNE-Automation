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
		this(null);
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

	/**
	 * Fetches patent metadata for a given application number text.
	 *
	 * @param applicationNumberText e.g. "16520775" or "15/834863" (non-digits are sanitized)
	 * @return Parsed Map of flattened bibliographic metadata fields
	 */
	public Map<String, Object> fetchApplicationMetadata(String applicationNumberText) throws IOException, InterruptedException {
		String cleanAppNumber = sanitizeApplicationNumber(applicationNumberText);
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

		return extractMetadataFields(response.getBody());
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

		// The response might be root-level or nested under "patentData", "recordList", or "applicationMetaData"
		if (rootObj.has("patentData") && rootObj.get("patentData").isJsonObject()) {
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
		extractScalar(targetObj, extracted, "inventionTitle", "inventionTitle");
		extractScalar(targetObj, extracted, "applicationStatusDescription", "applicationStatusDescription");
		extractScalar(targetObj, extracted, "applicationStatusDate", "applicationStatusDate");
		extractScalar(targetObj, extracted, "grantDocumentIdentifier", "grantDocumentIdentifier");
		extractScalar(targetObj, extracted, "grantDate", "grantDate");
		extractScalar(targetObj, extracted, "patentNumber", "patentNumber");
		extractScalar(targetObj, extracted, "customerNumber", "customerNumber");
		extractScalar(targetObj, extracted, "entityStatusDescription", "entityStatusDescription");
		extractScalar(targetObj, extracted, "groupArtUnitNumber", "groupArtUnitNumber");
		extractScalar(targetObj, extracted, "examinerNameText", "examinerNameText");
		extractScalar(targetObj, extracted, "confirmationNumber", "confirmationNumber");
		extractScalar(targetObj, extracted, "firstApplicantName", "firstApplicantName");
		extractScalar(targetObj, extracted, "firstInventorName", "firstInventorName");

		// Extract nested entities (e.g. inventors, applicants, attorneys)
		if (targetObj.has("inventorNameArrayText") && targetObj.get("inventorNameArrayText").isJsonArray()) {
			List<String> inventors = new ArrayList<>();
			for (JsonElement inv : targetObj.getAsJsonArray("inventorNameArrayText")) {
				inventors.add(inv.getAsString());
			}
			extracted.put("inventors", String.join("; ", inventors));
		}

		if (targetObj.has("applicantNameArrayText") && targetObj.get("applicantNameArrayText").isJsonArray()) {
			List<String> applicants = new ArrayList<>();
			for (JsonElement app : targetObj.getAsJsonArray("applicantNameArrayText")) {
				applicants.add(app.getAsString());
			}
			extracted.put("applicants", String.join("; ", applicants));
		}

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
		map.put("inventionTitle", "Title");
		map.put("applicationStatusDescription", "Status");
		map.put("grantDocumentIdentifier", "Patent Number");
		map.put("patentNumber", "Patent Number");
		map.put("grantDate", "Patent Issue Date");
		map.put("entityStatusDescription", "Entity Status");
		map.put("customerNumber", "Customer Number");
		map.put("groupArtUnitNumber", "Group Art Unit");
		map.put("confirmationNumber", "Confirmation Number");
		map.put("examinerNameText", "Examiner Name");
		map.put("inventors", "Inventors");
		map.put("applicants", "Applicant / Assignee");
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
