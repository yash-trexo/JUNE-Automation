package pages.oashelldraft;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import pages.BasePage;
import pages.IDSPage.helpers.*;
import pages.oashelldraft.helpers.OAShellZipValidator;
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

public class OAShellDraftPage extends BasePage {

    private static final Duration UI_TIMEOUT = Duration.ofSeconds(28);

    // Accommodates slower live file-wrapper retrieval from external USPTO endpoints
    private static final Duration BACKEND_TIMEOUT = Duration.ofSeconds(180);

    // GENERATE WITHOUT CLAIMS ends one of two ways inside this window: the chat shows the Download link,
    // or it shows "is now submitted" and the result is picked up from the status page.
    private static final Duration RESULT_TIMEOUT = Duration.ofSeconds(90);

    private static final int DOWNLOAD_TIMEOUT_SECONDS = 60;
    private static final long DOWNLOAD_POLL_MILLIS = 1000L;
    private static final long CLOCK_SKEW_SLACK_SECONDS = 1L;

    private static final String WORKFLOW_NAME = "OA Shell Draft";
    // The status-page row for this workflow shows Task Type "OA Shell Draft" and Subtask "N/A".
    private static final String STATUS_PAGE_SUBTASK = "N/A";
    private static final String DOWNLOAD_FILE_NAME_PART = "Office_Action_Documents";
    private static final String QUERY_PLACEHOLDER = "Enter your query or select a task to get started";

    // Exact live wording, taken from the recorded runs.
    private static final String APP_NUMBER_INSTRUCTION_TEXT = "Please enter the application number.";
    private static final String FILES_RETRIEVED_TEXT = "Files are successfully retrieved for the provided application number.";
    private static final String CLAIMS_PROMPT_TEXT = "Would you like to upload a claims DOCX file?";
    private static final String CONTINUE_CONFIRMATION_TEXT = "Would you like to continue with " + WORKFLOW_NAME + "?";

    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("Request ID\\s*(\\d+)");
    private static final Pattern SUBMITTED_ID_PATTERN = Pattern.compile("Your request with ID\\s*(\\d+)\\s*is now submitted");

    // The menu item is the first match in the DOM - once selected, the same label also appears
    // as the user's chat bubble further down the page.
    private static final By MENU_ITEM = By.xpath("(//*[normalize-space(text())='" + WORKFLOW_NAME + "'])[1]");

    private static final By ALL_APP_NUMBER_INSTRUCTIONS = By.xpath("//*[contains(normalize-space(),'Please enter the application number')]");
    private static final By ALL_FILES_RETRIEVED = By.xpath("//*[contains(text(),'Files are successfully retrieved')]");
    private static final By ALL_CLAIMS_PROMPTS = By.xpath("//*[contains(text(),'Would you like to upload a claims DOCX file')]");

    // The button label is upper-cased by CSS in the UI, so the DOM casing is not relied on.
    private static final By GENERATE_WITHOUT_CLAIMS = By.xpath(
            "(//button[translate(normalize-space(),'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ')='GENERATE WITHOUT CLAIMS'])[last()]");

    private static final By FILE_INPUT = By.cssSelector("input[type='file']");
    private static final By ALL_ATTACHED_FILE_BUBBLES = By.xpath("//*[contains(text(),'file attached')]");

    private static final By COMPLETION_MESSAGE = By.xpath("(//p[contains(text(),'Your task with Request ID') and contains(text(),'has been completed')])[last()]");
    private static final By COMPLETED_DOWNLOAD_LINK = By.xpath("(//p[contains(.,'Request ID') and contains(.,'has been completed')]//a)[last()]");

    // Async shape: "Your request with ID N is now submitted. You can click here to view its current status..."
    private static final By ALL_SUBMITTED_MESSAGES = By.xpath("//*[contains(text(),'is now submitted')]");
    private static final By STATUS_LINK = By.xpath("(//*[contains(text(),'is now submitted')]//*[normalize-space()='click here'])[last()]");

    // The send/stop icons swap in the same slot, so "stop is gone" == "generation done".
    private static final By STOP_BUTTON = By.xpath("//*[name()='svg' and @data-testid='StopCircleOutlinedIcon']");

    private static final String CONTINUE_ANCHOR = "//*[contains(text(),'Would you like to continue with " + WORKFLOW_NAME + "')]";
    private static final By CONTINUE_CONFIRMATION = By.xpath("(" + CONTINUE_ANCHOR + ")[last()]");
    // ancestor::div scopes the Yes/No to THIS dialog; [last()] picks the newest one in the transcript.
    private static final By CONTINUE_YES = By.xpath("(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='YES' or normalize-space()='Yes'])[last()]");
    private static final By CONTINUE_NO = By.xpath("(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='NO' or normalize-space()='No'])[last()]");

