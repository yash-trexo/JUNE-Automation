package utils.api;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import utils.DataComparisonReportStore;
import utils.Log;

/**
 * Core Verification Engine for API Data against Output Files.
 * Performs deep semantic comparison between JSON API responses and
 * tabular records parsed from Excel (.xlsx), CSV, or JSON output files.
 *
 * @author Yash Shrivastava
 */
public class ApiDataVerificationEngine {

	private static final Path DEFAULT_REPORT_DIR = Paths.get("output", "comparison", "api");

	/**
	 * Executes full verification of API response records against an output file.
	 */
	public static ApiVerificationResult verify(ApiVerificationRequest request) throws IOException {
		Log.info(String.format("[ApiVerificationEngine] Starting API Data vs File Verification for [%s | %s]",
				request.getWorkflowName(), request.getScenarioName()));
		Log.info(String.format("[ApiVerificationEngine] Target Output File: %s", request.getOutputFilePath().toAbsolutePath()));

		// 1. Parse Output File Records
		List<Map<String, String>> fileRows;
		Path filePath = request.getOutputFilePath();
		String fileName = filePath.getFileName().toString().toLowerCase();

		if (fileName.endsWith(".xlsx") || fileName.endsWith(".xls")) {
			fileRows = OutputFileParser.parseExcel(filePath, request.getExcelSheetIndex(), request.getExcelHeaderRowIndex());
		} else {
			fileRows = OutputFileParser.parse(filePath);
		}

		List<Map<String, Object>> apiRecords = request.getApiRecords();
		Log.info(String.format("[ApiVerificationEngine] Loaded %d API records and %d File rows",
				apiRecords.size(), fileRows.size()));

		List<ApiVerificationResult.Discrepancy> discrepancies = new ArrayList<>();
		int totalEvaluated = 0;
		int matchedCount = 0;
		int mismatchedCount = 0;

		// 2. Index file rows by Primary Key if configured
		String primaryKey = request.getPrimaryKey();
		Map<String, Map<String, String>> fileRowIndex = new LinkedHashMap<>();

		if (primaryKey != null && !primaryKey.trim().isEmpty()) {
			for (int i = 0; i < fileRows.size(); i++) {
				Map<String, String> row = fileRows.get(i);
				String keyVal = findValueByCanonicalKey(row, primaryKey, request.getFieldMappings(), request.isTrimWhitespace(), request.isCaseSensitive());
				if (keyVal == null || keyVal.isEmpty()) {
					keyVal = "ROW_" + (i + 1);
				}
				fileRowIndex.put(normalizeKey(keyVal, request.isCaseSensitive()), row);
			}
		}

		// 3. Evaluate each API record against corresponding file row
		int maxIterations = Math.max(apiRecords.size(), fileRows.size());

		for (int i = 0; i < apiRecords.size(); i++) {
			Map<String, Object> apiRecord = apiRecords.get(i);
			Map<String, String> fileRow = null;
			String recordIdentifier = "Record #" + (i + 1);

			if (primaryKey != null && !fileRowIndex.isEmpty()) {
				Object apiPkVal = apiRecord.get(primaryKey);
				if (apiPkVal == null) {
					// Check canonical key
					apiPkVal = findInApiRecord(apiRecord, primaryKey);
				}
				if (apiPkVal != null) {
					recordIdentifier = String.valueOf(apiPkVal);
					fileRow = fileRowIndex.get(normalizeKey(recordIdentifier, request.isCaseSensitive()));
				}
			}

			if (fileRow == null && i < fileRows.size()) {
				fileRow = fileRows.get(i);
			}

			if (fileRow == null) {
				mismatchedCount++;
				totalEvaluated++;
				discrepancies.add(new ApiVerificationResult.Discrepancy(
						recordIdentifier, "RECORD_EXISTS", "Present in API", "MISSING in Output File",
						"API record had no matching row in output file"));
				continue;
			}

			// Verify fields in API record
			for (Map.Entry<String, Object> apiEntry : apiRecord.entrySet()) {
				String apiField = apiEntry.getKey();
				Object rawApiValue = apiEntry.getValue();

				// If nested object or array, skip deep scalar verification or serialize
				if (rawApiValue instanceof Map || rawApiValue instanceof List) {
					continue;
				}

				String apiValueStr = rawApiValue == null ? "" : String.valueOf(rawApiValue);
				String matchingFileHeader = resolveFileColumnHeader(apiField, fileRow, request.getFieldMappings());

				if (matchingFileHeader == null) {
					if (!request.isIgnoreMissingFileFields()) {
						totalEvaluated++;
						mismatchedCount++;
						discrepancies.add(new ApiVerificationResult.Discrepancy(
								recordIdentifier, apiField, apiValueStr, "COLUMN_NOT_FOUND",
								"Field from API not found as column header in file"));
					}
					continue;
				}

				String fileValueStr = fileRow.get(matchingFileHeader);
				totalEvaluated++;

				if (valuesMatch(apiValueStr, fileValueStr, request.isCaseSensitive(), request.isTrimWhitespace())) {
					matchedCount++;
				} else {
					mismatchedCount++;
					discrepancies.add(new ApiVerificationResult.Discrepancy(
							recordIdentifier, apiField + " (" + matchingFileHeader + ")",
							apiValueStr, fileValueStr, "Value mismatch between API and Output File"));
				}
			}
		}

		// Check for orphan file rows not present in API
		if (!request.isIgnoreMissingApiFields() && fileRows.size() > apiRecords.size()) {
			int orphanCount = fileRows.size() - apiRecords.size();
			totalEvaluated += orphanCount;
			mismatchedCount += orphanCount;
			discrepancies.add(new ApiVerificationResult.Discrepancy(
					"FILE_ROW_COUNT", "ROW_COUNT_MISMATCH",
					"API has " + apiRecords.size() + " records",
					"File has " + fileRows.size() + " rows",
					"Output file contains extra rows not returned by API"));
		}

		double matchPercentage = totalEvaluated == 0 ? 100.0 : (matchedCount * 100.0) / totalEvaluated;
		boolean passed = matchPercentage >= request.getPassThresholdPercent() && discrepancies.isEmpty();

		// 4. Generate HTML Report
		Path reportPath = generateHtmlReport(request, apiRecords.size(), fileRows.size(),
				totalEvaluated, matchedCount, mismatchedCount, matchPercentage, passed, discrepancies);

		ApiVerificationResult result = new ApiVerificationResult(
				request.getWorkflowName(), request.getScenarioName(), request.getOutputFilePath(),
				apiRecords.size(), fileRows.size(), totalEvaluated, matchedCount, mismatchedCount,
				matchPercentage, passed, discrepancies, reportPath);

		// 5. Integrate with Centralized DataComparisonReportStore
		try {
			List<String> discrepancyStrings = new ArrayList<>();
			for (ApiVerificationResult.Discrepancy d : discrepancies) {
				discrepancyStrings.add(d.toString());
			}
			DataComparisonReportStore.record(DataComparisonReportStore.ScenarioComparisonReport.custom(
					request.getWorkflowName(),
					request.getWorkflowName(),
					request.getScenarioName(),
					"1",
					"API-REQ-" + System.currentTimeMillis(),
					request.getOutputFilePath(),
					reportPath,
					matchPercentage,
					discrepancyStrings,
					passed,
					matchedCount,
					mismatchedCount,
					reportPath
			));
		} catch (Throwable t) {
			Log.warn("[ApiVerificationEngine] Centralized report store registration: " + t.getMessage());
		}

		Log.info(result.getFormattedSummary());
		return result;
	}

