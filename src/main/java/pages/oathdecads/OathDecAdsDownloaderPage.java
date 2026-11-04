package pages.oathdecads;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import pages.BasePage;
import pages.IDSPage.helpers.ContinueDialogHelper;
import pages.IDSPage.helpers.DownloadFileHelper;
import pages.IDSPage.helpers.QueryInputHelper;
import pages.IDSPage.helpers.ZipContentValidator;
import utils.ConfigReader;
import utils.Log;
import utils.OutputFileWorkflowManager;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OathDecAdsDownloaderPage extends BasePage {

    private static final Duration UI_TIMEOUT = Duration.ofSeconds(28);

    // A 10-application request is processed server-side before the completion message shows.
    private static final Duration BACKEND_TIMEOUT = Duration.ofSeconds(90);

    private static final int DOWNLOAD_TIMEOUT_SECONDS = 30;
    private static final long DOWNLOAD_POLL_MILLIS = 1000L;
    private static final long CLOCK_SKEW_SLACK_SECONDS = 1L;

    public static final int MAX_APPLICATION_NUMBERS = 10;

    private static final String WORKFLOW_NAME = "Oath/Dec & ADS Downloader";
    private static final String DOWNLOAD_FILE_NAME_PART = "Oath_ADS";
    private static final String QUERY_PLACEHOLDER = "Enter your query or select a task to get started";

    // Exact live wording, taken from the recorded run.
    private static final String APP_NUMBERS_INSTRUCTION_TEXT =
            "Please enter the application numbers separated by new line(s). (Maximum: " + MAX_APPLICATION_NUMBERS + ")";
    // Exact live wording INCLUDING the app's own typo "Downlaoder" (seen in the recording and in a
    // live run). If the app is fixed to say "Downloader", this assertion will fail - update it then.
    private static final String CONTINUE_CONFIRMATION_TEXT = "Would you like to continue with Oath/Dec & ADS Downlaoder?";
    private static final String NO_INPUT_POPUP_TEXT = "No input detected. Please enter the required information and try again.";
    private static final String INVALID_APP_NUMBER_POPUP_TEXT = "The application number provided is invalid. Please verify and try again.";
    private static final String LIMIT_EXCEEDED_POPUP_TEXT = "Only " + MAX_APPLICATION_NUMBERS + " application numbers allowed per request";

    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("Request ID\\s*(\\d+)");

    // The menu item is the first match in the DOM - once selected, the same label also appears
    // as the user's chat bubble further down the page.
    private static final By MENU_ITEM = By.xpath("(//*[normalize-space(text())='" + WORKFLOW_NAME + "'])[1]");

    private static final By APP_NUMBERS_INSTRUCTION = By.xpath("(//*[contains(text(),'Please enter the application numbers')])[last()]");

    private static final By NO_INPUT_POPUP = By.xpath("(//*[contains(text(),'" + NO_INPUT_POPUP_TEXT + "')])[last()]");
    private static final By INVALID_APP_NUMBER_POPUP = By.xpath("(//*[contains(text(),'" + INVALID_APP_NUMBER_POPUP_TEXT + "')])[last()]");
    private static final By LIMIT_EXCEEDED_POPUP = By.xpath("(//*[contains(text(),'" + LIMIT_EXCEEDED_POPUP_TEXT + "')])[last()]");

    private static final By COMPLETION_MESSAGE = By.xpath("(//p[contains(text(),'Your task with Request ID') and contains(text(),'has been completed')])[last()]");
    private static final By COMPLETED_DOWNLOAD_LINK = By.xpath("(//p[contains(.,'Request ID') and contains(.,'has been completed')]//a)[last()]");

    // The send/stop icons swap in the same slot, so "stop is gone" == "generation done".
    private static final By STOP_BUTTON = By.xpath("//*[name()='svg' and @data-testid='StopCircleOutlinedIcon']");

    // Anchored on the text BEFORE the misspelled workflow name (see CONTINUE_CONFIRMATION_TEXT), and
    // not tied to a tag name - the prompt is not a <span> here as it is in the IDS workflows.
    private static final String CONTINUE_ANCHOR = "//*[contains(text(),'Would you like to continue with Oath/Dec')]";
    private static final By CONTINUE_CONFIRMATION = By.xpath("(" + CONTINUE_ANCHOR + ")[last()]");
    // ancestor::div scopes the Yes/No to THIS dialog; [last()] picks the newest one in the transcript.
    private static final By CONTINUE_YES = By.xpath("(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='YES' or normalize-space()='Yes'])[last()]");
    private static final By CONTINUE_NO = By.xpath("(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='NO' or normalize-space()='No'])[last()]");

    private static final By WORKFLOW_EXITED_MESSAGE = By.xpath("(//*[contains(text(),'" + QUERY_PLACEHOLDER + "')])[last()]");

    private final QueryInputHelper queryInput;
    private final ContinueDialogHelper continueDialog;

    private String lastKnownCompletionText = "";

    public OathDecAdsDownloaderPage(WebDriver driver) {
        super(driver);
        this.queryInput = new QueryInputHelper(driver);
        this.continueDialog = new ContinueDialogHelper(driver);
    }

    // ── Selecting the workflow ───────────────────────────────────────────────

    public void selectWorkflow() {
        step("Select '" + WORKFLOW_NAME + "' from the side menu");
        guardedRun(() -> {
            safeClick(MENU_ITEM);
            Log.info("  Clicked the menu item");
        });
    }

    public void verifyApplicationNumbersInstruction() {
        step("Check the bot asks for application numbers");
        guardedRun(this::checkApplicationNumbersInstruction);
    }

    private void checkApplicationNumbersInstruction() {
        checkText("Application-numbers instruction", APP_NUMBERS_INSTRUCTION_TEXT, waitVisible(APP_NUMBERS_INSTRUCTION).getText());
    }

    // ── Input validation (error pop-ups) ────────────────────────────────────────────

    public void submitEmptyAndVerifyNoInputPopup() {
        step("Submit an empty query");
        guardedRun(() -> {
            queryInput.clickSubmitButton();
            assertPopupAndInstructionStillShown(NO_INPUT_POPUP, NO_INPUT_POPUP_TEXT, "empty submit");
        });
    }

    public void submitWhitespaceAndVerifyNoInputPopup(String whitespaceOnlyQuery) {
        step("Submit a whitespace-only query");
        guardedRun(() -> {
            queryInput.enterQuery(whitespaceOnlyQuery);
            queryInput.clickSubmitButton();
            assertPopupAndInstructionStillShown(NO_INPUT_POPUP, NO_INPUT_POPUP_TEXT, "whitespace-only submit");
        });
    }

    public void submitAndVerifyInvalidAppNumberPopup(String invalidAppNumber) {
        step("Submit an invalid application number: " + invalidAppNumber);
        guardedRun(() -> {
            queryInput.enterQuery(invalidAppNumber);
            queryInput.clickSubmitButton();
            assertPopupAndInstructionStillShown(INVALID_APP_NUMBER_POPUP, INVALID_APP_NUMBER_POPUP_TEXT,
                    "invalid application number '" + invalidAppNumber + "'");
        });
    }

    public void submitAndVerifyLimitExceededPopup(String queryOverTheLimit) {
        step("Submit more than " + MAX_APPLICATION_NUMBERS + " application numbers (the limit is " + MAX_APPLICATION_NUMBERS + ")");
        guardedRun(() -> {
            queryInput.enterQuery(queryOverTheLimit);
            queryInput.clickSubmitButton();
            assertPopupAndInstructionStillShown(LIMIT_EXCEEDED_POPUP, LIMIT_EXCEEDED_POPUP_TEXT,
                    "more than " + MAX_APPLICATION_NUMBERS + " application numbers");
        });
    }

    private void assertPopupAndInstructionStillShown(By popupLocator, String expectedPopupText, String context) {
        checkText("Error pop-up", expectedPopupText, waitVisible(popupLocator).getText());

        // Rejected input must not advance the workflow - the same instruction is still showing.
        checkApplicationNumbersInstruction();
        Log.info("  PASS: the chat did not move on");
        Log.info("RESULT: {} was rejected, as expected", context);
    }

    // ── Submit + download ────────────────────────────────────────────────────

    public Path submitAndDownloadZip(String query) {
        step("Submit " + query.split("\\R").length + " application number(s): " + query.replaceAll("\\R", ", "));
        return guarded(() -> doSubmitAndDownloadZip(query));
    }

    private Path doSubmitAndDownloadZip(String query) {
        String previousCompletionText = lastKnownCompletionText;

        queryInput.enterQuery(query);
        queryInput.clickSubmitButton();
        Log.info("  Submitted the query");

        String requestId = awaitNewCompletion(previousCompletionText);

        Instant beforeClick = Instant.now().minusSeconds(CLOCK_SKEW_SLACK_SECONDS);
        safeClick(COMPLETED_DOWNLOAD_LINK);
        Log.info("  Clicked the Download link for Request ID {}", requestId);

        return awaitAndValidateDownloadedZip(beforeClick, requestId);
    }

    // Must be VISIBLE and DIFFERENT from whatever completion message was already on screen, or
    // the previous request's still-visible message would be matched on the very first poll.
    private String awaitNewCompletion(String previousText) {
        WebElement message;
        try {
            message = new WebDriverWait(driver, BACKEND_TIMEOUT).until(d -> {
                List<WebElement> matches = d.findElements(COMPLETION_MESSAGE);
                if (matches.isEmpty()) {
                    return null;
                }
                WebElement last = matches.get(matches.size() - 1);
                return (last.isDisplayed() && !last.getText().equals(previousText)) ? last : null;
            });
        } catch (TimeoutException e) {
            throw new TimeoutException("Completion message ('...has been completed') never appeared as a NEW message within "
                    + BACKEND_TIMEOUT.getSeconds() + "s - still showing: [" + previousText + "]", e);
        }

        String text = message.getText();
        lastKnownCompletionText = text;

        Matcher matcher = REQUEST_ID_PATTERN.matcher(text);
        Assert.assertTrue(matcher.find(), "Could not read a Request ID from the completion message: " + text);
        Assert.assertTrue(text.contains("Download"), "Completion message has no Download link text: " + text);

        boolean stopGone = new WebDriverWait(driver, UI_TIMEOUT)
                .until(ExpectedConditions.invisibilityOfElementLocated(STOP_BUTTON));
        Assert.assertTrue(stopGone, "Stop button is still present - the request has not finished generating");

        Log.info("  PASS: request completed - Request ID {}", matcher.group(1));
        return matcher.group(1);
    }

    private Path awaitAndValidateDownloadedZip(Instant beforeClick, String requestId) {
        try {
            Path downloadDir = OutputFileWorkflowManager.resolveIncomingDownloadDirectory(ConfigReader.loadConfig());

            Path file = DownloadFileHelper.waitForNewFile(downloadDir, DOWNLOAD_FILE_NAME_PART,
                    DOWNLOAD_TIMEOUT_SECONDS, DOWNLOAD_POLL_MILLIS, beforeClick);
            Assert.assertNotNull(file, "Download did not complete: no file containing '" + DOWNLOAD_FILE_NAME_PART
                    + "' modified after " + beforeClick + " appeared in " + downloadDir + " within " + DOWNLOAD_TIMEOUT_SECONDS + "s");

            Assert.assertTrue(file.getFileName().toString().contains(requestId),
                    "Downloaded file '" + file.getFileName() + "' is not named after Request ID " + requestId);

            ZipContentValidator.assertValidNonEmptyZip(file);
            Log.info("RESULT: Request ID {} - downloaded {} ({} KB)", requestId, file.getFileName(), DownloadFileHelper.sizeInKb(file));
            return file;

        } catch (InterruptedException e) {
            // Catching InterruptedException clears the flag - restore it for whoever is shutting us down.
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while waiting for the download", e);
        } catch (IOException e) {
            throw new RuntimeException("Failed while checking for the downloaded file", e);
        }
    }

    // ── Continue dialog ──────────────────────────────────────────────────────

    public void clickContinueYes() {
        step("Answer YES to 'continue with " + WORKFLOW_NAME + "?'");
        guardedRun(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            checkText("Continue prompt", CONTINUE_CONFIRMATION_TEXT, driver.findElement(CONTINUE_CONFIRMATION).getText());
            continueDialog.clickYes(CONTINUE_YES, WORKFLOW_NAME);

            // Wait for the EFFECT: the instruction prompt reappearing proves the workflow is ready.
            waitVisible(APP_NUMBERS_INSTRUCTION);
            Log.info("RESULT: chat is ready for the next request");
        });
    }

    public void clickContinueNo() {
        step("Answer NO to 'continue with " + WORKFLOW_NAME + "?'");
        guardedRun(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            continueDialog.clickNo(CONTINUE_NO, WORKFLOW_NAME);

            waitVisible(WORKFLOW_EXITED_MESSAGE);
            Log.info("RESULT: workflow exited, the chat is back at its default prompt");
        });
    }

    // ── Log helpers (same STEP / Expected / Actual / PASS / RESULT format as the Patent File Wrapper page) ──

    private String currentStep = "";
    private boolean failLineLogged = false;
    private boolean resultLineLogged = false;

    private void step(String description) {
        currentStep = description;
        failLineLogged = false;
        resultLineLogged = false;
        Log.info("STEP: {}", description);
    }

    // Logs Expected / Actual on two short lines, then asserts (ignoring stray whitespace).
    private void checkText(String what, String expected, String actual) {
        String expectedText = expected.replaceAll("\\s+", " ").trim();
        String actualText = actual.replaceAll("\\s+", " ").trim();
        Log.info("  Expected: {}", expectedText);
        Log.info("  Actual:   {}", actualText);
        if (!actualText.equals(expectedText)) {
            Log.info("  FAIL: {} text does not match", what);
            failLineLogged = true;
        }
        Assert.assertEquals(actualText, expectedText, what + " - text does not match");
        Log.info("  PASS: {} text matches", what);
    }

    // Any failure inside a step gets a FAIL line (unless a check already wrote one) and one RESULT line, then
    // is rethrown unchanged - the test result and its message are not altered.
    private void guardedRun(Runnable body) {
        guarded(() -> {
            body.run();
            return null;
        });
    }

    private <T> T guarded(Supplier<T> body) {
        try {
            return body.get();
        } catch (RuntimeException | AssertionError e) {
            if (!resultLineLogged) {
                if (!failLineLogged) {
                    String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    Log.info("  FAIL: {}", message.split("\\R", 2)[0].trim());
                }
                Log.info("RESULT: FAILED at step \"{}\"", currentStep);
                resultLineLogged = true;
            }
            throw e;
        }
    }
}

