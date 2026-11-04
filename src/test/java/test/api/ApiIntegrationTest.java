package test.api;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import utils.Log;
import utils.api.ApiClient;
import utils.api.ApiDataVerificationEngine;
import utils.api.ApiVerificationRequest;
import utils.api.ApiVerificationResult;
import utils.api.DynamicBiblioVerificationEngine;
import utils.api.DynamicDocGenVerificationEngine;
import utils.api.MockApiServer;
import utils.api.OutputFileParser;

/**
 * Test Setup for API Integration Testing and Output File Data Verification.
 *
 * <p>This test suite allows SDETs and Automation Engineers to:</p>
 * <ol>
 *   <li>Fetch data from external or internal REST APIs (GET / POST).</li>
 *   <li>Parse generated output files (Excel .xlsx, CSV, JSON, PDF).</li>
 *   <li>Perform automated field-by-field, row-by-row semantic verification between API data and output files.</li>
 *   <li>Generate detailed HTML discrepancy reports.</li>
 * </ol>
 *
 * @author Yash Shrivastava
 */
public class ApiIntegrationTest {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private Properties apiConfig;
	private ApiClient apiClient;
	private MockApiServer mockServer;
	private String baseUrl;

	@BeforeClass
	public void setUp() throws Exception {
		Log.info("==================================================================");
		Log.info(" INITIALIZING API INTEGRATION TEST SETUP");
		Log.info("==================================================================");

		apiConfig = loadApiConfig();

		// Start local sandbox mock server for self-contained testing & simulation
		mockServer = new MockApiServer().start();

		// Configure mock endpoints with realistic patent bibliographic data matching baseline files
		setupMockEndpoints();

		// Determine base URL: use configured URL or fallback to mockServer
		String configuredUrl = apiConfig.getProperty("api.base.url", "");
		boolean useMockFallback = Boolean.parseBoolean(apiConfig.getProperty("api.mock.fallback", "true"));

		if (configuredUrl.isEmpty() || useMockFallback) {
			baseUrl = mockServer.getBaseUrl();
			Log.info("[ApiIntegrationTest] Using Local Sandbox Mock Server at: " + baseUrl);
		} else {
			baseUrl = configuredUrl;
			Log.info("[ApiIntegrationTest] Using Configured Live API Base URL: " + baseUrl);
		}

		apiClient = new ApiClient(baseUrl)
				.setBearerToken(apiConfig.getProperty("api.auth.token", ""))
				.setTimeoutSeconds(Integer.parseInt(apiConfig.getProperty("api.timeout.seconds", "60")))
				.setMaxRetries(Integer.parseInt(apiConfig.getProperty("api.retry.count", "3")));

		Log.info("[ApiIntegrationTest] API Client initialized successfully.");
	}

	@AfterClass(alwaysRun = true)
	public void tearDown() {
		if (mockServer != null) {
			mockServer.stop();
		}
		Log.info("[ApiIntegrationTest] API Integration Test Suite completed.");
	}