    private static final By WORKFLOW_EXITED_MESSAGE = By.xpath("(//*[contains(text(),'" + QUERY_PLACEHOLDER + "')])[last()]");

    private final QueryInputHelper queryInput;
    private final ContinueDialogHelper continueDialog;
    private final StatusPagePoller statusPagePoller;

    private String lastKnownCompletionText = "";
    private int attachedBubbleBaseline = 0;
    private int filesRetrievedBaseline = 0;
    private int claimsPromptBaseline = 0;

    public OAShellDraftPage(WebDriver driver) {
        super(driver);
        this.queryInput = new QueryInputHelper(driver);
        this.continueDialog = new ContinueDialogHelper(driver);
        this.statusPagePoller = new StatusPagePoller(driver, WORKFLOW_NAME, STATUS_PAGE_SUBTASK);
    }

    // ── Selecting the workflow ───────────────────────────────────────────────

    public void selectWorkflow() {
        step("Select '" + WORKFLOW_NAME + "' from the side menu");
        guardedRun(() -> {
            waitVisible(MENU_ITEM);
            safeClick(MENU_ITEM);
            Log.info("  Clicked the menu item");
        });
    }

    public int instructionCount() {
        return driver.findElements(ALL_APP_NUMBER_INSTRUCTIONS).size();
    }

    public void verifyApplicationNumberInstruction(int previousCount) {
        step("Check the bot asks for the application number");
        guardedRun(() -> {
            awaitNewMessage(ALL_APP_NUMBER_INSTRUCTIONS, previousCount, "application-number instruction");
            List<WebElement> instructions = driver.findElements(ALL_APP_NUMBER_INSTRUCTIONS);
            WebElement instruction = instructions.get(instructions.size() - 1);
            String actual = instruction.getText().replaceAll("\\s+", " ").trim();
            Assert.assertTrue(actual.contains("Please enter the application number"),
                    "Application-number instruction text does not contain expected snippet. Actual: " + actual);
            Log.pass("Application-number instruction verified: {}", actual);
        });
    }

    public void verifyApplicationNumberInstruction() {
        step("Check the bot asks for the application number");
        guardedRun(() -> {
            WebElement instruction = new WebDriverWait(driver, UI_TIMEOUT).until(d -> lastVisible(ALL_APP_NUMBER_INSTRUCTIONS));
            String actual = instruction.getText().replaceAll("\\s+", " ").trim();
            Assert.assertTrue(actual.contains("Please enter the application number"),
                    "Application-number instruction text does not contain expected snippet. Actual: " + actual);
            Log.pass("Application-number instruction verified: {}", actual);
        });
    }

    // ── Application number -> files retrieved -> claims prompt ───────────────

    public void submitApplicationNumber(String applicationNumber) {
        step("Submit application number: " + applicationNumber);
        guardedRun(() -> doSubmitApplicationNumber(applicationNumber));
    }

    private void doSubmitApplicationNumber(String applicationNumber) {
        // The previous run's messages stay in the transcript - remember how many there are so the
        // next verification waits for NEW ones instead of matching the stale ones instantly.
        filesRetrievedBaseline = driver.findElements(ALL_FILES_RETRIEVED).size();
        claimsPromptBaseline = driver.findElements(ALL_CLAIMS_PROMPTS).size();

        queryInput.enterQuery(applicationNumber);
        queryInput.clickSubmitButton();
        Log.info("  Submitted the query");
    }

    public void verifyFilesRetrievedAndClaimsPrompt() {
        step("Check the files are retrieved and the bot asks about claims");
        guardedRun(this::checkFilesRetrievedAndClaimsPrompt);
    }

    private void checkFilesRetrievedAndClaimsPrompt() {
        String retrieved = awaitNewMessage(ALL_FILES_RETRIEVED, filesRetrievedBaseline, "files-retrieved message");
        checkText("Files-retrieved message", FILES_RETRIEVED_TEXT, retrieved);

        String claimsPrompt = awaitNewMessage(ALL_CLAIMS_PROMPTS, claimsPromptBaseline, "claims prompt");
        checkText("Claims prompt", CLAIMS_PROMPT_TEXT, claimsPrompt);

        // The button is only live while this prompt is awaiting an answer - uploading earlier is ignored.
        try {
            new WebDriverWait(driver, UI_TIMEOUT).until(ExpectedConditions.elementToBeClickable(GENERATE_WITHOUT_CLAIMS));
        } catch (TimeoutException e) {
            throw new TimeoutException("GENERATE WITHOUT CLAIMS never became active on the new claims prompt", e);
        }
        Log.info("  PASS: GENERATE WITHOUT CLAIMS is active on the claims prompt");
    }

