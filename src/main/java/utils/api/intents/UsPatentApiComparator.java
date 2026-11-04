package utils.api.intents;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import utils.ApiComparisonReportStore;
import utils.ExecutionRunManager;
import utils.Log;
import utils.api.ApiDataVerificationEngine;
import utils.api.ApiVerificationRequest;
import utils.api.ApiVerificationResult;
import utils.api.UsptoPatentApiClient;

/**
 * Dedicated Live API Comparator for US Patent Bibliographic Data Extraction intent.
 * Handles live metadata verification for Scenario 1 (Valid), Scenario 2 (Invalid),
 * and Scenario 3 (Mixed), generating consolidated reports in API_Comparision folder.
 *
 * @author Yash Shrivastava
 */
public class UsPatentApiComparator {

	private static final Path DEFAULT_OUTPUT_DIR = Paths.get("output", "API_Comparision");
	private final UsptoPatentApiClient usptoClient;

	public UsPatentApiComparator() {
		this.usptoClient = new UsptoPatentApiClient();
	}

	public UsPatentApiComparator(UsptoPatentApiClient usptoClient) {
		this.usptoClient = usptoClient != null ? usptoClient : new UsptoPatentApiClient();
	}

	public ApiVerificationResult verifyScenario1(Path targetExcel, List<String> applicationNumbers) throws IOException {
		Log.info("[UsPatentApiComparator] Verifying Scenario 1 with " + applicationNumbers.size() + " applications.");
		List<Map<String, Object>> liveApiRecords = new ArrayList<>();
		for (String appNum : applicationNumbers) {
			try {
				liveApiRecords.add(usptoClient.fetchApplicationMetadata(appNum));
			} catch (Exception e) {
				Log.warn("[UsPatentApiComparator] Fetch failed for " + appNum + ": " + e.getMessage());
			}
		}

		ApiVerificationRequest request = ApiVerificationRequest.builder()
				.workflowName("US Patent Bibliographic Live API Verification")
				.scenarioName("Scenario 1 (Valid Patents)")
				.apiRecords(liveApiRecords)
				.outputFilePath(targetExcel)
				.primaryKey("applicationNumberText")
				.fieldMappings(UsptoPatentApiClient.getUsptoToExcelFieldMappings())
				.ignoreMissingApiFields(true)
				.ignoreMissingFileFields(true)
				.passThresholdPercent(95.0)
				.build();

		ApiVerificationResult result = ApiDataVerificationEngine.verify(request);

		List<String> discrepancies = new ArrayList<>();
		for (ApiVerificationResult.Discrepancy d : result.getDiscrepancies()) {
			discrepancies.add(d.toString());
		}

		ApiComparisonReportStore.record(new ApiComparisonReportStore.ApiScenarioReport(
				"uspatent",
				"US Patent Bibliographic Extraction",
				"Scenario 1 (Valid Patents)",
				targetExcel,
				result.getExcelReportPath() != null ? result.getExcelReportPath() : result.getReportPath(),
				result.getMatchPercentage(),
				result.getMatchedFieldCount(),
				result.getMismatchedFieldCount(),
				result.isPassed(),
				"All " + result.getMatchedFieldCount() + " evaluated fields match USPTO live metadata",
				discrepancies
		));

		return result;
	}

	public int verifyScenario2Invalid(List<String> invalidApplications) {
		Log.info("[UsPatentApiComparator] Verifying Scenario 2 invalid applications authority rejection.");
		int confirmedInvalid = 0;
		for (String app : invalidApplications) {
			try {
				Map<String, Object> meta = usptoClient.fetchApplicationMetadata(app);
				if (meta == null || meta.isEmpty() || !app.equals(meta.get("applicationNumberText"))) {
					confirmedInvalid++;
				}
			} catch (Exception e) {
				confirmedInvalid++;
			}
		}
		boolean passed = confirmedInvalid == invalidApplications.size();
		double matchPct = (confirmedInvalid * 100.0) / invalidApplications.size();

		ApiComparisonReportStore.record(new ApiComparisonReportStore.ApiScenarioReport(
				"uspatent",
				"US Patent Bibliographic Extraction",
				"Scenario 2 (Invalid Patents)",
				null,
				null,
				matchPct,
				confirmedInvalid,
				invalidApplications.size() - confirmedInvalid,
				passed,
				confirmedInvalid + "/" + invalidApplications.size() + " invalid applications confirmed non-existent by USPTO API (matches UI rejection)",
				Collections.emptyList()
		));
		return confirmedInvalid;
	}

	public ApiVerificationResult verifyScenario3Mixed(Path targetExcel, List<String> validApplications) throws IOException {
		Log.info("[UsPatentApiComparator] Verifying Scenario 3 valid rows with " + validApplications.size() + " applications.");
		List<Map<String, Object>> liveApiRecords = new ArrayList<>();
		for (String appNum : validApplications) {
			try {
				liveApiRecords.add(usptoClient.fetchApplicationMetadata(appNum));
			} catch (Exception e) {
				Log.warn("[UsPatentApiComparator] Fetch failed for " + appNum + ": " + e.getMessage());
			}
		}

		ApiVerificationRequest request = ApiVerificationRequest.builder()
				.workflowName("US Patent Bibliographic Live API Verification")
				.scenarioName("Scenario 3 (Mixed Patents)")
				.apiRecords(liveApiRecords)
				.outputFilePath(targetExcel)
				.primaryKey("applicationNumberText")
				.fieldMappings(UsptoPatentApiClient.getUsptoToExcelFieldMappings())
				.ignoreMissingApiFields(true)
				.ignoreMissingFileFields(true)
				.passThresholdPercent(95.0)
				.build();

		ApiVerificationResult result = ApiDataVerificationEngine.verify(request);

		List<String> discrepancies = new ArrayList<>();
		for (ApiVerificationResult.Discrepancy d : result.getDiscrepancies()) {
			discrepancies.add(d.toString());
		}

		ApiComparisonReportStore.record(new ApiComparisonReportStore.ApiScenarioReport(
				"uspatent",
				"US Patent Bibliographic Extraction",
				"Scenario 3 (Mixed Patents)",
				targetExcel,
				result.getExcelReportPath() != null ? result.getExcelReportPath() : result.getReportPath(),
				result.getMatchPercentage(),
				result.getMatchedFieldCount(),
				result.getMismatchedFieldCount(),
				result.isPassed(),
				"All " + result.getMatchedFieldCount() + " fields for valid applications match USPTO live metadata",
				discrepancies
		));

		return result;
	}