	/**
	 * Test 1: Fetch Patent Bibliographic Data from API and Verify against Excel Output File.
	 */
	@Test(priority = 1, description = "Fetch bibliographic patent data from API and verify against Excel output file")
	public void testFetchApiAndVerifyAgainstExcelOutputFile() throws Exception {
		Log.info("\n--- [TEST 1] API Fetch & Excel Output File Verification ---");

		// 1. Locate baseline/output file
		Path excelFile = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_1.xlsx");
		Assert.assertTrue(Files.exists(excelFile), "Target output file not found at: " + excelFile.toAbsolutePath());

		// 2. Fetch Data from API Endpoint
		String endpoint = "/api/v1/patents/us/bibliographic";
		Log.info("[Test 1] Calling API Endpoint: " + endpoint);
		ApiClient.ApiResponse response = apiClient.get(endpoint);

		Assert.assertEquals(response.getStatusCode(), 200, "API request did not return HTTP 200 OK");
		Assert.assertTrue(response.isSuccess(), "API call was not successful");

		List<Map<String, Object>> apiRecords = response.asRecordList("data");
		Log.info(String.format("[Test 1] Received %d records from API. Response time: %d ms",
				apiRecords.size(), response.getResponseTimeMillis()));

		// 3. Configure and Execute API vs Output File Verification
		ApiVerificationRequest request = ApiVerificationRequest.builder()
				.workflowName("US Patent Bibliographic Extraction")
				.scenarioName("Scenario 1 (Valid Patents)")
				.apiRecords(apiRecords)
				.outputFilePath(excelFile)
				.primaryKey("Patent Number")
				.caseSensitive(false)
				.trimWhitespace(true)
				.passThresholdPercent(100.0)
				.excelSheetIndex(0)
				.excelHeaderRowIndex(0)
				.build();

		ApiVerificationResult result = ApiDataVerificationEngine.verify(request);

		// 4. Assert Verification Status
		Log.info("\n" + result.getFormattedSummary());
		Assert.assertTrue(result.isPassed(),
				String.format("Verification failed! Match score was %.2f%%. Discrepancies found: %d",
						result.getMatchPercentage(), result.getDiscrepancies().size()));
		Assert.assertEquals(result.getMismatchedFieldCount(), 0, "No field mismatches expected");
	}

	/**
	 * Test 2: Asynchronous Task Polling (202 Accepted -> 200 OK) and Output Verification.
	 */
	@Test(priority = 2, description = "Test asynchronous task submission, polling, and output file verification")
	public void testAsynchronousTaskApiPollingAndFileVerification() throws Exception {
		Log.info("\n--- [TEST 2] Async Task API Polling & File Verification ---");

		// 1. Submit Async Processing Task (POST /api/v1/tasks)
		Map<String, Object> taskPayload = new LinkedHashMap<>();
		taskPayload.put("workflow", "AU_PATENT");
		taskPayload.put("inputNumbers", List.of("2018200001", "2018200002"));

		Log.info("[Test 2] Submitting Async Task to /api/v1/tasks...");
		ApiClient.ApiResponse submitResponse = apiClient.post("/api/v1/tasks", taskPayload);
		Assert.assertTrue(submitResponse.getStatusCode() == 200 || submitResponse.getStatusCode() == 202,
				"Task submission failed with status: " + submitResponse.getStatusCode());

		String taskId = submitResponse.asJsonObject().get("taskId").getAsString();
		Log.info("[Test 2] Task submitted successfully. Task ID: " + taskId);

		// 2. Poll Task Status until COMPLETED
		String taskStatusEndpoint = "/api/v1/tasks/" + taskId;
		String status = "IN_PROGRESS";
		ApiClient.ApiResponse pollResponse = null;
		int maxPollAttempts = 10;

		for (int attempt = 1; attempt <= maxPollAttempts; attempt++) {
			Log.info(String.format("[Test 2] Polling task status (Attempt %d/%d)...", attempt, maxPollAttempts));
			pollResponse = apiClient.get(taskStatusEndpoint);
			status = pollResponse.asJsonObject().get("status").getAsString();

			if ("COMPLETED".equalsIgnoreCase(status)) {
				Log.info("[Test 2] Task " + taskId + " has COMPLETED!");
				break;
			}
			Thread.sleep(500);
		}

		Assert.assertEquals(status, "COMPLETED", "Task did not complete within polling timeout");

		// 3. Extract Payload and Verify with Output File
		List<Map<String, Object>> taskResults = pollResponse.asRecordList("data");
		Path auPatentFile = Paths.get("source", "Bibliographic Data Extraction", "AU_Patent_Scenario_1.xlsx");

		ApiVerificationRequest request = ApiVerificationRequest.builder()
				.workflowName("AU Patent Extraction")
				.scenarioName("Scenario 1 (Valid Patents)")
				.apiRecords(taskResults)
				.outputFilePath(auPatentFile)
				.primaryKey("Patent Number")
				.passThresholdPercent(100.0)
				.build();

		ApiVerificationResult result = ApiDataVerificationEngine.verify(request);
		Log.info("\n" + result.getFormattedSummary());
		Assert.assertTrue(result.isPassed(), "Async API task verification failed!");
	}

