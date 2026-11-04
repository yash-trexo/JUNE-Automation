package test.document_generation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;
import test.AbstractWorkflowTest;
import annotations.IntentPriority;
import pages.document_generation.CorrectOrUpdateApplicantName146Page;
import utils.Log;
import utils.OutputFileWorkflowManager;

/**
 * Test suite for the "Correct or Update Applicant Name(1.46)" intent under Document Generation.
 * Covers Maximum Input Limit (500 limit, 501 inputs), Application Number Length Validation,
 * Valid inputs (with/without signature), Invalid inputs, and Mixed inputs (with/without signature).
 *
 * @author Yash Shrivastava
 */
@IntentPriority(13)
public class CorrectOrUpdateApplicantName146Test extends AbstractWorkflowTest {

	private boolean loginPerformed = false;

	@Override
	protected String getWorkflowTag() {
		return "CorrectOrUpdateApplicantName146Test";
	}

	@Override
	protected String getWorkflowConfigPrefix() {
		return "correctorupdateapplicantname146";
	}

	@Override
	protected void performLogin() {
		try {
			String currentUrl = getDriver().getCurrentUrl();
			if (currentUrl.contains("/login") || !currentUrl.contains("/dashboard")) {
				Log.info("[CorrectOrUpdateApplicantName146Test] Browser not on dashboard. Performing standard login.");
				super.performLogin();
				loginPerformed = true;
			} else {
				Log.info("[CorrectOrUpdateApplicantName146Test] Browser already logged in and on dashboard. Skipping login step.");
				loginPerformed = false;
			}
		} catch (Exception e) {
			Log.warn("[CorrectOrUpdateApplicantName146Test] Active driver session invalid or dead: " + e.getMessage() + ". Recreating browser session.");
			try {
				setup("chrome");
				super.performLogin();
				loginPerformed = true;
			} catch (Exception ex) {
				Log.error("[CorrectOrUpdateApplicantName146Test] Failed to recover browser session: " + ex.getMessage());
				throw new RuntimeException(ex);
			}
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Validation Scenarios (Max Limit & Length Validation)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 1, description = "Correct or Update Applicant Name (1.46): Maximum input limit validation (501 inputs)")
	public void testCorrectOrUpdateApplicantName_MaxInputLimit() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		CorrectOrUpdateApplicantName146Page page = null;
		try {
			performLogin();
			loggedIn = true;
			page = new CorrectOrUpdateApplicantName146Page(getDriver());
			if (!loginPerformed) {
				page.backToIPAssistantChatAndConfirm();
			}
			page.clickDashboardTile("JUNE");
			page.selectDropdownOptionByLabel("Document Generation", "Correct or Update Applicant Name(1.46)");
			page.waitForPrompt("application numbers");
			runMaxInputValidation(page, softAssert);
			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for Correct or Update Applicant Name (1.46)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", config.getProperty("updateapplicantname146.intentName", "Correct or Update Applicant Name (1.46)")),
					"max-limit-validation", "Correct or Update Applicant Name (1.46): Maximum input limit validation (501 inputs)", null, null, null, true, 0, 0, 0, 0, 0,
					null, "NOT APPLIED (Validation / No output file to compare)", null));
			*/
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	@Test(priority = 2, description = "Correct or Update Applicant Name (1.46): Application number length validation ('123456789')")
	public void testCorrectOrUpdateApplicantName_LengthValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		CorrectOrUpdateApplicantName146Page page = null;
		try {
			performLogin();
			loggedIn = true;
			page = new CorrectOrUpdateApplicantName146Page(getDriver());
			if (!loginPerformed) {
				page.backToIPAssistantChatAndConfirm();
			}
			page.clickDashboardTile("JUNE");
			page.selectDropdownOptionByLabel("Document Generation", "Correct or Update Applicant Name(1.46)");
			page.waitForPrompt("application numbers");
			runLengthValidation(page, softAssert);
			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for Correct or Update Applicant Name (1.46)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", config.getProperty("updateapplicantname146.intentName", "Correct or Update Applicant Name (1.46)")),
					"length-validation", "Correct or Update Applicant Name (1.46): Incorrect application number length validation", null, null, null, true, 0, 0, 0, 0, 0,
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
	//  Functional Scenarios (Valid, Invalid, Mixed)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 3, description = "Correct or Update Applicant Name (1.46): Valid inputs with signature")
	public void testCorrectOrUpdateApplicantName_ValidWithSignature() throws Exception {
		runCorrectOrUpdateApplicantNameScenario("valid-with-sig", "16520775\n16994325\n17031417", true, false);
	}

	@Test(priority = 4, description = "Correct or Update Applicant Name (1.46): Invalid application number validation")
	public void testCorrectOrUpdateApplicantName_InvalidInputs() throws Exception {
		runCorrectOrUpdateApplicantNameScenario("invalid-inputs", "1234\n123412341234\n312412432134", false, true);
	}

	@Test(priority = 5, description = "Correct or Update Applicant Name (1.46): Mixed inputs with signature")
	public void testCorrectOrUpdateApplicantName_MixedWithSignature() throws Exception {
		runCorrectOrUpdateApplicantNameScenario("mixed-with-sig", "16520775\n1234\n17031417\n312412432134", true, false);
	}

	@Test(priority = 6, description = "Correct or Update Applicant Name (1.46): Valid inputs without signature")
	public void testCorrectOrUpdateApplicantName_ValidWithoutSignature() throws Exception {
		runCorrectOrUpdateApplicantNameScenario("valid-no-sig", "16520775\n16994325\n17031417", false, false);
	}

	@Test(priority = 7, description = "Correct or Update Applicant Name (1.46): Mixed inputs without signature")
	public void testCorrectOrUpdateApplicantName_MixedWithoutSignature() throws Exception {
		runCorrectOrUpdateApplicantNameScenario("mixed-no-sig", "16520775\n1234\n17031417\n312412432134", false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Core Scenario Runner
	// ──────────────────────────────────────────────────────────

	private void runCorrectOrUpdateApplicantNameScenario(String scenarioKey, String inputs, boolean withSignature, boolean isInvalidScenario) throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		CorrectOrUpdateApplicantName146Page page = null;

		try {
			performLogin();
			loggedIn = true;
			page = new CorrectOrUpdateApplicantName146Page(getDriver());

			// If login was skipped (session reused), reset back to chat home
			if (!loginPerformed) {
				try {
					page.backToIPAssistantChatAndConfirm();
				} catch (Exception e) {
					Log.warn("[CorrectOrUpdateApplicantName146Test] Failed to reset to chat home: " + e.getMessage() + ". Clearing cookies and logging in again.");
					try {
						getDriver().manage().deleteAllCookies();
						getDriver().get(config.getProperty("url"));
						super.performLogin();
					} catch (Exception ex) {
						Log.error("[CorrectOrUpdateApplicantName146Test] Emergency login reset failed: " + ex.getMessage());
						throw ex;
					}
				}
			}

			Log.info("[CorrectOrUpdateApplicantName146Test] Starting scenario: " + scenarioKey);

			// Config setup
			String downloadFileContains = config.getProperty(getWorkflowConfigPrefix() + ".downloadFileContains",
					config.getProperty("updateapplicantname146.downloadFileContains",
					config.getProperty("workflow.downloadFileContains", "")));
			int downloadWaitSeconds = Integer.parseInt(config.getProperty(getWorkflowConfigPrefix() + ".downloadWaitSeconds",
					config.getProperty("updateapplicantname146.downloadWaitSeconds",
					config.getProperty("workflow.downloadWaitSeconds", "240"))));
			OutputFileWorkflowManager workflowManager = new OutputFileWorkflowManager(config, getWorkflowConfigPrefix());

			// Step 1: Navigate & Select Intent
			page.clickDashboardTile("JUNE");
			page.selectDropdownOptionByLabel("Document Generation", "Correct or Update Applicant Name(1.46)");

			// Wait for initial prompt
			page.waitForPrompt("application numbers");

			// Step 2: Input Application Numbers
			page.enterInputValueByLabel("InputBox", inputs);

			if (isInvalidScenario) {
				Log.info("[CorrectOrUpdateApplicantName146Test] Validating invalid input popup message.");
				By popupLocator = By.xpath("//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.') " +
						"or contains(normalize-space(), 'provided is invalid')]");
				WebElement popupEl = new WebDriverWait(getDriver(), Duration.ofSeconds(30))
						.until(ExpectedConditions.visibilityOfElementLocated(popupLocator));
				String actualMsg = popupEl.getText().trim();
				softAssert.assertTrue(actualMsg.contains("invalid"),
						"Expected invalid message pop-up not found. Got: " + actualMsg);

				// Dismiss the popup
				page.dismissAlertPopup();

				/*
				// [COMMENTED] Non-API PDF comparison logic not in use for Correct or Update Applicant Name (1.46)
				utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", config.getProperty("updateapplicantname146.intentName", "Correct or Update Applicant Name (1.46)")),
						scenarioKey, resolveScenarioTitle(scenarioKey), null, null, null, true, 0, 0, 0, 0, 0,
						null, "NOT APPLIED (Validation / No output file to compare)", null));
				*/
				// Return early to skip signature and completion verification
				return;
			}

			// Step 3: Fill Attorney / Applicant Details
			page.waitForPrompt("Attorney's name");
			page.enterInputValueByLabel("InputBox", "Yash Test");

			page.waitForPrompt("Attorney's registration number");
			page.enterInputValueByLabel("InputBox", "YashTest_12345678");

			// Step 4: Handle Signature Prompt
			page.waitForPrompt("signature");
			if (withSignature) {
				Log.info("[CorrectOrUpdateApplicantName146Test] Clicking YES for signature prompt.");
				page.clickYes();
			} else {
				Log.info("[CorrectOrUpdateApplicantName146Test] Clicking NO for signature prompt.");
				page.clickNo();
			}

			// Step 5: Wait & Verify Completion
			Log.info("[CorrectOrUpdateApplicantName146Test] Waiting for task completion response...");
			By completionLocator = By.xpath("//p[contains(., 'Request ID')]");

			String message = page.waitForLatestMessageContaining(completionLocator, "Request ID", downloadWaitSeconds);
			softAssert.assertNotNull(message, "Expected completion message but it stayed empty or timed out.");

			if (message != null) {
				softAssert.assertTrue(message.contains("Request ID"), "Completion message does not contain Request ID.");

				String requestId = page.extractRequestId(message);
				Log.info("[CorrectOrUpdateApplicantName146Test] Extracted Request ID: " + requestId);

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
					Log.info("[CorrectOrUpdateApplicantName146Test] Successfully verified downloaded file: " + downloadedFile + " (Size: " + downloadedFile.toFile().length() + " bytes)");

					// Live USPTO API Data Verification
					Log.info("[CorrectOrUpdateApplicantName146Test] Initiating Live USPTO API Data Verification for scenario: " + scenarioKey);
					try {
						utils.api.intents.CorrectApplicantNameApiComparator apiComparator = new utils.api.intents.CorrectApplicantNameApiComparator();
						utils.api.intents.CorrectApplicantNameApiComparator.CorrectApplicantNameResult apiResult = 
								apiComparator.verifyScenario("correctorupdateapplicantname146", "Correct or Update Applicant Name (1.46)",
										scenarioKey, resolveScenarioTitle(scenarioKey), downloadedFile);
						if (!apiResult.isPassed()) {
							Log.warn("[CorrectOrUpdateApplicantName146Test] Live API verification recorded discrepancies for " + scenarioKey + ": " + apiResult.getDiscrepancies());
							softAssert.fail("Correct or Update Applicant Name (1.46) Live API verification failed for " + scenarioKey + ": " + apiResult.getDiscrepancies());
						} else {
							Log.info(String.format("[CorrectOrUpdateApplicantName146Test] Live API verification PASSED 100%% for %s (%d/%d fields matched)",
									scenarioKey, apiResult.getMatchedCount(), apiResult.getTotalEvaluated()));
						}
					} catch (Exception e) {
						Log.error("[CorrectOrUpdateApplicantName146Test] Live API verification error for " + scenarioKey + ": " + e.getMessage(), e);
						softAssert.fail("Correct or Update Applicant Name (1.46) Live API verification threw exception for " + scenarioKey + ": " + e.getMessage());
					}
				}
			} else {
				/*
				// [COMMENTED] File/PDF comparison logic not in use for Correct or Update Applicant Name (1.46)
				utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", config.getProperty("updateapplicantname146.intentName", "Correct or Update Applicant Name (1.46)")),
						scenarioKey, resolveScenarioTitle(scenarioKey), null, null, null, false, 0, 0, 0, 0, 0, null,
						"Execution Failed: Completion message containing Request ID timed out or was empty.", null));
				*/
				utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
						"correctorupdateapplicantname146", "Correct or Update Applicant Name (1.46)",
						resolveScenarioTitle(scenarioKey), null, null, 0.0, 0, 1, false,
						"Execution Failed: Completion message containing Request ID timed out or was empty.",
						java.util.Collections.singletonList("Completion message containing Request ID timed out or was empty.")));
			}

		} finally {
			if (loggedIn && page != null) {
				try {
					performLogout(page, softAssert);
				} catch (Exception e) {
					Log.warn("[CorrectOrUpdateApplicantName146Test] Failed to perform logout: " + e.getMessage());
					try {
						getDriver().manage().deleteAllCookies();
						getDriver().get(config.getProperty("url"));
					} catch (Exception ex) {
						Log.error("[CorrectOrUpdateApplicantName146Test] Failed to reload to login page after failed logout: " + ex.getMessage());
					}
				}
			}
			softAssert.assertAll();
		}
	}

	private String resolveScenarioTitle(String scenarioKey) {
		switch (scenarioKey) {
		case "max-limit-validation":
			return "Correct or Update Applicant Name (1.46): Maximum input limit validation (501 inputs)";
		case "length-validation":
			return "Correct or Update Applicant Name (1.46): Incorrect application number length validation";
		case "valid-with-sig":
			return "Correct or Update Applicant Name (1.46): Valid inputs with signature";
		case "invalid-inputs":
			return "Correct or Update Applicant Name (1.46): Invalid application number validation";
		case "mixed-with-sig":
			return "Correct or Update Applicant Name (1.46): Mixed inputs with signature";
		case "valid-no-sig":
			return "Correct or Update Applicant Name (1.46): Valid inputs without signature";
		case "mixed-no-sig":
			return "Correct or Update Applicant Name (1.46): Mixed inputs without signature";
		default:
			return "Correct or Update Applicant Name (1.46): Scenario " + scenarioKey;
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Standalone Live API Validation Test for All Baselines
	// ──────────────────────────────────────────────────────────

	@Test(priority = 8, description = "Correct or Update Applicant Name (1.46): Standalone Live USPTO API Data Validation for All Baseline Scenarios")
	public void testCorrectOrUpdateApplicantName_StandaloneLiveApiValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		try {
			Path sourceDir = OutputFileWorkflowManager.resolveSourceRoot(config);
			Path addrDir = sourceDir.resolve("Document Generation/Change of correspondence address");
			if (!Files.exists(addrDir)) {
				addrDir = Paths.get("source", "Document Generation", "Change of correspondence address");
			}
			if (!Files.exists(addrDir)) {
				addrDir = Paths.get("PROD_JUNE", "source", "Document Generation", "Change of correspondence address");
			}

			String[][] scenarioDefs = new String[][] {
				{"valid-with-sig", "Correct or Update Applicant Name (1.46): Valid inputs with signature", "Change of Correspondence Address Valid inputs with signature.zip"},
				{"valid-no-sig", "Correct or Update Applicant Name (1.46): Valid inputs without signature", "Change of Correspondence Address Valid inputs without signature.zip"},
				{"mixed-with-sig", "Correct or Update Applicant Name (1.46): Mixed inputs with signature", "Change of Correspondence Address Mixed inputs with signature.zip"},
				{"mixed-no-sig", "Correct or Update Applicant Name (1.46): Mixed inputs without signature", "Change of Correspondence Address Mixed inputs without signature.zip"}
			};

			utils.api.intents.CorrectApplicantNameApiComparator apiComparator = new utils.api.intents.CorrectApplicantNameApiComparator();
			Log.info(String.format("[CorrectOrUpdateApplicantName146Test] Starting Standalone Live API Data Validation across all %d baseline scenarios...", scenarioDefs.length));

			int passedCount = 0;
			int totalFields = 0;
			int matchedFields = 0;

			for (String[] def : scenarioDefs) {
				String key = def[0];
				String name = def[1];
				String zipName = def[2];
				Path zipPath = addrDir.resolve(zipName);

				softAssert.assertTrue(Files.exists(zipPath), "Baseline ZIP does not exist: " + zipPath);
				if (!Files.exists(zipPath)) {
					Log.error("[CorrectOrUpdateApplicantName146Test] Missing baseline ZIP for scenario: " + name + " -> " + zipPath);
					continue;
				}

				utils.api.intents.CorrectApplicantNameApiComparator.CorrectApplicantNameResult result = 
						apiComparator.verifyScenario("correctorupdateapplicantname146", "Correct or Update Applicant Name (1.46)", key, name, zipPath);
				softAssert.assertTrue(result.isPassed(), "Live API validation failed for " + name + ": " + result.getDiscrepancies());
				softAssert.assertEquals(result.getMismatchedCount(), 0, "Mismatched fields should be 0 for " + name);

				if (result.isPassed()) {
					passedCount++;
				}
				totalFields += result.getTotalEvaluated();
				matchedFields += result.getMatchedCount();
			}

			Log.info(String.format("\n==================================================================\n"
					+ " [CorrectOrUpdateApplicantName146Test] ALL BASELINE SCENARIOS LIVE API VERIFICATION COMPLETE\n"
					+ " Passed Scenarios: %d/%d\n"
					+ " Fields Verified: %d (Matched: %d | Discrepancies: %d)\n"
					+ " Overall Score: %.2f%%\n"
					+ "==================================================================",
					passedCount, scenarioDefs.length, totalFields, matchedFields, (totalFields - matchedFields),
					totalFields > 0 ? (matchedFields * 100.0) / totalFields : 100.0));

		} catch (Exception e) {
			Log.error("[CorrectOrUpdateApplicantName146Test] Standalone live API verification error across all scenarios: " + e.getMessage(), e);
			softAssert.fail("Standalone live API verification error: " + e.getMessage());
		} finally {
			softAssert.assertAll();
		}
	}
}