	// ─── Value Comparison Helpers ───────────────────────────────

	public static boolean valuesMatch(String val1, String val2, boolean caseSensitive, boolean trimWhitespace) {
		String s1 = val1 == null ? "" : val1;
		String s2 = val2 == null ? "" : val2;

		if (trimWhitespace) {
			s1 = s1.trim();
			s2 = s2.trim();
		}

		if (!caseSensitive) {
			s1 = s1.toLowerCase();
			s2 = s2.toLowerCase();
		}

		if (s1.equals(s2)) {
			return true;
		}

		// Semantic number normalization (e.g., 100.0 vs 100 or 1,000 vs 1000)
		String cleanNum1 = s1.replaceAll("[,\\s]", "");
		String cleanNum2 = s2.replaceAll("[,\\s]", "");
		try {
			double d1 = Double.parseDouble(cleanNum1);
			double d2 = Double.parseDouble(cleanNum2);
			if (Math.abs(d1 - d2) < 0.000001) {
				return true;
			}
		} catch (NumberFormatException ignored) {
		}

		// Date semantic normalization (e.g. 2024-05-12 vs 05/12/2024 or 2024/05/12)
		String cleanDate1 = s1.replaceAll("[-/.]", "");
		String cleanDate2 = s2.replaceAll("[-/.]", "");
		if (!cleanDate1.isEmpty() && cleanDate1.equals(cleanDate2)) {
			return true;
		}

		return false;
	}

