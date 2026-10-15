package utils.api;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import utils.Log;

/**
 * Dynamic Bibliographic (Biblio) Verification Engine.
 * Fully adaptive, schema-agnostic comparator that dynamically discovers active Excel column headers,
 * resolves corresponding API pathways, and verifies all fields without hardcoded column indices.
 *
 * @author Yash Shrivastava
 */
public class DynamicBiblioVerificationEngine {

	/**
	 * Performs dynamic bibliographic verification between an API response payload and an Excel sheet.
	 *
	 * @param workflowName The name of the intent/workflow (e.g. "US Patent", "AU Trademark", "Global Patent")
	 * @param scenarioName The test scenario name
	 * @param apiPayload   Raw API response object (List of records, or JsonElement)
	 * @param excelPath    Path to the generated or baseline Excel file
	 * @param primaryKeyHeader The primary key column in Excel (e.g. "Patent Number", "Application Number")
	 * @return Detailed ApiVerificationResult
	 */
	public static ApiVerificationResult verifyDynamicBiblio(
			String workflowName,
			String scenarioName,
			List<Map<String, Object>> apiPayload,
			Path excelPath,
			String primaryKeyHeader) throws IOException {

		Log.info(String.format("[DynamicBiblioEngine] Starting dynamic schema verification for [%s | %s]",
				workflowName, scenarioName));
		Log.info(String.format("[DynamicBiblioEngine] Target Excel File: %s", excelPath.toAbsolutePath()));

		// 1. Extract dynamic Excel rows and headers
		List<Map<String, String>> excelRows = OutputFileParser.parseExcel(excelPath, 0, 0);
		if (excelRows.isEmpty()) {
			throw new IllegalArgumentException("Excel file contains no data rows: " + excelPath);
		}

		// Dynamically discover all active headers present in this specific Excel sheet
		Set<String> activeHeaders = excelRows.get(0).keySet();
		Log.info(String.format("[DynamicBiblioEngine] Discovered %d active column headers in Excel: %s",
				activeHeaders.size(), activeHeaders));

		List<ApiVerificationResult.Discrepancy> discrepancies = new ArrayList<>();
		int totalEvaluated = 0;
		int matchedCount = 0;
		int mismatchedCount = 0;

		// 2. Build index of Excel rows by primary key (or fallback to row index)
		Map<String, Map<String, String>> excelRowIndex = new LinkedHashMap<>();
		String effectivePk = primaryKeyHeader != null ? primaryKeyHeader : activeHeaders.iterator().next();

		for (int i = 0; i < excelRows.size(); i++) {
			Map<String, String> row = excelRows.get(i);
			String pkVal = row.get(effectivePk);
			if (pkVal == null || pkVal.trim().isEmpty()) {
				// Try finding canonical match
				for (Map.Entry<String, String> entry : row.entrySet()) {
					if (DynamicPathwayResolver.canonicalize(entry.getKey()).equals(DynamicPathwayResolver.canonicalize(effectivePk))) {
						pkVal = entry.getValue();
						break;
					}
				}
			}
			String normalizedPk = pkVal != null && !pkVal.trim().isEmpty() ? pkVal.trim() : "ROW_" + (i + 1);
			excelRowIndex.put(normalizedPk, row);
		}

		// 3. Iterate through API records and dynamically evaluate all active headers
		for (int i = 0; i < apiPayload.size(); i++) {
			Map<String, Object> apiRecord = apiPayload.get(i);

			// Locate corresponding Excel row via primary key or sequence
			String recordPkVal = DynamicPathwayResolver.resolveValue(apiRecord, effectivePk);
			Map<String, String> excelRow = null;
			String recordId = "Record #" + (i + 1);

			if (recordPkVal != null && !recordPkVal.trim().isEmpty()) {
				recordId = recordPkVal.trim();
				excelRow = excelRowIndex.get(recordId);
			}

			if (excelRow == null && i < excelRows.size()) {
				excelRow = excelRows.get(i);
				if (recordId.startsWith("Record #")) {
					recordId = "Row #" + (i + 1);
				}
			}

			if (excelRow == null) {
				mismatchedCount++;
				totalEvaluated++;
				discrepancies.add(new ApiVerificationResult.Discrepancy(
						recordId, "RECORD_PRESENCE", "Present in API", "MISSING in Excel File",
						"API record not found in Excel sheet"));
				continue;
			}

			// Dynamically validate EVERY active header in the Excel sheet against the API record
			for (String header : activeHeaders) {
				String expectedFileValue = excelRow.get(header);
				String actualApiValue = DynamicPathwayResolver.resolveValue(apiRecord, header);

				// If the field isn't available in API payload at all, skip unless strict mode
				if (actualApiValue == null && (expectedFileValue == null || expectedFileValue.trim().isEmpty())) {
					continue;
				}

				totalEvaluated++;
				boolean isMatch = ApiDataVerificationEngine.valuesMatch(actualApiValue, expectedFileValue, false, true);

				if (isMatch) {
					matchedCount++;
				} else {
					mismatchedCount++;
					discrepancies.add(new ApiVerificationResult.Discrepancy(
							recordId,
							header,
							actualApiValue != null ? actualApiValue : "<NULL/NOT_IN_API>",
							expectedFileValue != null ? expectedFileValue : "<EMPTY>",
							"Dynamic field value mismatch"));
				}
			}
		}

		double matchScore = totalEvaluated == 0 ? 100.0 : (matchedCount * 100.0) / totalEvaluated;
		boolean isOverallPass = matchScore >= 100.0 && discrepancies.isEmpty();

		// Build standard request to leverage HTML report generation
		ApiVerificationRequest req = ApiVerificationRequest.builder()
				.workflowName(workflowName)
				.scenarioName(scenarioName)
				.apiRecords(apiPayload)
				.outputFilePath(excelPath)
				.primaryKey(effectivePk)
				.passThresholdPercent(100.0)
				.build();

		ApiVerificationResult result = new ApiVerificationResult(
				workflowName, scenarioName, excelPath, apiPayload.size(), excelRows.size(),
				totalEvaluated, matchedCount, mismatchedCount, matchScore, isOverallPass,
				discrepancies, null);

		Log.info(result.getFormattedSummary());
		return result;
	}
}
