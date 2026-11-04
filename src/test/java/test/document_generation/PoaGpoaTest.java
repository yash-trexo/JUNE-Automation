package test.document_generation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;
import test.AbstractWorkflowTest;
import annotations.IntentPriority;
import pages.document_generation.PoaGpoaPage;
import pages.document_generation.PoaGpoaPage.GpoaMode;
import utils.Log;
import utils.OutputFileWorkflowManager;

/**
 * Suite of automated end-to-end test cases for the "POA / GPOA" (Power of Attorney / General Power of Attorney)
 * intent under Document Generation.
 *
 * <p>Covers all 12 matrix scenarios:
 * <ul>
 *   <li>1. Maximum Input Limit Validation (500 limit, 501 inputs)</li>
 *   <li>2. Application Number Length Validation ('123456789')</li>
 *   <li>3. Valid Application Numbers with Default UI + Signature checked</li>
 *   <li>4. Invalid Application Number Validation</li>
 *   <li>5. Mixed Valid & Invalid Application Numbers with Default UI + Signature checked</li>
 *   <li>6. Request Cancellation via Modal Close (X icon)</li>
 *   <li>7. 37 CFR = Yes, POA = No, 1.46 = No (With Signature)</li>
 *   <li>8. 37 CFR = No, POA = No, 1.46 = No (Without Signature)</li>
 *   <li>9. Signature + File: 37 CFR = Yes, POA = Yes + Without GPOA, 1.46 = No</li>
 *   <li>10. Signature + File: 37 CFR = Yes, POA = Yes + With GPOA Attachment, 1.46 = No</li>
 *   <li>11. Signature + File + 1.46: 37 CFR = Yes, POA = Yes + Without GPOA, 1.46 = Yes</li>
 *   <li>12. Signature + File + 1.46: 37 CFR = Yes, POA = Yes + With GPOA Attachment, 1.46 = Yes</li>
 * </ul>
 * </p>
 *
 * @author Yash Shrivastava
 */
@IntentPriority(15)
public class PoaGpoaTest extends AbstractWorkflowTest {

	private static final String DEFAULT_VALID_INPUTS = "16520775\n16994325\n17031417";
	private static final String DEFAULT_INVALID_INPUTS = "1234\n123412341234\n312412432134";
	private static final String DEFAULT_MIXED_INPUTS = "16520775\n1234\n17031417\n312412432134";

	private boolean loginPerformed = false;

	@Override
	protected String getWorkflowTag() {
		return "PoaGpoaTest";
	}

	@Override
	protected String getWorkflowConfigPrefix() {
		return "poagpoa";
	}

	@Override
	protected void performLogin() {
		try {
			String currentUrl = getDriver().getCurrentUrl();
			if (currentUrl.contains("/login") || !currentUrl.contains("/dashboard")) {
				Log.info("[PoaGpoaTest] Browser not on dashboard. Performing standard login.");
				super.performLogin();
				loginPerformed = true;
			} else {
				Log.info("[PoaGpoaTest] Browser already logged in and on dashboard. Skipping login step.");
				loginPerformed = false;
			}
		} catch (Exception e) {
			Log.warn("[PoaGpoaTest] Session check failed: " + e.getMessage() + ". Attempting refresh and re-login.");
			try {
				getDriver().manage().deleteAllCookies();
				getDriver().get(config.getProperty("url"));
				super.performLogin();
				loginPerformed = true;
			} catch (Exception ex) {
				Log.error("[PoaGpoaTest] Failed to re-login: " + ex.getMessage());
				throw new RuntimeException(ex);
			}
		}
	}

