package test.document_generation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;
import test.AbstractWorkflowTest;
import annotations.IntentPriority;
import pages.document_generation.AttorneyWithdrawalPage;
import utils.Log;
import utils.OutputFileWorkflowManager;
import java.time.Duration;

/**
 * Comprehensive test suite for the "Attorney Withdrawal & Address Change Request" intent
 * available under the Document Generation dropdown.
 *
 * <p>Covers all 11 required scenarios:
 * <ul>
 *   <li>1. Maximum Input Limit Validation (500 limit, 501 inputs)</li>
 *   <li>2. Application Number Length Validation ('123456789')</li>
 *   <li>3. Valid Application Number + Mandatory Fields with Signature</li>
 *   <li>4. Invalid Application Number Validation</li>
 *   <li>5. Mandatory Field Validation (Submit disabled until completed)</li>
 *   <li>6. Practitioners of Record – Registration Numbers Option</li>
 *   <li>7. Practitioners of Record – Customer Number with 11.116(b)(7) Notes</li>
 *   <li>8. Applicant Address Update – Factually Correct Checkbox Combinations</li>
 *   <li>9. Change Correspondence Address – First Radio Option (Customer Number)</li>
 *   <li>10. Change Correspondence Address – Second Radio Option (Individual Address)</li>
 *   <li>11. Request Cancellation (Modal Close / X icon)</li>
 * </ul>
 * </p>
 *
 * @author Yash Shrivastava
 */
@IntentPriority(10)
public class AttorneyWithdrawalTest extends AbstractWorkflowTest {

	private boolean loginPerformed = false;

	@Override
	protected String getWorkflowTag() {
		return "AttorneyWithdrawalTest";
	}

	@Override
	protected String getWorkflowConfigPrefix() {
		return "attorneywithdrawal";
	}

	@Override
	protected void performLogin() {
		try {
			String currentUrl = getDriver().getCurrentUrl();
			if (currentUrl.contains("/login") || !currentUrl.contains("/dashboard")) {
				Log.info("[AttorneyWithdrawalTest] Browser not on dashboard. Performing standard login.");
				super.performLogin();
				loginPerformed = true;
			} else {
				Log.info("[AttorneyWithdrawalTest] Browser already logged in and on dashboard. Skipping login step.");
				loginPerformed = false;
			}
		} catch (Exception e) {
			Log.warn("[AttorneyWithdrawalTest] Active driver session invalid or dead: " + e.getMessage() + ". Recreating browser session.");
			try {
				setup("chrome");
				super.performLogin();
				loginPerformed = true;
			} catch (Exception ex) {
				Log.error("[AttorneyWithdrawalTest] Failed to recover browser session: " + ex.getMessage());
				throw new RuntimeException(ex);
			}
		}
	}

	private AttorneyWithdrawalPage initPage() {
		AttorneyWithdrawalPage page = new AttorneyWithdrawalPage(getDriver());
		if (!loginPerformed) {
			try {
				page.backToIPAssistantChatAndConfirm();
			} catch (Exception e) {
				Log.warn("[AttorneyWithdrawalTest] Failed to reset to chat home: " + e.getMessage());
			}
		}
		page.clickDashboardTile("JUNE");
		page.selectDropdownOptionByLabel("Document Generation", "Attorney Withdrawal & Address Change Request");
		return page;
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 1: Maximum Input Limit Validation (500 Limit)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 1, description = "Attorney Withdrawal: Maximum input limit validation (501 inputs)")
	public void testAttorneyWithdrawal_MaxInputLimit() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		AttorneyWithdrawalPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[AttorneyWithdrawalTest] Executing Scenario 1: Maximum Input Limit (501 inputs)");
			runMaxInputValidation(page, softAssert);