    private String awaitNewMessage(By allMatches, int baseline, String description) {
        try {
            return new WebDriverWait(driver, BACKEND_TIMEOUT).until(d -> {
                List<WebElement> matches = d.findElements(allMatches);
                if (matches.size() <= baseline) {
                    return null;
                }
                WebElement last = matches.get(matches.size() - 1);
                return last.isDisplayed() ? last.getText() : null;
            });
        } catch (TimeoutException e) {
            throw new TimeoutException("No NEW " + description + " appeared within " + BACKEND_TIMEOUT.getSeconds()
                    + "s (transcript already held " + baseline + ")", e);
        }
    }

    // ── Scenario 1: generate without claims ──────────────────────────────────

    public Path generateWithoutClaimsAndDownloadZip(String applicationNumber, Path claimsFixture) {
        step("Choose GENERATE WITHOUT CLAIMS for " + applicationNumber);
        return guarded(() -> doGenerateWithoutClaims(applicationNumber, claimsFixture));
    }

    private Path doGenerateWithoutClaims(String applicationNumber, Path claimsFixture) {
        String previousCompletionText = lastKnownCompletionText;
        int submittedBaseline = driver.findElements(ALL_SUBMITTED_MESSAGES).size();

        safeClick(GENERATE_WITHOUT_CLAIMS);
        Log.info("  Clicked 'GENERATE WITHOUT CLAIMS'");

        Path zip = awaitCompletionOrSubmission(previousCompletionText, submittedBaseline) == Outcome.COMPLETED_IN_CHAT
                ? awaitCompletionAndDownload(previousCompletionText, applicationNumber)
                : followStatusPageAndDownload(applicationNumber);
        try {
            OAShellZipValidator.assertPackageWithoutClaims(zip, applicationNumber, claimsFixture);
            Log.info("  PASS: package contents match the no-claims expectations");
        } catch (IOException e) {
            throw new RuntimeException("Failed while validating the no-claims package " + zip, e);
        }
        return zip;
    }

    // ── Scenario 2: upload claims DOCX ───────────────────────────────────────

    public Path uploadClaimsAndDownloadZip(String applicationNumber, Path claimsFile) {
        step("Upload the claims file " + claimsFile.getFileName() + " for " + applicationNumber);
        return guarded(() -> doUploadClaims(applicationNumber, claimsFile));
    }

    private Path doUploadClaims(String applicationNumber, Path claimsFile) {
        String previousCompletionText = lastKnownCompletionText;
        int submittedBaseline = driver.findElements(ALL_SUBMITTED_MESSAGES).size();

        attachedBubbleBaseline = driver.findElements(ALL_ATTACHED_FILE_BUBBLES).size();

        // Selenium sets the path straight on the hidden file input - the native picker never opens.
        WebElement input = new WebDriverWait(driver, UI_TIMEOUT)
                .until(ExpectedConditions.presenceOfElementLocated(FILE_INPUT));
        input.sendKeys(claimsFile.toAbsolutePath().toString());
        Log.info("  Attached claims file: {}", claimsFile.getFileName());

        queryInput.clickSubmitButton();
        Log.info("  Submitted the query");
        verifyFileAttachedBubble(claimsFile.getFileName().toString());

        Path zip = awaitCompletionOrSubmission(previousCompletionText, submittedBaseline) == Outcome.COMPLETED_IN_CHAT
                ? awaitCompletionAndDownload(previousCompletionText, applicationNumber)
                : followStatusPageAndDownload(applicationNumber);
        try {
            OAShellZipValidator.assertPackageWithClaims(zip, applicationNumber, claimsFile);
            Log.info("  PASS: package contents match the with-claims expectations");
        } catch (IOException e) {
            throw new RuntimeException("Failed while validating the with-claims package " + zip, e);
        }
        return zip;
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
        // The bubble text spans two lines ("1 file attached" / file name), so match on parts.
        String bubbleText = bubble.findElement(By.xpath("./ancestor::*[self::div or self::p][1]")).getText();
        Log.debug("Attached bubble text: [{}]", bubbleText.replace("\n", " | "));
        Assert.assertTrue(bubbleText.contains("1 file attached"), "Attached-file bubble should read '1 file attached'. Actual: " + bubbleText);
        Assert.assertTrue(bubbleText.contains(fileName), "Attached-file bubble does not contain '" + fileName + "'. Actual: " + bubbleText);
        Log.info("  PASS: '{}' attached and shown in the chat", fileName);
    }

