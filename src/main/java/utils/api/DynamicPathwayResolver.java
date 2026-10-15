package utils.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import utils.Log;

/**
 * Intelligent Dynamic Pathway Resolver for API Responses.
 * Automatically traverses arbitrary nested JSON objects/arrays and maps
 * arbitrary, dynamically-provided Excel column headers to their corresponding
 * API fields using semantic canonicalization, synonym aliases, and nested path discovery.
 *
 * @author Yash Shrivastava
 */
public class DynamicPathwayResolver {

	// Common synonym dictionary for IP / Patent & Trademark domains
	private static final Map<String, List<String>> SYNONYM_MAP = new LinkedHashMap<>();

	static {
		registerSynonyms("applicationnumber", "applicationnumbertext", "appnumber", "appno", "appl_num", "application_no", "applicationid", "appnum");
		registerSynonyms("applicationfilingdate", "filingdate", "appfilingdate", "applicationdate", "filing_date", "filedate");
		registerSynonyms("patentnumber", "grantdocumentidentifier", "patentno", "patnum", "grantnumber", "docnumber", "patent_num");
		registerSynonyms("patentissuedate", "grantdate", "issuedate", "publicationdate", "pubdate", "issue_date", "patentdate");
		registerSynonyms("title", "inventiontitle", "patenttitle", "trademarkname", "marktext", "titletext", "invention_title");
		registerSynonyms("status", "applicationstatusdescription", "legalstatus", "statusdescription", "statustext", "casestatus", "currentstatus");
		registerSynonyms("entitystatus", "entitystatusdescription", "entitytype", "entitysize");
		registerSynonyms("examinername", "examinernametext", "examiner", "examinerfullname");
		registerSynonyms("groupartunit", "groupartunitnumber", "artunit", "gau");
		registerSynonyms("customernumber", "customerno", "custnum", "customernumbertext");
		registerSynonyms("confirmationnumber", "confirmationno", "confnum");
		registerSynonyms("inventors", "inventornamearraytext", "firstinventorname", "inventorlist", "inventornames");
		registerSynonyms("applicants", "applicantnamearraytext", "firstapplicantname", "assigneename", "applicantlist", "applicantassignee");
		registerSynonyms("attorneydocketnumber", "docketnumber", "appattrdocknumber", "docknum", "custdocketnumber", "internaldocketnumber");
		registerSynonyms("correspondenceaddress", "addressline1", "addressline2", "correspondencename", "corradr");
	}

	private static void registerSynonyms(String canonical, String... aliases) {
		List<String> list = new ArrayList<>();
		list.add(canonical);
		for (String a : aliases) {
			list.add(canonicalize(a));
		}
		SYNONYM_MAP.put(canonical, list);
	}

	/**
	 * Dynamically resolves the value for a target Excel header from an API JSON element / map.
	 * Searches across root object, standard envelope wrappers (patentData, recordList, etc.),
	 * and nested structures.
	 *
	 * @param apiPayload JsonElement or Map<String, Object> representing the API response
	 * @param excelHeader The active column header from Excel (e.g. "Application Number", "Status", "Custom Header X")
	 * @return Extracted value as a normalized String, or null if not found
	 */
	public static String resolveValue(Object apiPayload, String excelHeader) {
		if (apiPayload == null || excelHeader == null || excelHeader.trim().isEmpty()) {
			return null;
		}

		String canonicalHeader = canonicalize(excelHeader);
		Set<String> searchCandidates = getSearchCandidates(canonicalHeader);

		if (apiPayload instanceof Map) {
			@SuppressWarnings("unchecked")
			Map<String, Object> map = (Map<String, Object>) apiPayload;
			return findInMap(map, searchCandidates);
		} else if (apiPayload instanceof JsonElement) {
			JsonElement json = (JsonElement) apiPayload;
			return findInJson(json, searchCandidates);
		}

		return null;
	}