	private static String resolveFileColumnHeader(String apiField, Map<String, String> fileRow,
			Map<String, String> explicitMappings) {
		// 1. Explicit mapping lookup
		if (explicitMappings != null && explicitMappings.containsKey(apiField)) {
			String mappedHeader = explicitMappings.get(apiField);
			if (fileRow.containsKey(mappedHeader)) {
				return mappedHeader;
			}
		}

		// 2. Direct exact match
		if (fileRow.containsKey(apiField)) {
			return apiField;
		}

		// 3. Canonical matching (ignoring case, spaces, underscores, dashes)
		String canonicalApiField = canonicalize(apiField);
		for (String header : fileRow.keySet()) {
			if (canonicalize(header).equals(canonicalApiField)) {
				return header;
			}
		}

		return null;
	}

	private static String findValueByCanonicalKey(Map<String, String> row, String key,
			Map<String, String> mappings, boolean trim, boolean caseSensitive) {
		String header = resolveFileColumnHeader(key, row, mappings);
		if (header != null) {
			String val = row.get(header);
			return trim && val != null ? val.trim() : val;
		}
		return null;
	}

	private static Object findInApiRecord(Map<String, Object> record, String key) {
		if (record.containsKey(key)) {
			return record.get(key);
		}
		String target = canonicalize(key);
		for (Map.Entry<String, Object> e : record.entrySet()) {
			if (canonicalize(e.getKey()).equals(target)) {
				return e.getValue();
			}
		}
		return null;
	}

	private static String canonicalize(String str) {
		if (str == null) return "";
		return str.toLowerCase().replaceAll("[^a-z0-9]", "");
	}

	private static String normalizeKey(String key, boolean caseSensitive) {
		if (key == null) return "";
		return caseSensitive ? key.trim() : key.trim().toLowerCase();
	}

	// ─── HTML Report Generator ──────────────────────────────────