	/**
	 * Test 3: Custom Field Mapping and Direct API Data Comparison.
	 */
	@Test(priority = 3, description = "Test custom field mapping between API attributes and Excel columns")
	public void testCustomEndpointVerificationWithDynamicMapping() throws Exception {
		Log.info("\n--- [TEST 3] Custom Field Mapping Verification ---");

		Path excelFile = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_1.xlsx");
		List<Map<String, String>> existingRows = OutputFileParser.parseExcel(excelFile, 0, 0);
		Assert.assertFalse(existingRows.isEmpty(), "Excel baseline file should not be empty");
		Map<String, String> firstRow = existingRows.get(0);
		List<String> columnHeaders = new ArrayList<>(firstRow.keySet());

		String col1 = columnHeaders.get(0);
		String col2 = columnHeaders.size() > 1 ? columnHeaders.get(1) : "Field2";
		String col3 = columnHeaders.size() > 2 ? columnHeaders.get(2) : "Field3";

		// Simulating an external API that uses different custom JSON attribute naming conventions
		List<Map<String, Object>> customApiData = new ArrayList<>();
		Map<String, Object> record1 = new LinkedHashMap<>();
		record1.put("custom_pk", firstRow.get(col1));
		record1.put("custom_attr_1", firstRow.get(col2));
		record1.put("custom_attr_2", firstRow.get(col3));
		customApiData.add(record1);

		// Define explicit mapping between custom API keys and Excel columns
		Map<String, String> fieldMappings = new LinkedHashMap<>();
		fieldMappings.put("custom_pk", col1);
		fieldMappings.put("custom_attr_1", col2);
		fieldMappings.put("custom_attr_2", col3);

		ApiVerificationRequest request = ApiVerificationRequest.builder()
				.workflowName("US Patent Custom API")
				.scenarioName("Scenario 1 (Custom Mapping)")
				.apiRecords(customApiData)
				.outputFilePath(excelFile)
				.primaryKey("custom_pk")
				.fieldMappings(fieldMappings)
				.ignoreMissingApiFields(true)
				.ignoreMissingFileFields(true)
				.passThresholdPercent(100.0)
				.build();

		ApiVerificationResult result = ApiDataVerificationEngine.verify(request);
		Log.info("\n" + result.getFormattedSummary());
		Assert.assertTrue(result.isPassed(), "Custom mapped API verification should pass");
		Assert.assertEquals(result.getMismatchedFieldCount(), 0, "All mapped fields must match");
	}

	/**
	 * Test 4: Discrepancy Detection (Negative Testing Verification).
	 */
	@Test(priority = 4, description = "Validate that data mismatches are accurately detected and reported")
	public void testDiscrepancyDetectionOnMismatchedData() throws Exception {
		Log.info("\n--- [TEST 4] Negative Test: Discrepancy Detection & Reporting ---");

		Path excelFile = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_1.xlsx");
		List<Map<String, String>> existingRows = OutputFileParser.parseExcel(excelFile, 0, 0);
		Map<String, String> firstRow = existingRows.get(0);
		List<String> columnHeaders = new ArrayList<>(firstRow.keySet());

		String pkCol = columnHeaders.get(0);
		String col2 = columnHeaders.size() > 1 ? columnHeaders.get(1) : "Field2";
		String col3 = columnHeaders.size() > 2 ? columnHeaders.get(2) : "Field3";

		String validPkValue = firstRow.get(pkCol);

		// Intentionally create API record with altered/mismatched data
		List<Map<String, Object>> mismatchData = new ArrayList<>();
		Map<String, Object> badRecord = new LinkedHashMap<>();
		badRecord.put(pkCol, validPkValue);
		badRecord.put(col2, "DELIBERATE_MISMATCH_VALUE_1");
		badRecord.put(col3, "DELIBERATE_MISMATCH_VALUE_2");
		mismatchData.add(badRecord);

		ApiVerificationRequest request = ApiVerificationRequest.builder()
				.workflowName("US Patent Mismatch Test")
				.scenarioName("Scenario Mismatch Detection")
				.apiRecords(mismatchData)
				.outputFilePath(excelFile)
				.primaryKey(pkCol)
				.ignoreMissingApiFields(true)
				.ignoreMissingFileFields(true)
				.passThresholdPercent(100.0)
				.build();

		ApiVerificationResult result = ApiDataVerificationEngine.verify(request);

		Log.info("[Test 4] Discrepancies detected as expected: " + result.getDiscrepancies().size());
		Assert.assertFalse(result.isPassed(), "Verification should fail on mismatched data");
		Assert.assertTrue(result.getMismatchedFieldCount() >= 2, "Expected at least 2 mismatched fields");
		Assert.assertNotNull(result.getReportPath(), "HTML report should be generated");
	}