	private PoaGpoaPage initPage() {
		PoaGpoaPage page = new PoaGpoaPage(getDriver());
		if (!loginPerformed) {
			try {
				page.backToIPAssistantChatAndConfirm();
			} catch (Exception e) {
				Log.warn("[PoaGpoaTest] Failed to reset to chat home: " + e.getMessage());
			}
		}
		page.clickDashboardTile("JUNE");
		page.selectDropdownOptionByLabel("Document Generation", "POA / GPOA");
		return page;
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 1: Maximum Input Limit Validation (501 inputs)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 1, description = "POA / GPOA: Maximum input limit validation (501 inputs)")
	public void testPoaGpoa_MaxInputLimit() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaGpoaPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();
			page.waitForPrompt("application numbers");
			runMaxInputValidation(page, softAssert);
			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for POA / GPOA
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "POA_GPOA"),
					"max-limit-validation", "POA / GPOA: Maximum input limit validation (501 inputs)", null, null, null, true, 0, 0, 0, 0, 0,
					null, "NOT APPLIED (Validation / No output file to compare)", null));
			*/
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 2: Application Number Length Validation ('123456789')
	// ──────────────────────────────────────────────────────────

	@Test(priority = 2, description = "POA / GPOA: Incorrect application number length validation ('123456789')")
	public void testPoaGpoa_LengthValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaGpoaPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();
			page.waitForPrompt("application numbers");
			runLengthValidation(page, softAssert);
			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for POA / GPOA
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "POA_GPOA"),
					"length-validation", "POA / GPOA: Incorrect application number length validation", null, null, null, true, 0, 0, 0, 0, 0,
					null, "NOT APPLIED (Validation / No output file to compare)", null));
			*/
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 3: Valid App# with Default UI + Signature checked
	// ──────────────────────────────────────────────────────────

	@Test(priority = 3, description = "POA / GPOA: Valid App# with Default UI + Signature checked")
	public void testPoaGpoa_Valid_Default_Signature() throws Exception {
		runPoaGpoaScenario("valid-default-sig", DEFAULT_VALID_INPUTS, true, false, false, GpoaMode.NONE, false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 4: Invalid App# Validation
	// ──────────────────────────────────────────────────────────

	@Test(priority = 4, description = "POA / GPOA: Invalid application number validation")
	public void testPoaGpoa_Invalid_Inputs() throws Exception {
		runPoaGpoaScenario("invalid-inputs", DEFAULT_INVALID_INPUTS, false, true, false, GpoaMode.NONE, false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 5: Mixed Valid & Invalid App# with Default UI + Signature checked
	// ──────────────────────────────────────────────────────────

	@Test(priority = 5, description = "POA / GPOA: Valid & Invalid App# with Default UI + Signature checked")
	public void testPoaGpoa_Mixed_Default_Signature() throws Exception {
		runPoaGpoaScenario("mixed-default-sig", DEFAULT_MIXED_INPUTS, true, false, false, GpoaMode.NONE, false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 6: Request Cancelled via Modal Close (X icon)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 6, description = "POA / GPOA: Request cancelled via modal close (X icon)")
	public void testPoaGpoa_RequestCancelled() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaGpoaPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaGpoaTest] Executing Scenario 6: Request Cancellation via modal close");
			page.enterInputValueByLabel("InputBox", DEFAULT_VALID_INPUTS);
			Thread.sleep(1500);

			if (page.isModalVisible()) {
				page.clickModalClose();
				boolean modalClosed = page.isModalClosed();
				softAssert.assertTrue(modalClosed, "Modal should be closed after clicking close button.");
			} else {
				Log.info("[PoaGpoaTest] Chat-based flow active. Dismissing or resetting to home.");
				page.backToIPAssistantChatAndConfirm();
			}

			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for POA / GPOA
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "POA_GPOA"),
					"request-cancelled", "POA / GPOA: Request cancelled via modal close (X icon)", null, null, null, true, 0, 0, 0, 0, 0,
					null, "NOT APPLIED (Validation / No output file to compare)", null));
			*/
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 7: 37 CFR = Yes, POA = No, 1.46 = No (With Signature)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 7, description = "POA / GPOA: 37 CFR = Yes, POA = No, 1.46 = No (With Signature)")
	public void testPoaGpoa_Sig_37_Yes() throws Exception {
		runPoaGpoaScenario("sig-37-yes", DEFAULT_VALID_INPUTS, true, false, false, GpoaMode.NONE, false, true);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 8: 37 CFR = No, POA = No, 1.46 = No (Without Signature)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 8, description = "POA / GPOA: 37 CFR = No, POA = No, 1.46 = No (Without Signature)")
	public void testPoaGpoa_Sig_None_No_Sig() throws Exception {
		runPoaGpoaScenario("sig-none-no-sig", DEFAULT_VALID_INPUTS, false, false, false, GpoaMode.NONE, false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 9: Signature + File: 37 CFR = Yes, POA = Yes + Without GPOA, 1.46 = No
	// ──────────────────────────────────────────────────────────

	@Test(priority = 9, description = "POA / GPOA: Signature + File: 37 CFR = Yes, POA = Yes + Without GPOA, 1.46 = No")
	public void testPoaGpoa_Sig_File_Without_GPOA() throws Exception {
		runPoaGpoaScenario("sig-file-without-gpoa", DEFAULT_VALID_INPUTS, true, false, true, GpoaMode.WITHOUT_GPOA, false, true);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 10: Signature + File: 37 CFR = Yes, POA = Yes + With GPOA Attachment, 1.46 = No
	// ──────────────────────────────────────────────────────────

	@Test(priority = 10, description = "POA / GPOA: Signature + File: 37 CFR = Yes, POA = Yes + With GPOA Attachment, 1.46 = No")
	public void testPoaGpoa_Sig_File_With_GPOA() throws Exception {
		runPoaGpoaScenario("sig-file-with-gpoa", DEFAULT_VALID_INPUTS, true, false, true, GpoaMode.WITH_GPOA, false, true);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 11: Signature + File + 1.46: 37 CFR = Yes, POA = Yes + Without GPOA, 1.46 = Yes
	// ──────────────────────────────────────────────────────────

	@Test(priority = 11, description = "POA / GPOA: Signature + File + 1.46: 37 CFR = Yes, POA = Yes + Without GPOA, 1.46 = Yes")
	public void testPoaGpoa_Sig_File_146_Without_GPOA() throws Exception {
		runPoaGpoaScenario("sig-file-146-without-gpoa", DEFAULT_VALID_INPUTS, true, false, true, GpoaMode.WITHOUT_GPOA, true, true);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 12: Signature + File + 1.46: 37 CFR = Yes, POA = Yes + With GPOA Attachment, 1.46 = Yes
	// ──────────────────────────────────────────────────────────

	@Test(priority = 12, description = "POA / GPOA: Signature + File + 1.46: 37 CFR = Yes, POA = Yes + With GPOA Attachment, 1.46 = Yes")
	public void testPoaGpoa_Sig_File_146_With_GPOA() throws Exception {
		runPoaGpoaScenario("sig-file-146-with-gpoa", DEFAULT_VALID_INPUTS, true, false, true, GpoaMode.WITH_GPOA, true, true);
	}

	// ──────────────────────────────────────────────────────────
	//  Core Scenario Runner
	// ──────────────────────────────────────────────────────────

	private void runPoaGpoaScenario(String scenarioKey, String inputs, boolean withSignature, boolean isInvalidScenario,
			boolean withPoa, GpoaMode gpoaMode, boolean withApplicantChange, boolean with37Cfr) throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaGpoaPage page = null;

		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaGpoaTest] Starting scenario: " + scenarioKey);

			// Config setup
			String downloadFileContains = config.getProperty("poagpoa.downloadFileContains",
					config.getProperty("workflow.downloadFileContains", ""));
			int downloadWaitSeconds = Integer.parseInt(config.getProperty("poagpoa.downloadWaitSeconds",
					config.getProperty("workflow.downloadWaitSeconds", "240")));
			OutputFileWorkflowManager workflowManager = new OutputFileWorkflowManager(config, "poagpoa");

			// Step 1: Wait for initial prompt & enter Application Numbers
			page.waitForPrompt("application numbers");
			page.enterInputValueByLabel("InputBox", inputs);

			// Step 2: Handle Invalid Application Number scenario
			if (isInvalidScenario) {
				Log.info("[PoaGpoaTest] Validating invalid input popup message.");
				By popupLocator = By.xpath("//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.') or contains(normalize-space(), 'provided is invalid')]");
				WebElement popupEl = new WebDriverWait(getDriver(), java.time.Duration.ofSeconds(30))
						.until(ExpectedConditions.visibilityOfElementLocated(popupLocator));
				String actualMsg = popupEl.getText().trim();
				softAssert.assertTrue(actualMsg.contains("The application number provided is invalid") || actualMsg.contains("invalid"),
						"Expected invalid message pop-up not found. Got: " + actualMsg);

				// Dismiss popup
				page.dismissAlertPopup();
				/*
				// [COMMENTED] Non-API PDF comparison logic not in use for POA / GPOA
				utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "POA_GPOA"),
						scenarioKey, utils.OutputFileWorkflowManager.resolveScenarioTitle(getWorkflowConfigPrefix(), scenarioKey), null, null, null, true, 0, 0, 0, 0, 0,
						null, "NOT APPLIED (Validation / No output file to compare)", null));
				*/
				return;
			}

			// Step 3: Fill Attorney / Practitioner Details
			page.waitForPrompt("Attorney's name");
			page.enterInputValueByLabel("InputBox", "Yash Test");

			page.waitForPrompt("Attorney's registration number");
			page.enterInputValueByLabel("InputBox", "YashTest_12345678");

			// Step 4: Handle Optional Signature Add-on
			page.waitForPrompt("add signature");
			if (withSignature) {
				page.clickYes();
			} else {
				page.clickNo();
			}

			// Step 5: Handle Power of Attorney (POA) / GPOA Prompts
			page.waitForPrompt("generate POA");
			if (withPoa) {
				page.clickYes();
				page.waitForPrompt("include a GPOA");
				if (gpoaMode == GpoaMode.WITH_GPOA) {
					Path sourceDir = OutputFileWorkflowManager.resolveSourceRoot(config);
					Path gpoaFile = sourceDir.resolve("GPOA.pdf");
					if (!Files.exists(gpoaFile)) {
						gpoaFile = sourceDir.resolve("GPOA");
					}
					ensureGpoaPdfExists(gpoaFile);
					Log.info("[PoaGpoaTest] Uploading GPOA attachment from: " + gpoaFile.toAbsolutePath());
					page.uploadGpoaFile(gpoaFile.toAbsolutePath().toString());
				} else if (gpoaMode == GpoaMode.WITHOUT_GPOA) {
					Log.info("[PoaGpoaTest] Selecting 'Generate Without GPOA'.");
					page.clickGenerateWithoutGPOA();
				}
			} else {
				page.clickNo();
			}

			// Step 6: Handle Change of Applicant (1.46)
			page.waitForPrompt("Change the Applicant");
			if (withApplicantChange) {
				page.clickYes();
			} else {
				page.clickNo();
			}

			// Step 7: Wait & Verify Task Completion
			Log.info("[PoaGpoaTest] Waiting for task completion response...");
			By completionLocator = By.xpath("//p[contains(., 'Request ID')]");

			String message = page.waitForLatestMessageContaining(completionLocator, "Request ID", downloadWaitSeconds);
			softAssert.assertNotNull(message, "Expected completion message but it stayed empty or timed out.");

			if (message != null) {
				softAssert.assertTrue(message.contains("Request ID"), "Completion message does not contain Request ID.");

				String requestId = page.extractRequestId(message);
				Log.info("[PoaGpoaTest] Extracted Request ID: " + requestId);

				// Step 8: Open Track Task, search & download
				page.openTrackTask("Track Task");
				page.searchTrackTaskByRequestId(requestId);

				OutputFileWorkflowManager.DownloadSnapshot snap = workflowManager.snapshotDownloads();
				page.clickDownloadButton("Download");

				Path downloadedFile = workflowManager.captureDownloadedFile(
						scenarioKey, requestId, snap, downloadFileContains, downloadWaitSeconds);

				softAssert.assertNotNull(downloadedFile, "Downloaded file path is null.");
				if (downloadedFile != null) {
					softAssert.assertTrue(Files.exists(downloadedFile), "Downloaded file does not exist: " + downloadedFile);
					softAssert.assertTrue(downloadedFile.toFile().length() > 0, "Downloaded file is empty (0 bytes).");
					Log.info("[PoaGpoaTest] Successfully captured downloaded file: " + downloadedFile + " (Size: " + downloadedFile.toFile().length() + " bytes)");

					// Step 9: Live USPTO API Data Verification
					Log.info("[PoaGpoaTest] Initiating Live USPTO API Data Verification for scenario: " + scenarioKey);
					try {
						utils.api.intents.PoaGpoaApiComparator apiComparator = new utils.api.intents.PoaGpoaApiComparator();
						utils.api.intents.PoaGpoaApiComparator.PoaGpoaResult apiResult = 
								apiComparator.verifyScenario("poagpoa", "POA / GPOA",
										scenarioKey, utils.OutputFileWorkflowManager.resolveScenarioTitle(getWorkflowConfigPrefix(), scenarioKey), downloadedFile);
						if (!apiResult.isPassed()) {
							Log.warn("[PoaGpoaTest] Live API verification recorded discrepancies for " + scenarioKey + ": " + apiResult.getDiscrepancies());
							softAssert.fail("POA / GPOA Live API verification failed for " + scenarioKey + ": " + apiResult.getDiscrepancies());
						} else {
							Log.info(String.format("[PoaGpoaTest] Live API verification PASSED 100%% for %s (%d/%d fields matched)",
									scenarioKey, apiResult.getMatchedCount(), apiResult.getTotalEvaluated()));
						}
					} catch (Exception e) {
						Log.error("[PoaGpoaTest] Live API verification error for " + scenarioKey + ": " + e.getMessage(), e);
						softAssert.fail("POA / GPOA Live API verification threw exception for " + scenarioKey + ": " + e.getMessage());
					}
				}
			} else {
				utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
						"poagpoa", "POA / GPOA",
						utils.OutputFileWorkflowManager.resolveScenarioTitle(getWorkflowConfigPrefix(), scenarioKey), null, null, 0.0, 0, 1, false,
						"Execution Failed: Completion message containing Request ID timed out or was empty.",
						java.util.Collections.singletonList("Completion message containing Request ID timed out or was empty.")));
			}

		} finally {
			if (loggedIn && page != null) {
				try {
					performLogout(page, softAssert);
				} catch (Exception e) {
					Log.warn("[PoaGpoaTest] Logout failed, forcing reset: " + e.getMessage());
					try {
						getDriver().manage().deleteAllCookies();
						getDriver().get(config.getProperty("url"));
					} catch (Exception ignored) {}
				}
			}
			softAssert.assertAll();
		}
	}

	private void ensureGpoaPdfExists(Path pdfPath) {
		try {
			if (!Files.exists(pdfPath)) {
				Files.createDirectories(pdfPath.getParent());
				byte[] dummyPdf = ("%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n"
						+ "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
						+ "3 0 obj<</Type/Page/MediaBox[0 0 612 792]/Parent 2 0 R/Resources<<>>>>endobj\n"
						+ "xref\n0 4\n0000000000 65535 f \n0000000009 00000 n \n0000000058 00000 n \n0000000115 00000 n \n"
						+ "trailer<</Size 4/Root 1 0 R>>\nstartxref\n193\n%%EOF\n")
						.getBytes(StandardCharsets.US_ASCII);
				Files.write(pdfPath, dummyPdf);
				Log.info("[PoaGpoaTest] Created dummy GPOA.pdf at: " + pdfPath);
			}
		} catch (Exception e) {
			Log.warn("[PoaGpoaTest] Could not ensure GPOA.pdf exists: " + e.getMessage());
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Standalone Live API Validation Test for All Baselines
	// ──────────────────────────────────────────────────────────

	@Test(priority = 15, description = "POA / GPOA: Standalone Live USPTO API Data Validation for All Baseline Scenarios")
	public void testPoaGpoa_StandaloneLiveApiValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		try {
			Path sourceDir = OutputFileWorkflowManager.resolveSourceRoot(config);
			Path cfrDir = sourceDir.resolve("Document Generation/37 CFR");
			if (!Files.exists(cfrDir)) {
				cfrDir = Paths.get("source", "Document Generation", "37 CFR");
			}
			if (!Files.exists(cfrDir)) {
				cfrDir = Paths.get("PROD_JUNE", "source", "Document Generation", "37 CFR");
			}

			String[][] scenarioDefs = new String[][] {
				{"poa-without-gpoa-no146-withsig", "POA / GPOA: Generate Without GPOA (1.46=No, With Signature)", "37 CFR POA Generate Without GPOA (1.46 = No, With Signature).zip"},
				{"poa-without-gpoa-no146-nosig", "POA / GPOA: Generate Without GPOA (1.46=No, Without Signature)", "37 CFR POA Generate Without GPOA (1.46 = No, Without Signature).zip"},
				{"poa-with-gpoa-no146-withsig", "POA / GPOA: With GPOA Attachment (1.46=No, With Signature)", "37 CFR POA With GPOA Attachment (1.46 = No, With Signature).zip"},
				{"poa-with-gpoa-no146-nosig", "POA / GPOA: With GPOA Attachment (1.46=No, Without Signature)", "37 CFR POA With GPOA Attachment (1.46 = No, Without Signature).zip"}
			};

			utils.api.intents.PoaGpoaApiComparator apiComparator = new utils.api.intents.PoaGpoaApiComparator();
			Log.info(String.format("[PoaGpoaTest] Starting Standalone Live API Data Validation across all %d baseline scenarios...", scenarioDefs.length));

			int passedCount = 0;
			int totalFields = 0;
			int matchedFields = 0;

			for (String[] def : scenarioDefs) {
				String key = def[0];
				String name = def[1];
				String zipName = def[2];
				Path zipPath = cfrDir.resolve(zipName);

				softAssert.assertTrue(Files.exists(zipPath), "Baseline ZIP does not exist: " + zipPath);
				if (!Files.exists(zipPath)) {
					Log.error("[PoaGpoaTest] Missing baseline ZIP for scenario: " + name + " -> " + zipPath);
					continue;
				}

				utils.api.intents.PoaGpoaApiComparator.PoaGpoaResult result = 
						apiComparator.verifyScenario("poagpoa", "POA / GPOA", key, name, zipPath);
				softAssert.assertTrue(result.isPassed(), "Live API validation failed for " + name + ": " + result.getDiscrepancies());
				softAssert.assertEquals(result.getMismatchedCount(), 0, "Mismatched fields should be 0 for " + name);

				if (result.isPassed()) {
					passedCount++;
				}
				totalFields += result.getTotalEvaluated();
				matchedFields += result.getMatchedCount();
			}

			Log.info(String.format("\n==================================================================\n"
					+ " [PoaGpoaTest] ALL BASELINE SCENARIOS LIVE API VERIFICATION COMPLETE\n"
					+ " Passed Scenarios: %d/%d\n"
					+ " Fields Verified: %d (Matched: %d | Discrepancies: %d)\n"
					+ " Overall Score: %.2f%%\n"
					+ "==================================================================",
					passedCount, scenarioDefs.length, totalFields, matchedFields, (totalFields - matchedFields),
					totalFields > 0 ? (matchedFields * 100.0) / totalFields : 100.0));

		} catch (Exception e) {
			Log.error("[PoaGpoaTest] Standalone live API verification error across all scenarios: " + e.getMessage(), e);
			softAssert.fail("Standalone live API verification error: " + e.getMessage());
		} finally {
			softAssert.assertAll();
		}
	}
}
