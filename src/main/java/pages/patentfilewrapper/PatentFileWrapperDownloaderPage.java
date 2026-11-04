package pages.patentfilewrapper;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import pages.BasePage;
import pages.IDSPage.helpers.ContinueDialogHelper;
import pages.IDSPage.helpers.QueryInputHelper;
import pages.IDSPage.helpers.StatusPagePoller;
import utils.Log;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PatentFileWrapperDownloaderPage extends BasePage {

    private static final Duration UI_TIMEOUT = Duration.ofSeconds(30);
    // Chat acknowledgement (completed or submitted) after the output choice is made.
    private static final Duration ACK_TIMEOUT = Duration.ofSeconds(90);

    private static final String WORKFLOW_NAME = "Patent File Wrapper Downloader";
    private static final String TASK_TYPE = "File Wrapper";
    private static final String SUBTASK = "Patent File Wrapper Download";

    private static final String APP_NUMBER_PROMPT_TEXT =
            "Please enter the application numbers separated by new line. (upto 10 application numbers)";
    private static final String OUTPUT_PROMPT_TEXT = "How would you like the output for each application number?";
    private static final String CONTINUE_CONFIRMATION_TEXT = "Would you like to continue with " + WORKFLOW_NAME + "?";

    private static final String COLLATED_LABEL = "Collated file";
    private static final String INDIVIDUAL_LABEL = "Individual file(s)";

    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("ID\\s*(\\d+)");

    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijklmnopqrstuvwxyz";

    // Top-level sidebar item (not inside the IDS dropdown). First DOM match is the menu entry - once selected,
    // the same label is also the user's chat bubble.
    private static final By MENU_ITEM = By.xpath("(//*[normalize-space(text())='" + WORKFLOW_NAME + "'])[1]");

    private static final String MAX_NUMBERS_POPUP_TEXT =
            "Please input a max. of 10 application numbers. Please limit the input and try again";
    private static final By MAX_NUMBERS_POPUP = By.xpath(
            "(//*[contains(text(),'Please input a max. of 10 application numbers')])[last()]");

    private static final By ALL_APP_NUMBER_PROMPTS = By.xpath(
            "//*[contains(text(),'Please enter the application numbers separated by new line')]");
    private static final By ALL_OUTPUT_PROMPTS = By.xpath(
            "//*[contains(text(),'How would you like the output for each application number')]");

    // Chat renders the button label in either case, so compare case-insensitively.
    private static final By COLLATED_BUTTON = outputButton("collated file");
    private static final By INDIVIDUAL_BUTTON = outputButton("individual file");

    private static final String COMPLETED_XPATH =
            "//*[contains(text(),'Your task with Request ID') and contains(text(),'has been completed')]";
    private static final String SUBMITTED_XPATH = "//*[contains(text(),'is now submitted')]";
    // Union is returned in document order, so the last match is always the newest acknowledgement.
    private static final By ALL_ACKNOWLEDGEMENTS = By.xpath(COMPLETED_XPATH + " | " + SUBMITTED_XPATH);
    private static final By COMPLETED_DOWNLOAD_LINK = By.xpath(
            "(" + COMPLETED_XPATH + "//a[normalize-space()='Download'])[last()]");
    private static final By STATUS_LINK = By.xpath(
            "(" + SUBMITTED_XPATH + "//*[normalize-space()='click here'])[last()]");

    private static final String CONTINUE_ANCHOR = "//*[contains(text(),'Would you like to continue with " + WORKFLOW_NAME + "')]";
    private static final By CONTINUE_CONFIRMATION = By.xpath("(" + CONTINUE_ANCHOR + ")[last()]");
    private static final By CONTINUE_NO = By.xpath(
            "(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='NO' or normalize-space()='No'])[last()]");
    private static final By WORKFLOW_EXITED_MESSAGE = By.xpath(
            "(//*[contains(text(),'Enter your query or select a task to get started')])[last()]");
    private static final By CONTINUE_YES = By.xpath(
            "(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='YES' or normalize-space()='Yes'])[last()]");

    public enum Output { COLLATED, INDIVIDUAL }

    public enum CompletionPath { CHAT, TRACK_TASK }

    /** What a completed request produced: a file, error lines for numbers that were not available, or both. */
    public static final class Result {
        public final String requestId;
        public final CompletionPath path;
        public final boolean downloaded;
        public final boolean stillPending;
        public final List<String> errors;

        Result(String requestId, CompletionPath path, boolean downloaded, boolean stillPending, List<String> errors) {
            this.requestId = requestId;
            this.path = path;
            this.downloaded = downloaded;
            this.stillPending = stillPending;
            this.errors = errors;
        }
    }

    private final QueryInputHelper queryInput;
    private final ContinueDialogHelper continueDialog;
    private final StatusPagePoller statusPagePoller;

    private int acknowledgementBaseline = 0;
    private List<String> lastSubmittedAppNumbers = List.of();
    private final List<String> requestIds = new ArrayList<>();

    public PatentFileWrapperDownloaderPage(WebDriver driver) {
        super(driver);
        this.queryInput = new QueryInputHelper(driver);
        this.continueDialog = new ContinueDialogHelper(driver);
        this.statusPagePoller = new StatusPagePoller(driver, TASK_TYPE, SUBTASK);
    }

    private static final String SUBMITTED_MESSAGE_FORMAT =
            "Your request with ID %s is now submitted. You can click here to view its current status. "
                    + "Once completed, you will also receive a notification in your inbox.";

    private static By outputButton(String labelLowercase) {
        return By.xpath("(//button[contains(translate(normalize-space(.),'" + UPPER + "','" + LOWER + "'),'"
                + labelLowercase + "')])[last()]");
    }

    // ── Selecting the workflow ───────────────────────────────────────────────

    public void selectWorkflow() {
        guardedRun(this::selectWorkflowImpl);
    }

    private void selectWorkflowImpl() {
        step("Select '" + WORKFLOW_NAME + "' from the side menu");
        safeClick(MENU_ITEM);
        Log.info("  Clicked the menu item");
    }

    public int appNumberPromptCount() {
        return driver.findElements(ALL_APP_NUMBER_PROMPTS).size();
    }

    public void verifyNewAppNumberPrompt(int previousCount) {
        guardedRun(() -> verifyNewAppNumberPromptImpl(previousCount));
    }

    private void verifyNewAppNumberPromptImpl(int previousCount) {
        step("Check the bot asks for application numbers");
        awaitNewMessage(ALL_APP_NUMBER_PROMPTS, previousCount, "application-numbers prompt");
        List<WebElement> prompts = driver.findElements(ALL_APP_NUMBER_PROMPTS);
        checkText("Application-numbers prompt", APP_NUMBER_PROMPT_TEXT, prompts.get(prompts.size() - 1).getText());
    }

    // ── Submitting ───────────────────────────────────────────────────────────

    public void submitApplicationNumbers(List<String> appNumbers) {
        guardedRun(() -> submitApplicationNumbersImpl(appNumbers));
    }

    private void submitApplicationNumbersImpl(List<String> appNumbers) {
        Assert.assertFalse(appNumbers.isEmpty(), "At least one application number is required");
        step("Submit " + appNumbers.size() + " application number(s): " + String.join(", ", appNumbers));
        int outputPromptsBefore = driver.findElements(ALL_OUTPUT_PROMPTS).size();
        queryInput.enterQuery(String.join("\n", appNumbers));
        queryInput.clickSubmitButton();
        lastSubmittedAppNumbers = List.copyOf(appNumbers);

        awaitNewMessage(ALL_OUTPUT_PROMPTS, outputPromptsBefore, "output-choice prompt");
        List<WebElement> prompts = driver.findElements(ALL_OUTPUT_PROMPTS);
        checkText("Output-choice prompt", OUTPUT_PROMPT_TEXT, prompts.get(prompts.size() - 1).getText());
    }

    /** Submits more numbers than allowed and verifies the max-10 error pop-up, with the flow not advancing to the output choice. */
    public void submitTooManyAndVerifyRejected(List<String> appNumbers) {
        guardedRun(() -> submitTooManyAndVerifyRejectedImpl(appNumbers));
    }

    /** Submits more numbers than allowed and verifies the max-10 error pop-up, with the flow not advancing to the output choice. */
    private void submitTooManyAndVerifyRejectedImpl(List<String> appNumbers) {
        step("Submit " + appNumbers.size() + " application numbers (the limit is 10): " + String.join(", ", appNumbers));
        int outputPromptsBefore = driver.findElements(ALL_OUTPUT_PROMPTS).size();
        queryInput.enterQuery(String.join("\n", appNumbers));
        queryInput.clickSubmitButton();

        WebElement popup;
        try {
            popup = new WebDriverWait(driver, UI_TIMEOUT)
                    .until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(MAX_NUMBERS_POPUP));
        } catch (TimeoutException e) {
            failReported("no error pop-up appeared within " + UI_TIMEOUT.getSeconds() + " seconds");
            throw new TimeoutException("Expected an error pop-up after submitting " + appNumbers.size()
                    + " application numbers, but none appeared", e);
        }
        checkText("Error pop-up", MAX_NUMBERS_POPUP_TEXT, popup.getText());

        int outputPromptsAfter = driver.findElements(ALL_OUTPUT_PROMPTS).size();
        if (outputPromptsAfter != outputPromptsBefore) {
            failReported("the chat moved on to the output choice even though " + appNumbers.size() + " numbers were submitted");
        }
        Assert.assertEquals(outputPromptsAfter, outputPromptsBefore,
                "The output-choice prompt appeared even though " + appNumbers.size() + " numbers were submitted");
        Log.info("  PASS: the chat did not move on to the output choice");

        try {
            new WebDriverWait(driver, UI_TIMEOUT)
                    .until(org.openqa.selenium.support.ui.ExpectedConditions.invisibilityOfElementLocated(MAX_NUMBERS_POPUP));
        } catch (TimeoutException e) {
            failReported("the error pop-up is still showing after " + UI_TIMEOUT.getSeconds() + " seconds");
            throw new TimeoutException("Error pop-up is still showing after " + UI_TIMEOUT.getSeconds() + "s", e);
        }
        Log.info("  PASS: error pop-up closed");
        Log.info("RESULT: {} application numbers were rejected, as expected", appNumbers.size());
    }

    public void chooseOutput(Output output) {
        guardedRun(() -> chooseOutputImpl(output));
    }

    private void chooseOutputImpl(Output output) {
        step("Choose the output type: " + (output == Output.COLLATED ? COLLATED_LABEL : INDIVIDUAL_LABEL));
        verifyOutputButtonLabels();
        acknowledgementBaseline = driver.findElements(ALL_ACKNOWLEDGEMENTS).size();
        safeClick(output == Output.COLLATED ? COLLATED_BUTTON : INDIVIDUAL_BUTTON);
        Log.info("  Clicked '{}'", output == Output.COLLATED ? COLLATED_LABEL : INDIVIDUAL_LABEL);
    }

    // The labels render upper-case on screen, so compare ignoring case.
    private void verifyOutputButtonLabels() {
        checkText("Collated button label", COLLATED_LABEL.toLowerCase(), driver.findElement(COLLATED_BUTTON).getText().toLowerCase());
        checkText("Individual button label", INDIVIDUAL_LABEL.toLowerCase(), driver.findElement(INDIVIDUAL_BUTTON).getText().toLowerCase());
    }

    // ── Completion + download ────────────────────────────────────────────────

    public Result awaitCompletion() {
        return guarded(this::awaitCompletionImpl);
    }

    /**
     * Waits for the new acknowledgement and takes whichever route the app offers: a Download link right in the
     * chat, or "click here" to Track Task where the row is checked (one refresh if Pending). A Success row may
     * carry a file, error lines ("... is not available"), or both - see {@link Result}.
     */
    private Result awaitCompletionImpl() {
        step("Wait for the request to be acknowledged in the chat");
        WebElement ack = awaitNewMessage(ALL_ACKNOWLEDGEMENTS, acknowledgementBaseline, "completed/submitted message");
        String text = ack.getText();

        Matcher matcher = REQUEST_ID_PATTERN.matcher(text);
        Assert.assertTrue(matcher.find(), "Could not read a Request ID from the acknowledgement: " + text);
        String requestId = matcher.group(1);
        requestIds.add(requestId);

        if (text.contains("is now submitted")) {
            checkText("Submitted message (Request ID " + requestId + ")", String.format(SUBMITTED_MESSAGE_FORMAT, requestId), text);
            step("Open Track Task via 'click here' and check Request ID " + requestId);
            StatusPagePoller.StatusFlowResult flow =
                    statusPagePoller.followStatusFlowAndDownloadOrCollectErrors(STATUS_LINK, requestId);
            verifyErrorsNameSubmittedNumbers(flow.errors);
            Log.info("RESULT: Request ID {} - {}", requestId, describe(flow.downloaded, flow.stillPending, flow.errors));
            return new Result(requestId, CompletionPath.TRACK_TASK, flow.downloaded, flow.stillPending, flow.errors);
        }

        Log.info("  Request ID {} finished right in the chat - downloading from the chat link", requestId);
        statusPagePoller.downloadFromCompletedMessage(COMPLETED_DOWNLOAD_LINK, requestId);
        Log.info("RESULT: Request ID {} - {}", requestId, describe(true, false, List.of()));
        return new Result(requestId, CompletionPath.CHAT, true, false, List.of());
    }

    private static String describe(boolean downloaded, boolean stillPending, List<String> errors) {
        if (stillPending) {
            return "still Pending after one refresh, so no file was downloaded";
        }
        String file = downloaded ? "file downloaded" : "no file";
        return errors.isEmpty() ? file : file + ", app reported: " + errors;
    }

    // An "X is not available" line must be about a number we actually submitted.
    private void verifyErrorsNameSubmittedNumbers(List<String> errors) {
        for (String error : errors) {
            String digits = error.replaceAll("\\D", "");
            boolean namesSubmitted = lastSubmittedAppNumbers.stream()
                    .map(n -> n.replaceAll("\\D", ""))
                    .anyMatch(digits::contains);
            if (!namesSubmitted) {
                failReported("error '" + error + "' does not refer to any number we submitted");
            }
            Assert.assertTrue(namesSubmitted,
                    "Error line '" + error + "' does not refer to any submitted application number " + lastSubmittedAppNumbers);
            Log.info("  PASS: error '{}' refers to a number we submitted", error);
        }
    }

    // ── Continue dialog ──────────────────────────────────────────────────────

    public void clickContinueYes() {
        guardedRun(this::clickContinueYesImpl);
    }

    private void clickContinueYesImpl() {
        step("Answer YES to 'continue with " + WORKFLOW_NAME + "?'");
        continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
        checkText("Continue prompt", CONTINUE_CONFIRMATION_TEXT, driver.findElement(CONTINUE_CONFIRMATION).getText());
        int before = appNumberPromptCount();

        continueDialog.clickYes(CONTINUE_YES, WORKFLOW_NAME);

        verifyNewAppNumberPrompt(before);
        Log.info("RESULT: chat is ready for the next request");
    }

    public void clickContinueNo() {
        guardedRun(this::clickContinueNoImpl);
    }

    private void clickContinueNoImpl() {
        step("Answer NO to 'continue with " + WORKFLOW_NAME + "?'");
        continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
        continueDialog.clickNo(CONTINUE_NO, WORKFLOW_NAME);
        continueDialog.waitUntilNoButtonDisabled(CONTINUE_NO, WORKFLOW_NAME);

        waitVisible(WORKFLOW_EXITED_MESSAGE);
        Log.info("RESULT: workflow exited, the chat is back at its default prompt");
    }

    public List<String> submittedRequestIds() {
        return List.copyOf(requestIds);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private String currentStep = "";
    private boolean failLineLogged = false;
    private boolean resultLineLogged = false;

    private void step(String description) {
        currentStep = description;
        failLineLogged = false;
        resultLineLogged = false;
        Log.info("STEP: {}", description);
    }

    private void failReported(String reason) {
        Log.info("  FAIL: {}", reason);
        failLineLogged = true;
    }

    // Logs Expected / Actual on two short lines, then asserts (ignoring stray whitespace).
    private void checkText(String what, String expected, String actual) {
        String expectedText = expected.replaceAll("\\s+", " ").trim();
        String actualText = actual.replaceAll("\\s+", " ").trim();
        Log.info("  Expected: {}", expectedText);
        Log.info("  Actual:   {}", actualText);
        if (!actualText.equals(expectedText)) {
            failReported(what + " text does not match");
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
                    Log.info("  FAIL: {}", firstLine(e));
                }
                Log.info("RESULT: FAILED at step \"{}\"", currentStep);
                resultLineLogged = true;
            }
            throw e;
        }
    }

    private static String firstLine(Throwable e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return message.split("\\R", 2)[0].trim();
    }

    private WebElement awaitNewMessage(By locator, int previousCount, String what) {
        Duration timeout = locator == ALL_ACKNOWLEDGEMENTS ? ACK_TIMEOUT : UI_TIMEOUT;
        try {
            return new WebDriverWait(driver, timeout).until(d -> {
                List<WebElement> found = d.findElements(locator);
                if (found.size() <= previousCount) {
                    return null;
                }
                WebElement last = found.get(found.size() - 1);
                return last.isDisplayed() ? last : null;
            });
        } catch (TimeoutException e) {
            failReported("no new " + what + " appeared within " + timeout.getSeconds() + " seconds");
            throw new TimeoutException("No NEW " + what + " appeared for " + WORKFLOW_NAME + " within "
                    + timeout.getSeconds() + "s (had " + previousCount + " before)", e);
        }
    }
}