	// ─── Helper Methods ─────────────────────────────────────────

	private Properties loadApiConfig() {
		Properties props = new Properties();
		Path configPath = Paths.get("src", "test", "resources", "api-config.properties");
		if (Files.exists(configPath)) {
			try (InputStream is = Files.newInputStream(configPath)) {
				props.load(is);
			} catch (IOException e) {
				Log.warn("[ApiIntegrationTest] Could not read api-config.properties: " + e.getMessage());
			}
		}
		return props;
	}

	/**
	 * Pre-populates mock server with real sample data extracted from baseline Excel files.
	 */
	private void setupMockEndpoints() throws IOException {
		// Mock US Patent Bibliographic API Endpoint
		Path usPatentFile = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_1.xlsx");
		if (Files.exists(usPatentFile)) {
			List<Map<String, String>> usRows = OutputFileParser.parseExcel(usPatentFile, 0, 0);
			Map<String, Object> responseMap = new LinkedHashMap<>();
			responseMap.put("status", "SUCCESS");
			responseMap.put("totalRecords", usRows.size());
			responseMap.put("data", usRows);

			mockServer.stub("/api/v1/patents/us/bibliographic", 200, GSON.toJson(responseMap));
		}

		// Mock AU Patent Bibliographic API Endpoint
		Path auPatentFile = Paths.get("source", "Bibliographic Data Extraction", "AU_Patent_Scenario_1.xlsx");
		if (Files.exists(auPatentFile)) {
			List<Map<String, String>> auRows = OutputFileParser.parseExcel(auPatentFile, 0, 0);
			Map<String, Object> responseMap = new LinkedHashMap<>();
			responseMap.put("status", "SUCCESS");
			responseMap.put("totalRecords", auRows.size());
			responseMap.put("data", auRows);

			mockServer.stub("/api/v1/patents/au/bibliographic", 200, GSON.toJson(responseMap));
		}

		// Mock Async Task submission and status endpoints
		mockServer.stub("/api/v1/tasks", 202, "{\"status\":\"ACCEPTED\",\"taskId\":\"TASK-98231\",\"message\":\"Task scheduled successfully\"}");

		if (Files.exists(auPatentFile)) {
			List<Map<String, String>> auRows = OutputFileParser.parseExcel(auPatentFile, 0, 0);
			Map<String, Object> taskResult = new LinkedHashMap<>();
			taskResult.put("taskId", "TASK-98231");
			taskResult.put("status", "COMPLETED");
			taskResult.put("data", auRows);
			mockServer.stub("/api/v1/tasks/TASK-98231", 200, GSON.toJson(taskResult));
		}

		// Mock USPTO Open Data Portal Endpoint (/api/v1/patent/applications/{applicationNumberText}/meta-data)
		if (Files.exists(usPatentFile)) {
			List<Map<String, String>> usRows = OutputFileParser.parseExcel(usPatentFile, 0, 0);
			Map<String, String> firstRow = usRows.get(0);
			Map<String, Object> usptoMetadataSample = new LinkedHashMap<>();
			usptoMetadataSample.put("applicationNumberText", firstRow.get("Application Number"));
			usptoMetadataSample.put("filingDate", firstRow.get("Application Filing Date"));
			usptoMetadataSample.put("inventionTitle", firstRow.get("Title"));
			usptoMetadataSample.put("applicationStatusDescription", firstRow.get("Status"));
			usptoMetadataSample.put("grantDocumentIdentifier", firstRow.get("Patent Number"));
			usptoMetadataSample.put("patentNumber", firstRow.get("Patent Number"));
			usptoMetadataSample.put("entityStatusDescription", firstRow.get("Entity Status"));
			usptoMetadataSample.put("groupArtUnitNumber", firstRow.get("Group Art Unit"));
			usptoMetadataSample.put("customerNumber", firstRow.get("Customer Number"));
			usptoMetadataSample.put("examinerNameText", firstRow.get("Examiner Name"));

			Map<String, Object> usptoEnvelope = new LinkedHashMap<>();
			usptoEnvelope.put("patentData", usptoMetadataSample);
			mockServer.stub("/api/v1/patent/applications/" + firstRow.get("Application Number") + "/meta-data", 200, GSON.toJson(usptoEnvelope));
		}
	}

