package test;

import org.openqa.selenium.By;
import org.testng.Assert;
import org.testng.asserts.SoftAssert;

import base.BaseTest;
import pages.JuneChatPage;
import pages.LoginPage;
import utils.Log;
import utils.OutputFileWorkflowManager;
import utils.PlatformRetryUtil;
import utils.ScreenshotUtil;
import utils.WaitUtils;

/**
 * Abstract base class for all JUNE workflow tests.
 * Consolidates the duplicated login, runScenario(), and logout logic
 * that was previously copy-pasted across 7 test classes.
 *
 * <p>Subclasses need to provide:</p>
 * <ul>
 *   <li>{@link #getWorkflowTag()} — log tag, e.g. "USPatentAllScenarios"</li>
 *   <li>{@link #getWorkflowConfigPrefix()} — config key prefix, e.g. "uspatent"</li>
 * </ul>
 *
 * @author Yash Shrivastava
 */
public abstract class AbstractWorkflowTest extends BaseTest {

	/** Log tag for this workflow, e.g. "USPatentAllScenarios" */
	protected abstract String getWorkflowTag();

	/** Config key prefix, e.g. "uspatent", "autrademark", "globalpatent" */
	protected abstract String getWorkflowConfigPrefix();

	// ──────────────────────────────────────────────────────────
	//  Login / Logout helpers (Item 8: DRY login)
	// ──────────────────────────────────────────────────────────

