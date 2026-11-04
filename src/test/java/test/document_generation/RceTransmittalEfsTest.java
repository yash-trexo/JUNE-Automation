package test.document_generation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;
import test.AbstractWorkflowTest;
import annotations.IntentPriority;
import pages.document_generation.RceTransmittalEfsPage;
import utils.Log;
import utils.OutputFileWorkflowManager;

/**
 * Comprehensive test suite for the "RCE Transmittal (EFS)" intent under Document Generation.
 * Covers:
 * <ul>
 *   <li>1. Maximum Input Limit Validation (500 limit, 501 inputs)</li>
 *   <li>2. Application Number Length Validation ('123456789')</li>
 *   <li>3. Valid App# with Default UI + Mandatory (*) fields + Signature checked</li>
 *   <li>4. Invalid Application Number Validation</li>
 *   <li>5. Mixed Valid + Invalid App# with Default UI + Mandatory (*) fields + Signature checked</li>
 *   <li>6. Mandatory Field Validation (Submit disabled until mandatory fields populated)</li>
 *   <li>7. Applicant Address Update Radio Options iteration with enabled sub-fields</li>
 *   <li>8. Change Correspondence Address Radio Options iteration with enabled sub-fields</li>
 *   <li>9. "I am the:" Radio Options iteration with enabled sub-fields</li>
 *   <li>10. Request Cancellation via Modal Close (X icon)</li>
 * </ul>
 *
 * @author Yash Shrivastava
 */
@IntentPriority(16)
public class RceTransmittalEfsTest extends AbstractWorkflowTest {

	private boolean loginPerformed = false;
	private static final String DEFAULT_APPLICATION_NUMBERS = "16520775\n16994325\n17031417";
	private static final String DEFAULT_PRACTITIONER_NAME = "John Doe";
	private static final String DEFAULT_REG_NUMBER = "12345";

	@Override
	protected String getWorkflowTag() {
		return "RceTransmittalEfsTest";
	}

	@Override
	protected String getWorkflowConfigPrefix() {
		return "rcetransmittalefs";
	}

	@Override
	protected void performLogin() {
		try {
			String currentUrl = getDriver().getCurrentUrl();
			if (currentUrl.contains("/login") || !currentUrl.contains("/dashboard")) {
				Log.info("[RceTransmittalEfsTest] Browser not on dashboard. Performing standard login.");
				super.performLogin();
				loginPerformed = true;
			} else {
				Log.info("[RceTransmittalEfsTest] Browser already logged in and on dashboard. Skipping login step.");
				loginPerformed = false;
			}
		} catch (Exception e) {
			Log.warn("[RceTransmittalEfsTest] Active driver session invalid or dead: " + e.getMessage() + ". Recreating browser session.");
			try {
				setup("chrome");
				super.performLogin();
				loginPerformed = true;
			} catch (Exception ex) {
				Log.error("[RceTransmittalEfsTest] Failed to recover browser session: " + ex.getMessage());
				throw new RuntimeException(ex);
			}
		}
	}

