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
import pages.document_generation.Cfr37Page;
import utils.Log;
import utils.OutputFileWorkflowManager;

/**
 * Suite of test cases for the "37 CFR or 3.73(c)" intent under Document Generation.
 * Covers Maximum Input Limit, Length Validation, Valid, Invalid, Mixed inputs,
 * Power of Attorney (With GPOA / Without GPOA), and Change of Applicant (1.46 = Yes / No).
 *
 * @author Yash Shrivastava
 */
@IntentPriority(9)
public class Cfr37Test extends AbstractWorkflowTest {

	public enum GpoaMode {
		NONE,
		WITH_GPOA,
		WITHOUT_GPOA
	}

	private boolean loginPerformed = false;

	@Override
	protected String getWorkflowTag() {
		return "Cfr37Test";
	}

	@Override
	protected String getWorkflowConfigPrefix() {
		return "cfrdocgen";
	}

	@Override
	protected void performLogin() {
		try {
			String currentUrl = getDriver().getCurrentUrl();
			if (currentUrl.contains("/login") || !currentUrl.contains("/dashboard")) {
				Log.info("[Cfr37Test] Browser not on dashboard. Performing standard login.");
				super.performLogin();
				loginPerformed = true;
			} else {
				Log.info("[Cfr37Test] Browser already logged in and on dashboard. Skipping login step.");
				loginPerformed = false;
			}
		} catch (Exception e) {
			Log.warn("[Cfr37Test] Active driver session invalid or dead: " + e.getMessage() + ". Recreating browser session.");
			try {
				setup("chrome");
				super.performLogin();
				loginPerformed = true;
			} catch (Exception ex) {
				Log.error("[Cfr37Test] Failed to recover browser session: " + ex.getMessage());
				throw new RuntimeException(ex);
			}
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Validation Test Cases (Max Limit & Length Validation)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 1, description = "37 CFR: Maximum input limit validation (501 inputs)")
	public void test37CFR_MaxInput() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		Cfr37Page page = null;
		try {
			performLogin();
			loggedIn = true;
			page = new Cfr37Page(getDriver());
			if (!loginPerformed) {
				page.backToIPAssistantChatAndConfirm();
			}
			page.clickDashboardTile("JUNE");
			page.selectDropdownOptionByLabel("Document Generation", "37 CFR or 3.73(c)");
			page.waitForPrompt("application numbers");
			runMaxInputValidation(page, softAssert);
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "37 CFR Document Generation"),
					"max-limit-validation", "37 CFR: Maximum input limit validation", null, null, null, true, 0, 0, 0, 0, 0,
					null, "NOT APPLIED (Validation / No output file to compare)", null));
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"cfrdocgen", "37 CFR Document Generation", "37 CFR: Maximum input limit validation",
					null, null, 100.0, 0, 0, true, "NOT APPLIED (Validation / No output file to compare)",
					java.util.Collections.emptyList()));
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	@Test(priority = 2, description = "37 CFR: Incorrect application number length validation ('123456789')")
	public void test37CFR_IncorrectNumberLength() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		Cfr37Page page = null;
		try {
			performLogin();
			loggedIn = true;
			page = new Cfr37Page(getDriver());
			if (!loginPerformed) {
				page.backToIPAssistantChatAndConfirm();
			}
			page.clickDashboardTile("JUNE");
			page.selectDropdownOptionByLabel("Document Generation", "37 CFR or 3.73(c)");
			page.waitForPrompt("application numbers");
			runLengthValidation(page, softAssert);
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "37 CFR Document Generation"),
					"length-validation", "37 CFR: Incorrect application number length validation", null, null, null, true, 0, 0, 0, 0, 0,
					null, "NOT APPLIED (Validation / No output file to compare)", null));
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"cfrdocgen", "37 CFR Document Generation", "37 CFR: Incorrect application number length validation",
					null, null, 100.0, 0, 0, true, "NOT APPLIED (Validation / No output file to compare)",
					java.util.Collections.emptyList()));
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Base Scenarios (Valid, Invalid, Mixed)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 3, description = "37 CFR: Valid inputs with signature")
	public void test37CFR_Valid_With_Signature() throws Exception {
		runCfrScenario("valid-with-sig", "16520775\n16994325\n17031417", true, false, false, GpoaMode.NONE, false);
	}

	@Test(priority = 4, description = "37 CFR: Valid inputs without signature")
	public void test37CFR_Valid_Without_Signature() throws Exception {
		runCfrScenario("valid-no-sig", "16520775\n16994325\n17031417", false, false, false, GpoaMode.NONE, false);
	}

	@Test(priority = 5, description = "37 CFR: Invalid inputs")
	public void test37CFR_Invalid_Inputs() throws Exception {
		runCfrScenario("invalid-inputs", "1234\n123412341234\n312412432134", false, true, false, GpoaMode.NONE, false);
	}

	@Test(priority = 6, description = "37 CFR: Mixed inputs with signature")
	public void test37CFR_Mixed_With_Signature() throws Exception {
		runCfrScenario("mixed-with-sig", "16520775\n1234\n17031417\n312412432134", true, false, false, GpoaMode.NONE, false);
	}

	@Test(priority = 7, description = "37 CFR: Mixed inputs without signature")
	public void test37CFR_Mixed_Without_Signature() throws Exception {
		runCfrScenario("mixed-no-sig", "16520775\n1234\n17031417\n312412432134", false, false, false, GpoaMode.NONE, false);
	}

	// ──────────────────────────────────────────────────────────
	//  POA With GPOA Attachment (POA = Yes, With GPOA)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 8, description = "37 CFR: POA With GPOA Attachment (1.46 = No, With Signature)")
	public void test37CFR_POA_With_GPOA_146_No_With_Signature() throws Exception {
		runCfrScenario("poa-with-gpoa-146-no-with-sig", "16520775\n16994325\n17031417", true, false, true, GpoaMode.WITH_GPOA, false);
	}

	@Test(priority = 9, description = "37 CFR: POA With GPOA Attachment (1.46 = No, Without Signature)")
	public void test37CFR_POA_With_GPOA_146_No_Without_Signature() throws Exception {
		runCfrScenario("poa-with-gpoa-146-no-no-sig", "16520775\n16994325\n17031417", false, false, true, GpoaMode.WITH_GPOA, false);
	}

	@Test(priority = 10, description = "37 CFR: POA With GPOA Attachment (1.46 = Yes, With Signature)")
	public void test37CFR_POA_With_GPOA_146_Yes_With_Signature() throws Exception {
		runCfrScenario("poa-with-gpoa-146-yes-with-sig", "16520775\n16994325\n17031417", true, false, true, GpoaMode.WITH_GPOA, true);
	}

	@Test(priority = 11, description = "37 CFR: POA With GPOA Attachment (1.46 = Yes, Without Signature)")
	public void test37CFR_POA_With_GPOA_146_Yes_Without_Signature() throws Exception {
		runCfrScenario("poa-with-gpoa-146-yes-no-sig", "16520775\n16994325\n17031417", false, false, true, GpoaMode.WITH_GPOA, true);
	}

	// ──────────────────────────────────────────────────────────
	//  POA Generate Without GPOA (POA = Yes, Without GPOA)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 12, description = "37 CFR: POA Generate Without GPOA (1.46 = No, With Signature)")
	public void test37CFR_POA_Without_GPOA_146_No_With_Signature() throws Exception {
		runCfrScenario("poa-without-gpoa-146-no-with-sig", "16520775\n16994325\n17031417", true, false, true, GpoaMode.WITHOUT_GPOA, false);
	}

	@Test(priority = 13, description = "37 CFR: POA Generate Without GPOA (1.46 = No, Without Signature)")
	public void test37CFR_POA_Without_GPOA_146_No_Without_Signature() throws Exception {
		runCfrScenario("poa-without-gpoa-146-no-no-sig", "16520775\n16994325\n17031417", false, false, true, GpoaMode.WITHOUT_GPOA, false);
	}

	@Test(priority = 14, description = "37 CFR: POA Generate Without GPOA (1.46 = Yes, With Signature)")
	public void test37CFR_POA_Without_GPOA_146_Yes_With_Signature() throws Exception {
		runCfrScenario("poa-without-gpoa-146-yes-with-sig", "16520775\n16994325\n17031417", true, false, true, GpoaMode.WITHOUT_GPOA, true);
	}

	@Test(priority = 15, description = "37 CFR: POA Generate Without GPOA (1.46 = Yes, Without Signature)")
	public void test37CFR_POA_Without_GPOA_146_Yes_Without_Signature() throws Exception {
		runCfrScenario("poa-without-gpoa-146-yes-no-sig", "16520775\n16994325\n17031417", false, false, true, GpoaMode.WITHOUT_GPOA, true);
	}

	// ──────────────────────────────────────────────────────────
	//  Core Scenario Runner
	// ──────────────────────────────────────────────────────────

	private void runCfrScenario(String scenarioKey, String inputs, boolean withSignature, boolean isInvalidScenario,
			boolean withPoa, GpoaMode gpoaMode, boolean withApplicantChange) throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		Cfr37Page page = null;

		try {
			performLogin();
			loggedIn = true;
			page = new Cfr37Page(getDriver());

			// If login was skipped (session was reused), reset cleanly back to chat home
			if (!loginPerformed) {
				try {
					page.backToIPAssistantChatAndConfirm();
				} catch (Exception e) {
					Log.warn("[Cfr37Test] Failed to reset to chat home: " + e.getMessage() + ". Clearing cookies and logging in again.");
					try {
						getDriver().manage().deleteAllCookies();
						getDriver().get(config.getProperty("url"));
						super.performLogin();
					} catch (Exception ex) {
						Log.error("[Cfr37Test] Emergency login reset failed: " + ex.getMessage());
						throw ex;
					}
				}
			}

			Log.info("[Cfr37Test] Starting scenario: " + scenarioKey);

			// Config setup
			String downloadFileContains = config.getProperty("cfrdocgen.downloadFileContains",
					config.getProperty("workflow.downloadFileContains", ""));
			int downloadWaitSeconds = Integer.parseInt(config.getProperty("cfrdocgen.downloadWaitSeconds",
					config.getProperty("workflow.downloadWaitSeconds", "240")));
			OutputFileWorkflowManager workflowManager = new OutputFileWorkflowManager(config, "cfrdocgen");

			// Step 1: Navigate & Select Intent
			page.clickDashboardTile("JUNE");
			page.selectDropdownOptionByLabel("Document Generation", "37 CFR or 3.73(c)");

			// Wait for initial prompt
			page.waitForPrompt("application numbers");

			// Step 2: Input Application Numbers
			page.enterInputValueByLabel("InputBox", inputs);

			if (isInvalidScenario) {
				Log.info("[Cfr37Test] Validating invalid input popup message.");
				By popupLocator = By.xpath("//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.')]");
				WebElement popupEl = new WebDriverWait(getDriver(), java.time.Duration.ofSeconds(30))
						.until(ExpectedConditions.visibilityOfElementLocated(popupLocator));
				String actualMsg = popupEl.getText().trim();
				softAssert.assertTrue(actualMsg.contains("The application number provided is invalid. Please verify and try again."),
						"Expected invalid message pop-up not found. Got: " + actualMsg);

				// Dismiss the popup
				By closeButtonLocator = By.xpath(
						"//button[contains(text(),'OK') or contains(text(),'Ok') or contains(text(),'Close') or contains(text(),'Dismiss') or contains(text(),'Agree')] " +
						"| //*[name()='svg' and (contains(@data-testid,'Close') or contains(@class,'close') or contains(@class,'Close'))]");
				if (!getDriver().findElements(closeButtonLocator).isEmpty()) {
					try {
						getDriver().findElement(closeButtonLocator).click();
						Log.info("[Cfr37Test] Clicked UI alert close/OK button.");
						Thread.sleep(1500);
					} catch (Exception e) {
						Log.warn("[Cfr37Test] Failed to click close button on popup: " + e.getMessage());
					}
				}
				utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "37 CFR Document Generation"),
						scenarioKey, utils.OutputFileWorkflowManager.resolveCfrScenarioTitle(scenarioKey), null, null, null, true, 0, 0, 0, 0, 0,
						null, "NOT APPLIED (Validation / No output file to compare)", null));
				utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
						"cfrdocgen", "37 CFR Document Generation", utils.OutputFileWorkflowManager.resolveCfrScenarioTitle(scenarioKey),
						null, null, 100.0, 0, 0, true, "NOT APPLIED (Validation / No output file to compare)",
						java.util.Collections.emptyList()));
				// Return early to skip signature and completion verification
				return;
			}

			// Step 3: Fill Attorney Details
			page.waitForPrompt("Attorney's name");
			page.enterInputValueByLabel("InputBox", "Yash Test");

			page.waitForPrompt("Attorney's registration number");
			page.enterInputValueByLabel("InputBox", "YashTest_12345678");

			// Step 4: Handle Optional Add-ons
			page.waitForPrompt("add signature");
			if (withSignature) {
				page.clickYes();
			} else {
				page.clickNo();
			}

			// Step 5: Handle Power of Attorney (POA)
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
					Log.info("[Cfr37Test] Uploading GPOA attachment from: " + gpoaFile.toAbsolutePath());
					page.uploadGpoaFile(gpoaFile.toAbsolutePath().toString());
				} else if (gpoaMode == GpoaMode.WITHOUT_GPOA) {
					Log.info("[Cfr37Test] Selecting 'Generate Without GPOA'.");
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

			// Step 7: Wait & Verify Completion
			Log.info("[Cfr37Test] Waiting for task completion response...");
			By completionLocator = By.xpath("//p[contains(., 'Request ID')]");

			// Wait dynamically for completion
			String message = page.waitForLatestMessageContaining(completionLocator, "Request ID", downloadWaitSeconds);
			
			softAssert.assertNotNull(message, "Expected completion message but it stayed empty or timed out.");

			if (message != null) {
				softAssert.assertTrue(message.contains("Request ID"), "Completion message does not contain Request ID.");
				
				String requestId = page.extractRequestId(message);
				Log.info("[Cfr37Test] Extracted Request ID: " + requestId);
				
				// Open Track Task, search and download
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
					Log.info("[Cfr37Test] Successfully verified downloaded file: " + downloadedFile + " (Size: " + downloadedFile.toFile().length() + " bytes)");

					// Phase 2: PDF Content & Placeholder Baseline Verification
					Log.info("[Cfr37Test] Initiating Phase 2 PDF Comparison for scenario: " + scenarioKey);
					try {
						workflowManager.verifyPdfScenario(scenarioKey, downloadedFile);
						Log.info("[Cfr37Test] Phase 2 PDF Comparison PASSED for scenario: " + scenarioKey);
					} catch (Exception | AssertionError e) {
						Log.error("[Cfr37Test] Phase 2 PDF Comparison FAILED for scenario " + scenarioKey + ": " + e.getMessage());
						softAssert.fail("PDF comparison failed for scenario [" + scenarioKey + "]: " + e.getMessage());
					}

					// Phase 3: Live USPTO API Data Verification for All Scenarios
					Log.info("[Cfr37Test] Initiating Phase 3 Live USPTO API Data Verification for scenario: " + scenarioKey);
					try {
						utils.api.intents.Cfr37ApiComparator apiComparator = new utils.api.intents.Cfr37ApiComparator();
						String fullScenarioTitle = utils.OutputFileWorkflowManager.resolveCfrScenarioTitle(scenarioKey);
						utils.api.intents.Cfr37ApiComparator.Cfr37ApiResult apiResult = apiComparator.verifyScenario(
								scenarioKey, fullScenarioTitle, downloadedFile);
						if (!apiResult.isPassed()) {
							Log.warn("[Cfr37Test] Live API verification recorded discrepancies for " + scenarioKey + ": " + apiResult.getDiscrepancies());
							softAssert.fail("37 CFR Live API verification failed for " + scenarioKey + ": " + apiResult.getDiscrepancies());
						} else {
							Log.info(String.format("[Cfr37Test] Live API verification PASSED 100%% for %s (%d/%d fields matched)",
									scenarioKey, apiResult.getMatchedCount(), apiResult.getTotalEvaluated()));
						}
					} catch (Exception e) {
						Log.error("[Cfr37Test] Phase 3 Live USPTO API Data Verification error for " + scenarioKey + ": " + e.getMessage(), e);
						softAssert.fail("37 CFR Live API verification threw exception for " + scenarioKey + ": " + e.getMessage());
					}
				}
			}

		} finally {
			if (loggedIn && page != null) {
				try {
					performLogout(page, softAssert);
				} catch (Exception e) {
					Log.warn("[Cfr37Test] Failed to perform logout, forcing cookie wipe and redirect: " + e.getMessage());
					try {
						getDriver().manage().deleteAllCookies();
						getDriver().get(config.getProperty("url"));
					} catch (Exception ex) {
						Log.error("[Cfr37Test] Failed to reload to login page after failed logout: " + ex.getMessage());
					}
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
				Log.info("[Cfr37Test] Created dummy GPOA.pdf at: " + pdfPath);
			}
		} catch (Exception e) {
			Log.warn("[Cfr37Test] Could not ensure GPOA.pdf exists: " + e.getMessage());
		}
	}

	@Test(priority = 16, description = "37 CFR: Standalone Live USPTO API Data Validation for Scenario 1")
	public void test37CFR_Scenario1_LiveApiValidationOnly() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		try {
			Path sourceDir = OutputFileWorkflowManager.resolveSourceRoot(config);
			Path sampleZip = sourceDir.resolve("Document Generation/37 CFR/37 CFR Valid inputs with signature.zip");
			if (!Files.exists(sampleZip)) {
				sampleZip = Paths.get("source", "Document Generation", "37 CFR", "37 CFR Valid inputs with signature.zip");
			}
			Log.info("[Cfr37Test] Running standalone live API validation on file: " + sampleZip.toAbsolutePath());
			softAssert.assertTrue(Files.exists(sampleZip), "Sample ZIP file not found for standalone verification: " + sampleZip);
			
			utils.api.intents.Cfr37ApiComparator apiComparator = new utils.api.intents.Cfr37ApiComparator();
			utils.api.intents.Cfr37ApiComparator.Cfr37ApiResult result = apiComparator.verifyScenario1("Scenario 1 (Valid with Signature)", sampleZip);
			
			softAssert.assertTrue(result.isPassed(), "Live API validation failed with discrepancies: " + result.getDiscrepancies());
			softAssert.assertEquals(result.getMismatchedCount(), 0, "Mismatched count should be 0");
			softAssert.assertTrue(result.getMatchedCount() > 0, "Matched count should be > 0");
		} catch (Exception e) {
			Log.error("[Cfr37Test] Standalone live API verification error: " + e.getMessage(), e);
			softAssert.fail("Standalone live API verification error: " + e.getMessage());
		} finally {
			softAssert.assertAll();
		}
	}

	@Test(priority = 17, description = "37 CFR: Standalone Live USPTO API Data Validation for All Scenarios")
	public void test37CFR_AllScenarios_LiveApiValidationOnly() throws Exception {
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
				{"valid-with-sig", "37 CFR Valid inputs with signature", "37 CFR Valid inputs with signature.zip"},
				{"valid-no-sig", "37 CFR Valid inputs without signature", "37 CFR Valid inputs without signature.zip"},
				{"mixed-with-sig", "37 CFR Mixed inputs with signature", "37 CFR Mixed inputs with signature.zip"},
				{"mixed-no-sig", "37 CFR Mixed inputs without signature", "37 CFR Mixed inputs without signature.zip"},
				{"poa-with-gpoa-146-no-with-sig", "37 CFR POA With GPOA Attachment (1.46 = No, With Signature)", "37 CFR POA With GPOA Attachment (1.46 = No, With Signature).zip"},
				{"poa-with-gpoa-146-no-no-sig", "37 CFR POA With GPOA Attachment (1.46 = No, Without Signature)", "37 CFR POA With GPOA Attachment (1.46 = No, Without Signature).zip"},
				{"poa-with-gpoa-146-yes-with-sig", "37 CFR POA With GPOA Attachment (1.46 = Yes, With Signature)", "37 CFR POA With GPOA Attachment (1.46 = Yes, With Signature).zip"},
				{"poa-with-gpoa-146-yes-no-sig", "37 CFR POA With GPOA Attachment (1.46 = Yes, Without Signature)", "37 CFR POA With GPOA Attachment (1.46 = Yes, Without Signature).zip"},
				{"poa-without-gpoa-146-no-with-sig", "37 CFR POA Generate Without GPOA (1.46 = No, With Signature)", "37 CFR POA Generate Without GPOA (1.46 = No, With Signature).zip"},
				{"poa-without-gpoa-146-no-no-sig", "37 CFR POA Generate Without GPOA (1.46 = No, Without Signature)", "37 CFR POA Generate Without GPOA (1.46 = No, Without Signature).zip"},
				{"poa-without-gpoa-146-yes-with-sig", "37 CFR POA Generate Without GPOA (1.46 = Yes, With Signature)", "37 CFR POA Generate Without GPOA (1.46 = Yes, With Signature).zip"},
				{"poa-without-gpoa-146-yes-no-sig", "37 CFR POA Generate Without GPOA (1.46 = Yes, Without Signature)", "37 CFR POA Generate Without GPOA (1.46 = Yes, Without Signature).zip"}
			};

			utils.api.intents.Cfr37ApiComparator apiComparator = new utils.api.intents.Cfr37ApiComparator();
			Log.info(String.format("[Cfr37Test] Starting Standalone Live API Data Validation across all %d scenarios...", scenarioDefs.length));

			int passedScenarios = 0;
			int totalFields = 0;
			int matchedFields = 0;

			for (String[] def : scenarioDefs) {
				String key = def[0];
				String name = def[1];
				String zipName = def[2];
				Path zipPath = cfrDir.resolve(zipName);

				softAssert.assertTrue(Files.exists(zipPath), "Baseline ZIP does not exist: " + zipPath);
				if (!Files.exists(zipPath)) {
					Log.error("[Cfr37Test] Missing baseline ZIP for scenario: " + name + " -> " + zipPath);
					continue;
				}

				utils.api.intents.Cfr37ApiComparator.Cfr37ApiResult result = apiComparator.verifyScenario(key, name, zipPath);
				softAssert.assertTrue(result.isPassed(), "Live API validation failed for " + name + ": " + result.getDiscrepancies());
				softAssert.assertEquals(result.getMismatchedCount(), 0, "Mismatched fields should be 0 for " + name);

				if (result.isPassed()) {
					passedScenarios++;
				}
				totalFields += result.getTotalEvaluated();
				matchedFields += result.getMatchedCount();
			}

			Log.info(String.format("\n==================================================================\n"
					+ " [Cfr37Test] ALL 12 SCENARIOS LIVE API VERIFICATION COMPLETE\n"
					+ " Passed Scenarios: %d/%d\n"
					+ " Fields Verified: %d (Matched: %d | Discrepancies: %d)\n"
					+ " Overall Score: %.2f%%\n"
					+ "==================================================================",
					passedScenarios, scenarioDefs.length, totalFields, matchedFields, (totalFields - matchedFields),
					totalFields > 0 ? (matchedFields * 100.0) / totalFields : 100.0));

		} catch (Exception e) {
			Log.error("[Cfr37Test] Standalone live API verification error across all scenarios: " + e.getMessage(), e);
			softAssert.fail("Standalone live API verification error: " + e.getMessage());
		} finally {
			softAssert.assertAll();
		}
	}

}