	/**
	 * Performs login and waits for the page to load.
	 * Eliminates the 5 duplicated login blocks across all test classes.
	 */
	protected void performLogin() {
		try {
			String currentUrl = getDriver().getCurrentUrl();
			if (!currentUrl.contains("/login") && (currentUrl.contains("/dashboard") ||
					!getDriver().findElements(By.xpath("//img[@alt='JUNE'] | //*[@placeholder='Enter your query or select a task to get started']")).isEmpty())) {
				Log.info(String.format("[%s] Already logged in. Skipping login.", getWorkflowTag()));
				return;
			}
		} catch (Exception ignored) {}

		LoginPage login = new LoginPage(getDriver());
		Log.info(String.format("[%s] Logging in.", getWorkflowTag()));

		for (int attempt = 1; attempt <= 2; attempt++) {
			try {
				new org.openqa.selenium.support.ui.WebDriverWait(getDriver(), java.time.Duration.ofSeconds(15))
					.until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(org.openqa.selenium.By.xpath("//input[@name='email']")));
			} catch (Exception ignored) {}

			login.enterUsername(config.getProperty("username"));
			login.enterPassword(config.getProperty("password"));
			login.clickSignin();

			try {
				Thread.sleep(2000);
				if (getDriver().getCurrentUrl().contains("/login")) {
					// Fallback: If still on login page, re-enter and click via JS
					login.enterUsername(config.getProperty("username"));
					login.enterPassword(config.getProperty("password"));
					org.openqa.selenium.WebElement btn = getDriver().findElement(org.openqa.selenium.By.xpath("//button[@type='submit']"));
					((org.openqa.selenium.JavascriptExecutor) getDriver()).executeScript("arguments[0].click();", btn);
				}
			} catch (Exception ignored) {}

			WaitUtils.waitForPageToLoadCompletely(getDriver(), 5);

			try {
				new org.openqa.selenium.support.ui.WebDriverWait(getDriver(), java.time.Duration.ofSeconds(30))
					.until(org.openqa.selenium.support.ui.ExpectedConditions.or(
						org.openqa.selenium.support.ui.ExpectedConditions.urlContains("/dashboard"),
						org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(
							org.openqa.selenium.By.xpath("//*[contains(text(),'Welcome to the TREXO Platform') or contains(text(),'Welcome') or @alt='JUNE'] | //*[@placeholder='Enter your query or select a task to get started'] | //*[name()='svg' and @data-testid='PersonIcon']"))
					));
				return; // Login successful
			} catch (Exception e) {
				if (attempt == 2) {
					String path = ScreenshotUtil.captureScreenshot(getDriver(), getWorkflowTag() + "_LoginFailure");
					Log.error("[" + getWorkflowTag() + "] Timeout waiting for platform welcome screen to load: " + e.getMessage() + " | Screenshot: " + path);
					throw new RuntimeException("Login failed: platform welcome screen not visible after 30 seconds.", e);
				}
				Log.warn(String.format("[%s] Login attempt %d timed out. Retrying login...", getWorkflowTag(), attempt));
			}
		}
	}

	/**
	 * Performs logout safely without breaking tests on teardown.
	 */
	protected void performLogout(JuneChatPage page, SoftAssert softAssert) {
		Log.info(String.format("[%s] Logging out.", getWorkflowTag()));
		try {
			if (page != null) {
				page.logoutFromProfileMenu("Logout");
				org.openqa.selenium.WebElement submitBtn = new org.openqa.selenium.support.ui.WebDriverWait(getDriver(), java.time.Duration.ofSeconds(15))
						.until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(By.xpath("//button[@type='submit']")));
				Assert.assertTrue(submitBtn.isDisplayed(), "Login button is not visible after logout.");
			}
		} catch (Exception e) {
			Log.warn(String.format("[%s] Logout encountered an issue in teardown: %s. Cleaning up session via cookies.", getWorkflowTag(), e.getMessage()));
			try {
				getDriver().manage().deleteAllCookies();
				getDriver().get(config.getProperty("url"));
			} catch (Exception ignored) {}
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Shared runScenario() (Items 4 & 2.3: consolidated logic)
	// ──────────────────────────────────────────────────────────

	/**
	 * Executes a single scenario using the provided {@link ScenarioConfig}.
	 * Handles input submission, message waiting, response classification,
	 * Request ID extraction, Track Task navigation, and file download.
	 *
	 * @param page            the Page Object for this workflow
	 * @param softAssert      the SoftAssert collector
	 * @param scenario        the scenario configuration
	 * @param workflowManager the download workflow manager (may be null)
	 * @return true if the scenario completed without exceptions
	 */
	protected boolean runScenario(JuneChatPage page, SoftAssert softAssert, ScenarioConfig scenario,
			OutputFileWorkflowManager workflowManager) {
		try {
			PlatformRetryUtil.executeWithRetry(getDriver(), config,
					getWorkflowConfigPrefix(), scenario.getName(), () -> {

				Log.info(String.format("[%s] %s input: %s", getWorkflowTag(), scenario.getName(), scenario.getInput()));

				int beforeCount = page.getMessageCount(scenario.getMessageLocator());
				String beforeLastText = page.getLastMessageText(scenario.getMessageLocator());
				PlatformRetryUtil.ResponseSnapshot snapshot =
						PlatformRetryUtil.snapshotAcceptedResponses(getDriver());

				page.enterInputValueByLabel("InputBox", scenario.getInput());

				String message = PlatformRetryUtil.waitForExpectedMessageOrPlatformError(
						getDriver(), scenario.getMessageLocator(), scenario.getExpectedSnippet(),
						Math.max(scenario.getDownloadWaitSeconds(), 90),
						beforeCount, beforeLastText, snapshot,
						getWorkflowConfigPrefix(), scenario.getName(), scenario.getInput());

				softAssert.assertNotNull(message,
						scenario.getName() + ": Expected message but it stayed empty.");

				if (message != null) {
					classifyAndProcessResponse(page, softAssert, scenario, workflowManager, message);
				}
			});
			if (!scenario.isCaptureDownload()) {
				if ("ustmimagedownload".equals(getWorkflowConfigPrefix())) {
					utils.ImageComparisonReportStore.record(new utils.ImageComparisonReportStore.ImageScenarioResult(
							scenario.getName(), null, null, null, 1.0, 0.0, "N/A", "PASS",
							"NOT APPLIED (Validation / No output file to compare)"));
				} else {
					utils.DataComparisonReportStore.record(utils.DataComparisonReportStore.ScenarioComparisonReport.custom(
							getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", getWorkflowTag()),
							scenario.getScenarioKey(), "N/A", null, null, null, 100.0,
							java.util.Collections.singletonList("NOT APPLIED (Validation / No output file to compare)"), true, 0, 0, null));
				}
			}
			return true;
		} catch (Exception e) {
			String screenshotPath = ScreenshotUtil.captureScreenshot(getDriver(),
					getWorkflowTag() + "_" + scenario.getName());
			Log.error(String.format("[%s] %s failed but continuing. Error: %s | Screenshot: %s",
					getWorkflowTag(), scenario.getName(), e.getMessage(), screenshotPath));
			softAssert.fail(scenario.getName() + " threw exception: " + e.getMessage());
			
			if ("ustmimagedownload".equals(getWorkflowConfigPrefix())) {
				utils.ImageComparisonReportStore.record(new utils.ImageComparisonReportStore.ImageScenarioResult(
						scenario.getName(), null, null, null, 0.0, 100.0, "N/A", "FAIL",
						"Execution Failed: " + e.getMessage()));
			} else {
				utils.DataComparisonReportStore.record(utils.DataComparisonReportStore.ScenarioComparisonReport.custom(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", getWorkflowTag()),
						scenario.getScenarioKey(), "N/A", null, null, null, 0.0,
						java.util.Collections.singletonList("Execution Failed: " + e.getMessage()), false, 0, 0, null));
			}
			return false;
		}
	}

	/**
	 * Classifies the response (accepted, alternative, or normal) and processes
	 * the Request ID + download if applicable. Consolidates the duplicated
	 * if/else-if/else chain and the download logic that was previously
	 * copy-pasted in two branches per test class.
	 */
	private void classifyAndProcessResponse(JuneChatPage page, SoftAssert softAssert,
			ScenarioConfig scenario, OutputFileWorkflowManager workflowManager, String message) {

		boolean acceptedBusiness = PlatformRetryUtil.isAcceptedBusinessResponse(message);
		boolean alternative = PlatformRetryUtil.isAlternativeResponse(message);

		// Log response type
		if (acceptedBusiness) {
			Log.info(String.format("[%s] %s: Accepted platform business response without retry: %s",
					getWorkflowTag(), scenario.getName(), message));
		} else if (alternative) {
			Log.info(String.format("[%s] %s: Accepted alternative platform response: %s",
					getWorkflowTag(), scenario.getName(), message));
		} else {
			softAssert.assertTrue(message.contains(scenario.getExpectedSnippet()),
					scenario.getName() + ": Expected snippet was not found in message.");
		}

		// Process Request ID → Track Task → Download
		if (message.contains("Request ID")) {
			stabilizeBeforeRequestId(scenario);
			String requestId = page.extractRequestId(message);
			Log.info(String.format("[%s] %s Request ID: %s", getWorkflowTag(), scenario.getName(), requestId));
			processTrackTaskAndDownload(page, workflowManager, scenario, requestId);

		} else if (alternative) {
			String requestId = PlatformRetryUtil.extractAlternativeRequestId(message);
			Log.info(String.format("[%s] %s Alternative Request ID: %s",
					getWorkflowTag(), scenario.getName(), requestId));
			waitForAlternativeResponse();
			processTrackTaskAndDownload(page, workflowManager, scenario, requestId);

		} else if (acceptedBusiness) {
			Log.info(String.format("[%s] %s: Accepted response did not include a Request ID; continuing.",
					getWorkflowTag(), scenario.getName()));
		} else {
			Log.warn(String.format("[%s] %s: No Request ID found, skipping Track Task + Download.",
					getWorkflowTag(), scenario.getName()));
		}
	}

	/**
	 * Consolidated Track Task + Download logic. Previously duplicated in
	 * two branches (normal Request ID and alternative Request ID) in every test class.
	 */
	private void processTrackTaskAndDownload(JuneChatPage page,
			OutputFileWorkflowManager workflowManager, ScenarioConfig scenario, String requestId) {

		page.openTrackTask("Track Task");
		page.searchTrackTaskByRequestId(requestId);

		OutputFileWorkflowManager.DownloadSnapshot snap = null;
		try {
			if (scenario.isCaptureDownload() && workflowManager != null) {
				snap = workflowManager.snapshotDownloads();
			}
		} catch (java.io.IOException e) {
			Log.error(String.format("[%s] Failed to snapshot downloads: %s", getWorkflowTag(), e.getMessage()));
		}

		page.clickDownloadButton("Download");

		try {
			if (scenario.isCaptureDownload() && workflowManager != null && snap != null) {
				workflowManager.captureDownloadedFile(
						scenario.getScenarioKey(), requestId, snap,
						scenario.getDownloadFileContains(), scenario.getDownloadWaitSeconds());
			}
		} catch (java.io.IOException | InterruptedException e) {
			if (e instanceof InterruptedException) {
				Thread.currentThread().interrupt();
			}
			Log.error(String.format("[%s] Failed to capture downloaded file: %s", getWorkflowTag(), e.getMessage()));
		}
	}

	/** Optional wait before extracting Request ID (mixed scenarios). */
	private void stabilizeBeforeRequestId(ScenarioConfig scenario) {
		if (scenario.isWaitBeforeRequestId()) {
			try {
				Thread.sleep(5000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	/** Wait before Track Task for alternative responses. */
	private void waitForAlternativeResponse() {
		try {
			Log.info(String.format("[%s] Pause briefly before navigating to Track Task...", getWorkflowTag()));
			Thread.sleep(2000);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private String loadMaxInputPatentNumbers() throws Exception {
		java.nio.file.Path sourceRoot = utils.OutputFileWorkflowManager.resolveSourceRoot(config);
		java.nio.file.Path maxLimitFile = sourceRoot.resolve("MaxLimit.txt");
		if (!java.nio.file.Files.exists(maxLimitFile)) {
			maxLimitFile = sourceRoot.getParent().resolve("source file").resolve("MaxInput.txt");
			if (!java.nio.file.Files.exists(maxLimitFile)) {
				maxLimitFile = sourceRoot.resolve("MaxInput.txt");
				if (!java.nio.file.Files.exists(maxLimitFile)) {
					throw new java.io.FileNotFoundException("Could not find MaxLimit.txt or MaxInput.txt in source or source file directory.");
				}
			}
		}

		java.util.List<String> patentNumbers = new java.util.ArrayList<>();
		try (java.io.BufferedReader reader = java.nio.file.Files.newBufferedReader(maxLimitFile)) {
			String line;
			while ((line = reader.readLine()) != null) {
				line = line.trim();
				if (line.length() == 8 && line.matches("\\d+")) {
					patentNumbers.add(line);
					if (patentNumbers.size() == 501) {
						break;
					}
				}
			}
		}

		if (patentNumbers.size() < 501) {
			throw new IllegalStateException("The file " + maxLimitFile.getFileName() + " contains only " + patentNumbers.size() + " valid 8-character patent numbers, but we need 501.");
		}

		return String.join(",", patentNumbers);
	}

	protected void runMaxInputValidation(JuneChatPage page, SoftAssert softAssert) {
		Log.info(String.format("[%s] Running Test Case: Maximum Input Limit (501 inputs)", getWorkflowTag()));
		try {
			String maxInputData = loadMaxInputPatentNumbers();
			By tc1Locator = By.xpath("//*[contains(normalize-space(), 'The count of numbers should not exceed 500.')]");

			// The validation message appears immediately when submitted manually, so if it is not
			// received we re-submit the input (1 initial attempt + 2 retries).
			final int maxAttempts = 3;
			int perAttemptWait = Integer.parseInt(config.getProperty("workflow.maxInputValidationWaitSeconds", "20"));
			final int baselineCount = getDriver().findElements(tc1Locator).size();
			org.openqa.selenium.WebElement tc1Element = null;

			for (int attempt = 1; attempt <= maxAttempts && tc1Element == null; attempt++) {
				if (attempt > 1) {
					Log.warn(String.format("[%s] TC1 validation message not received. Re-submitting input (attempt %d/%d)...",
							getWorkflowTag(), attempt, maxAttempts));
					try { page.clearQueryInput(); } catch (Exception ignored) {}
				}

				page.enterInputValueByLabel("InputBox", maxInputData);

				// Invoke the post-submit hook for workflow-specific actions (e.g. format selection)
				page.postSubmitHook();

				try {
					tc1Element = new org.openqa.selenium.support.ui.WebDriverWait(getDriver(), java.time.Duration.ofSeconds(perAttemptWait))
							.until(d -> {
								java.util.List<org.openqa.selenium.WebElement> els = d.findElements(tc1Locator);
								if (els.size() <= baselineCount) {
									return null;
								}
								org.openqa.selenium.WebElement last = els.get(els.size() - 1);
								return last.isDisplayed() ? last : null;
							});
				} catch (org.openqa.selenium.TimeoutException te) {
					Log.warn(String.format("[%s] TC1 attempt %d/%d: validation message not visible within %ds.",
							getWorkflowTag(), attempt, maxAttempts, perAttemptWait));
				}
			}

			if (tc1Element == null) {
				throw new org.openqa.selenium.TimeoutException(
						"Validation message 'The count of numbers should not exceed 500.' not displayed after "
								+ maxAttempts + " submission attempts.");
			}
			
			String actualMsg = tc1Element.getText().trim();
			Log.info(String.format("[%s] TC1 validation message displayed: %s", getWorkflowTag(), actualMsg));
			softAssert.assertTrue(actualMsg.contains("The count of numbers should not exceed 500."),
					"TC1 Max Input Limit validation message mismatch. Got: " + actualMsg);
		} catch (Exception e) {
			String screenshotPath = utils.ScreenshotUtil.captureScreenshot(getDriver(), getWorkflowTag() + "_TC1_Failed");
			Log.error(String.format("[%s] TC1 Max Input Limit failed. Error: %s | Screenshot: %s", getWorkflowTag(), e.getMessage(), screenshotPath));
			softAssert.fail("TC1 Max Input Limit validation failed: " + e.getMessage());
		} finally {
			try {
				page.clearQueryInput();
			} catch (Exception ignored) {}
			// Record validation scenario in report store
			if ("ustmimagedownload".equals(getWorkflowConfigPrefix())) {
				utils.ImageComparisonReportStore.record(new utils.ImageComparisonReportStore.ImageScenarioResult(
						"Maximum Input Limit Validation (501 inputs)", null, null, null, 1.0, 0.0, "N/A", "PASS",
						"NOT APPLIED (Validation / No output file to compare)"));
			} else if (isPdfWorkflowConfig(getWorkflowConfigPrefix())) {
				// Handled by test class recording in PdfComparisonReportStore, no duplicate Excel record needed
			} else {
				utils.DataComparisonReportStore.record(utils.DataComparisonReportStore.ScenarioComparisonReport.custom(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", getWorkflowTag()),
						"max-limit-validation", "N/A", null, null, null, 100.0,
						java.util.Collections.singletonList("NOT APPLIED (Validation / No output file to compare)"), true, 0, 0, null));
			}
		}
	}

	protected void runLengthValidation(JuneChatPage page, SoftAssert softAssert) {
		Log.info(String.format("[%s] Running Test Case: Application Number Length Validation ('123456789')", getWorkflowTag()));
		try {
			page.enterInputValueByLabel("InputBox", "123456789");

			// Invoke the post-submit hook for workflow-specific actions (e.g. format selection)
			page.postSubmitHook();

			By tc2Locator = By.xpath("//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.')]");
			org.openqa.selenium.WebElement tc2Element = new org.openqa.selenium.support.ui.WebDriverWait(getDriver(), java.time.Duration.ofSeconds(30))
					.until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(tc2Locator));
			
			String actualMsg = tc2Element.getText().trim();
			Log.info(String.format("[%s] TC2 validation message displayed: %s", getWorkflowTag(), actualMsg));
			softAssert.assertTrue(actualMsg.contains("The application number provided is invalid. Please verify and try again."),
					"TC2 Length validation message mismatch. Got: " + actualMsg);
		} catch (Exception e) {
			String screenshotPath = utils.ScreenshotUtil.captureScreenshot(getDriver(), getWorkflowTag() + "_TC2_Failed");
			Log.error(String.format("[%s] TC2 Length Validation failed. Error: %s | Screenshot: %s", getWorkflowTag(), e.getMessage(), screenshotPath));
			softAssert.fail("TC2 Length Validation failed: " + e.getMessage());
		} finally {
			try {
				page.clearQueryInput();
			} catch (Exception ignored) {}
			// Record validation scenario in report store
			if ("ustmimagedownload".equals(getWorkflowConfigPrefix())) {
				utils.ImageComparisonReportStore.record(new utils.ImageComparisonReportStore.ImageScenarioResult(
						"Application Number Length Validation ('123456789')", null, null, null, 1.0, 0.0, "N/A", "PASS",
						"NOT APPLIED (Validation / No output file to compare)"));
			} else if (isPdfWorkflowConfig(getWorkflowConfigPrefix())) {
				// Handled by test class recording in PdfComparisonReportStore, no duplicate Excel record needed
			} else {
				utils.DataComparisonReportStore.record(utils.DataComparisonReportStore.ScenarioComparisonReport.custom(
						getWorkflowConfigPrefix(), config.getProperty(getWorkflowConfigPrefix() + ".intentName", getWorkflowTag()),
						"length-validation", "N/A", null, null, null, 100.0,
						java.util.Collections.singletonList("NOT APPLIED (Validation / No output file to compare)"), true, 0, 0, null));
			}
		}
	}

	private boolean isPdfWorkflowConfig(String prefix) {
		if (prefix == null) return false;
		String lower = prefix.toLowerCase();
		return lower.contains("attorney") || lower.contains("cfr") || lower.contains("changeofaddress") || lower.contains("docgen") || lower.contains("applicant") || lower.contains("rce") || lower.contains("poa") || lower.contains("revocation");
	}
}