	private RceTransmittalEfsPage initPage() {
		RceTransmittalEfsPage page = new RceTransmittalEfsPage(getDriver());
		if (!loginPerformed) {
			try {
				page.backToIPAssistantChatAndConfirm();
			} catch (Exception e) {
				Log.warn("[RceTransmittalEfsTest] Failed to reset to chat home: " + e.getMessage());
			}
		}
		page.clickDashboardTile("JUNE");
		page.selectDropdownOptionByLabel("Document Generation", "RCE Transmittal (EFS)");
		return page;
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 1: Maximum Input Limit Validation (500 Limit)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 1, description = "RCE Transmittal (EFS): Maximum input limit validation (501 inputs)")
	public void testRceTransmittalEfs_MaxInputLimit() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 1: Maximum Input Limit (501 inputs)");
			runMaxInputValidation(page, softAssert);

			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for RCE Transmittal (EFS)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "RCE Transmittal (EFS)"),
					"rce-efs-max-limit", "RCE Transmittal (EFS): Maximum input limit validation (501 inputs)",
					null, null, null, true, 0, 0, 0, 0, 0, null,
					"NOT APPLIED (Validation / No output file to compare)", null));
			*/
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 2: Application Number Length Validation
	// ──────────────────────────────────────────────────────────

	@Test(priority = 2, description = "RCE Transmittal (EFS): Application number length validation ('123456789')")
	public void testRceTransmittalEfs_LengthValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 2: Application Number Length Validation ('123456789')");
			runLengthValidation(page, softAssert);

			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for RCE Transmittal (EFS)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "RCE Transmittal (EFS)"),
					"rce-efs-length-validation", "RCE Transmittal (EFS): Incorrect application number length validation",
					null, null, null, true, 0, 0, 0, 0, 0, null,
					"NOT APPLIED (Validation / No output file to compare)", null));
			*/
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 3: Valid App# + Default UI + Mandatory Fields + Signature
	// ──────────────────────────────────────────────────────────

	@Test(priority = 3, description = "RCE Transmittal (EFS): Valid App# with Default UI, Mandatory (*) fields & Signature checked")
	public void testRceTransmittalEfs_ValidWithDefaultMandatoryAndSignature() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 3: Valid App# + Default UI + Mandatory Fields + Signature");
			page.enterInputValueByLabel("InputBox", DEFAULT_APPLICATION_NUMBERS);
			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			page.clickSubmit();

			verifySubmissionOutput(page, "valid-default-mandatory-sig", softAssert);

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 4: Invalid Application Number Validation
	// ──────────────────────────────────────────────────────────

	@Test(priority = 4, description = "RCE Transmittal (EFS): Invalid application number validation")
	public void testRceTransmittalEfs_InvalidApplicationNumber() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 4: Invalid application number validation");
			page.enterInputValueByLabel("InputBox", "1234\n123412341234\n312412432134");

			By popupLocator = By.xpath("//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.')]");
			WebElement popupEl = new WebDriverWait(getDriver(), Duration.ofSeconds(30))
					.until(ExpectedConditions.visibilityOfElementLocated(popupLocator));
			String actualMsg = popupEl.getText().trim();
			softAssert.assertTrue(actualMsg.contains("The application number provided is invalid. Please verify and try again."),
					"Expected invalid application number message pop-up not found. Got: " + actualMsg);

			// Dismiss popup
			By closeButtonLocator = By.xpath(
					"//button[contains(text(),'OK') or contains(text(),'Ok') or contains(text(),'Close') or contains(text(),'Dismiss') or contains(text(),'Agree')] " +
					"| //*[local-name()='svg' and (contains(@data-testid,'Close') or contains(@class,'close') or contains(@class,'Close'))]");
			if (!getDriver().findElements(closeButtonLocator).isEmpty()) {
				try {
					getDriver().findElement(closeButtonLocator).click();
					Log.info("[RceTransmittalEfsTest] Dismissed invalid application number alert.");
					Thread.sleep(1500);
				} catch (Exception e) {
					Log.warn("[RceTransmittalEfsTest] Failed to click close button on alert: " + e.getMessage());
				}
			}

			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for RCE Transmittal (EFS)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "RCE Transmittal (EFS)"),
					"rce-efs-invalid-input", "RCE Transmittal (EFS): Invalid application number validation",
					null, null, null, true, 0, 0, 0, 0, 0, null,
					"NOT APPLIED (Validation / No output file to compare)", null));
			*/
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 5: Mixed Valid/Invalid App# + Default UI + Mandatory Fields + Signature
	// ──────────────────────────────────────────────────────────

	@Test(priority = 5, description = "RCE Transmittal (EFS): Mixed valid and invalid App# with Default UI, Mandatory (*) fields & Signature checked")
	public void testRceTransmittalEfs_MixedWithDefaultMandatoryAndSignature() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 5: Mixed Valid/Invalid App# + Default UI + Mandatory Fields + Signature");
			page.enterInputValueByLabel("InputBox", "16520775\n1234\n17031417\n312412432134");
			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			page.clickSubmit();

			verifySubmissionOutput(page, "mixed-default-mandatory-sig", softAssert);

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 6: Mandatory Fields Validation (Submit Disabled until filled)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 6, description = "RCE Transmittal (EFS): Mandatory fields validation (Submit button disabled until mandatory fields filled)")
	public void testRceTransmittalEfs_MandatoryFieldsValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 6: Mandatory Fields Validation");

			// Step 1: Enter valid App Numbers
			page.enterInputValueByLabel("InputBox", DEFAULT_APPLICATION_NUMBERS);
			Thread.sleep(1500);

			// Step 2: Verify Submit is initially disabled before mandatory data
			boolean initiallyDisabled = page.isSubmitButtonDisabled();
			Log.info("[RceTransmittalEfsTest] Submit button initially disabled: " + initiallyDisabled);
			softAssert.assertTrue(initiallyDisabled, "Submit button should be disabled before mandatory fields are populated.");

			// Step 3: Populate all mandatory fields
			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			Thread.sleep(1000);

			// Step 4: Verify Submit becomes enabled
			boolean nowEnabled = page.isSubmitButtonEnabled();
			Log.info("[RceTransmittalEfsTest] Submit button enabled after mandatory fields: " + nowEnabled);
			softAssert.assertTrue(nowEnabled, "Submit button should be enabled after mandatory fields are populated.");

			page.clickSubmit();
			verifySubmissionOutput(page, "mandatory-field-validation", softAssert);

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 7: Applicant Address Update Radio Button Options
	// ──────────────────────────────────────────────────────────

	@Test(priority = 7, description = "RCE Transmittal (EFS): Applicant Address Update radio button options with enabled fields + Mandatory + Signature")
	public void testRceTransmittalEfs_ApplicantAddressUpdateRadioOptions() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 7: Applicant Address Update Radio Options");
			page.enterInputValueByLabel("InputBox", DEFAULT_APPLICATION_NUMBERS);

			int radioCount = page.getApplicantAddressRadioCount();
			Log.info("[RceTransmittalEfsTest] Found " + radioCount + " radio options in Applicant Address Update section.");

			if (radioCount > 0) {
				for (int i = 0; i < radioCount; i++) {
					page.selectApplicantAddressRadioByIndex(i);
					page.fillApplicantAddressSectionInputs("Applicant Address Option " + (i + 1) + " Sample Data");
				}
			}

			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			page.clickSubmit();

			verifySubmissionOutput(page, "applicant-address-update-radio-options", softAssert);

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 8: Change Correspondence Address Radio Button Options
	// ──────────────────────────────────────────────────────────

	@Test(priority = 8, description = "RCE Transmittal (EFS): Change Correspondence Address radio button options with enabled fields + Mandatory + Signature")
	public void testRceTransmittalEfs_ChangeCorrespondenceAddressRadioOptions() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 8: Change Correspondence Address Radio Options");
			page.enterInputValueByLabel("InputBox", DEFAULT_APPLICATION_NUMBERS);

			int radioCount = page.getCorrespondenceAddressRadioCount();
			Log.info("[RceTransmittalEfsTest] Found " + radioCount + " radio options in Change Correspondence Address section.");

			if (radioCount > 0) {
				for (int i = 0; i < radioCount; i++) {
					page.selectCorrespondenceAddressRadioByIndex(i);
					page.fillCorrespondenceAddressSectionInputs("Correspondence Address Option " + (i + 1) + " Data");
				}
			}

			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			page.clickSubmit();

			verifySubmissionOutput(page, "change-correspondence-address-radio-options", softAssert);

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 9: "I am the:" Radio Button Options
	// ──────────────────────────────────────────────────────────

	@Test(priority = 9, description = "RCE Transmittal (EFS): 'I am the:' radio button options with enabled fields + Mandatory + Signature")
	public void testRceTransmittalEfs_IAmTheRadioOptions() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 9: 'I am the:' Radio Options");
			page.enterInputValueByLabel("InputBox", DEFAULT_APPLICATION_NUMBERS);

			int radioCount = page.getIAmTheRadioCount();
			Log.info("[RceTransmittalEfsTest] Found " + radioCount + " radio options in 'I am the:' section.");

			if (radioCount > 0) {
				for (int i = 0; i < radioCount; i++) {
					page.selectIAmTheRadioByIndex(i);
					page.fillIAmTheSectionInputs("I Am The Option " + (i + 1) + " Data");
				}
			}

			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			page.clickSubmit();

			verifySubmissionOutput(page, "i-am-the-radio-options", softAssert);

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 10: Request Cancellation (Modal Close / X icon)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 10, description = "RCE Transmittal (EFS): Request cancellation via modal close (X icon)")
	public void testRceTransmittalEfs_RequestCancellation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		RceTransmittalEfsPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[RceTransmittalEfsTest] Executing Scenario 10: Request Cancellation via Modal Close");

			// Step 1: Input valid Application Numbers to open modal
			page.enterInputValueByLabel("InputBox", DEFAULT_APPLICATION_NUMBERS);
			Thread.sleep(1000);

			// Step 2: Click modal close button (X icon)
			page.clickModalClose();

			// Step 3: Assert modal is closed
			softAssert.assertTrue(page.isModalClosed(), "Modal dialog should be closed after clicking X icon.");
			Log.info("[RceTransmittalEfsTest] Verified modal closed successfully upon clicking close button.");

			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for RCE Transmittal (EFS)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "RCE Transmittal (EFS)"),
					"rce-efs-request-cancellation", "RCE Transmittal (EFS): Request cancellation via modal close (X icon)",
					null, null, null, true, 0, 0, 0, 0, 0, null,
					"NOT APPLIED (Modal Closed / No submission file)", null));
			*/

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Output Verification & Track Task Capture
	// ──────────────────────────────────────────────────────────

	private void verifySubmissionOutput(RceTransmittalEfsPage page, String scenarioKey, SoftAssert softAssert)
			throws Exception {
		int downloadWaitSeconds = Integer.parseInt(config.getProperty("rcetransmittalefs.downloadWaitSeconds",
				config.getProperty("workflow.downloadWaitSeconds", "240")));
		String downloadFileContains = config.getProperty("rcetransmittalefs.downloadFileContains",
				config.getProperty("workflow.downloadFileContains", ""));
		OutputFileWorkflowManager workflowManager = new OutputFileWorkflowManager(config, "rcetransmittalefs");

		Log.info("[RceTransmittalEfsTest] Waiting for task completion response for scenario: " + scenarioKey);
		By completionLocator = By.xpath("//p[contains(., 'Request ID')]");

		String message = page.waitForLatestMessageContaining(completionLocator, "Request ID", downloadWaitSeconds);
		softAssert.assertNotNull(message, "Expected completion message but it stayed empty or timed out.");

		if (message != null) {
			softAssert.assertTrue(message.contains("Request ID"), "Completion message does not contain Request ID.");
			String requestId = page.extractRequestId(message);
			Log.info("[RceTransmittalEfsTest] Extracted Request ID: " + requestId);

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
				Log.info("[RceTransmittalEfsTest] Successfully captured downloaded file: " + downloadedFile);

				// Live USPTO API Data Verification
				Log.info("[RceTransmittalEfsTest] Initiating Live USPTO API Data Verification for scenario: " + scenarioKey);
				try {
					utils.api.intents.RceTransmittalEfsApiComparator apiComparator = new utils.api.intents.RceTransmittalEfsApiComparator();
					utils.api.intents.RceTransmittalEfsApiComparator.RceTransmittalEfsResult apiResult = 
							apiComparator.verifyScenario("rcetransmittalefs", "RCE Transmittal (EFS)",
									scenarioKey, resolveScenarioTitle(scenarioKey), downloadedFile);
					if (!apiResult.isPassed()) {
						Log.warn("[RceTransmittalEfsTest] Live API verification recorded discrepancies for " + scenarioKey + ": " + apiResult.getDiscrepancies());
						softAssert.fail("RCE Transmittal (EFS) Live API verification failed for " + scenarioKey + ": " + apiResult.getDiscrepancies());
					} else {
						Log.info(String.format("[RceTransmittalEfsTest] Live API verification PASSED 100%% for %s (%d/%d fields matched)",
								scenarioKey, apiResult.getMatchedCount(), apiResult.getTotalEvaluated()));
					}
				} catch (Exception e) {
					Log.error("[RceTransmittalEfsTest] Live API verification error for " + scenarioKey + ": " + e.getMessage(), e);
					softAssert.fail("RCE Transmittal (EFS) Live API verification threw exception for " + scenarioKey + ": " + e.getMessage());
				}
			}
		} else {
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"rcetransmittalefs", "RCE Transmittal (EFS)",
					resolveScenarioTitle(scenarioKey), null, null, 0.0, 0, 1, false,
					"Execution Failed: Completion message containing Request ID timed out or was empty.",
					java.util.Collections.singletonList("Completion message containing Request ID timed out or was empty.")));
		}
	}

	private String resolveScenarioTitle(String scenarioKey) {
		switch (scenarioKey) {
		case "valid-default-mandatory-sig":
			return "RCE Transmittal (EFS): Valid App# with Default UI, Mandatory (*) fields & Signature checked";
		case "mixed-default-mandatory-sig":
			return "RCE Transmittal (EFS): Mixed valid and invalid App# with Default UI, Mandatory (*) fields & Signature checked";
		case "mandatory-field-validation":
			return "RCE Transmittal (EFS): Mandatory fields validation (Submit button disabled until mandatory fields filled)";
		case "applicant-address-update-radio-options":
			return "RCE Transmittal (EFS): Applicant Address Update radio button options with enabled fields";
		case "change-correspondence-address-radio-options":
			return "RCE Transmittal (EFS): Change Correspondence Address radio button options with enabled fields";
		case "i-am-the-radio-options":
			return "RCE Transmittal (EFS): 'I am the:' radio button options with enabled fields";
		case "rce-efs-request-cancellation":
			return "RCE Transmittal (EFS): Request cancellation via modal close (X icon)";
		default:
			return "RCE Transmittal (EFS): Scenario " + scenarioKey;
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Standalone Live API Validation Test for All Baselines
	// ──────────────────────────────────────────────────────────

	@Test(priority = 10, description = "RCE Transmittal (EFS): Standalone Live USPTO API Data Validation for All Baseline Scenarios")
	public void testRceTransmittalEfs_StandaloneLiveApiValidation() throws Exception {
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
				{"valid-default-mandatory-sig", "RCE Transmittal (EFS): Valid App# with Default UI, Mandatory (*) fields & Signature checked", "Change of Correspondence Address Valid inputs with signature.zip"},
				{"mixed-default-mandatory-sig", "RCE Transmittal (EFS): Mixed valid and invalid App# with Default UI, Mandatory (*) fields & Signature checked", "Change of Correspondence Address Mixed inputs with signature.zip"}
			};

			utils.api.intents.RceTransmittalEfsApiComparator apiComparator = new utils.api.intents.RceTransmittalEfsApiComparator();
			Log.info(String.format("[RceTransmittalEfsTest] Starting Standalone Live API Data Validation across all %d baseline scenarios...", scenarioDefs.length));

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
					Log.error("[RceTransmittalEfsTest] Missing baseline ZIP for scenario: " + name + " -> " + zipPath);
					continue;
				}

				utils.api.intents.RceTransmittalEfsApiComparator.RceTransmittalEfsResult result = 
						apiComparator.verifyScenario("rcetransmittalefs", "RCE Transmittal (EFS)", key, name, zipPath);
				softAssert.assertTrue(result.isPassed(), "Live API validation failed for " + name + ": " + result.getDiscrepancies());
				softAssert.assertEquals(result.getMismatchedCount(), 0, "Mismatched fields should be 0 for " + name);

				if (result.isPassed()) {
					passedCount++;
				}
				totalFields += result.getTotalEvaluated();
				matchedFields += result.getMatchedCount();
			}

			Log.info(String.format("\n==================================================================\n"
					+ " [RceTransmittalEfsTest] ALL BASELINE SCENARIOS LIVE API VERIFICATION COMPLETE\n"
					+ " Passed Scenarios: %d/%d\n"
					+ " Fields Verified: %d (Matched: %d | Discrepancies: %d)\n"
					+ " Overall Score: %.2f%%\n"
					+ "==================================================================",
					passedCount, scenarioDefs.length, totalFields, matchedFields, (totalFields - matchedFields),
					totalFields > 0 ? (matchedFields * 100.0) / totalFields : 100.0));

		} catch (Exception e) {
			Log.error("[RceTransmittalEfsTest] Standalone live API verification error across all scenarios: " + e.getMessage(), e);
			softAssert.fail("Standalone live API verification error: " + e.getMessage());
		} finally {
			softAssert.assertAll();
		}
	}
}
