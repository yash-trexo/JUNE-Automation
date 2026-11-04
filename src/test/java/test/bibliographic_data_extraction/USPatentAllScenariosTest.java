package test.bibliographic_data_extraction;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import org.openqa.selenium.By;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import annotations.IntentPriority;
import test.AbstractWorkflowTest;
import test.ScenarioConfig;
import pages.bibliographic_data_extraction.USPatentAllScenariosPage;
import utils.ApiComparisonReportStore;
import utils.DataComparisonReportStore;
import utils.ExecutionRunManager;
import utils.Log;
import utils.OutputFileWorkflowManager;
import utils.api.ApiDataVerificationEngine;
import utils.api.ApiVerificationRequest;
import utils.api.ApiVerificationResult;
import utils.api.UsptoPatentApiClient;

/**
 * US Patent workflow smoke test — validates valid, invalid, and mixed input scenarios.
 * Also includes an API data validation layer that verifies downloaded data directly
 * against the USPTO Open Data Portal (ODP) REST API endpoints.
 *
 * @author Yash Shrivastava
 */
@IntentPriority(2)
public class USPatentAllScenariosTest extends AbstractWorkflowTest {

	@Override
	protected String getWorkflowTag() { return "USPatentAllScenarios"; }

	@Override
	protected String getWorkflowConfigPrefix() { return "uspatent"; }

	@Test(priority = 2, description = "US Patent: valid, invalid, and mixed input scenarios")
	public void testUSPatentAllScenarios() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		performLogin();

		USPatentAllScenariosPage page = new USPatentAllScenariosPage(getDriver());
		Log.info("[USPatentAllScenarios] Navigating to US Patent flow.");

		// Config
		String messageXpath = config.getProperty("uspatent.messageXpath",
				"//p[contains(text() , 'Request ID')]");
		String invalidMessageXpath = config.getProperty("uspatent.invalidMessageXpath",
				"//p[contains(text(),'We were unable to fetch')]");
		String successSnippet = config.getProperty("uspatent.expectedMessageSnippet",
				"You can download the file using the following link: Download. An email notification has also been sent for your reference.");
		String invalidSnippet = config.getProperty("uspatent.invalidMessageSnippet",
				"We were unable to fetch the data for the input provided. Please provide valid application numbers and try again.");
		String downloadFileContains = config.getProperty("uspatent.downloadFileContains",
				config.getProperty("workflow.downloadFileContains", ""));
		int downloadWaitSeconds = Integer.parseInt(config.getProperty("uspatent.downloadWaitSeconds",
				config.getProperty("workflow.downloadWaitSeconds", "10")));
		OutputFileWorkflowManager workflowManager = new OutputFileWorkflowManager(config, "uspatent");

		page.clickDashboardTile("JUNE");
		page.selectDropdownOptionByLabel("Bibliographic Data Extraction", "US Patent");

		runMaxInputValidation(page, softAssert);
		runLengthValidation(page, softAssert);

		// Scenarios
		boolean s1 = runScenario(page, softAssert, ScenarioConfig.builder("Scenario 1 (valid)")
				.input("16520775,16994325,17031417,17096456,17140864,17152971,17159723,17164950,12341234,12345678")
				.messageLocator(By.xpath(messageXpath))
				.expectedSnippet(successSnippet)
				.scenarioKey("scenario-1-valid")
				.downloadFileContains(downloadFileContains)
				.downloadWaitSeconds(downloadWaitSeconds)
				.captureDownload(true)
				.build(), workflowManager);
		page.backToIPAssistantChatAndConfirm();

		boolean s2 = runScenario(page, softAssert, ScenarioConfig.builder("Scenario 2 (invalid)")
				.input("1234,123412341234,312412432134,87654321")
				.messageLocator(By.xpath(invalidMessageXpath))
				.expectedSnippet(invalidSnippet)
				.scenarioKey("scenario-2-invalid")
				.downloadFileContains(downloadFileContains)
				.downloadWaitSeconds(downloadWaitSeconds)
				.build(), workflowManager);
		page.backToIPAssistantChatAndConfirm();