	/**
	 * Dynamically flattens any JSON response tree into a normalized lookup map
	 * of CanonicalKey -> Value, enabling O(1) instant resolution for any Excel header.
	 */
	public static Map<String, String> flattenJsonToCanonicalMap(JsonElement root) {
		Map<String, String> flatMap = new LinkedHashMap<>();
		if (root == null || root.isJsonNull()) {
			return flatMap;
		}

		flattenRecursive(root, "", flatMap);
		return flatMap;
	}

	private static void flattenRecursive(JsonElement element, String currentPath, Map<String, String> flatMap) {
		if (element.isJsonObject()) {
			JsonObject obj = element.getAsJsonObject();
			for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
				String key = entry.getKey();
				String canonical = canonicalize(key);
				JsonElement child = entry.getValue();

				if (child.isJsonPrimitive()) {
					flatMap.putIfAbsent(canonical, child.getAsString());
					if (!currentPath.isEmpty()) {
						flatMap.put(canonicalize(currentPath + "_" + key), child.getAsString());
					}
				} else if (child.isJsonArray()) {
					JsonArray arr = child.getAsJsonArray();
					List<String> primitiveValues = new ArrayList<>();
					for (int i = 0; i < arr.size(); i++) {
						JsonElement item = arr.get(i);
						if (item.isJsonPrimitive()) {
							primitiveValues.add(item.getAsString());
						} else {
							flattenRecursive(item, key + "_" + i, flatMap);
						}
					}
					if (!primitiveValues.isEmpty()) {
						flatMap.putIfAbsent(canonical, String.join("; ", primitiveValues));
					}
				} else if (child.isJsonObject()) {
					flattenRecursive(child, key, flatMap);
				}
			}
		} else if (element.isJsonArray()) {
			JsonArray arr = element.getAsJsonArray();
			for (int i = 0; i < arr.size(); i++) {
				flattenRecursive(arr.get(i), String.valueOf(i), flatMap);
			}
		}
	}

	private static String findInMap(Map<String, Object> map, Set<String> candidates) {
		// Direct canonical search
		for (Map.Entry<String, Object> entry : map.entrySet()) {
			String keyCanonical = canonicalize(entry.getKey());
			if (candidates.contains(keyCanonical)) {
				return entry.getValue() != null ? String.valueOf(entry.getValue()) : "";
			}
		}

		// Search nested maps/envelopes (e.g. patentData, data, records)
		for (Object val : map.values()) {
			if (val instanceof Map) {
				@SuppressWarnings("unchecked")
				String nestedResult = findInMap((Map<String, Object>) val, candidates);
				if (nestedResult != null) {
					return nestedResult;
				}
			} else if (val instanceof List) {
				for (Object item : (List<?>) val) {
					if (item instanceof Map) {
						@SuppressWarnings("unchecked")
						String nestedResult = findInMap((Map<String, Object>) item, candidates);
						if (nestedResult != null) {
							return nestedResult;
						}
					}
				}
			}
		}
		return null;
	}

	private static String findInJson(JsonElement element, Set<String> candidates) {
		Map<String, String> flat = flattenJsonToCanonicalMap(element);
		for (String candidate : candidates) {
			if (flat.containsKey(candidate)) {
				return flat.get(candidate);
			}
		}
		return null;
	}

	private static Set<String> getSearchCandidates(String canonicalHeader) {
		Set<String> candidates = new HashSet<>();
		candidates.add(canonicalHeader);

		for (Map.Entry<String, List<String>> entry : SYNONYM_MAP.entrySet()) {
			if (entry.getValue().contains(canonicalHeader) || entry.getKey().equals(canonicalHeader)) {
				candidates.addAll(entry.getValue());
			}
		}
		return candidates;
	}

	public static String canonicalize(String str) {
		if (str == null) return "";
		return str.toLowerCase().replaceAll("[^a-z0-9]", "");
	}
}
