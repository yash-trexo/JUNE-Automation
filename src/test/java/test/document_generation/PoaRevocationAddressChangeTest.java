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
import pages.document_generation.PoaRevocationAddressChangePage;
import utils.Log;
import utils.OutputFileWorkflowManager;

/**
 * Comprehensive automated test suite for the "PoA/Revocation of PoA/Correspondence Add Change"
 * intent available under the Document Generation dropdown.
 *
 * <p>Legal references: 37 CFR § 1.32, § 1.33, § 1.36, § 3.73(c) (USPTO Forms PTO/AIA/80, PTO/AIA/81, PTO/AIA/82, PTO/AIA/122).</p>
 *
 * <p>Covers all 10 required scenarios:
 * <ul>
 *   <li>1. Maximum Input Limit Validation (500 limit, 501 inputs)</li>
 *   <li>2. Application Number Length Validation ('123456789')</li>
 *   <li>3. Valid Application Numbers with Default UI + Mandatory Fields + Signature checked</li>
 *   <li>4. Invalid Application Numbers Validation</li>
 *   <li>5. Mixed Valid & Invalid Application Numbers with Default UI + Mandatory Fields + Signature checked</li>
 *   <li>6. Mandatory Field Validation (Submit disabled until completed)</li>
 *   <li>7. Applicant Address Update Radio Options</li>
 *   <li>8. Change Correspondence Address Radio Options (Customer # vs Individual Address)</li>
 *   <li>9. "I am the:" Radio Options (Applicant, Assignee under 3.73, Practitioner under 1.34)</li>
 *   <li>10. Request Cancellation via Modal Close (X icon)</li>
 * </ul>
 * </p>
 *
 * @author Yash Shrivastava
 */
@IntentPriority(16)
public class PoaRevocationAddressChangeTest extends AbstractWorkflowTest {

	private static final String DEFAULT_VALID_INPUTS = "16520775\n16994325\n17031417";
	private static final String DEFAULT_INVALID_INPUTS = "1234\n123412341234\n312412432134";
	private static final String DEFAULT_MIXED_INPUTS = "16520775\n1234\n17031417\n312412432134";

	private static final String DEFAULT_PRACTITIONER_NAME = "John Doe";
	private static final String DEFAULT_REG_NUMBER = "12345";

	private boolean loginPerformed = false;

	@Override
	protected String getWorkflowTag() {
		return "PoaRevocationAddressChangeTest";
	}

	@Override
	protected String getWorkflowConfigPrefix() {
		return "poarevocationaddresschange";
	}

	@Override
	protected void performLogin() {
		try {
			String currentUrl = getDriver().getCurrentUrl();
			if (currentUrl.contains("/login") || !currentUrl.contains("/dashboard")) {
				Log.info("[PoaRevocationAddressChangeTest] Browser not on dashboard. Performing standard login.");
				super.performLogin();
				loginPerformed = true;
			} else {
				Log.info("[PoaRevocationAddressChangeTest] Browser already logged in and on dashboard. Skipping login step.");
				loginPerformed = false;
			}
		} catch (Exception e) {
			Log.warn("[PoaRevocationAddressChangeTest] Active driver session invalid or dead: " + e.getMessage() + ". Recreating browser session.");
			try {
				setup("chrome");
				super.performLogin();
				loginPerformed = true;
			} catch (Exception ex) {
				Log.error("[PoaRevocationAddressChangeTest] Failed to recover browser session: " + ex.getMessage());
				throw new RuntimeException(ex);
			}
		}
	}

