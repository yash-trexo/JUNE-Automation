package pages.IDSPage;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import pages.BasePage;
import pages.IDSPage.helpers.*;
import utils.ConfigReader;
import utils.Log;
import utils.OutputFileWorkflowManager;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/**
 * Page object for the "1449 and 892 Downloader" IDS workflow: selecting it
 * from the IDS dropdown, submitting application numbers, and validating the
 * resulting zip download. The mechanics shared with the other IDS workflows
 * (dropdown, query box, continue dialog, filesystem download polling) live in
 * {@code pages.IDSPage.helpers}; this class only owns what's specific to this
 * workflow - the download-link wait, and the zip/PDF/API validation.
 */
public class documentDownloaderMenuPage extends BasePage {


    private static final Duration UI_TIMEOUT = Duration.ofSeconds(28);


    private static final Duration QUICK_PROBE_TIMEOUT = Duration.ofSeconds(8);


    private static final Duration BACKEND_TIMEOUT = Duration.ofSeconds(32);

    // Batch submissions (duplicate/mixed-validity entries) can be routed to the same
    // async "is now submitted" path Reference Count uses, which takes longer than a
    // single-entry synchronous completion.
    private static final Duration BATCH_BACKEND_TIMEOUT = Duration.ofSeconds(60);

    // Submitting a new request too soon after a previous one is acknowledged can make the
    // backend hand back a zip populated with a PREVIOUS request's documents under the new
    // Request ID's link. Scoping this delay to only the mixed-batch step at 30s/60s/90s all
    // still reproduced it; only applying it after EVERY acknowledgement, accumulated across the
    // whole sequence, had proven reliable (twice) at 90s. Now that submitBatchAndCollectPartialErrors
    // always makes a real status-page round trip (Track Task or 'click here', search, expand,
    // read, back) regardless of sync/async, that round trip's own wall-clock time may already
    // provide enough settling on its own - current value (10s) is re-testing that, not yet
    // re-verified against the corruption bug at this setting.
    private static final Duration BACKEND_SETTLE_DELAY = Duration.ofSeconds(2);


    private static final int DOWNLOAD_TIMEOUT_SECONDS = 30;


    private static final long DOWNLOAD_POLL_MILLIS = 1000L;


    private static final long CLOCK_SKEW_SLACK_SECONDS = 1L;

    private static final String FORM_1449 = "1449";
    private static final String DOWNLOADER_NAME = "1449 and 892 Downloader";
    private static final String QUERY_PLACEHOLDER = "Enter your query or select a task to get started";

    // Exact live wording, harvested from a real run.
    private static final String APP_NUMBERS_INSTRUCTION_FULL =
            "Please enter the application numbers separated by new line(s). (Maximum: 100)";
    private static final String CONTINUE_CONFIRMATION_TEXT = "Would you like to continue with " + DOWNLOADER_NAME + "?";
    private static final String COMPLETED_MESSAGE_TEMPLATE =
            "Your task with Request ID %s has been completed You can download the file using the following link: "
                    + "Download. An email notification has also been sent for your reference.";
    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("Request ID\\s*(\\d+)");
    // Matches both "Request ID X has been completed" and "with ID X is now submitted".
    private static final Pattern BATCH_ID_PATTERN = Pattern.compile("ID\\s*(\\d+)");

    // Exact live wording, harvested from a real run against invalid/empty input.
    private static final String NO_INPUT_POPUP_TEXT = "No input detected. Please enter the required information and try again.";
    private static final String INVALID_APP_NUMBER_POPUP_TEXT = "The application number provided is invalid. Please verify and try again.";
    private static final String NOT_AVAILABLE_TEXT = "The input application number(s) is not available";


    private static final By DOWNLOADER_OPTION = By.xpath("//li[@role='option' and contains(.,'" + DOWNLOADER_NAME + "')]");

    private static final By DOWNLOADER_LABEL = By.xpath("//span[normalize-space()='" + DOWNLOADER_NAME + "']");

    private static final By APP_NUMBERS_INSTRUCTION = By.xpath("(//span[contains(text(),'Please enter the application numbers')])[last()]");

    private static final By QUERY_INPUT = By.cssSelector("textarea[placeholder='" + QUERY_PLACEHOLDER + "']");

    // SVG lives in its own XML namespace, so //svg does NOT work in XPath.
    // //*[name()='svg'] is the standard workaround.
    private static final By SUBMIT_BUTTON = By.xpath("//*[name()='svg' and @data-testid='SendOutlinedIcon']");