    // ── Async hand-off: "is now submitted" -> status page -> download ────────

    private enum Outcome { COMPLETED_IN_CHAT, SUBMITTED_ASYNC }

    // WebDriverWait treats Boolean.FALSE as "keep waiting", so the two outcomes are an enum, not a boolean.
    private Outcome awaitCompletionOrSubmission(String previousCompletionText, int submittedBaseline) {
        try {
            return new WebDriverWait(driver, RESULT_TIMEOUT).until(d -> {
                if (isNewCompletionVisible(previousCompletionText)) {
                    return Outcome.COMPLETED_IN_CHAT;
                }
                return isNewSubmissionVisible(submittedBaseline) ? Outcome.SUBMITTED_ASYNC : null;
            });
        } catch (TimeoutException e) {
            logCompletionDiagnostics();
            throw new TimeoutException("Neither a completion message nor an 'is now submitted' acknowledgement appeared within "
                    + RESULT_TIMEOUT.getSeconds() + "s after GENERATE WITHOUT CLAIMS", e);
        }
    }

    private boolean isNewCompletionVisible(String previousText) {
        WebElement last = lastOf(COMPLETION_MESSAGE);
        return last != null && last.isDisplayed() && !last.getText().equals(previousText);
    }

    private boolean isNewSubmissionVisible(int baseline) {
        List<WebElement> matches = driver.findElements(ALL_SUBMITTED_MESSAGES);
        return matches.size() > baseline && matches.get(matches.size() - 1).isDisplayed();
    }

    private WebElement lastOf(By locator) {
        List<WebElement> matches = driver.findElements(locator);
        return matches.isEmpty() ? null : matches.get(matches.size() - 1);
    }

    private Path followStatusPageAndDownload(String applicationNumber) {
        List<WebElement> submitted = driver.findElements(ALL_SUBMITTED_MESSAGES);
        String text = submitted.get(submitted.size() - 1).getText();
        Matcher matcher = SUBMITTED_ID_PATTERN.matcher(text.replaceAll("\\s+", " "));
        Assert.assertTrue(matcher.find(), "Could not read a request ID from the acknowledgement: " + text);
        String requestId = matcher.group(1);
        Log.info("  Backend acknowledged the request - Request ID {} (async, result is on the status page)", requestId);

        Instant beforeFlow = Instant.now().minusSeconds(CLOCK_SKEW_SLACK_SECONDS);
        StatusPagePoller.StatusFlowResult result = statusPagePoller.followStatusFlowAndDownloadOrCollectErrors(STATUS_LINK, requestId);

        Assert.assertFalse(result.stillPending, "Request ID " + requestId + " is still Pending after the status-page refresh - no package to verify");
        Assert.assertTrue(result.downloaded, "Request ID " + requestId + " finished without a downloadable package. Errors: " + result.errors);

        return awaitAndValidateDownloadedZip(beforeFlow, applicationNumber, requestId);
    }

    // ── Completion + download (shared) ───────────────────────────────────────

    private Path awaitCompletionAndDownload(String previousCompletionText, String applicationNumber) {
        String requestId = awaitNewCompletion(previousCompletionText);

        Instant beforeClick = Instant.now().minusSeconds(CLOCK_SKEW_SLACK_SECONDS);
        safeClick(COMPLETED_DOWNLOAD_LINK);
        Log.info("  Clicked the Download link for Request ID {}", requestId);

        return awaitAndValidateDownloadedZip(beforeClick, applicationNumber, requestId);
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
            logCompletionDiagnostics();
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

    // Timeout evidence: shows whether the request finished under different markup/wording, or is genuinely still running.
    private void logCompletionDiagnostics() {
        try {
            By anyRequestIdText = By.xpath("//*[contains(text(),'Request ID')]");
            List<WebElement> requestIdNodes = driver.findElements(anyRequestIdText);
            Log.info("  DIAG: {} element(s) mention 'Request ID'", requestIdNodes.size());
            for (WebElement node : requestIdNodes) {
                Log.info("  DIAG: <{}> displayed={} text=[{}]", node.getTagName(), node.isDisplayed(),
                        node.getText().replace("\n", " | "));
            }
            Log.info("  DIAG: stop button present={}, continue prompt present={}",
                    !driver.findElements(STOP_BUTTON).isEmpty(), !driver.findElements(CONTINUE_CONFIRMATION).isEmpty());
            Object ackHtml = ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                    "const hits=[...document.querySelectorAll('*')].filter(e=>(e.textContent||'').includes('request with ID')"
                            + "&&![...e.children].some(c=>(c.textContent||'').includes('request with ID')));"
                            + "return hits.map(e=>e.outerHTML).join(' ### ');");
            Log.info("  DIAG: ack element HTML=[{}]", ackHtml);
            Log.info("  DIAG: page tail=[{}]", tail(driver.findElement(By.tagName("body")).getText(), 800).replace("\n", " | "));
        } catch (RuntimeException diagnosticFailure) {
            Log.info("  DIAG: could not collect diagnostics - {}", diagnosticFailure.getMessage());
        }
    }