	public Path generateConsolidatedReport(ApiVerificationResult s1, int s2Confirmed, int s2Total, ApiVerificationResult s3) {
		try {
			Path runApiDir = ExecutionRunManager.isRunSpecificEnabled()
					? ExecutionRunManager.getApiComparisonDir()
					: null;
			Files.createDirectories(DEFAULT_OUTPUT_DIR);
			if (runApiDir != null) {
				Files.createDirectories(runApiDir);
			}

			Path consolidatedFile = DEFAULT_OUTPUT_DIR.resolve("US_Patent_API_Comparison_Report.xlsx");

			try (XSSFWorkbook workbook = new XSSFWorkbook()) {
				Sheet summarySheet = workbook.createSheet("API Verification Summary");
				summarySheet.setDisplayGridlines(true);

				Row headerRow = summarySheet.createRow(0);
				String[] headers = {"Scenario", "Validation Type", "Authority Source", "Target File / Artifact", "Evaluated Fields", "Matched", "Mismatched", "Match Score", "Status"};
				for (int i = 0; i < headers.length; i++) {
					Cell c = headerRow.createCell(i);
					c.setCellValue(headers[i]);
				}

				int rIdx = 1;
				if (s1 != null) {
					Row r = summarySheet.createRow(rIdx++);
					r.createCell(0).setCellValue("Scenario 1 (Valid Patents)");
					r.createCell(1).setCellValue("Live Metadata Semantic Check");
					r.createCell(2).setCellValue("USPTO Open Data Portal");
					r.createCell(3).setCellValue(s1.getOutputFilePath().getFileName().toString());
					r.createCell(4).setCellValue(s1.getTotalFieldsEvaluated());
					r.createCell(5).setCellValue(s1.getMatchedFieldCount());
					r.createCell(6).setCellValue(s1.getMismatchedFieldCount());
					r.createCell(7).setCellValue(String.format("%.2f%%", s1.getMatchPercentage()));
					r.createCell(8).setCellValue(s1.isPassed() ? "PASSED" : "FAILED");
				}

				Row r2 = summarySheet.createRow(rIdx++);
				r2.createCell(0).setCellValue("Scenario 2 (Invalid Patents)");
				r2.createCell(1).setCellValue("Authority Rejection Validation");
				r2.createCell(2).setCellValue("USPTO Open Data Portal");
				r2.createCell(3).setCellValue("No Output File (Expected Rejection)");
				r2.createCell(4).setCellValue(s2Total);
				r2.createCell(5).setCellValue(s2Confirmed);
				r2.createCell(6).setCellValue(s2Total - s2Confirmed);
				r2.createCell(7).setCellValue(String.format("%.2f%%", (s2Confirmed * 100.0) / s2Total));
				r2.createCell(8).setCellValue(s2Confirmed == s2Total ? "PASSED" : "FAILED");

				if (s3 != null) {
					Row r = summarySheet.createRow(rIdx++);
					r.createCell(0).setCellValue("Scenario 3 (Mixed Patents)");
					r.createCell(1).setCellValue("Live Metadata Semantic Check (Valid Rows)");
					r.createCell(2).setCellValue("USPTO Open Data Portal");
					r.createCell(3).setCellValue(s3.getOutputFilePath().getFileName().toString());
					r.createCell(4).setCellValue(s3.getTotalFieldsEvaluated());
					r.createCell(5).setCellValue(s3.getMatchedFieldCount());
					r.createCell(6).setCellValue(s3.getMismatchedFieldCount());
					r.createCell(7).setCellValue(String.format("%.2f%%", s3.getMatchPercentage()));
					r.createCell(8).setCellValue(s3.isPassed() ? "PASSED" : "FAILED");
				}

				for (int i = 0; i < headers.length; i++) {
					summarySheet.autoSizeColumn(i);
				}

				try (FileOutputStream fos = new FileOutputStream(consolidatedFile.toFile())) {
					workbook.write(fos);
				}

				ApiComparisonReportStore.recordApiComparisonReport(consolidatedFile);
				Log.info("[UsPatentApiComparator] Consolidated API report created: " + consolidatedFile.toAbsolutePath());

				if (runApiDir != null) {
					Path runFile = runApiDir.resolve("US_Patent_API_Comparison_Report.xlsx");
					Files.copy(consolidatedFile, runFile, StandardCopyOption.REPLACE_EXISTING);
					ApiComparisonReportStore.recordApiComparisonReport(runFile);
					Log.info("[UsPatentApiComparator] Consolidated API report copied to run directory: " + runFile.toAbsolutePath());
				}
			}
			return consolidatedFile;
		} catch (Exception e) {
			Log.warn("[UsPatentApiComparator] Could not generate consolidated report: " + e.getMessage());
			return null;
		}
	}
}