    private static final By STOP_BUTTON = By.xpath("//*[name()='svg' and @data-testid='StopCircleOutlinedIcon']");

    private static final By COMPLETION_MESSAGE = By.xpath("(//p[contains(text(),'Your task with Request ID') and contains(text(),'has been completed')])[last()]");

    private static final By REQUEST_ID_MESSAGE = By.xpath("(//p[contains(text(),'Request ID')])[last()]");

    // Input-validation error pop-ups - a floating alert, not a chat bubble; the workflow's
    // instruction/state does not advance when one of these fires.
    private static final By NO_INPUT_POPUP = By.xpath("(//*[contains(text(),'" + NO_INPUT_POPUP_TEXT + "')])[last()]");
    private static final By INVALID_APP_NUMBER_POPUP = By.xpath("(//*[contains(text(),'" + INVALID_APP_NUMBER_POPUP_TEXT + "')])[last()]");

    // A well-formed but non-existent application number is a normal chat bubble (not an
    // error pop-up) and is immediately followed by the usual continue prompt.
    private static final By NOT_AVAILABLE_MESSAGE = By.xpath("(//*[contains(text(),'" + NOT_AVAILABLE_TEXT + "')])[last()]");

    // Duplicate/mixed-validity batches can come back on the same async "is now submitted"
    // path Reference Count uses, instead of the synchronous "has been completed" message.
    private static final By ALL_SUBMITTED_MESSAGES = By.xpath("//span[contains(text(),'is now submitted')]");
    private static final By STATUS_LINK = By.xpath("(//span[contains(text(),'is now submitted')]//span[normalize-space()='click here'])[last()]");
    private static final By COMPLETED_DOWNLOAD_LINK = By.xpath("(//p[contains(.,'Request ID') and contains(.,'has been completed')]//a)[last()]");

    /**
     * ALL matching download links (no [last()]) - we need the full list to detect a NEW one.
     */
    private static final By ALL_DOWNLOAD_LINKS = By.xpath("//a[@download and contains(@href,'" + FORM_1449 + "') and contains(@href,'.zip')]");

    private static final By CONTINUE_CONFIRMATION = By.xpath("(//span[contains(text(),'Would you like to continue with " + DOWNLOADER_NAME + "')])[last()]");

    // ancestor::div scopes the Yes/No to THIS dialog; [last()] picks the newest one
    // in the transcript. Both are needed - other dialogs also have Yes/No buttons.
    private static final By CONTINUE_YES = By.xpath("(//span[contains(text(),'Would you like to continue')]/ancestor::div//button[normalize-space()='Yes'])[last()]");

    private static final By CONTINUE_NO = By.xpath("(//span[contains(text(),'Would you like to continue')]/ancestor::div//button[normalize-space()='No'])[last()]");

    private static final By WORKFLOW_EXITED_MESSAGE = By.xpath("(//*[contains(text(),'" + QUERY_PLACEHOLDER + "')])[last()]");

    private String lastDownloadHref = null;
    private String lastKnownCompletionText = "";
    private String lastKnownSubmittedText = "";

    private final IdsDropdownHelper dropdown;
    private final QueryInputHelper queryInput;
    private final ContinueDialogHelper continueDialog;
    private final UsptoCountCrossChecker usptoCrossChecker;
    private final StatusPagePoller statusPagePoller;
    private final StepLog log = new StepLog();

    public documentDownloaderMenuPage(WebDriver driver) {
        super(driver);
        this.dropdown = new IdsDropdownHelper(driver);
        this.queryInput = new QueryInputHelper(driver);
        this.continueDialog = new ContinueDialogHelper(driver);
        this.usptoCrossChecker = new UsptoCountCrossChecker();
        this.statusPagePoller = new StatusPagePoller(driver, DOWNLOADER_NAME);
    }

    public void clickIdsDropdown() {
        log.step("Open the IDS dropdown");
        log.guardedRun(dropdown::clickIdsDropdown);
    }

    public void selectDocumentDownloader() {
        log.step("Select '" + DOWNLOADER_NAME + "' from the IDS dropdown");
        log.guardedRun(() -> {
            waitVisible(DOWNLOADER_OPTION).click();
            log.action("Clicked the dropdown option");
        });
    }

    public void verifyIdsDropdownAvailableAfterSelection() {
        log.step("Check the IDS dropdown offers '" + DOWNLOADER_NAME + "' again");
        log.guardedRun(() -> {
            dropdown.verifyDropdownAvailableAfterSelection(DOWNLOADER_OPTION, DOWNLOADER_NAME, QUICK_PROBE_TIMEOUT);
        });
    }