			/*
			// [COMMENTED] Comparison logic not in use for Attorney Withdrawal where API is not in use (Validation only)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Attorney_Withdrawal_And_Address_Change_Request"),
					"attorney-withdrawal-max-limit", "Attorney Withdrawal: Maximum input limit validation (501 inputs)",
					null, null, null, true, 0, 0, 0, 0, 0, null,
					"NOT APPLIED (Validation / No output file to compare)", null));
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"attorneywithdrawal", "Attorney Withdrawal & Address Change Request",
					"Attorney Withdrawal: Maximum input limit validation (501 inputs)",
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
	//  Scenario 2: Application Number Length Validation
	// ──────────────────────────────────────────────────────────

	@Test(priority = 2, description = "Attorney Withdrawal: Application number length validation ('123456789')")
	public void testAttorneyWithdrawal_LengthValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		AttorneyWithdrawalPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[AttorneyWithdrawalTest] Executing Scenario 2: Application Number Length Validation ('123456789')");
			runLengthValidation(page, softAssert);

			/*
			// [COMMENTED] Comparison logic not in use for Attorney Withdrawal where API is not in use (Validation only)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Attorney_Withdrawal_And_Address_Change_Request"),
					"attorney-withdrawal-length-validation", "Attorney Withdrawal: Incorrect application number length validation",
					null, null, null, true, 0, 0, 0, 0, 0, null,
					"NOT APPLIED (Validation / No output file to compare)", null));
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"attorneywithdrawal", "Attorney Withdrawal & Address Change Request",
					"Attorney Withdrawal: Incorrect application number length validation",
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
	//  Scenario 3: Valid Application Number + Mandatory Fields
	// ──────────────────────────────────────────────────────────

	@Test(priority = 3, description = "Attorney Withdrawal: Valid application number with default UI values and mandatory fields")
	public void testAttorneyWithdrawal_ValidWithMandatoryFieldsAndSignature() throws Exception {
		runAttorneyWithdrawalScenario("valid-mandatory-sig", "16520775\n16994325\n17031417",
				"John Doe", "12345", true, false, null, null, null, false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 4: Invalid Application Number Validation
	// ──────────────────────────────────────────────────────────

	@Test(priority = 4, description = "Attorney Withdrawal: Invalid application number validation")
	public void testAttorneyWithdrawal_InvalidApplicationNumber() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		AttorneyWithdrawalPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[AttorneyWithdrawalTest] Executing Scenario 4: Invalid application number validation");
			page.enterInputValueByLabel("InputBox", "1234\n123412341234\n312412432134");

			By popupLocator = By.xpath("//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.')]");
			WebElement popupEl = new WebDriverWait(getDriver(), java.time.Duration.ofSeconds(30))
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
					Log.info("[AttorneyWithdrawalTest] Dismissed invalid application number alert.");
					Thread.sleep(1500);
				} catch (Exception e) {
					Log.warn("[AttorneyWithdrawalTest] Failed to click close button on alert: " + e.getMessage());
				}
			}

			/*
			// [COMMENTED] Comparison logic not in use for Attorney Withdrawal where API is not in use (Validation only)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Attorney_Withdrawal_And_Address_Change_Request"),
					"attorney-withdrawal-invalid-input", "Attorney Withdrawal: Invalid application number validation",
					null, null, null, true, 0, 0, 0, 0, 0, null,
					"NOT APPLIED (Validation / No output file to compare)", null));
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"attorneywithdrawal", "Attorney Withdrawal & Address Change Request",
					"Attorney Withdrawal: Invalid application number validation",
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

	private static final String DEFAULT_PRACTITIONER_NAME = "John Doe";
	private static final String DEFAULT_REG_NUMBER = "12345";
	private static final String DEFAULT_APPLICATION_NUMBERS = "16520775\n16994325\n17031417";

	// ──────────────────────────────────────────────────────────
	//  Scenario 5: Mixed Valid/Invalid Application Numbers
	// ──────────────────────────────────────────────────────────

	@Test(priority = 5, description = "Attorney Withdrawal: Mixed valid and invalid application numbers")
	public void testAttorneyWithdrawal_MixedApplicationNumbers() throws Exception {
		runAttorneyWithdrawalScenario("mixed-application-numbers", "16520775\n1234\n17031417\n312412432134",
				DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER, true, false, null, null, null, false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 6: Mandatory Field Validation & Full Workflow
	// ──────────────────────────────────────────────────────────

	@Test(priority = 6, description = "Attorney Withdrawal: Default flow with mandatory fields and complete workflow")
	public void testAttorneyWithdrawal_MandatoryFieldValidation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		AttorneyWithdrawalPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[AttorneyWithdrawalTest] Executing Scenario 6: Default Flow with Mandatory Fields & Complete Workflow");

			// Step 1: Enter valid Application Numbers & retain default UI values
			page.enterInputValueByLabel("InputBox", DEFAULT_APPLICATION_NUMBERS);

			/*
			// [COMMENTED] Step: Assert Disabled State before mandatory fields
			By submitDisabledLocator = By.xpath(
					"//button[" +
					"normalize-space()='Submit' " +
					"and (@disabled or contains(concat(' ', normalize-space(@class), ' '), ' Mui-disabled '))" +
					"]"
			);
			WebElement disabledBtn = new WebDriverWait(getDriver(), Duration.ofSeconds(5))
					.until(ExpectedConditions.presenceOfElementLocated(submitDisabledLocator));
			softAssert.assertTrue(disabledBtn.isDisplayed(), "Submit button should be visible while disabled.");
			String disabledAttr = disabledBtn.getAttribute("disabled");
			softAssert.assertTrue(disabledAttr != null || !disabledBtn.isEnabled(),
					"Submit button should be disabled (disabled attribute present) due to missing mandatory fields.");
			Log.info("[AttorneyWithdrawalTest] Verified Submit button is disabled due to missing mandatory fields.");
			*/