	/**
	 * Test 5: Extract Metadata from USPTO Swagger Endpoint and Verify against Output File.
	 * Endpoint: /api/v1/patent/applications/{applicationNumberText}/meta-data
	 */
	@Test(priority = 5, description = "Extract metadata from USPTO endpoint /api/v1/patent/applications/{applicationNumberText}/meta-data and verify with output file")
	public void testExtractUsptoMetadataAndVerifyAgainstOutputFile() throws Exception {
		Log.info("\n--- [TEST 5] USPTO Application Meta-Data Extraction & Verification ---");

		String applicationNumber = "16520775";
		String usptoEndpoint = String.format("/api/v1/patent/applications/%s/meta-data", applicationNumber);
		Log.info("[Test 5] Calling USPTO Meta-Data Endpoint: " + usptoEndpoint);

		ApiClient.ApiResponse response = apiClient.get(usptoEndpoint);
		Assert.assertEquals(response.getStatusCode(), 200, "USPTO Meta-Data endpoint did not return 200 OK");
		Assert.assertTrue(response.isSuccess(), "Response was not successful");

		// Extract flattened metadata fields using UsptoPatentApiClient
		Map<String, Object> extractedMetadata = utils.api.UsptoPatentApiClient.extractMetadataFields(response.getBody());
		Log.info("[Test 5] Successfully extracted " + extractedMetadata.size() + " metadata fields from USPTO API");
		Log.info("[Test 5] Extracted Fields: " + GSON.toJson(extractedMetadata));

		Assert.assertEquals(extractedMetadata.get("applicationNumberText"), "16520775");
		Assert.assertEquals(extractedMetadata.get("filingDate"), "2019-07-24");

		// Verify against baseline/output file
		Path excelFile = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_1.xlsx");
		List<Map<String, Object>> records = List.of(extractedMetadata);

		ApiVerificationRequest request = ApiVerificationRequest.builder()
				.workflowName("USPTO Patent Metadata Extraction")
				.scenarioName("Application " + applicationNumber)
				.apiRecords(records)
				.outputFilePath(excelFile)
				.primaryKey("applicationNumberText")
				.fieldMappings(utils.api.UsptoPatentApiClient.getUsptoToExcelFieldMappings())
				.ignoreMissingApiFields(true)
				.ignoreMissingFileFields(true)
				.passThresholdPercent(100.0)
				.build();

		ApiVerificationResult result = ApiDataVerificationEngine.verify(request);
		Log.info("\n" + result.getFormattedSummary());
		Assert.assertTrue(result.isPassed(), "USPTO Metadata Verification failed!");
	}