    public void verifyDocumentDownloaderLabel() {
        log.step("Check '" + DOWNLOADER_NAME + "' is selected");
        log.guardedRun(() -> {
            Assert.assertTrue(waitVisible(DOWNLOADER_LABEL).isDisplayed(), "'" + DOWNLOADER_NAME + "' label is not displayed after selection");
            log.pass("'{}' label is displayed", DOWNLOADER_NAME);
        });
    }

    public void verifyApplicationNumbersInstruction() {
        log.step("Check the bot asks for application numbers");
        log.guardedRun(this::checkApplicationNumbersInstruction);
    }

    private void checkApplicationNumbersInstruction() {
        WebElement instruction = waitVisible(APP_NUMBERS_INSTRUCTION);
        Assert.assertTrue(instruction.isDisplayed(), "Application numbers instruction is not displayed");
        log.checkText("Application-numbers instruction", APP_NUMBERS_INSTRUCTION_FULL, instruction.getText());
    }

    public void enterQuery(String query) {
        log.step("Submit " + query.split("[\\r\\n,]+").length + " application number(s): " + query.replaceAll("[\\r\\n]+", ", "));
        log.guardedRun(() -> queryInput.enterQuery(query));
    }

    public void enterIntentAsQuery(String intentText) {
        log.step("Type the intent: " + intentText);
        log.guardedRun(() -> queryInput.enterIntentAsQuery(intentText));
    }

    public void clickSubmitButton() {
        // Snapshot whatever completion/submitted message is CURRENTLY showing before this
        // click fires a new request - proven live (a duplicate batch's own completion message
        // was still on screen and visible when the next, different batch was submitted right
        // after it) that waiting for "a completion message that is displayed" with no baseline
        // matches the OLD still-visible message on the very first poll, before the real new one
        // has rendered, since WebDriverWait.until() evaluates its condition immediately. Every
        // submit path in this class funnels through here, so capturing here (not inside the
        // wait itself, which would run too late) covers all of them centrally.
        lastKnownCompletionText = currentDisplayedText(COMPLETION_MESSAGE);
        lastKnownSubmittedText = currentDisplayedText(ALL_SUBMITTED_MESSAGES);
        queryInput.clickSubmitButton();
    }

    private String currentDisplayedText(By locator) {
        List<WebElement> matches = driver.findElements(locator);
        if (matches.isEmpty()) {
            return "";
        }
        WebElement last = matches.get(matches.size() - 1);
        return last.isDisplayed() ? last.getText() : "";
    }