    private static String tail(String text, int maxChars) {
        return text.length() <= maxChars ? text : text.substring(text.length() - maxChars);
    }

    private Path awaitAndValidateDownloadedZip(Instant beforeClick, String applicationNumber, String requestId) {
        try {
            Path downloadDir = OutputFileWorkflowManager.resolveIncomingDownloadDirectory(ConfigReader.loadConfig());

            Path file = DownloadFileHelper.waitForNewFile(downloadDir, DOWNLOAD_FILE_NAME_PART,
                    DOWNLOAD_TIMEOUT_SECONDS, DOWNLOAD_POLL_MILLIS, beforeClick);
            Assert.assertNotNull(file, "Download did not complete: no file containing '" + DOWNLOAD_FILE_NAME_PART
                    + "' modified after " + beforeClick + " appeared in " + downloadDir + " within " + DOWNLOAD_TIMEOUT_SECONDS + "s");

            String fileName = file.getFileName().toString();
            Assert.assertTrue(fileName.matches(applicationNumber + "_" + DOWNLOAD_FILE_NAME_PART + "-" + requestId + "\\.zip"),
                    "Downloaded file '" + fileName + "' does not match {appNo}_" + DOWNLOAD_FILE_NAME_PART
                            + "-{RequestID}.zip for " + applicationNumber + " / " + requestId);

            ZipContentValidator.assertValidNonEmptyZip(file);
            Log.info("RESULT: Request ID {} - downloaded {} ({} KB)", requestId, fileName, DownloadFileHelper.sizeInKb(file));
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
        guardedRun(this::doClickContinueYes);
    }

    private void doClickContinueYes() {
        int instructionsBefore = driver.findElements(ALL_APP_NUMBER_INSTRUCTIONS).size();

        continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
        checkText("Continue prompt", CONTINUE_CONFIRMATION_TEXT, driver.findElement(CONTINUE_CONFIRMATION).getText());
        continueDialog.clickYes(CONTINUE_YES, WORKFLOW_NAME);

        // Wait for the EFFECT: a NEW instruction prompt (the earlier one is still in the transcript).
        try {
            new WebDriverWait(driver, UI_TIMEOUT)
                    .until(d -> d.findElements(ALL_APP_NUMBER_INSTRUCTIONS).size() > instructionsBefore);
        } catch (TimeoutException e) {
            throw new TimeoutException("Application-number prompt did not reappear after clicking YES", e);
        }
        Log.info("RESULT: chat is ready for the next application number");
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

    // Null (not an exception) while nothing matches, so it can drive a WebDriverWait.
    private WebElement lastVisible(By locator) {
        List<WebElement> matches = driver.findElements(locator);
        if (matches.isEmpty()) {
            return null;
        }
        WebElement last = matches.get(matches.size() - 1);
        return last.isDisplayed() ? last : null;
    }

    // ── Log helpers (same STEP / Expected / Actual / PASS / RESULT format as the Patent File Wrapper page) ──

    private String currentStep = "";
    private boolean failLineLogged = false;
    private boolean resultLineLogged = false;

    private void step(String description) {
        currentStep = description;
        failLineLogged = false;
        resultLineLogged = false;
    }

    // Asserts expected vs actual ignoring stray whitespace; logs only upon failure.
    private void checkText(String what, String expected, String actual) {
        String expectedText = expected.replaceAll("\\s+", " ").trim();
        String actualText = actual.replaceAll("\\s+", " ").trim();
        if (!actualText.equals(expectedText)) {
            Log.error("  FAIL: {} text does not match. Expected='{}', Actual='{}'", what, expectedText, actualText);
            failLineLogged = true;
        }
        Assert.assertEquals(actualText, expectedText, what + " - text does not match");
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
