package pages.claimsformatter;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import pages.BasePage;
import pages.IDSPage.helpers.ContinueDialogHelper;
import pages.IDSPage.helpers.DownloadFileHelper;
import pages.IDSPage.helpers.QueryInputHelper;
import utils.ConfigReader;
import utils.Log;
import utils.OutputFileWorkflowManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class ClaimsFormatterPage extends BasePage {

    private static final Duration UI_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration QUICK_PROBE_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration POPUP_DISMISS_TIMEOUT = Duration.ofSeconds(15);

    // The recorded run finished in about 4s; the ceiling leaves room for slower documents.
    private static final Duration BACKEND_TIMEOUT = Duration.ofSeconds(90);

    private static final int DOWNLOAD_TIMEOUT_SECONDS = 30;
    private static final long DOWNLOAD_POLL_MILLIS = 1000L;
    private static final long CLOCK_SKEW_SLACK_SECONDS = 1L;

    private static final String WORKFLOW_NAME = "Claims Formatter";
    private static final String QUERY_PLACEHOLDER = "Enter your query or select a task to get started";

    // Exact live wording, taken from the recorded run. The apostrophe in "you'd" is a curly one.
    private static final String UPLOAD_PROMPT_TEXT = "Please upload the Claims DOCX file you’d like me to format. (Maximum: 1 File)";
    private static final String UPLOAD_PROMPT_ANCHOR_TEXT = "Please upload the Claims DOCX file";
    private static final String MULTI_FILE_ERROR_TEXT = "Please upload only one DOCX file.";
    private static final String CONTINUE_CONFIRMATION_TEXT = "Would you like to continue with " + WORKFLOW_NAME + "?";

    // Downloads arrive as cleaned_claims-<RequestID>.docx
    private static final String DOWNLOAD_FILE_TYPE = ".docx";
    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("Request ID\\s*(\\d+)");

    // Sidebar item is the first match in the DOM - once selected, the same label is also the user's chat bubble.
    private static final By MENU_ITEM = By.xpath("(//*[normalize-space(text())='" + WORKFLOW_NAME + "'])[1]");

    private static final By ALL_UPLOAD_PROMPTS = By.xpath("//*[contains(text(),'" + UPLOAD_PROMPT_ANCHOR_TEXT + "')]");

    private static final By FILE_INPUT = By.cssSelector("input[type='file']");
    private static final By ALL_ATTACHED_FILE_BUBBLES = By.xpath("//*[contains(text(),'file attached')]");

    // Attached-file chips in the composer, each with a remove (x) control.
    private static final By CHIP_REMOVE_CONTROLS = By.xpath(
            "//*[name()='svg' and (@data-testid='CancelIcon' or @data-testid='CloseIcon')]"
                    + " | //button[normalize-space()='×' or normalize-space()='x' or normalize-space()='X']");

    private static final By ALL_COMPLETED_MESSAGES = By.xpath(
            "//p[contains(text(),'Your task with Request ID') and contains(text(),'has been completed')]");
    private static final By COMPLETED_DOWNLOAD_LINK = By.xpath(
            "(//p[contains(.,'Request ID') and contains(.,'has been completed')]//a[normalize-space()='Download'])[last()]");

    // The send/stop icons swap in the same slot, so "stop is gone" == "generation done".
    private static final By STOP_BUTTON = By.xpath("//*[name()='svg' and @data-testid='StopCircleOutlinedIcon']");

    private static final By MULTI_FILE_ERROR = By.xpath("//*[contains(text(),'Please upload only one DOCX file')]");
    private static final By MULTI_FILE_ERROR_ACTION = By.xpath(
            "(//*[contains(text(),'Please upload only one DOCX file')]"
                    + "/ancestor::*[@role='dialog' or @role='alert' or contains(@class,'Modal') or contains(@class,'Snackbar')][1]"
                    + "//button)[last()]");

    private static final String CONTINUE_ANCHOR = "//*[contains(text(),'Would you like to continue with " + WORKFLOW_NAME + "')]";
    private static final By CONTINUE_CONFIRMATION = By.xpath("(" + CONTINUE_ANCHOR + ")[last()]");
    private static final By CONTINUE_YES = By.xpath(
            "(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='YES' or normalize-space()='Yes'])[last()]");
    private static final By CONTINUE_NO = By.xpath(
            "(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='NO' or normalize-space()='No'])[last()]");

    private static final By WORKFLOW_EXITED_MESSAGE = By.xpath("(//*[contains(text(),'" + QUERY_PLACEHOLDER + "')])[last()]");

    private final QueryInputHelper queryInput;
    private final ContinueDialogHelper continueDialog;

    private int attachedBubbleBaseline = 0;
    private int completedMessageBaseline = 0;
    private final List<String> requestIds = new ArrayList<>();

    public ClaimsFormatterPage(WebDriver driver) {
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

    public int uploadPromptCount() {
        return driver.findElements(ALL_UPLOAD_PROMPTS).size();
    }

    public void verifyNewUploadPrompt(int previousCount) {
        step("Check the bot asks for the Claims DOCX file");
        guardedRun(() -> checkNewUploadPrompt(previousCount));
    }

    private void checkNewUploadPrompt(int previousCount) {
        try {
            new WebDriverWait(driver, UI_TIMEOUT).until(d -> d.findElements(ALL_UPLOAD_PROMPTS).size() > previousCount);
        } catch (TimeoutException e) {
            throw new TimeoutException("No NEW upload prompt appeared for " + WORKFLOW_NAME
                    + " - still showing the " + previousCount + " from earlier turns", e);
        }
        List<WebElement> prompts = driver.findElements(ALL_UPLOAD_PROMPTS);
        String text = prompts.get(prompts.size() - 1).getText();
        checkText("Upload prompt", UPLOAD_PROMPT_TEXT, text);
    }

    public void baselineExistingState() {
        attachedBubbleBaseline = driver.findElements(ALL_ATTACHED_FILE_BUBBLES).size();
        completedMessageBaseline = driver.findElements(ALL_COMPLETED_MESSAGES).size();
        Log.debug("Baselined transcript - {} 'file attached' bubble(s), {} 'completed' message(s)",
                attachedBubbleBaseline, completedMessageBaseline);
    }

    // ── Upload ───────────────────────────────────────────────────────────────

    /** Attaches one file via the hidden input and submits it. */
    public void uploadAndSubmit(Path file) {
        step("Upload 1 file: " + file.getFileName());
        guardedRun(() -> {
            baselineExistingState();
            attach(file);
            queryInput.clickSubmitButton();
            Log.info("  Submitted the query");
            verifyFileAttachedBubble(file.getFileName().toString());
        });
    }

    /**
     * Attaches several files in one go (the picker accepts multiple selection) and submits.
     * The app is expected to reject this - see {@link #verifyMultiFileRejectedAndDismiss()}.
     */
    public void attachMultipleAndSubmit(List<Path> files) {
        step("Submit " + files.size() + " files in one go (the limit is 1): "
                + files.stream().map(f -> f.getFileName().toString()).collect(Collectors.joining(", ")));
        guardedRun(() -> doAttachMultipleAndSubmit(files));
    }

    private void doAttachMultipleAndSubmit(List<Path> files) {
        baselineExistingState();
        WebElement input = fileInput();
        Log.debug("File input 'multiple' attribute: [{}]", input.getDomAttribute("multiple"));

        String joined = files.stream()
                .map(f -> f.toAbsolutePath().toString())
                .collect(Collectors.joining("\n"));
        input.sendKeys(joined);
        Log.info("  Attached {} files in one selection", files.size());

        queryInput.clickSubmitButton();
        Log.info("  Submitted the query");
    }

    private void attach(Path file) {
        Assert.assertTrue(Files.isRegularFile(file), "Fixture is missing: " + file);
        fileInput().sendKeys(file.toAbsolutePath().toString());
        Log.info("  Attached file: {}", file.getFileName());
    }

    // The hidden input is <input type=file multiple> and keeps its previous selection even after the
    // chips are removed, so a later single-file attach would silently re-submit the old files too.
    private WebElement fileInput() {
        WebElement input = new WebDriverWait(driver, UI_TIMEOUT)
                .until(ExpectedConditions.presenceOfElementLocated(FILE_INPUT));
        ((JavascriptExecutor) driver).executeScript("arguments[0].value = '';", input);
        return input;
    }

    private void verifyFileAttachedBubble(String fileName) {
        try {
            new WebDriverWait(driver, UI_TIMEOUT)
                    .until(d -> d.findElements(ALL_ATTACHED_FILE_BUBBLES).size() > attachedBubbleBaseline);
        } catch (TimeoutException e) {
            throw new TimeoutException("No NEW 'file attached' bubble appeared after uploading " + fileName, e);
        }
        List<WebElement> bubbles = driver.findElements(ALL_ATTACHED_FILE_BUBBLES);
        WebElement bubble = bubbles.get(bubbles.size() - 1);
        String bubbleText = bubble.findElement(By.xpath("./ancestor::*[self::div or self::p][1]")).getText();
        Log.debug("Attached bubble text: [{}]", bubbleText.replace("\n", " | "));

        Assert.assertTrue(bubbleText.contains("1 file attached"),
                "Attached-file bubble should read '1 file attached'. Actual: " + bubbleText);
        // The chat strips whitespace from file names in the bubble ("Claim formatter -x.docx" -> "Claimformatter-x.docx").
        Assert.assertTrue(stripWhitespace(bubbleText).contains(stripWhitespace(fileName)),
                "Attached-file bubble does not contain '" + fileName + "' (ignoring whitespace). Actual: " + bubbleText);
        Log.info("  PASS: '{}' attached and shown in the chat", fileName);
    }

    // ── Multi-file rejection ─────────────────────────────────────────────────

    public void verifyMultiFileRejectedAndDismiss() {
        step("Check the bot rejects the multi-file submission");
        guardedRun(this::checkMultiFileRejectedAndDismiss);
    }

    private void checkMultiFileRejectedAndDismiss() {
        WebElement error;
        try {
            error = new WebDriverWait(driver, UI_TIMEOUT)
                    .until(ExpectedConditions.visibilityOfElementLocated(MULTI_FILE_ERROR));
        } catch (TimeoutException e) {
            throw new TimeoutException("Expected the '" + MULTI_FILE_ERROR_TEXT + "' popup after submitting two files, but none appeared", e);
        }
        checkText("Error pop-up", MULTI_FILE_ERROR_TEXT, error.getText());

        Assert.assertEquals(driver.findElements(ALL_COMPLETED_MESSAGES).size(), completedMessageBaseline,
                "A request completed even though two files were submitted");
        Log.info("  PASS: no request was created for the rejected submission");

        dismissErrorPopup();
        clearAttachedFiles();
        Log.info("RESULT: {} files were rejected, as expected", 2);
    }

    // Popups here are either a dialog with a button or a self-closing toast - handle both.
    private void dismissErrorPopup() {
        try {
            WebElement action = new WebDriverWait(driver, QUICK_PROBE_TIMEOUT)
                    .until(ExpectedConditions.elementToBeClickable(MULTI_FILE_ERROR_ACTION));
            Log.info("  Dismissing the error pop-up via its '{}' button", action.getText());
            safeClick(action);
        } catch (TimeoutException e) {
            Log.info("  Error pop-up has no button - waiting for it to close on its own");
        }
        try {
            new WebDriverWait(driver, POPUP_DISMISS_TIMEOUT)
                    .until(ExpectedConditions.invisibilityOfElementLocated(MULTI_FILE_ERROR));
        } catch (TimeoutException e) {
            throw new TimeoutException("Multi-file error popup is still showing after " + POPUP_DISMISS_TIMEOUT.getSeconds() + "s", e);
        }
        Log.info("  PASS: error pop-up closed");
    }

    // Leftover chips would make the next single-file upload a two-file one.
    private void clearAttachedFiles() {
        int removed = 0;
        List<WebElement> controls = driver.findElements(CHIP_REMOVE_CONTROLS);
        while (!controls.isEmpty() && removed < 10) {
            safeClick(controls.get(0));
            removed++;
            controls = driver.findElements(CHIP_REMOVE_CONTROLS);
        }
        Log.info("  Removed {} leftover attached-file chip(s) from the composer", removed);
    }

    // ── Completion + download ────────────────────────────────────────────────

    public String awaitCompletionAndDownload(Path uploaded) {
        step("Wait for the request to complete and download the result for " + uploaded.getFileName());
        return guarded(() -> completeAndDownload(uploaded));
    }

    private String completeAndDownload(Path uploaded) {
        String requestId = awaitNewCompletion();
        requestIds.add(requestId);

        Instant beforeClick = Instant.now().minusSeconds(CLOCK_SKEW_SLACK_SECONDS);
        safeClick(COMPLETED_DOWNLOAD_LINK);
        Log.info("  Clicked the Download link for Request ID {}", requestId);

        Path file = awaitDownloadedFile(requestId, beforeClick);
        Log.info("RESULT: Request ID {} - downloaded {} ({} KB) for {}",
                requestId, file.getFileName(), DownloadFileHelper.sizeInKb(file), uploaded.getFileName());
        return requestId;
    }

    private String awaitNewCompletion() {
        long start = System.currentTimeMillis();
        WebElement message;
        try {
            message = new WebDriverWait(driver, BACKEND_TIMEOUT).until(d -> {
                List<WebElement> completed = d.findElements(ALL_COMPLETED_MESSAGES);
                if (completed.size() <= completedMessageBaseline) {
                    return null;
                }
                WebElement last = completed.get(completed.size() - 1);
                return last.isDisplayed() ? last : null;
            });
        } catch (TimeoutException e) {
            throw new TimeoutException("Timed out after " + BACKEND_TIMEOUT.getSeconds()
                    + "s waiting for a NEW 'has been completed' message for " + WORKFLOW_NAME, e);
        }

        String text = message.getText();
        Log.info("  Backend completed the request in {}s", (System.currentTimeMillis() - start) / 1000);

        Matcher matcher = REQUEST_ID_PATTERN.matcher(text);
        Assert.assertTrue(matcher.find(), "Could not read a Request ID from the completion message: " + text);
        String requestId = matcher.group(1);
        checkText("Completed message (Request ID " + requestId + ")",
                "Your task with Request ID " + requestId + " has been completed You can download the file using the following link: "
                        + "Download. An email notification has also been sent for your reference.",
                text);

        boolean stopGone = new WebDriverWait(driver, UI_TIMEOUT)
                .until(ExpectedConditions.invisibilityOfElementLocated(STOP_BUTTON));
        Assert.assertTrue(stopGone, "Stop button is still present - the request has not finished generating");

        completedMessageBaseline = driver.findElements(ALL_COMPLETED_MESSAGES).size();
        return requestId;
    }

    private Path awaitDownloadedFile(String requestId, Instant after) {
        try {
            Path downloadDir = OutputFileWorkflowManager.resolveIncomingDownloadDirectory(ConfigReader.loadConfig());
            Path file = DownloadFileHelper.waitForNewFile(downloadDir, requestId, DOWNLOAD_TIMEOUT_SECONDS,
                    DOWNLOAD_POLL_MILLIS, after);
            Assert.assertNotNull(file, "Download did not complete for Request ID " + requestId
                    + ": no new file containing the Request ID appeared in " + downloadDir
                    + " within " + DOWNLOAD_TIMEOUT_SECONDS + "s");

            String fileName = file.getFileName().toString();
            Assert.assertTrue(fileName.matches("cleaned_claims-" + requestId + Pattern.quote(DOWNLOAD_FILE_TYPE)),
                    "Downloaded file '" + fileName + "' does not match cleaned_claims-{RequestID}" + DOWNLOAD_FILE_TYPE);
            Assert.assertTrue(Files.size(file) > 0, "Downloaded file is empty: " + file);
            return file;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while waiting for the " + WORKFLOW_NAME + " download", e);
        } catch (IOException e) {
            throw new RuntimeException("Failed while checking for the downloaded file for Request ID " + requestId, e);
        }
    }

    public List<String> submittedRequestIds() {
        return List.copyOf(requestIds);
    }

    // ── Continue dialog ──────────────────────────────────────────────────────

    public void clickContinueYes() {
        step("Answer YES to 'continue with " + WORKFLOW_NAME + "?'");
        int before = guarded(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            checkText("Continue prompt", CONTINUE_CONFIRMATION_TEXT, driver.findElement(CONTINUE_CONFIRMATION).getText());
            int count = uploadPromptCount();
            continueDialog.clickYes(CONTINUE_YES, WORKFLOW_NAME);
            return count;
        });

        // YES goes straight back to the upload prompt (no extra question in between).
        verifyNewUploadPrompt(before);
        Log.info("RESULT: chat is ready for the next file");
    }

    public void clickContinueNo() {
        step("Answer NO to 'continue with " + WORKFLOW_NAME + "?'");
        guardedRun(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            continueDialog.clickNo(CONTINUE_NO, WORKFLOW_NAME);
            continueDialog.waitUntilNoButtonDisabled(CONTINUE_NO, WORKFLOW_NAME);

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

    private static String stripWhitespace(String s) {
        return s.replaceAll("\\s+", "");
    }
}