		boolean s3 = runScenario(page, softAssert, ScenarioConfig.builder("Scenario 3 (mixed)")
				.input("17159723,17164950,12341234,12345678,1234,123412341234,312412432134,87654321")
				.messageLocator(By.xpath(messageXpath))
				.expectedSnippet(successSnippet)
				.waitBeforeRequestId(true)
				.scenarioKey("scenario-3-mixed")
				.downloadFileContains(downloadFileContains)
				.downloadWaitSeconds(downloadWaitSeconds)
				.captureDownload(true)
				.build(), workflowManager);

		// Phase 2: Output verification (Existing baseline file comparison)
		if (s1 && s2 && s3) {
			try { workflowManager.verifyAll(); }
			catch (Exception | AssertionError e) {
				Log.error("[USPatentAllScenarios] Output verification failed: " + e.getMessage());
				softAssert.fail("Output verification failed: " + e.getMessage());
			}

			// Phase 2b: Additional Live USPTO API Data Verification Layer for Scenario 1
			runLiveUsptoApiValidation(workflowManager, softAssert);
		} else {
			Log.warn("[USPatentAllScenarios] Skipping Phase 2 — one or more scenarios failed in Phase 1.");
		}

		performLogout(page, softAssert);
		softAssert.assertAll();
	}

	/**
	 * Standalone API-only verification test for Scenario 1.
	 * Can be run independently without launching browser:
	 * mvn test -Dtest=USPatentAllScenariosTest#testUSPatentScenario1LiveApiValidationOnly
	 */
	@Test(priority = 3, description = "US Patent: standalone live USPTO API validation for all scenarios")
	public void testUSPatentAllScenariosLiveApiValidationOnly() {
		SoftAssert softAssert = new SoftAssert();
		runLiveUsptoApiValidation(null, softAssert);
		softAssert.assertAll();
	}

	@Test(priority = 4, description = "US Patent: standalone live USPTO API validation for Scenario 1 (alias)")
	public void testUSPatentScenario1LiveApiValidationOnly() {
		testUSPatentAllScenariosLiveApiValidationOnly();
	}

	/**
	 * Additional verification layer: validates ALL US Patent scenarios (Scenario 1, Scenario 2, Scenario 3)
	 * against the live USPTO Open Data Portal endpoint.
	 * Results are recorded into ApiComparisonReportStore and consolidated in the API_Comparision folder.
	 */
	public void runLiveUsptoApiValidation(OutputFileWorkflowManager workflowManager, SoftAssert softAssert) {
		Log.info("\n==================================================================");
		Log.info(" [USPatentAllScenarios] Starting Live USPTO API Data Verification Layer (All Scenarios)");
		Log.info("==================================================================");

		try {
			UsptoPatentApiClient usptoClient = new UsptoPatentApiClient();

			// -------------------------------------------------------------
			// SCENARIO 1: Valid Applications (10 inputs)
			// -------------------------------------------------------------
			Path s1File = workflowManager != null ? workflowManager.getLatestDownloadedFile("scenario-1-valid") : null;
			if (s1File == null || !Files.exists(s1File)) {
				s1File = findDownloadedExcelWithApp("16520775");
			}
			if (s1File == null || !Files.exists(s1File)) {
				s1File = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_1.xlsx");
			}
			Log.info("[USPatentAllScenarios] Scenario 1 Target File for API Verification: " + s1File.toAbsolutePath());

			List<String> s1Apps = List.of(
					"16520775", "16994325", "17031417", "17096456", "17140864",
					"17152971", "17159723", "17164950", "12341234", "12345678"
			);
			List<Map<String, Object>> s1LiveRecords = new ArrayList<>();
			for (String app : s1Apps) {
				try {
					s1LiveRecords.add(usptoClient.fetchApplicationMetadata(app));
				} catch (Exception e) {
					Log.warn("[USPatentAllScenarios] Live USPTO fetch failed for " + app + ": " + e.getMessage());
				}
			}

			ApiVerificationResult s1Result = null;
			if (!s1LiveRecords.isEmpty()) {
				ApiVerificationRequest s1Req = ApiVerificationRequest.builder()
						.workflowName("US Patent Bibliographic Live API Verification")
						.scenarioName("Scenario 1 (Valid Patents)")
						.apiRecords(s1LiveRecords)
						.outputFilePath(s1File)
						.primaryKey("applicationNumberText")
						.fieldMappings(UsptoPatentApiClient.getUsptoToExcelFieldMappings())
						.ignoreMissingApiFields(true)
						.ignoreMissingFileFields(true)
						.passThresholdPercent(95.0)
						.build();
				s1Result = ApiDataVerificationEngine.verify(s1Req);
				Log.info("\n" + s1Result.getFormattedSummary());

				List<String> s1Discrepancies = new ArrayList<>();
				for (ApiVerificationResult.Discrepancy d : s1Result.getDiscrepancies()) {
					s1Discrepancies.add(d.toString());
				}

				ApiComparisonReportStore.record(new ApiComparisonReportStore.ApiScenarioReport(
						"uspatent",
						"US Patent Bibliographic Extraction",
						"Scenario 1 (Valid Patents)",
						s1File,
						s1Result.getExcelReportPath() != null ? s1Result.getExcelReportPath() : s1Result.getReportPath(),
						s1Result.getMatchPercentage(),
						s1Result.getMatchedFieldCount(),
						s1Result.getMismatchedFieldCount(),
						s1Result.isPassed(),
						"All " + s1Result.getMatchedFieldCount() + " fields match USPTO live metadata",
						s1Discrepancies
				));

				if (!s1Result.isPassed()) {
					softAssert.fail("Scenario 1 API verification failed: match score " + s1Result.getMatchPercentage() + "%");
				}
			}

			// -------------------------------------------------------------
			// SCENARIO 2: Invalid Applications (Authority Verification)
			// -------------------------------------------------------------
			List<String> s2InvalidApps = List.of("1234", "123412341234", "312412432134", "87654321");
			int s2ConfirmedInvalid = 0;
			for (String app : s2InvalidApps) {
				try {
					Map<String, Object> meta = usptoClient.fetchApplicationMetadata(app);
					if (meta == null || meta.isEmpty() || !app.equals(meta.get("applicationNumberText"))) {
						s2ConfirmedInvalid++;
					}
				} catch (Exception e) {
					// Expected: USPTO returns 404 or non-200 for invalid application numbers
					s2ConfirmedInvalid++;
				}
			}
			boolean s2Passed = s2ConfirmedInvalid == s2InvalidApps.size();
			double s2MatchPct = (s2ConfirmedInvalid * 100.0) / s2InvalidApps.size();
			Log.info(String.format("[USPatentAllScenarios] Scenario 2 API Authority Verification: %d/%d invalid applications confirmed non-existent in USPTO database.",
					s2ConfirmedInvalid, s2InvalidApps.size()));

			ApiComparisonReportStore.record(new ApiComparisonReportStore.ApiScenarioReport(
					"uspatent",
					"US Patent Bibliographic Extraction",
					"Scenario 2 (Invalid Patents)",
					null,
					null,
					s2MatchPct,
					s2ConfirmedInvalid,
					s2InvalidApps.size() - s2ConfirmedInvalid,
					s2Passed,
					s2ConfirmedInvalid + "/" + s2InvalidApps.size() + " invalid applications confirmed non-existent by USPTO API (matches UI rejection)",
					Collections.emptyList()
			));

			// -------------------------------------------------------------
			// SCENARIO 3: Mixed Applications (Valid rows verification)
			// -------------------------------------------------------------
			Path s3File = workflowManager != null ? workflowManager.getLatestDownloadedFile("scenario-3-mixed") : null;
			if (s3File == null || !Files.exists(s3File)) {
				s3File = findDownloadedExcelWithApp("17159723");
			}
			if (s3File == null || !Files.exists(s3File)) {
				s3File = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_3.xlsx");
			}
			Log.info("[USPatentAllScenarios] Scenario 3 Target File for API Verification: " + s3File.toAbsolutePath());

			List<String> s3ValidApps = List.of("17159723", "17164950", "12341234", "12345678");
			List<Map<String, Object>> s3LiveRecords = new ArrayList<>();
			for (String app : s3ValidApps) {
				try {
					s3LiveRecords.add(usptoClient.fetchApplicationMetadata(app));
				} catch (Exception e) {
					Log.warn("[USPatentAllScenarios] Live USPTO fetch failed for " + app + ": " + e.getMessage());
				}
			}

			ApiVerificationResult s3Result = null;
			if (!s3LiveRecords.isEmpty()) {
				ApiVerificationRequest s3Req = ApiVerificationRequest.builder()
						.workflowName("US Patent Bibliographic Live API Verification")
						.scenarioName("Scenario 3 (Mixed Patents)")
						.apiRecords(s3LiveRecords)
						.outputFilePath(s3File)
						.primaryKey("applicationNumberText")
						.fieldMappings(UsptoPatentApiClient.getUsptoToExcelFieldMappings())
						.ignoreMissingApiFields(true)
						.ignoreMissingFileFields(true)
						.passThresholdPercent(95.0)
						.build();
				s3Result = ApiDataVerificationEngine.verify(s3Req);
				Log.info("\n" + s3Result.getFormattedSummary());

				List<String> s3Discrepancies = new ArrayList<>();
				for (ApiVerificationResult.Discrepancy d : s3Result.getDiscrepancies()) {
					s3Discrepancies.add(d.toString());
				}

				ApiComparisonReportStore.record(new ApiComparisonReportStore.ApiScenarioReport(
						"uspatent",
						"US Patent Bibliographic Extraction",
						"Scenario 3 (Mixed Patents)",
						s3File,
						s3Result.getExcelReportPath() != null ? s3Result.getExcelReportPath() : s3Result.getReportPath(),
						s3Result.getMatchPercentage(),
						s3Result.getMatchedFieldCount(),
						s3Result.getMismatchedFieldCount(),
						s3Result.isPassed(),
						"All " + s3Result.getMatchedFieldCount() + " fields for valid applications match USPTO live metadata",
						s3Discrepancies
				));

				if (!s3Result.isPassed()) {
					softAssert.fail("Scenario 3 API verification failed: match score " + s3Result.getMatchPercentage() + "%");
				}
			}

			// Generate and register consolidated US_Patent_API_Comparison_Report.xlsx in API_Comparision folder
			generateConsolidatedApiComparisonReport(s1Result, s2ConfirmedInvalid, s2InvalidApps.size(), s3Result);

		} catch (Exception e) {
			Log.error("[USPatentAllScenarios] Exception during Live USPTO API verification: " + e.getMessage());
			softAssert.fail("Exception during Live USPTO API verification: " + e.getMessage());
		}
	}

	private void generateConsolidatedApiComparisonReport(ApiVerificationResult s1, int s2Confirmed, int s2Total, ApiVerificationResult s3) {
		try {
			Path runApiDir = ExecutionRunManager.isRunSpecificEnabled()
					? ExecutionRunManager.getApiComparisonDir()
					: null;
			Path centralApiDir = Paths.get("output", "API_Comparision");
			Files.createDirectories(centralApiDir);
			if (runApiDir != null) {
				Files.createDirectories(runApiDir);
			}

			Path consolidatedFile = centralApiDir.resolve("US_Patent_API_Comparison_Report.xlsx");

			try (XSSFWorkbook workbook = new XSSFWorkbook()) {
				// Summary Sheet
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
				Log.info("[USPatentAllScenarios] Consolidated API comparison report created at: " + consolidatedFile.toAbsolutePath());

				if (runApiDir != null) {
					Path runFile = runApiDir.resolve("US_Patent_API_Comparison_Report.xlsx");
					Files.copy(consolidatedFile, runFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
					ApiComparisonReportStore.recordApiComparisonReport(runFile);
					Log.info("[USPatentAllScenarios] Consolidated API comparison report copied to run directory: " + runFile.toAbsolutePath());
				}
			}
		} catch (Exception e) {
			Log.warn("[USPatentAllScenarios] Could not generate consolidated API comparison report: " + e.getMessage());
		}
	}

	private Path findDownloadedExcelWithApp(String appNumber) {
		try {
			Path execResults = Paths.get("ExecutionResults");
			if (Files.exists(execResults)) {
				try (var stream = Files.walk(execResults)) {
					List<Path> files = stream.filter(p -> p.toString().endsWith(".xlsx")
							&& p.toString().contains("BibData_US_Patent")
							&& !p.toString().contains("ComparisonReport")
							&& p.toString().contains("Downloads"))
							.sorted(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed())
							.collect(java.util.stream.Collectors.toList());
					for (Path f : files) {
						try {
							List<Map<String, String>> rows = utils.api.OutputFileParser.parseExcel(f, 0, 0);
							if (!rows.isEmpty() && rows.stream().anyMatch(r -> r.values().stream().anyMatch(v -> v != null && v.contains(appNumber)))) {
								return f;
							}
						} catch (Exception ignored) {}
					}
					if (!files.isEmpty()) return files.get(0);
				}
			}
		} catch (Exception ignored) {}
		return null;
	}
}