    public void clickContinueYes() {
        log.step("Answer YES to 'continue with " + DOWNLOADER_NAME + "?'");
        log.guardedRun(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            log.checkText("Continue prompt", CONTINUE_CONFIRMATION_TEXT, driver.findElement(CONTINUE_CONFIRMATION).getText());
            continueDialog.clickYes(CONTINUE_YES, DOWNLOADER_NAME);

            // Wait for the EFFECT, not just the click: the instruction prompt reappearing
            // is what proves the workflow is genuinely ready for the next batch.
            waitVisible(APP_NUMBERS_INSTRUCTION);
            log.result("chat is ready for the next request");
        });
    }

    public void clickContinueNo() {
        log.step("Answer NO to 'continue with " + DOWNLOADER_NAME + "?'");
        log.guardedRun(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            continueDialog.clickNo(CONTINUE_NO, DOWNLOADER_NAME);

            waitVisible(WORKFLOW_EXITED_MESSAGE);
            log.result("workflow exited, the chat is back at its default prompt");
        });
    }

    // ── Negative-path: input validation ─────────────────────────────────────

    public void submitAndVerifyNoInputPopup() {
        log.step("Submit an empty query");
        log.guardedRun(() -> {
            clickSubmitButton();
            assertPopupAndInstructionStillShown(NO_INPUT_POPUP, NO_INPUT_POPUP_TEXT, "empty submit");
        });
    }

    public void submitWhitespaceAndVerifyNoInputPopup(String whitespaceOnlyQuery) {
        log.step("Submit a whitespace-only query");
        log.guardedRun(() -> {
            queryInput.enterQuery(whitespaceOnlyQuery);
            clickSubmitButton();
            assertPopupAndInstructionStillShown(NO_INPUT_POPUP, NO_INPUT_POPUP_TEXT, "whitespace-only submit");
        });
    }

    public void submitAndVerifyInvalidAppNumberPopup(String invalidAppNumber) {
        log.step("Submit an invalid application number: " + invalidAppNumber);
        log.guardedRun(() -> {
            queryInput.enterQuery(invalidAppNumber);
            clickSubmitButton();
            assertPopupAndInstructionStillShown(INVALID_APP_NUMBER_POPUP, INVALID_APP_NUMBER_POPUP_TEXT,
                    "invalid application number '" + invalidAppNumber + "'");
        });
    }

    private void assertPopupAndInstructionStillShown(By popupLocator, String expectedPopupText, String context) {
        log.checkText("Error pop-up", expectedPopupText, waitVisible(popupLocator).getText());

        // The workflow must not have advanced past the input step - re-assert the same
        // instruction is still what's showing, proving rejected input didn't corrupt state.
        checkApplicationNumbersInstruction();
        log.pass("the chat did not move on");
        log.result("{} was rejected, as expected", context);
    }

    public void submitAppNumberAndVerifyNotAvailable(String wellFormedNonExistentAppNumber) {
        log.step("Submit a well-formed but non-existent application number: " + wellFormedNonExistentAppNumber);
        log.guardedRun(() -> {
            queryInput.enterQuery(wellFormedNonExistentAppNumber);
            clickSubmitButton();

            log.checkText("'Not available' message", NOT_AVAILABLE_TEXT, waitVisible(NOT_AVAILABLE_MESSAGE).getText());
            log.result("'{}' was reported as not available, as expected", wellFormedNonExistentAppNumber);
        });
    }

    // ── Negative-path: batch submissions (duplicates / mixed valid+invalid) ────

    /**
     * Submits a batch, follows whichever acknowledgement the backend returns (synchronous
     * "has been completed" or async "is now submitted") through to a downloaded file, and
     * returns the Request ID. For batches where every entry is expected to eventually
     * succeed (e.g. duplicates of a valid number).
     */
    public String submitBatchAndFollowAcknowledgement(String query) {
        log.step("Submit a batch of " + query.split("[\\r\\n,]+").length + " application number(s): " + query.replaceAll("[\\r\\n]+", ", "));
        return log.guarded(() -> {
            Acknowledgement ack = awaitBatchAcknowledgement(query);
            if (ack.isAsync) {
                statusPagePoller.followAsyncStatusFlow(STATUS_LINK, ack.requestId);
            } else {
                statusPagePoller.downloadFromCompletedMessage(COMPLETED_DOWNLOAD_LINK, ack.requestId);
            }
            log.result("Request ID {} - batch was accepted without error", ack.requestId);
            return ack.requestId;
        });
    }

    /**
     * Submits a batch expected to partially fail (some entries valid, some not) and returns the
     * per-entry error lines read from the status page's "Error Message:" row (expanding "View
     * More Errors" when there's more than one). The batch's acknowledgement is racy - the same
     * input can come back either async ("is now submitted", with a per-request 'click here'
     * link) or sync ("has been completed", with a plain 'Download' link and no status link at
     * all) - but the status page shows the identical expandable error detail either way, so
     * both paths are followed here rather than asserting on which one occurred.
     */
    public List<String> submitBatchAndCollectPartialErrors(String query) {
        log.step("Submit a batch mixing valid and invalid application numbers: " + query.replaceAll("[\\r\\n]+", ", "));
        return log.guarded(() -> {
            Acknowledgement ack = awaitBatchAcknowledgement(query);
            List<String> errors = ack.isAsync
                    ? statusPagePoller.followAsyncStatusFlowAndCollectErrors(STATUS_LINK, ack.requestId)
                    : statusPagePoller.collectErrorsViaTrackTask(ack.requestId);
            log.result("Request ID {} - {} error line(s) reported: {}", ack.requestId, errors.size(), errors);
            return errors;
        });
    }

    private Acknowledgement awaitBatchAcknowledgement(String query) {
        String previousCompletionText = lastKnownCompletionText;
        String previousSubmittedText = lastKnownSubmittedText;

        queryInput.enterQuery(query);
        clickSubmitButton();

        // Must be a message that is both VISIBLE and DIFFERENT from whatever was already
        // showing before this submit (see clickSubmitButton) - proven live that without the
        // "different from before" check, this can match the PREVIOUS request's still-visible
        // completion message on the very first poll, before the new one has rendered at all,
        // silently handing the wrong Request ID to everything downstream.
        WebElement ackElement = new WebDriverWait(driver, BATCH_BACKEND_TIMEOUT).until(d -> {
            List<WebElement> submitted = d.findElements(ALL_SUBMITTED_MESSAGES);
            if (!submitted.isEmpty()) {
                WebElement last = submitted.get(submitted.size() - 1);
                if (last.isDisplayed() && !last.getText().equals(previousSubmittedText)) {
                    return last;
                }
            }
            List<WebElement> completed = d.findElements(COMPLETION_MESSAGE);
            if (!completed.isEmpty()) {
                WebElement last = completed.get(completed.size() - 1);
                if (last.isDisplayed() && !last.getText().equals(previousCompletionText)) {
                    return last;
                }
            }
            return null;
        });

        String text = ackElement.getText();
        Matcher matcher = BATCH_ID_PATTERN.matcher(text);
        Assert.assertTrue(matcher.find(), "Could not read a Request ID from the batch acknowledgement: " + text);
        String requestId = matcher.group(1);
        boolean isAsync = text.contains("is now submitted");
        if (isAsync) {
            lastKnownSubmittedText = text;
        } else {
            lastKnownCompletionText = text;
        }

        log.pass("batch acknowledged {} - Request ID {}", isAsync ? "asynchronously (submitted)" : "synchronously (completed)", requestId);
        sleepUninterruptibly(BACKEND_SETTLE_DELAY);
        return new Acknowledgement(requestId, isAsync, text);
    }

    private static void sleepUninterruptibly(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted during backend settle delay", e);
        }
    }

    private static final class Acknowledgement {
        final String requestId;
        final boolean isAsync;
        final String text;

        Acknowledgement(String requestId, boolean isAsync, String text) {
            this.requestId = requestId;
            this.isAsync = isAsync;
            this.text = text;
        }
    }

    public Path clickDownloadAndAssertTxt() {
        log.step("Wait for the request to complete and download the zip");
        return log.guarded(this::doClickDownloadAndAssertTxt);
    }

    private Path doClickDownloadAndAssertTxt() {
        assertRequestCompleted();

        String previousHref = lastDownloadHref;
        WebElement link = waitForNewDownloadLink(previousHref);
        String href = hrefOf(link);
        lastDownloadHref = href;

        log.action("New download link ready: {}", stripQueryString(href));
        logDownloadLinkCandidates();

        // Watermark BEFORE the click: anything on disk older than this is not ours.
        Instant beforeClick = Instant.now().minusSeconds(CLOCK_SKEW_SLACK_SECONDS);
        safeClick(link);
        log.action("Clicked the download link");

        return awaitAndValidateDownloadedFile(beforeClick);
    }

    public void assertZipContents(Path zipPath, String... appNumbers) {
        log.step("Validate the zip contents for application(s): " + String.join(", ", appNumbers));
        log.guardedRun(() -> doAssertZipContents(zipPath, appNumbers));
    }

    private void doAssertZipContents(Path zipPath, String... appNumbers) {
        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            List<String> entryNames = ZipContentValidator.collectEntryNames(zip);

            log.action("Zip contents: {} ({} entries)", zipPath.getFileName(), entryNames.size());
            Log.debug("Full manifest:");
            entryNames.forEach(entry -> Log.debug("    {}", entry));

            ZipContentValidator.assertOnlyPdfFiles(entryNames);

            for (String appNum : appNumbers) {
                ZipContentValidator.AppFormCounts counts = ZipContentValidator.validateApplicationFolder(zip, entryNames, appNum);
                usptoCrossChecker.assertCountsMatch(appNum, counts.count1449, counts.count892);
            }
            log.result("zip contents are valid for {}", String.join(", ", appNumbers));
        } catch (IOException e) {
            throw new RuntimeException("Failed to read zip for content validation: " + zipPath, e);
        }
    }

    private WebElement waitForNewCompletionMessage(String previousText) {
        try {
            return new WebDriverWait(driver, UI_TIMEOUT).until(d -> {
                List<WebElement> matches = d.findElements(COMPLETION_MESSAGE);
                if (matches.isEmpty()) {
                    return null;
                }
                WebElement last = matches.get(matches.size() - 1);
                return (last.isDisplayed() && !last.getText().equals(previousText)) ? last : null;
            });
        } catch (TimeoutException e) {
            throw new TimeoutException("Completion message ('...has been completed') never appeared as a NEW "
                    + "message - still only showing the previous one: " + previousText, e);
        }
    }

    private void assertRequestCompleted() {
        WebElement completionMessage = waitForNewCompletionMessage(lastKnownCompletionText);
        String completionText = completionMessage.getText();
        lastKnownCompletionText = completionText;
        Matcher matcher = REQUEST_ID_PATTERN.matcher(completionText);
        Assert.assertTrue(matcher.find(), "Could not read a Request ID from the completion message: " + completionText);
        log.checkText("Completed message (Request ID " + matcher.group(1) + ")",
                String.format(COMPLETED_MESSAGE_TEMPLATE, matcher.group(1)), completionText);
        Assert.assertTrue(waitVisible(REQUEST_ID_MESSAGE).isDisplayed(),
                "Request ID message never appeared");

        // The send/stop icons swap in the same slot, so "stop is gone" == "generation done".
        // Waiting (rather than checking instantaneously) protects against the UI rendering
        // the completion text a beat before it swaps the icon back.
        boolean stillGenerating = !new WebDriverWait(driver, UI_TIMEOUT).until(ExpectedConditions.invisibilityOfElementLocated(STOP_BUTTON));
        Assert.assertFalse(stillGenerating,
                "Stop button is still present - the request has not finished generating");

        log.pass("request completed (completion message, request ID, generation finished)");
        sleepUninterruptibly(BACKEND_SETTLE_DELAY);
    }

    private WebElement waitForNewDownloadLink(String previousHref) {
        long start = System.currentTimeMillis();
        try {
            WebElement link = new WebDriverWait(driver, BACKEND_TIMEOUT).until(newDownloadLinkAppears(previousHref));
            log.action("Backend produced a new zip in {} ms", System.currentTimeMillis() - start);
            return link;
        } catch (TimeoutException e) {
            throw new TimeoutException(
                    "Timed out after " + BACKEND_TIMEOUT.getSeconds()
                            + "s waiting for a NEW download link. Still showing the previous one: "
                            + stripQueryString(previousHref), e);
        }
    }

    private static ExpectedCondition<WebElement> newDownloadLinkAppears(String previousHref) {
        return new ExpectedCondition<WebElement>() {
            @Override
            public WebElement apply(WebDriver d) {
                List<WebElement> links = d.findElements(ALL_DOWNLOAD_LINKS);
                if (links.isEmpty()) {
                    return null;
                }
                WebElement newest = links.get(links.size() - 1);
                String candidate = hrefOf(newest);
                return (candidate != null && !candidate.equals(previousHref)) ? newest : null;
            }

            @Override
            public String toString() {
                return "a 1449 .zip download link with an href different from "
                        + stripQueryString(previousHref);
            }
        };
    }

    private void logDownloadLinkCandidates() {
        List<WebElement> links = driver.findElements(ALL_DOWNLOAD_LINKS);
        Log.debug("Download links currently in DOM: {}", links.size());
        for (WebElement el : links) {
            Log.debug("    candidate: {}", stripQueryString(hrefOf(el)));
        }
    }

    private Path awaitAndValidateDownloadedFile(Instant beforeClick) {
        try {
            Path downloadDir = OutputFileWorkflowManager.resolveIncomingDownloadDirectory(ConfigReader.loadConfig());

            Path file = DownloadFileHelper.waitForNewFile(downloadDir, FORM_1449, DOWNLOAD_TIMEOUT_SECONDS, DOWNLOAD_POLL_MILLIS, beforeClick);

            Assert.assertNotNull(file, "Download did not complete: no file containing '" + FORM_1449 + "' modified after " + beforeClick + " appeared in " + downloadDir + " within " + DOWNLOAD_TIMEOUT_SECONDS + "s");

            ZipContentValidator.assertValidNonEmptyZip(file);
            log.result("downloaded {} ({} KB)", file.getFileName(), DownloadFileHelper.sizeInKb(file));
            return file;

        } catch (InterruptedException e) {
            // Catching InterruptedException CLEARS the interrupt flag - restore it so
            // whoever is shutting this thread down upstream still sees the cancellation.
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while waiting for the download", e);
        } catch (IOException e) {
            throw new RuntimeException("Failed while checking for the downloaded file", e);
        }
    }

    private static String hrefOf(WebElement element) {
        return element.getAttribute("href");
    }

    private static String stripQueryString(String url) {
        if (url == null) {
            return null;
        }
        int idx = url.indexOf('?');
        return idx == -1 ? url : url.substring(0, idx);
    }
}
