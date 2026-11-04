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
import pages.document_generation.ChangeOfAddressPatentPage;
import utils.Log;
import utils.OutputFileWorkflowManager;

/**
 * Test suite for the "Change of correspondence address (Patent)" intent under Document Generation.
 * Covers Maximum Input Limit (500 limit, 501 inputs), Patent/App Number Length Validation,
 * Valid inputs (with/without signature), Invalid inputs, and Mixed inputs (with/without signature).
 *
 * @author Yash Shrivastava
 */
@IntentPriority(12)
public class ChangeOfAddressPatentTest extends AbstractWorkflowTest {

	private boolean loginPerformed = false;

	@Override
	protected String getWorkflowTag() {
		return "ChangeOfAddressPatentTest";
	}

	@Override
	protected String getWorkflowConfigPrefix() {
		return "changeofaddresspatent";
	}

	@Override
	protected void performLogin() {
		try {
			String currentUrl = getDriver().getCurrentUrl();
			if (currentUrl.contains("/login") || !currentUrl.contains("/dashboard")) {
				Log.info("[ChangeOfAddressPatentTest] Browser not on dashboard. Performing standard login.");
				super.performLogin();
				loginPerformed = true;
			} else {
				Log.info("[ChangeOfAddressPatentTest] Browser already logged in and on dashboard. Skipping login step.");
				loginPerformed = false;
			}
		} catch (Exception e) {
			Log.warn("[ChangeOfAddressPatentTest] Active driver session invalid or dead: " + e.getMessage() + ". Recreating browser session.");
			try {
				setup("chrome");
				super.performLogin();
				loginPerformed = true;
			} catch (Exception ex) {
				Log.error("[ChangeOfAddressPatentTest] Failed to recover browser session: " + ex.getMessage());
				throw new RuntimeException(ex);
			}
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Validation Scenarios (Max Limit & Length Validation)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 1, description = "Change of Correspondence Address (Patent): Maximum input limit validation (501 inputs)")
	public void testChangeOfAddressPatent_MaxInputLimit() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		ChangeOfAddressPatentPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = new ChangeOfAddressPatentPage(getDriver());
			if (!loginPerformed) {
				page.backToIPAssistantChatAndConfirm();
			}
			page.clickDashboardTile("JUNE");
			page.selectDropdownOptionByLabel("Document Generation", "Change of correspondence address (Patent)");
			page.waitForInitialNumberPrompt();
			runMaxInputValidation(page, softAssert);

			/*
			// [COMMENTED] Comparison logic not in use for Change of Correspondence Address (Patent) where API is not in use (Validation only)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Change of Correspondence Address (Patent)"),
					"max-limit-validation", "Change of Correspondence Address (Patent): Maximum input limit validation (501 inputs)", null, null, null, true, 0, 0, 0, 0, 0,
					null, "NOT APPLIED (Validation / No output file to compare)", null));
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"changeofaddresspatent", "Change of Correspondence Address (Patent)",
					"Change of Correspondence Address (Patent): Maximum input limit validation (501 inputs)",
					null, null, 100.0, 0, 0, true,
					"NOT APPLIED (Validation / No output file to compare)",
					java.util.Collections.emptyList()));
			*/
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	@Test(priority = 2, description = "Change of Correspondence Address (Patent): Patent/App number length validation ('123456789')")
	public void testChangeOfAddressPatent_LengthValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		ChangeOfAddressPatentPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = new ChangeOfAddressPatentPage(getDriver());
			if (!loginPerformed) {
				page.backToIPAssistantChatAndConfirm();
			}
			page.clickDashboardTile("JUNE");
			page.selectDropdownOptionByLabel("Document Generation", "Change of correspondence address (Patent)");
			page.waitForInitialNumberPrompt();

			Log.info("[ChangeOfAddressPatentTest] Running Test Case: Patent/Application Number Length Validation ('123456789')");
			try {
				page.enterInputValueByLabel("InputBox", "123456789");
				page.postSubmitHook();

				By tc2Locator = By.xpath("//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.') " +
						"or contains(normalize-space(), 'The patent number provided is invalid. Please verify and try again.') " +
						"or contains(normalize-space(), 'provided is invalid')]");
				WebElement tc2Element = new WebDriverWait(getDriver(), Duration.ofSeconds(30))
						.until(ExpectedConditions.visibilityOfElementLocated(tc2Locator));

				String actualMsg = tc2Element.getText().trim();
				Log.info("[ChangeOfAddressPatentTest] Length validation message displayed: " + actualMsg);
				softAssert.assertTrue(actualMsg.contains("invalid"),
						"Length Validation message mismatch. Got: " + actualMsg);
			} catch (Exception e) {
				String screenshotPath = utils.ScreenshotUtil.captureScreenshot(getDriver(), getWorkflowTag() + "_LengthValidation_Failed");
				Log.error("[ChangeOfAddressPatentTest] Length Validation failed. Error: " + e.getMessage() + " | Screenshot: " + screenshotPath);
				softAssert.fail("Length Validation failed: " + e.getMessage());
			} finally {
				try {
					page.clearQueryInput();
				} catch (Exception ignored) {}
			}

			/*
			// [COMMENTED] Comparison logic not in use for Change of Correspondence Address (Patent) where API is not in use (Validation only)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Change of Correspondence Address (Patent)"),
					"length-validation", "Change of Correspondence Address (Patent): Incorrect patent/application number length validation", null, null, null, true, 0, 0, 0, 0, 0,
					null, "NOT APPLIED (Validation / No output file to compare)", null));
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"changeofaddresspatent", "Change of Correspondence Address (Patent)",
					"Change of Correspondence Address (Patent): Incorrect patent/application number length validation",
					null, null, 100.0, 0, 0, true,
					"NOT APPLIED (Validation / No output file to compare)",
					java.util.Collections.emptyList()));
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

	@Test(priority = 3, description = "Change of Correspondence Address (Patent): Valid inputs with signature")
	public void testChangeOfAddressPatent_ValidWithSignature() throws Exception {
		runChangeOfAddressPatentScenario("valid-with-sig", "16520775\n16994325\n17031417", true, false);
	}

	@Test(priority = 4, description = "Change of Correspondence Address (Patent): Invalid patent/app number validation")
	public void testChangeOfAddressPatent_InvalidInputs() throws Exception {
		runChangeOfAddressPatentScenario("invalid-inputs", "1234\n123412341234\n312412432134", false, true);
	}

	@Test(priority = 5, description = "Change of Correspondence Address (Patent): Mixed inputs with signature")
	public void testChangeOfAddressPatent_MixedWithSignature() throws Exception {
		runChangeOfAddressPatentScenario("mixed-with-sig", "16520775\n1234\n17031417\n312412432134", true, false);
	}

	@Test(priority = 6, description = "Change of Correspondence Address (Patent): Valid inputs without signature")
	public void testChangeOfAddressPatent_ValidWithoutSignature() throws Exception {
		runChangeOfAddressPatentScenario("valid-no-sig", "16520775\n16994325\n17031417", false, false);
	}

	@Test(priority = 7, description = "Change of Correspondence Address (Patent): Mixed inputs without signature")
	public void testChangeOfAddressPatent_MixedWithoutSignature() throws Exception {
		runChangeOfAddressPatentScenario("mixed-no-sig", "16520775\n1234\n17031417\n312412432134", false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Core Scenario Runner
	// ──────────────────────────────────────────────────────────

	private void runChangeOfAddressPatentScenario(String scenarioKey, String inputs, boolean withSignature, boolean isInvalidScenario) throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		ChangeOfAddressPatentPage page = null;

		try {
			performLogin();
			loggedIn = true;
			page = new ChangeOfAddressPatentPage(getDriver());

			// If login was skipped (session reused), reset back to chat home
			if (!loginPerformed) {
				try {
					page.backToIPAssistantChatAndConfirm();
				} catch (Exception e) {
					Log.warn("[ChangeOfAddressPatentTest] Failed to reset to chat home: " + e.getMessage() + ". Clearing cookies and logging in again.");
					try {
						getDriver().manage().deleteAllCookies();
						getDriver().get(config.getProperty("url"));
						super.performLogin();
					} catch (Exception ex) {
						Log.error("[ChangeOfAddressPatentTest] Emergency login reset failed: " + ex.getMessage());
						throw ex;
					}
				}
			}

			Log.info("[ChangeOfAddressPatentTest] Starting scenario: " + scenarioKey);

			// Config setup
			String downloadFileContains = config.getProperty("changeofaddresspatent.downloadFileContains",
					config.getProperty("workflow.downloadFileContains", ""));
			int downloadWaitSeconds = Integer.parseInt(config.getProperty("changeofaddresspatent.downloadWaitSeconds",
					config.getProperty("workflow.downloadWaitSeconds", "240")));
			OutputFileWorkflowManager workflowManager = new OutputFileWorkflowManager(config, "changeofaddresspatent");

			// Step 1: Navigate & Select Intent
			page.clickDashboardTile("JUNE");
			page.selectDropdownOptionByLabel("Document Generation", "Change of correspondence address (Patent)");

			// Wait for initial prompt
			page.waitForInitialNumberPrompt();

			// Step 2: Input Patent / Application Numbers
			page.enterInputValueByLabel("InputBox", inputs);

			if (isInvalidScenario) {
				Log.info("[ChangeOfAddressPatentTest] Validating invalid input popup message.");
				By popupLocator = By.xpath("//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.') " +
						"or contains(normalize-space(), 'The patent number provided is invalid. Please verify and try again.') " +
						"or contains(normalize-space(), 'provided is invalid')]");
				WebElement popupEl = new WebDriverWait(getDriver(), Duration.ofSeconds(30))
						.until(ExpectedConditions.visibilityOfElementLocated(popupLocator));
				String actualMsg = popupEl.getText().trim();
				softAssert.assertTrue(actualMsg.contains("invalid"),
						"Expected invalid message pop-up not found. Got: " + actualMsg);

				// Dismiss the popup
				page.dismissAlertPopup();

				/*
				// [COMMENTED] Comparison logic not in use for Change of Correspondence Address (Patent) where API is not in use (Validation only)
				utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Change of Correspondence Address (Patent)"),
						scenarioKey, resolveScenarioTitle(scenarioKey), null, null, null, true, 0, 0, 0, 0, 0,
						null, "NOT APPLIED (Validation / No output file to compare)", null));
				utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
						"changeofaddresspatent", "Change of Correspondence Address (Patent)",
						resolveScenarioTitle(scenarioKey),
						null, null, 100.0, 0, 0, true,
						"NOT APPLIED (Validation / No output file to compare)",
						java.util.Collections.emptyList()));
				*/
				// Return early to skip signature and completion verification
				return;
			}