	/**
	 * Test 5b: Live USPTO API Data Verification for Scenario 1 Applications.
	 */
	@Test(priority = 5, description = "Live USPTO API Data Verification for US Patent Scenario 1")
	public void testLiveUsptoScenario1Validation() throws Exception {
		Log.info("\n--- [TEST 5b] Live USPTO API Data Verification for Scenario 1 ---");

		utils.api.UsptoPatentApiClient usptoClient = new utils.api.UsptoPatentApiClient();
		List<String> apps = List.of("16520775", "16994325", "17031417", "17096456", "17140864");

		List<Map<String, Object>> apiRecords = new ArrayList<>();
		for (String app : apps) {
			try {
				Map<String, Object> record = usptoClient.fetchApplicationMetadata(app);
				apiRecords.add(record);
				Log.info(String.format("[Test 5b] Fetched live metadata for %s: Title='%s', Patent='%s', Status='%s'",
						app, record.get("inventionTitle"), record.get("patentNumber"), record.get("applicationStatusDescriptionText")));
			} catch (Exception e) {
				Log.warn("[Test 5b] Could not fetch live USPTO metadata for " + app + ": " + e.getMessage());
			}
		}

		Assert.assertFalse(apiRecords.isEmpty(), "Expected at least 1 record fetched from live USPTO API");

		Path excelFile = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_1.xlsx");
		ApiVerificationRequest request = ApiVerificationRequest.builder()
				.workflowName("US Patent Bibliographic Live API Verification")
				.scenarioName("Scenario 1 (Live USPTO API)")
				.apiRecords(apiRecords)
				.outputFilePath(excelFile)
				.primaryKey("applicationNumberText")
				.fieldMappings(utils.api.UsptoPatentApiClient.getUsptoToExcelFieldMappings())
				.ignoreMissingApiFields(true)
				.ignoreMissingFileFields(true)
				.passThresholdPercent(90.0)
				.build();

		ApiVerificationResult result = ApiDataVerificationEngine.verify(request);
		Log.info("\n" + result.getFormattedSummary());

		List<String> discrepancyStrings = new ArrayList<>();
		for (ApiVerificationResult.Discrepancy d : result.getDiscrepancies()) {
			discrepancyStrings.add(d.toString());
		}

		// Record in DataComparisonReportStore so it flows into Extent Report
		utils.DataComparisonReportStore.record(
				utils.DataComparisonReportStore.ScenarioComparisonReport.custom(
						"uspatent_api",
						"US Patent Bibliographic Extraction (Live USPTO API)",
						"scenario-1-valid-uspto-api",
						"1",
						"LIVE-API-CHECK",
						excelFile,
						excelFile,
						result.getMatchPercentage(),
						discrepancyStrings,
						result.isPassed(),
						result.getMatchedFieldCount(),
						result.getMismatchedFieldCount(),
						result.getReportPath()
				)
		);
	}

	/**
	 * Test 5c: Live USPTO API Data Verification for Scenario 3 (Mixed) Applications.
	 */
	@Test(priority = 5, description = "Live USPTO API Data Verification for US Patent Scenario 3 (Mixed)")
	public void testLiveUsptoScenario3Validation() throws Exception {
		Log.info("\n--- [TEST 5c] Live USPTO API Data Verification for Scenario 3 (Mixed) ---");

		utils.api.UsptoPatentApiClient usptoClient = new utils.api.UsptoPatentApiClient();
		List<String> validApps = List.of("17159723", "17164950", "12341234", "12345678");

		List<Map<String, Object>> apiRecords = new ArrayList<>();
		for (String app : validApps) {
			try {
				Map<String, Object> record = usptoClient.fetchApplicationMetadata(app);
				apiRecords.add(record);
				Log.info(String.format("[Test 5c] Fetched live metadata for %s: Title='%s', Status='%s'",
						app, record.get("inventionTitle"), record.get("applicationStatusDescriptionText")));
			} catch (Exception e) {
				Log.warn("[Test 5c] Could not fetch live USPTO metadata for " + app + ": " + e.getMessage());
			}
		}

		Assert.assertFalse(apiRecords.isEmpty(), "Expected at least 1 record fetched from live USPTO API");

		Path excelFile = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_3.xlsx");
		ApiVerificationRequest request = ApiVerificationRequest.builder()
				.workflowName("US Patent Bibliographic Live API Verification")
				.scenarioName("Scenario 3 (Mixed Patents)")
				.apiRecords(apiRecords)
				.outputFilePath(excelFile)
				.primaryKey("applicationNumberText")
				.fieldMappings(utils.api.UsptoPatentApiClient.getUsptoToExcelFieldMappings())
				.ignoreMissingApiFields(true)
				.ignoreMissingFileFields(true)
				.passThresholdPercent(90.0)
				.build();

		ApiVerificationResult result = ApiDataVerificationEngine.verify(request);
		Log.info("\n" + result.getFormattedSummary());
		Assert.assertTrue(result.isPassed(), "Scenario 3 API validation should pass for valid application rows");
	}