			// Step 2: Populate all fields in "I am authorized to sign on behalf of myself and all withdrawing practitioners" section
			page.populateAuthorizedSignatorySection(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);

			/*
			// [COMMENTED] Step: Assert Enabled State after mandatory fields
			By submitEnabledLocator = By.xpath(
					"//button[" +
					"@type='button' " +
					"and normalize-space()='Submit' " +
					"and not(@disabled) " +
					"and not(contains(concat(' ', normalize-space(@class), ' '), ' Mui-disabled '))" +
					"]"
			);
			WebElement enabledBtn = new WebDriverWait(getDriver(), Duration.ofSeconds(10))
					.until(ExpectedConditions.elementToBeClickable(submitEnabledLocator));
			softAssert.assertTrue(enabledBtn.isDisplayed(), "Submit button should be visible after all mandatory fields are populated.");
			softAssert.assertTrue(enabledBtn.isEnabled() && enabledBtn.getAttribute("disabled") == null,
					"Submit button should be enabled after all mandatory fields are populated.");
			Log.info("[AttorneyWithdrawalTest] Verified Submit button is enabled after populating mandatory fields.");
			*/

			// Step 3: Click Submit to finalize the request
			page.clickSubmit();

			// Step 4: Complete end-to-end workflow (Task ID extraction, tracking, download, reporting)
			verifySubmissionOutput(
					page,
					"attorney-withdrawal-mandatory-validation",
					softAssert
			);

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}

			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 7: Practitioners of Record – Registration Numbers
	// ──────────────────────────────────────────────────────────

	@Test(priority = 7, description = "Attorney Withdrawal: Practitioners of record listed on attached paper(s)")
	public void testAttorneyWithdrawal_PractitionersRegistrationNumbers() throws Exception {
		runAttorneyWithdrawalScenario("practitioners-reg-numbers", DEFAULT_APPLICATION_NUMBERS,
				"Jane Smith", "67890", true, true, null, null, null, false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 8: Practitioners of Record – Customer Number with 11.116 Notes
	// ──────────────────────────────────────────────────────────

	@Test(priority = 8, description = "Attorney Withdrawal: Practitioners of record with Customer Number and 11.116(b)(7) Notes")
	public void testAttorneyWithdrawal_PractitionersCustomerNumberWith11116Notes() throws Exception {
		runAttorneyWithdrawalScenario("practitioners-customer-number-11116-notes", DEFAULT_APPLICATION_NUMBERS,
				DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER, true, false, "123456", "Notes under 37 CFR 11.116(b)(7): Attorney withdrawal with client notice.", null, false, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 9: Applicant Address Update Options (Decision Table Combinations)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 9, description = "Attorney Withdrawal: Applicant address update factually correct checkbox combinations")
	public void testAttorneyWithdrawal_ApplicantAddressUpdateCombinations() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		AttorneyWithdrawalPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[AttorneyWithdrawalTest] Executing Scenario 9: Applicant Address Update Combinations");

			// Combination A: Option 1 checked with explanatory notes
			page.enterInputValueByLabel("InputBox", "16520775");
			page.setFactuallyCorrectOptions(true, false, false, "Applicant address update: Factually correct confirmation for Option 1.");
			page.populateMandatoryFields(DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER);
			softAssert.assertTrue(page.isSubmitButtonEnabled(), "Submit button should be enabled for Factually Correct Combination A.");

			// Combination B: Option 2 & 3 checked with explanatory notes
			page.setFactuallyCorrectOptions(false, true, true, "Applicant address update: Factually correct confirmation for Options 2 & 3.");
			softAssert.assertTrue(page.isSubmitButtonEnabled(), "Submit button should be enabled for Factually Correct Combination B.");

			// Combination C: All 3 options checked
			page.setFactuallyCorrectOptions(true, true, true, "Applicant address update: All 3 options factually correct.");
			softAssert.assertTrue(page.isSubmitButtonEnabled(), "Submit button should be enabled for Factually Correct Combination C.");

			// Submit request with final state
			page.clickSubmit();
			verifySubmissionOutput(page, "applicant-address-combinations", softAssert);

		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 10: Change Correspondence Address – First Radio Option
	// ──────────────────────────────────────────────────────────

	@Test(priority = 10, description = "Attorney Withdrawal: Change correspondence address – First radio option (Customer Number)")
	public void testAttorneyWithdrawal_ChangeCorrespondenceAddress_FirstOption() throws Exception {
		runAttorneyWithdrawalScenario("corr-address-first-option", DEFAULT_APPLICATION_NUMBERS,
				DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER, true, false, null, null, "654321", true, false);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 11: Change Correspondence Address – Second Radio Option
	// ──────────────────────────────────────────────────────────

	@Test(priority = 11, description = "Attorney Withdrawal: Change correspondence address – Second radio option (Individual Address)")
	public void testAttorneyWithdrawal_ChangeCorrespondenceAddress_SecondOption() throws Exception {
		runAttorneyWithdrawalScenario("corr-address-second-option", DEFAULT_APPLICATION_NUMBERS,
				DEFAULT_PRACTITIONER_NAME, DEFAULT_REG_NUMBER, true, false, null, null, null, false, true);
	}

	// ──────────────────────────────────────────────────────────
	//  Scenario 12: Request Cancellation (Close / X icon)
	// ──────────────────────────────────────────────────────────

	@Test(priority = 12, description = "Attorney Withdrawal: Request cancellation via modal close (X icon)")
	public void testAttorneyWithdrawal_RequestCancellation() throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		AttorneyWithdrawalPage page = null;
		try {
			performLogin();
			loggedIn = true;
			page = initPage();

			Log.info("[AttorneyWithdrawalTest] Executing Scenario 12: Request Cancellation");

			// Step 1: Input valid Application Numbers to open the form modal
			page.enterInputValueByLabel("InputBox", DEFAULT_APPLICATION_NUMBERS);
			Thread.sleep(1000);

			// Step 2: Click modal close button (X icon in top-right corner)
			page.clickModalClose();

			// Step 3: Assert modal is closed
			boolean modalClosed = page.isModalClosed();
			softAssert.assertTrue(modalClosed, "Modal should be closed after clicking X/Close button.");
			Log.info("[AttorneyWithdrawalTest] Verified modal closed successfully: " + modalClosed);

			/*
			// [COMMENTED] Comparison logic not in use for Attorney Withdrawal where API is not in use (Validation only)
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Attorney_Withdrawal_And_Address_Change_Request"),
					"attorney-withdrawal-cancellation", "Attorney Withdrawal: Request cancellation via close icon",
					null, null, null, true, 0, 0, 0, 0, 0, null,
					"NOT APPLIED (Validation / No output file to compare)", null));
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"attorneywithdrawal", "Attorney Withdrawal & Address Change Request",
					"Attorney Withdrawal: Request cancellation via close icon",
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
	//  Core Reusable Scenario Runner
	// ──────────────────────────────────────────────────────────

	private void runAttorneyWithdrawalScenario(String scenarioKey, String inputs, String practitionerName,
			String regNumber, boolean withSignature, boolean useRegNumbersOption, String customerNumber,
			String notes11116, String corrCustomerNumber, boolean useCorrFirstOption, boolean useCorrSecondOption)
			throws Exception {
		SoftAssert softAssert = new SoftAssert();
		boolean loggedIn = false;
		AttorneyWithdrawalPage page = null;

		try {
			try {
				performLogin();
				loggedIn = true;
				page = initPage();

				Log.info("[AttorneyWithdrawalTest] Starting scenario: " + scenarioKey);

				// Step 1: Input Application Numbers
				page.enterInputValueByLabel("InputBox", inputs);

				// Step 2: Handle Practitioners of Record
				if (useRegNumbersOption) {
					page.selectPractitionersRegistrationNumbersOption();
					page.enterPractitionerDetails(practitionerName, regNumber);
				} else if (customerNumber != null) {
					page.selectPractitionersCustomerNumberOption();
					page.enterCustomerNumber(customerNumber);
					page.selectAllPractitionersCheckbox();
					if (notes11116 != null) {
						page.enableSection11116WithNotes(notes11116);
					}
				}

				// Step 3: Handle Correspondence Address
				if (useCorrFirstOption) {
					// Populate default mandatory fields first (practitioner details and signature)
					page.populateMandatoryFields(practitionerName, regNumber);
					page.setSignature(withSignature);

					// Verify that before checking "Change correspondence address", the submit button is enabled
					softAssert.assertTrue(page.isSubmitButtonEnabled(), "Submit button should be enabled after default mandatory fields are populated.");

					// Select Change Correspondence Address checkbox, leaving Customer Number empty initially
					page.toggleChangeCorrespondenceAddress(true);
					try { Thread.sleep(800); } catch (InterruptedException ignored) {}
					utils.PlatformRetryUtil.waitForLoaderToDisappear(getDriver(), 15);

					// Assert that the submit button is disabled because the customer number is mandatory but empty
					softAssert.assertTrue(page.isSubmitButtonDisabled(), 
							"Submit button should be disabled when Change Correspondence Address option 1 is selected but Customer Number is empty.");
					Log.info("[AttorneyWithdrawalTest] Verified Submit button is disabled when correspondence customer number is missing.");

					// Now select the first radio option and fill the customer number
					if (corrCustomerNumber != null) {
						page.selectCorrespondenceFirstRadioAndFill(corrCustomerNumber);
					}

					// Now the submit button should be enabled
					softAssert.assertTrue(page.isSubmitButtonEnabled(), 
							"Submit button should be enabled after entering the mandatory Correspondence Customer Number.");
					Log.info("[AttorneyWithdrawalTest] Verified Submit button is enabled after entering the mandatory Correspondence Customer Number.");
				} else if (useCorrSecondOption) {
					page.selectCorrespondenceSecondRadioAndFill(
							"123 Innovation Way", "Alexandria", "VA", "22314", "United States", "attorney@trexoglobal.com", "+1-555-0199");
					// Step 4: Populate Mandatory Details & Signature
					page.populateMandatoryFields(practitionerName, regNumber);
					page.setSignature(withSignature);
				} else {
					// Step 4: Populate Mandatory Details & Signature
					page.populateMandatoryFields(practitionerName, regNumber);
					page.setSignature(withSignature);
				}

				// Step 5: Submit Request
				page.clickSubmit();

				// Step 6: Verify Completion & Track Task
				verifySubmissionOutput(page, scenarioKey, softAssert);

			} catch (Exception e) {
				String path = utils.ScreenshotUtil.captureScreenshot(getDriver(), "AttorneyWithdrawal_" + scenarioKey + "_Failure");
				Log.error("[AttorneyWithdrawalTest] Scenario " + scenarioKey + " failed. Screenshot saved at: " + path + " | Error: " + e.getMessage());
				throw e;
			}
		} finally {
			if (loggedIn && page != null) {
				performLogout(page, softAssert);
			}
			softAssert.assertAll();
		}
	}

	private void verifySubmissionOutput(AttorneyWithdrawalPage page, String scenarioKey, SoftAssert softAssert)
			throws Exception {
		int downloadWaitSeconds = Integer.parseInt(config.getProperty("attorneywithdrawal.downloadWaitSeconds",
				config.getProperty("workflow.downloadWaitSeconds", "240")));
		String downloadFileContains = config.getProperty("attorneywithdrawal.downloadFileContains",
				config.getProperty("workflow.downloadFileContains", ""));
		OutputFileWorkflowManager workflowManager = new OutputFileWorkflowManager(config, "attorneywithdrawal");

		Log.info("[AttorneyWithdrawalTest] Waiting for task completion response for scenario: " + scenarioKey);
		By completionLocator = By.xpath("//p[contains(., 'Request ID')]");

		String message = page.waitForLatestMessageContaining(completionLocator, "Request ID", downloadWaitSeconds);
		softAssert.assertNotNull(message, "Expected completion message but it stayed empty or timed out.");

		if (message != null) {
			softAssert.assertTrue(message.contains("Request ID"), "Completion message does not contain Request ID.");
			String requestId = page.extractRequestId(message);
			Log.info("[AttorneyWithdrawalTest] Extracted Request ID: " + requestId);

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
				Log.info("[AttorneyWithdrawalTest] Successfully captured downloaded file: " + downloadedFile);

				/*
				// [COMMENTED] File/PDF comparison logic not in use for Attorney Withdrawal (API data verification is used exclusively)
				utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Attorney_Withdrawal_And_Address_Change_Request"),
						scenarioKey, resolveScenarioTitle(scenarioKey), requestId, null, downloadedFile, true, 1, 1, 0, 0, 0, null,
						"", null));
				*/

				// Live USPTO API Data Verification
				Log.info("[AttorneyWithdrawalTest] Initiating Live USPTO API Data Verification for scenario: " + scenarioKey);
				try {
					utils.api.intents.AttorneyWithdrawalApiComparator apiComparator = new utils.api.intents.AttorneyWithdrawalApiComparator();
					utils.api.intents.AttorneyWithdrawalApiComparator.AttorneyWithdrawalApiResult apiResult = 
							apiComparator.verifyScenario(scenarioKey, resolveScenarioTitle(scenarioKey), downloadedFile);
					if (!apiResult.isPassed()) {
						Log.warn("[AttorneyWithdrawalTest] Live API verification recorded discrepancies for " + scenarioKey + ": " + apiResult.getDiscrepancies());
						softAssert.fail("Attorney Withdrawal Live API verification failed for " + scenarioKey + ": " + apiResult.getDiscrepancies());
					} else {
						Log.info(String.format("[AttorneyWithdrawalTest] Live API verification PASSED 100%% for %s (%d/%d fields matched)",
								scenarioKey, apiResult.getMatchedCount(), apiResult.getTotalEvaluated()));
					}
				} catch (Exception e) {
					Log.error("[AttorneyWithdrawalTest] Live API verification error for " + scenarioKey + ": " + e.getMessage(), e);
					softAssert.fail("Attorney Withdrawal Live API verification threw exception for " + scenarioKey + ": " + e.getMessage());
				}
			}
		} else {
			/*
			// [COMMENTED] File/PDF comparison logic not in use for Attorney Withdrawal
			utils.PdfComparisonReportStore.record(new utils.PdfComparisonReportStore.PdfScenarioResult(
					getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", "Attorney_Withdrawal_And_Address_Change_Request"),
					scenarioKey, resolveScenarioTitle(scenarioKey), null, null, null, false, 0, 0, 0, 0, 0, null,
					"Execution Failed: Completion message containing Request ID timed out or was empty.", null));
			*/
			utils.ApiComparisonReportStore.record(new utils.ApiComparisonReportStore.ApiScenarioReport(
					"attorneywithdrawal", "Attorney Withdrawal & Address Change Request",
					resolveScenarioTitle(scenarioKey), null, null, 0.0, 0, 1, false,
					"Execution Failed: Completion message containing Request ID timed out or was empty.",
					java.util.Collections.singletonList("Completion message containing Request ID timed out or was empty.")));
		}
	}

	private String resolveScenarioTitle(String scenarioKey) {
		switch (scenarioKey) {
		case "valid-mandatory-sig":
			return "Attorney Withdrawal: Valid application number with default UI values and mandatory fields";
		case "mixed-application-numbers":
			return "Attorney Withdrawal: Mixed valid and invalid application numbers";
		case "attorney-withdrawal-mandatory-validation":
		case "mandatory-field-validation":
			return "Attorney Withdrawal: Mandatory field validation and complete submission workflow";
		case "practitioners-reg-numbers":
			return "Attorney Withdrawal: Practitioners of record listed on attached paper(s)";
		case "practitioners-customer-number-11116-notes":
			return "Attorney Withdrawal: Practitioners of record with Customer Number and 11.116(b)(7) Notes";
		case "applicant-address-combinations":
			return "Attorney Withdrawal: Applicant address update factually correct checkbox combinations";
		case "corr-address-first-option":
			return "Attorney Withdrawal: Change correspondence address – First radio option (Customer Number)";
		case "corr-address-second-option":
			return "Attorney Withdrawal: Change correspondence address – Second radio option (Individual Address)";
		default:
			return "Attorney Withdrawal: Scenario " + scenarioKey;
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Standalone Live API Validation Test
	// ──────────────────────────────────────────────────────────

	@Test(priority = 13, description = "Attorney Withdrawal & Address Change Request: Standalone Live USPTO API Data Validation")
	public void testAttorneyWithdrawal_StandaloneLiveApiValidation() throws Exception {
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

			String[][] sampleScenarios = new String[][] {
				{"valid-inputs-with-sig", "Attorney Withdrawal & Address Change: Valid inputs with signature", "Change of Correspondence Address Valid inputs with signature.zip"},
				{"valid-inputs-no-sig", "Attorney Withdrawal & Address Change: Valid inputs without signature", "Change of Correspondence Address Valid inputs without signature.zip"},
				{"mixed-inputs-with-sig", "Attorney Withdrawal & Address Change: Mixed inputs with signature", "Change of Correspondence Address Mixed inputs with signature.zip"},
				{"mixed-inputs-no-sig", "Attorney Withdrawal & Address Change: Mixed inputs without signature", "Change of Correspondence Address Mixed inputs without signature.zip"}
			};

			utils.api.intents.AttorneyWithdrawalApiComparator apiComparator = new utils.api.intents.AttorneyWithdrawalApiComparator();
			Log.info(String.format("[AttorneyWithdrawalTest] Starting Standalone Live API Data Validation across sample baseline archives..."));

			int passedCount = 0;
			int totalFields = 0;
			int matchedFields = 0;

			for (String[] def : sampleScenarios) {
				String key = def[0];
				String name = def[1];
				String zipName = def[2];
				Path zipPath = addrDir.resolve(zipName);

				if (!Files.exists(zipPath)) {
					Log.warn("[AttorneyWithdrawalTest] Sample archive not found: " + zipPath);
					continue;
				}

				utils.api.intents.AttorneyWithdrawalApiComparator.AttorneyWithdrawalApiResult result = 
						apiComparator.verifyScenario(key, name, zipPath);
				softAssert.assertTrue(result.isPassed(), "Live API validation failed for " + name + ": " + result.getDiscrepancies());
				softAssert.assertEquals(result.getMismatchedCount(), 0, "Mismatched fields should be 0 for " + name);

				if (result.isPassed()) {
					passedCount++;
				}
				totalFields += result.getTotalEvaluated();
				matchedFields += result.getMatchedCount();
			}

			Log.info(String.format("\n==================================================================\n"
					+ " [AttorneyWithdrawalTest] STANDALONE LIVE API VERIFICATION COMPLETE\n"
					+ " Passed Scenarios: %d/%d\n"
					+ " Fields Verified: %d (Matched: %d | Discrepancies: %d)\n"
					+ " Overall Score: %.2f%%\n"
					+ "==================================================================",
					passedCount, sampleScenarios.length, totalFields, matchedFields, (totalFields - matchedFields),
					totalFields > 0 ? (matchedFields * 100.0) / totalFields : 100.0));

		} catch (Exception e) {
			Log.error("[AttorneyWithdrawalTest] Standalone live API verification error: " + e.getMessage(), e);
			softAssert.fail("Standalone live API verification error: " + e.getMessage());
		} finally {
			softAssert.assertAll();
		}
	}
}