			// Step 3: Fill Customer Number
			page.waitForPrompt("customer number");
			page.enterInputValueByLabel("InputBox", "123456");

			// Step 4: Fill Attorney Details
			page.waitForPrompt("Attorney's name");
			page.enterInputValueByLabel("InputBox", "Yash Test");

			page.waitForPrompt("Attorney's registration number");
			page.enterInputValueByLabel("InputBox", "YashTest_12345678");

			// Step 5: Handle Signature Prompt
			page.waitForPrompt("signature");
			if (withSignature) {
				Log.info("[ChangeOfAddressPatentTest] Clicking YES for signature prompt.");
				page.clickYes();
			} else {
				Log.info("[ChangeOfAddressPatentTest] Clicking NO for signature prompt.");
				page.clickNo();
			}

			// Step 6: Wait & Verify Completion
			Log.info("[ChangeOfAddressPatentTest] Waiting for task completion response...");
			By completionLocator = By.xpath("//p[contains(., 'Request ID')]");

			String message = page.waitForLatestMessageContaining(completionLocator, "Request ID", downloadWaitSeconds);
			softAssert.assertNotNull(message, "Expected completion message but it stayed empty or timed out.");

			if (message != null) {
				softAssert.assertTrue(message.contains("Request ID"), "Completion message does not contain Request ID.");

				String requestId = page.extractRequestId(message);
				Log.info("[ChangeOfAddressPatentTest] Extracted Request ID: " + requestId);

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
					Log.info("[ChangeOfAddressPatentTest] Successfully verified downloaded file: " + downloadedFile + " (Size: " + downloadedFile.toFile().length() + " bytes)");

					/*
					// [COMMENTED] File/PDF comparison logic not in use for Change of Correspondence Address (Patent) (API data verification is used exclusively)
					try {
						Path expectedZip = workflowManager.findExpectedDocGenZip(scenarioKey);
						if (expectedZip != null && Files.exists(expectedZip)) {
							Log.info("[ChangeOfAddressPatentTest] Initiating Phase 2 PDF Comparison for scenario: " + scenarioKey);
							workflowManager.verifyPdfScenario(scenarioKey, downloadedFile);
							Log.info("[ChangeOfAddressPatentTest] Phase 2 PDF Comparison PASSED for scenario: " + scenarioKey);
						} else {
							Log.info("[ChangeOfAddressPatentTest] Baseline reference ZIP not found for scenario: " + scenarioKey + ". Recording successful download output.");
							utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
									getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Change of Correspondence Address (Patent)"),
									scenarioKey, resolveScenarioTitle(scenarioKey), requestId, null, downloadedFile, true, 1, 1, 0, 0, 0, null,
									"", null));
						}
					} catch (Exception | AssertionError e) {
						Log.error("[ChangeOfAddressPatentTest] Phase 2 PDF Comparison FAILED for scenario " + scenarioKey + ": " + e.getMessage());
						softAssert.fail("PDF comparison failed for scenario [" + scenarioKey + "]: " + e.getMessage());
					}
					*/

					// Live USPTO API Data Verification
					Log.info("[ChangeOfAddressPatentTest] Initiating Live USPTO API Data Verification for scenario: " + scenarioKey);
					try {
						utils.api.intents.ChangeOfAddressPatentApiComparator apiComparator = new utils.api.intents.ChangeOfAddressPatentApiComparator();
						utils.api.intents.ChangeOfAddressPatentApiComparator.ChangeOfAddressPatentApiResult apiResult = 
								apiComparator.verifyScenario(scenarioKey, resolveScenarioTitle(scenarioKey), downloadedFile);
						if (!apiResult.isPassed()) {
							Log.warn("[ChangeOfAddressPatentTest] Live API verification recorded discrepancies for " + scenarioKey + ": " + apiResult.getDiscrepancies());
							softAssert.fail("Change of Correspondence Address (Patent) Live API verification failed for " + scenarioKey + ": " + apiResult.getDiscrepancies());
						} else {
							Log.info(String.format("[ChangeOfAddressPatentTest] Live API verification PASSED 100%% for %s (%d/%d fields matched)",
									scenarioKey, apiResult.getMatchedCount(), apiResult.getTotalEvaluated()));
						}
					} catch (Exception e) {
						Log.error("[ChangeOfAddressPatentTest] Live API verification error for " + scenarioKey + ": " + e.getMessage(), e);
						softAssert.fail("Change of Correspondence Address (Patent) Live API verification threw exception for " + scenarioKey + ": " + e.getMessage());
					}
				}
			} else {
				/*
				// [COMMENTED] File/PDF comparison logic not in use for Change of Correspondence Address (Patent)
				utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Change of Correspondence Address (Patent)"),
						scenarioKey, resolveScenarioTitle(scenarioKey), null, null, null, false, 0, 0, 0, 0, 0, null,
						"Execution Failed: Completion message containing Request ID timed out or was empty.", null));
				*/
				utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
						"changeofaddresspatent", "Change of Correspondence Address (Patent)",
						resolveScenarioTitle(scenarioKey), null, null, 0.0, 0, 1, false,
						"Execution Failed: Completion message containing Request ID timed out or was empty.",
						java.util.Collections.singletonList("Completion message containing Request ID timed out or was empty.")));
			}

		} finally {
			if (loggedIn && page != null) {
				try {
					performLogout(page, softAssert);
				} catch (Exception e) {
					Log.warn("[ChangeOfAddressPatentTest] Failed to perform logout: " + e.getMessage());
					try {
						getDriver().manage().deleteAllCookies();
						getDriver().get(config.getProperty("url"));
					} catch (Exception ex) {
						Log.error("[ChangeOfAddressPatentTest] Failed to reload to login page after failed logout: " + ex.getMessage());
					}
				}
			}
			softAssert.assertAll();
		}
	}

	private String resolveScenarioTitle(String scenarioKey) {
		switch (scenarioKey) {
		case "max-limit-validation":
			return "Change of Correspondence Address (Patent): Maximum input limit validation (501 inputs)";
		case "length-validation":
			return "Change of Correspondence Address (Patent): Incorrect patent/application number length validation";
		case "valid-with-sig":
			return "Change of Correspondence Address (Patent): Valid inputs with signature";
		case "invalid-inputs":
			return "Change of Correspondence Address (Patent): Invalid patent/application number validation";
		case "mixed-with-sig":
			return "Change of Correspondence Address (Patent): Mixed inputs with signature";
		case "valid-no-sig":
			return "Change of Correspondence Address (Patent): Valid inputs without signature";
		case "mixed-no-sig":
			return "Change of Correspondence Address (Patent): Mixed inputs without signature";
		default:
			return "Change of Correspondence Address (Patent): Scenario " + scenarioKey;
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Standalone Live API Validation Test for All Baselines
	// ──────────────────────────────────────────────────────────

	@Test(priority = 8, description = "Change of Correspondence Address (Patent): Standalone Live USPTO API Data Validation for All Baseline Scenarios")
	public void testChangeOfAddressPatent_StandaloneLiveApiValidation() throws Exception {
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
				{"valid-with-sig", "Change of Correspondence Address (Patent): Valid inputs with signature", "Change of Correspondence Address Valid inputs with signature.zip"},
				{"valid-no-sig", "Change of Correspondence Address (Patent): Valid inputs without signature", "Change of Correspondence Address Valid inputs without signature.zip"},
				{"mixed-with-sig", "Change of Correspondence Address (Patent): Mixed inputs with signature", "Change of Correspondence Address Mixed inputs with signature.zip"},
				{"mixed-no-sig", "Change of Correspondence Address (Patent): Mixed inputs without signature", "Change of Correspondence Address Mixed inputs without signature.zip"}
			};

			utils.api.intents.ChangeOfAddressPatentApiComparator apiComparator = new utils.api.intents.ChangeOfAddressPatentApiComparator();
			Log.info(String.format("[ChangeOfAddressPatentTest] Starting Standalone Live API Data Validation across all %d baseline scenarios...", scenarioDefs.length));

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
					Log.error("[ChangeOfAddressPatentTest] Missing baseline ZIP for scenario: " + name + " -> " + zipPath);
					continue;
				}

				utils.api.intents.ChangeOfAddressPatentApiComparator.ChangeOfAddressPatentApiResult result = 
						apiComparator.verifyScenario("changeofaddresspatent", "Change of Correspondence Address (Patent)", key, name, zipPath);
				softAssert.assertTrue(result.isPassed(), "Live API validation failed for " + name + ": " + result.getDiscrepancies());
				softAssert.assertEquals(result.getMismatchedCount(), 0, "Mismatched fields should be 0 for " + name);

				if (result.isPassed()) {
					passedCount++;
				}
				totalFields += result.getTotalEvaluated();
				matchedFields += result.getMatchedCount();
			}

			Log.info(String.format("\n==================================================================\n"
					+ " [ChangeOfAddressPatentTest] ALL BASELINE SCENARIOS LIVE API VERIFICATION COMPLETE\n"
					+ " Passed Scenarios: %d/%d\n"
					+ " Fields Verified: %d (Matched: %d | Discrepancies: %d)\n"
					+ " Overall Score: %.2f%%\n"
					+ "==================================================================",
					passedCount, scenarioDefs.length, totalFields, matchedFields, (totalFields - matchedFields),
					totalFields > 0 ? (matchedFields * 100.0) / totalFields : 100.0));

		} catch (Exception e) {
			Log.error("[ChangeOfAddressPatentTest] Standalone live API verification error across all scenarios: " + e.getMessage(), e);
			softAssert.fail("Standalone live API verification error: " + e.getMessage());
		} finally {
			softAssert.assertAll();
		}
	}
}