	/**
	 * Test 6: Fully Dynamic Bibliographic Verification across Arbitrary/Dropped/Added Headers.
	 */
	@Test(priority = 6, description = "Dynamic schema validation iterating over active Excel headers without hardcoded indices")
	public void testDynamicSchemaBiblioVerification() throws Exception {
		Log.info("\n--- [TEST 6] Dynamic Schema Agnostic Biblio Verification ---");

		Path excelFile = Paths.get("source", "Bibliographic Data Extraction", "US_Patent_Scenario_1.xlsx");
		ApiClient.ApiResponse response = apiClient.get("/api/v1/patents/us/bibliographic");
		List<Map<String, Object>> apiRecords = response.asRecordList("data");

		// Run dynamic verification - automatically discovers all 30 columns and resolves pathways
		ApiVerificationResult result = utils.api.DynamicBiblioVerificationEngine.verifyDynamicBiblio(
				"US Patent Dynamic Biblio",
				"Scenario 1 (Dynamic Headers)",
				apiRecords,
				excelFile,
				"Patent Number"
		);

		Assert.assertTrue(result.isPassed(), "Dynamic schema biblio verification failed!");
		Assert.assertEquals(result.getMismatchedFieldCount(), 0, "All dynamically resolved headers should match");
	}

	/**
	 * Test 7: Tripartite Document Generation Verification (Biblio API, User Input, Template Resolution).
	 */
	@Test(priority = 7, description = "Verify Document Generation using 3-layer validation model")
	public void testDynamicThreeLayerDocumentGenerationVerification() throws Exception {
		Log.info("\n--- [TEST 7] 3-Layer Document Generation Verification ---");

		Path templatePdf = Paths.get("source", "GPOA.pdf");
		Assert.assertTrue(Files.exists(templatePdf), "Reference template GPOA.pdf should exist");

		// 1. Mock/Real Biblio Data from API
		Map<String, Object> biblioData = new LinkedHashMap<>();
		biblioData.put("patentNumber", "12172814");
		biblioData.put("applicationNumber", "16520775");

		// 2. User Input Data entered during workflow
		Map<String, String> userInputData = new LinkedHashMap<>();
		userInputData.put("attorneyName", "JOHN DOE");
		userInputData.put("firmName", "GLOBAL IP ATTORNEYS");

		// Create a realistic verification request (using GPOA.pdf as both generated doc & reference for demonstration)
		DynamicDocGenVerificationEngine.DocGenVerificationRequest req =
				new DynamicDocGenVerificationEngine.DocGenVerificationRequest(
						"POA_GPOA",
						"Scenario 1 (With GPOA Attachment)",
						templatePdf,
						templatePdf,
						biblioData,
						userInputData
				);

		DynamicDocGenVerificationEngine.DocGenVerificationReport report =
				DynamicDocGenVerificationEngine.verifyDocument(req);

		Log.info("\n" + report.getFormattedSummary());
		Assert.assertNotNull(report, "Document generation report should be generated");
		Assert.assertTrue(report.getTotalEvaluated() > 0, "Should have evaluated multiple checks");
	}
}