	private static Path generateHtmlReport(ApiVerificationRequest request, int apiCount, int fileCount,
			int totalFields, int matchedFields, int mismatchedFields, double matchPct,
			boolean passed, List<ApiVerificationResult.Discrepancy> discrepancies) {
		try {
			Files.createDirectories(DEFAULT_REPORT_DIR);
			String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
			String sanitizedWorkflow = request.getWorkflowName().replaceAll("[^a-zA-Z0-9_-]", "_");
			String sanitizedScenario = request.getScenarioName().replaceAll("[^a-zA-Z0-9_-]", "_");
			Path reportFile = DEFAULT_REPORT_DIR.resolve(String.format("ApiVerification_%s_%s_%s.html",
					sanitizedWorkflow, sanitizedScenario, timestamp));

			StringBuilder html = new StringBuilder();
			html.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"UTF-8\">\n")
				.append("<title>API Integration Verification - ").append(request.getWorkflowName()).append("</title>\n")
				.append("<style>\n")
				.append("body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; background-color: #f8f9fa; color: #333; margin: 0; padding: 20px; }\n")
				.append(".container { max-width: 1100px; margin: 0 auto; background: #fff; border-radius: 8px; box-shadow: 0 4px 12px rgba(0,0,0,0.08); padding: 30px; }\n")
				.append(".header { display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #e9ecef; padding-bottom: 15px; margin-bottom: 25px; }\n")
				.append(".badge { padding: 8px 16px; border-radius: 20px; font-weight: bold; font-size: 14px; text-transform: uppercase; }\n")
				.append(".badge-pass { background-color: #d4edda; color: #155724; border: 1px solid #c3e6cb; }\n")
				.append(".badge-fail { background-color: #f8d7da; color: #721c24; border: 1px solid #f5c6cb; }\n")
				.append(".stats-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 15px; margin-bottom: 30px; }\n")
				.append(".stat-card { background: #fdfdfd; border: 1px solid #e2e8f0; border-radius: 6px; padding: 15px; text-align: center; }\n")
				.append(".stat-val { font-size: 24px; font-weight: bold; margin-top: 5px; color: #1a202c; }\n")
				.append(".stat-label { font-size: 12px; color: #718096; text-transform: uppercase; letter-spacing: 0.5px; }\n")
				.append("table { width: 100%; border-collapse: collapse; margin-top: 15px; font-size: 13px; }\n")
				.append("th, td { padding: 10px 14px; text-align: left; border: 1px solid #e2e8f0; }\n")
				.append("th { background-color: #edf2f7; color: #2d3748; }\n")
				.append("tr:nth-child(even) { background-color: #f7fafc; }\n")
				.append(".meta-row { margin-bottom: 8px; font-size: 14px; color: #4a5568; }\n")
				.append(".meta-label { font-weight: 600; width: 160px; display: inline-block; }\n")
				.append("</style>\n</head>\n<body>\n<div class=\"container\">\n")
				.append("<div class=\"header\">\n<div>\n")
				.append("<h2 style=\"margin:0;\">API Integration Data Verification</h2>\n")
				.append("<div style=\"color:#718096; font-size:13px; margin-top:4px;\">JUNE Test Automation Engine</div>\n</div>\n")
				.append("<span class=\"badge ").append(passed ? "badge-pass" : "badge-fail").append("\">")
				.append(passed ? "PASSED (" : "FAILED (").append(String.format("%.1f%%)", matchPct)).append("</span>\n</div>\n")
				.append("<div class=\"meta-row\"><span class=\"meta-label\">Workflow:</span> ").append(request.getWorkflowName()).append("</div>\n")
				.append("<div class=\"meta-row\"><span class=\"meta-label\">Scenario:</span> ").append(request.getScenarioName()).append("</div>\n")
				.append("<div class=\"meta-row\"><span class=\"meta-label\">Output File:</span> ").append(request.getOutputFilePath().toAbsolutePath()).append("</div>\n")
				.append("<div class=\"meta-row\"><span class=\"meta-label\">Generated At:</span> ").append(timestamp).append("</div>\n")
				.append("<hr style=\"border:0; border-top:1px solid #e2e8f0; margin: 20px 0;\">\n")
				.append("<div class=\"stats-grid\">\n")
				.append("<div class=\"stat-card\"><div class=\"stat-label\">API Records</div><div class=\"stat-val\">").append(apiCount).append("</div></div>\n")
				.append("<div class=\"stat-card\"><div class=\"stat-label\">File Records</div><div class=\"stat-val\">").append(fileCount).append("</div></div>\n")
				.append("<div class=\"stat-card\"><div class=\"stat-label\">Matched Fields</div><div class=\"stat-val\" style=\"color:#28a745;\">").append(matchedFields).append("</div></div>\n")
				.append("<div class=\"stat-card\"><div class=\"stat-label\">Mismatches</div><div class=\"stat-val\" style=\"color:").append(mismatchedFields > 0 ? "#dc3545" : "#28a745").append(";\">").append(mismatchedFields).append("</div></div>\n")
				.append("</div>\n");

			if (discrepancies.isEmpty()) {
				html.append("<div style=\"padding: 15px; background: #e8f5e9; border: 1px solid #c8e6c9; border-radius: 4px; color: #2e7d32; font-weight: 500;\">")
					.append("✓ Complete Match! All ").append(totalFields).append(" evaluated data fields from API match the output file perfectly.")
					.append("</div>\n");
			} else {
				html.append("<h3>Detected Discrepancies (").append(discrepancies.size()).append(")</h3>\n")
					.append("<table>\n<thead>\n<tr><th>#</th><th>Record Identifier</th><th>Field Name</th><th>API Value</th><th>Output File Value</th><th>Details</th></tr>\n</thead>\n<tbody>\n");
				int idx = 0;
				for (ApiVerificationResult.Discrepancy d : discrepancies) {
					idx++;
					html.append("<tr>")
						.append("<td>").append(idx).append("</td>")
						.append("<td><b>").append(escapeHtml(d.getRecordKey())).append("</b></td>")
						.append("<td><code>").append(escapeHtml(d.getFieldName())).append("</code></td>")
						.append("<td style=\"color:#0056b3;\">").append(escapeHtml(d.getApiValue())).append("</td>")
						.append("<td style=\"color:#28a745;\">").append(escapeHtml(d.getFileValue())).append("</td>")
						.append("<td>").append(escapeHtml(d.getDetails())).append("</td>")
						.append("</tr>\n");
				}
				html.append("</tbody>\n</table>\n");
			}

			html.append("</div>\n</body>\n</html>");
			Files.writeString(reportFile, html.toString(), StandardCharsets.UTF_8);
			return reportFile;
		} catch (Exception e) {
			Log.warn("[ApiVerificationEngine] Failed to generate HTML report: " + e.getMessage());
			return null;
		}
	}

	private static String escapeHtml(String text) {
		if (text == null) return "";
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}
}