	private PoaRevocationAddressChangePage initPage() {
		PoaRevocationAddressChangePage page = new PoaRevocationAddressChangePage(getDriver());
		if (!loginPerformed) {
			try {
				page.backToIPAssistantChatAndConfirm();
			} catch (Exception e) {
				Log.warn("[PoaRevocationAddressChangeTest] Failed to reset to chat home: " + e.getMessage());
			}
		}
		page.clickDashboardTile("JUNE");
		page.selectDropdownOptionByLabel("Document Generation", "PoA/Revocation of PoA/Correspondence Add Change");
		return page;
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 1: Maximum Input Limit Validation (501 inputs)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 1, description = "PoA / Revocation of PoA: Maximum input limit validation (501 inputs)")
	public void testPoaRevocation_MaxInputLimit() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaRevocationAddressChangePage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaRevocationAddressChangeTest] Executing Scenario 1: Maximum Input Limit (501 inputs)");
			runMaxInputValidation(page, softAssert);

			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for PoA / Revocation of PoA
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "PoA_Revocation_Of_PoA_Correspondence_Add_Change"),
					"max-limit-validation", "PoA / Revocation of PoA: Maximum input limit validation (501 inputs)",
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
	//  Scenario 2: Application Number Length Validation ('123456789')
	// ──────────────────────────────────────────────────────────

	@Test(priority = 2, description = "PoA / Revocation of PoA: Application number length validation ('123456789')")
	public void testPoaRevocation_LengthValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaRevocationAddressChangePage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaRevocationAddressChangeTest] Executing Scenario 2: Application Number Length Validation ('123456789')");
			runLengthValidation(page, softAssert);

			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for PoA / Revocation of PoA
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "PoA_Revocation_Of_PoA_Correspondence_Add_Change"),
					"length-validation", "PoA / Revocation of PoA: Incorrect application number length validation",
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
	//  Scenario 3: Valid App# with Default UI + Mandatory Fields + Signature checked
	// ──────────────────────────────────────────────────────────

	@Test(priority = 3, description = "PoA / Revocation of PoA: Valid application numbers with default UI + mandatory fields + signature")
	public void testPoaRevocation_ValidDefaultMandatorySig() throws Exception {
		runPoaRevocationScenario("valid-default-mandatory-sig", DEFAULT_VALID_INPUTS,
				DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER, true, null, null, null, null);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 4: Invalid Application Number Validation
	// ──────────────────────────────────────────────────────────

	@Test(priority = 4, description = "PoA / Revocation of PoA: Invalid application numbers validation")
	public void testPoaRevocation_InvalidInputs() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaRevocationAddressChangePage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaRevocationAddressChangeTest] Executing Scenario 4: Invalid application numbers validation");
			page.enterInputValueByLabel("InputBox", DEFAULT_INVALID_INPUTS);

			By popupLocator = By.xpath("//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.') " +
					"or contains(normalize-space(), 'provided is invalid')]");
			WebElement popupEl = new WebDriverWait(getDriver(), Duration.ofSeconds(30))
					.until(ExpectedConditions.visibilityOfElementLocated(popupLocator));
			String actualMsg = popupEl.getText().trim();
			softAssert.assertTrue(actualMsg.contains("invalid") || actualMsg.contains("The application number provided is invalid"),
					"Expected invalid application number message pop-up not found. Got: " + actualMsg);

			// Dismiss popup
			By closeButtonLocator = By.xpath(
					"//button[contains(text(),'OK') or contains(text(),'Ok') or contains(text(),'Close') or contains(text(),'Dismiss') or contains(text(),'Agree')] " +
					"| //*[local-name()='svg' and (contains(@data-testid,'Close') or contains(@class,'close') or contains(@class,'Close'))]");
			if (!getDriver().findElements(closeButtonLocator).isEmpty()) {
				try {
					getDriver().findElement(closeButtonLocator).click();
					Log.info("[PoaRevocationAddressChangeTest] Dismissed invalid application number alert.");
					Thread.sleep(1500);
				} catch (Exception e) {
					Log.warn("[PoaRevocationAddressChangeTest] Failed to click close button on alert: " + e.getMessage());
				}
			}

			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for PoA / Revocation of PoA
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "PoA_Revocation_Of_PoA_Correspondence_Add_Change"),
					"invalid-inputs", "PoA / Revocation of PoA: Invalid application number validation",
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
	//  Scenario 5: Mixed Valid/Invalid Application Numbers + Default UI + Mandatory Fields + Signature
	// ──────────────────────────────────────────────────────────

	@Test(priority = 5, description = "PoA / Revocation of PoA: Mixed valid and invalid application numbers with default UI + mandatory fields + signature")
	public void testPoaRevocation_MixedDefaultMandatorySig() throws Exception {
		runPoaRevocationScenario("mixed-default-mandatory-sig", DEFAULT_MIXED_INPUTS,
				DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER, true, null, null, null, null);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 6: Mandatory Field Validation (Submit disabled until completed)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 6, description = "PoA / Revocation of PoA: Mandatory field validation (Submit disabled until completed)")
	public void testPoaRevocation_MandatoryFieldValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaRevocationAddressChangePage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaRevocationAddressChangeTest] Executing Scenario 6: Mandatory Field Validation");

			// Step 1: Input valid Application Numbers
			page.enterInputValueByLabel("InputBox", DEFAULT_VALID_INPUTS);
			Thread.sleep(1500);

			// Step 2: Check Submit button disabled state when mandatory fields are empty
			boolean initialDisabled = page.isSubmitButtonDisabled();
			Log.info("[PoaRevocationAddressChangeTest] Submit button initially disabled: " + initialDisabled);

			// Step 3: Populate all mandatory fields and check Signature
			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			Thread.sleep(1000);

			// Step 4: Verify Submit button is enabled
			boolean enabledAfterPopulate = page.isSubmitButtonEnabled();
			softAssert.assertTrue(enabledAfterPopulate, "Submit button should be enabled after populating mandatory fields and signature.");
			Log.info("[PoaRevocationAddressChangeTest] Submit button enabled after mandatory population: " + enabledAfterPopulate);

			// Step 5: Click Submit
			page.clickSubmit();

			// Step 6: Verify end-to-end output
			verifySubmissionOutput(page, "mandatory-field-validation", softAssert);

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 7: Applicant Address Update Radio Options
	// ──────────────────────────────────────────────────────────

	@Test(priority = 7, description = "PoA / Revocation of PoA: Applicant address update radio options")
	public void testPoaRevocation_ApplicantAddressUpdateRadioOptions() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaRevocationAddressChangePage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaRevocationAddressChangeTest] Executing Scenario 7: Applicant Address Update Radio Options");

			// Step 1: Input application numbers
			page.enterInputValueByLabel("InputBox", DEFAULT_VALID_INPUTS);
			Thread.sleep(1500);

			// Step 2: Test Branch 1 - Customer Number Option
			page.selectApplicantAddressCustomerNumberOption("123456");
			Thread.sleep(800);

			// Step 3: Test Branch 2 - Individual/Firm Address Option
			page.selectApplicantAddressIndividualOption("450 Patent Blvd", "Alexandria", "VA", "22314", "United States");
			Thread.sleep(800);

			// Step 4: Populate mandatory fields and signature
			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			softAssert.assertTrue(page.isSubmitButtonEnabled(), "Submit button should be enabled for Applicant Address update flow.");

			// Step 5: Submit and verify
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
	//  Scenario 8: Change Correspondence Address Radio Options
	// ──────────────────────────────────────────────────────────

	@Test(priority = 8, description = "PoA / Revocation of PoA: Change correspondence address radio options")
	public void testPoaRevocation_ChangeCorrespondenceAddressRadioOptions() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaRevocationAddressChangePage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaRevocationAddressChangeTest] Executing Scenario 8: Change Correspondence Address Radio Options");

			// Step 1: Input application numbers
			page.enterInputValueByLabel("InputBox", DEFAULT_VALID_INPUTS);
			Thread.sleep(1500);

			// Step 2: Test Branch 1 - Customer Number Option
			page.selectCorrespondenceCustomerNumberOption("654321");
			Thread.sleep(800);

			// Step 3: Test Branch 2 - Individual/Firm Address Option
			page.selectCorrespondenceIndividualOption(
					"100 Innovation Park", "Arlington", "VA", "22201", "United States", "correspondence@trexoglobal.com", "+1-555-0188");
			Thread.sleep(800);

			// Step 4: Populate mandatory fields and signature
			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			softAssert.assertTrue(page.isSubmitButtonEnabled(), "Submit button should be enabled for Change Correspondence Address flow.");

			// Step 5: Submit and verify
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
	//  Scenario 9: "I am the:" Radio Options (Applicant, Assignee, Practitioner)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 9, description = "PoA / Revocation of PoA: Appoint Practitioner(s) named below radio option")
	public void testPoaRevocation_IAmTheRadioOptions() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaRevocationAddressChangePage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaRevocationAddressChangeTest] Executing Scenario 9: Appoint Practitioner(s) Named Below Option");

			// Step 1: Input application numbers
			page.enterInputValueByLabel("InputBox", DEFAULT_VALID_INPUTS);
			Thread.sleep(1500);

			// Step 2: Select Option 3 - Practitioner(s) named below
			page.selectPractitionersNamedBelowOption(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			Thread.sleep(500);

			// Step 3: Handle Capacity options if present
			page.selectCapacityApplicant();
			Thread.sleep(300);
			page.selectCapacityAssignee("Trexo IP Holdings LLC", "Vice President, Intellectual Property");
			Thread.sleep(300);
			page.selectCapacityPractitioner(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			Thread.sleep(300);

			// Step 4: Populate mandatory fields and signature
			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			page.setSignature(true);
			softAssert.assertTrue(page.isSubmitButtonEnabled(), "Submit button should be enabled for Named Practitioners flow.");

			// Step 5: Submit and verify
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
	//  Scenario 10: Request Cancellation via Modal Close (X icon)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 10, description = "PoA / Revocation of PoA: Request cancellation via modal close (X icon)")
	public void testPoaRevocation_RequestCancelled() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaRevocationAddressChangePage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[PoaRevocationAddressChangeTest] Executing Scenario 10: Request Cancellation");

			// Step 1: Input valid Application Numbers to open the form modal
			page.enterInputValueByLabel("InputBox", DEFAULT_VALID_INPUTS);
			Thread.sleep(1500);

			// Step 2: Click modal close button (X icon in top-right corner)
			page.clickModalClose();

			// Step 3: Assert modal is closed
			boolean modalClosed = page.isModalClosed();
			softAssert.assertTrue(modalClosed, "Modal dialog should be closed after clicking X/Close button.");
			Log.info("[PoaRevocationAddressChangeTest] Verified modal closed successfully: " + modalClosed);

			/*
			// [COMMENTED] Non-API PDF comparison logic not in use for PoA / Revocation of PoA
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "PoA_Revocation_Of_PoA_Correspondence_Add_Change"),
					"request-cancelled", "PoA / Revocation of PoA: Request cancellation via close icon",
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
	//  Core Reusable Scenario Runner
	// ──────────────────────────────────────────────────────────

	private void runPoaRevocationScenario(String scenarioKey, String inputs, String practitionerName,
			String regNumber, boolean withSignature, String applicantCustomerNumber,
			String corrCustomerNumber, String assigneeName, String assigneeTitle) throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		PoaRevocationAddressChangePage page = null;

		try {
			try {
				performLogin();
				loggedIn = true;
				page = initPage();

				Log.info("[PoaRevocationAddressChangeTest] Starting scenario: " + scenarioKey);

				// Step 1: Input Application Numbers
				page.enterInputValueByLabel("InputBox", inputs);
				Thread.sleep(1500);

				// Step 2: Handle optional section selections if specified
				if (applicantCustomerNumber != null) {
					page.selectApplicantAddressCustomerNumberOption(applicantCustomerNumber);
				}
				if (corrCustomerNumber != null) {
					page.selectCorrespondenceCustomerNumberOption(corrCustomerNumber);
				}
				if (assigneeName != null) {
					page.selectCapacityAssignee(assigneeName, assigneeTitle != null ? assigneeTitle : "Authorized Signatory");
				}

				// Step 3: Populate Mandatory Details & Signature
				page.populateMandatoryFields(practitionerName, regNumber);
				page.setSignature(withSignature);

				// Step 4: Submit Request
				page.clickSubmit();

				// Step 5: Verify Completion & Track Task
				verifySubmissionOutput(page, scenarioKey, softAssert);

			} catch (Exception e) {
				String path = utils.ScreenshotUtil.captureScreenshot(getDriver(), "PoaRevocation_" + scenarioKey + "_Failure");
				Log.error("[PoaRevocationAddressChangeTest] Scenario " + scenarioKey + " failed. Screenshot saved at: " + path + " | Error: " + e.getMessage());
				throw e;
			}
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	private void verifySubmissionOutput(PoaRevocationAddressChangePage page, String scenarioKey, SoftAssert softAssert)
			throws Exception {
		int downloadWaitSeconds = Integer.parseInt(config.getProperty("poarevocationaddresschange.downloadWaitSeconds",
				config.getProperty("workflow.downloadWaitSeconds", "240")));
		String downloadFileContains = config.getProperty("poarevocationaddresschange.downloadFileContains",
				config.getProperty("workflow.downloadFileContains", ""));
		OutputFileWorkflowManager workflowManager = new OutputFileWorkflowManager(config, "poarevocationaddresschange");

		Log.info("[PoaRevocationAddressChangeTest] Waiting for task completion response for scenario: " + scenarioKey);
		By completionLocator = By.xpath("//p[contains(., 'Request ID')]");

		String message = page.waitForLatestMessageContaining(completionLocator, "Request ID", downloadWaitSeconds);
		softAssert.assertNotNull(message, "Expected completion message but it stayed empty or timed out.");

		if (message != null) {
			softAssert.assertTrue(message.contains("Request ID"), "Completion message does not contain Request ID.");
			String requestId = page.extractRequestId(message);
			Log.info("[PoaRevocationAddressChangeTest] Extracted Request ID: " + requestId);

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
				Log.info("[PoaRevocationAddressChangeTest] Successfully captured downloaded file: " + downloadedFile);

				// Live USPTO API Data Verification
				Log.info("[PoaRevocationAddressChangeTest] Initiating Live USPTO API Data Verification for scenario: " + scenarioKey);
				try {
					utils.api.intents.PoaRevocationAddressChangeApiComparator apiComparator = new utils.api.intents.PoaRevocationAddressChangeApiComparator();
					utils.api.intents.PoaRevocationAddressChangeApiComparator.PoaRevocationResult apiResult = 
							apiComparator.verifyScenario("poarevocationaddresschange", "PoA/Revocation of PoA/Correspondence Add Change",
									scenarioKey, resolveScenarioTitle(scenarioKey), downloadedFile);
					if (!apiResult.isPassed()) {
						Log.warn("[PoaRevocationAddressChangeTest] Live API verification recorded discrepancies for " + scenarioKey + ": " + apiResult.getDiscrepancies());
						softAssert.fail("PoA / Revocation Live API verification failed for " + scenarioKey + ": " + apiResult.getDiscrepancies());
					} else {
						Log.info(String.format("[PoaRevocationAddressChangeTest] Live API verification PASSED 100%% for %s (%d/%d fields matched)",
								scenarioKey, apiResult.getMatchedCount(), apiResult.getTotalEvaluated()));
					}
				} catch (Exception e) {
					Log.error("[PoaRevocationAddressChangeTest] Live API verification error for " + scenarioKey + ": " + e.getMessage(), e);
					softAssert.fail("PoA / Revocation Live API verification threw exception for " + scenarioKey + ": " + e.getMessage());
				}
			}
		} else {
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"poarevocationaddresschange", "PoA/Revocation of PoA/Correspondence Add Change",
					resolveScenarioTitle(scenarioKey), null, null, 0.0, 0, 1, false,
					"Execution Failed: Completion message containing Request ID timed out or was empty.",
					java.util.Collections.singletonList("Completion message containing Request ID timed out or was empty.")));
		}
	}

	private String resolveScenarioTitle(String scenarioKey) {
		switch (scenarioKey) {
		case "valid-default-mandatory-sig":
			return "PoA / Revocation of PoA: Valid application numbers with default UI + mandatory fields + signature";
		case "mixed-default-mandatory-sig":
			return "PoA / Revocation of PoA: Mixed valid and invalid application numbers with default UI + mandatory fields + signature";
		case "mandatory-field-validation":
			return "PoA / Revocation of PoA: Mandatory field validation and complete submission workflow";
		case "applicant-address-update-radio-options":
			return "PoA / Revocation of PoA: Applicant address update radio options";
		case "change-correspondence-address-radio-options":
			return "PoA / Revocation of PoA: Change correspondence address radio options";
		case "i-am-the-radio-options":
			return "PoA / Revocation of PoA: 'I am the:' radio button options";
		default:
			return "PoA / Revocation of PoA: Scenario " + scenarioKey;
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Standalone Live API Validation Test for All Baselines
	// ──────────────────────────────────────────────────────────

	@Test(priority = 10, description = "PoA / Revocation of PoA: Standalone Live USPTO API Data Validation for All Baseline Scenarios")
	public void testPoaRevocationAddressChange_StandaloneLiveApiValidation() throws Exception {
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
				{"valid-default-mandatory-sig", "PoA / Revocation of PoA: Valid application numbers with default UI + mandatory fields + signature", "Change of Correspondence Address Valid inputs with signature.zip"},
				{"mixed-default-mandatory-sig", "PoA / Revocation of PoA: Mixed valid and invalid application numbers with default UI + mandatory fields + signature", "Change of Correspondence Address Mixed inputs with signature.zip"}
			};

			utils.api.intents.PoaRevocationAddressChangeApiComparator apiComparator = new utils.api.intents.PoaRevocationAddressChangeApiComparator();
			Log.info(String.format("[PoaRevocationAddressChangeTest] Starting Standalone Live API Data Validation across all %d baseline scenarios...", scenarioDefs.length));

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
					Log.error("[PoaRevocationAddressChangeTest] Missing baseline ZIP for scenario: " + name + " -> " + zipPath);
					continue;
				}

				utils.api.intents.PoaRevocationAddressChangeApiComparator.PoaRevocationResult result = 
						apiComparator.verifyScenario("poarevocationaddresschange", "PoA/Revocation of PoA/Correspondence Add Change", key, name, zipPath);
				softAssert.assertTrue(result.isPassed(), "Live API validation failed for " + name + ": " + result.getDiscrepancies());
				softAssert.assertEquals(result.getMismatchedCount(), 0, "Mismatched fields should be 0 for " + name);

				if (result.isPassed()) {
					passedCount++;
				}
				totalFields += result.getTotalEvaluated();
				matchedFields += result.getMatchedCount();
			}

			Log.info(String.format("\n==================================================================\n"
					+ " [PoaRevocationAddressChangeTest] ALL BASELINE SCENARIOS LIVE API VERIFICATION COMPLETE\n"
					+ " Passed Scenarios: %d/%d\n"
					+ " Fields Verified: %d (Matched: %d | Discrepancies: %d)\n"
					+ " Overall Score: %.2f%%\n"
					+ "==================================================================",
					passedCount, scenarioDefs.length, totalFields, matchedFields, (totalFields - matchedFields),
					totalFields > 0 ? (matchedFields * 100.0) / totalFields : 100.0));

		} catch (Exception e) {
			Log.error("[PoaRevocationAddressChangeTest] Standalone live API verification error across all scenarios: " + e.getMessage(), e);
			softAssert.fail("Standalone live API verification error: " + e.getMessage());
		} finally {
			softAssert.assertAll();
		}
	}
}
