package pages.IDSPage;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import pages.BasePage;
import pages.IDSPage.helpers.*;
import utils.Log;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class referenceCountMenuPage extends BasePage {


    private static final Duration UI_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration QUICK_PROBE_TIMEOUT = Duration.ofSeconds(5);

    private static final Duration BACKEND_TIMEOUT = Duration.ofSeconds(90);
    private static final long EXPECTED_ACK_SECONDS = 60L;


    private static final String WORKFLOW_NAME = "Reference Count";
    private static final String CANCELLED_TEXT = "Request cancelled.";
    private static final String INSTRUCTION_TEXT = "Please enter the application numbers separated by new line(s). (Maximum: 500)";

    // Exact live wording, harvested from a real run.
    private static final String CONTINUE_CONFIRMATION_TEXT = "Would you like to continue with " + WORKFLOW_NAME + "?";
    // The leading count sentence is backend-computed, so its value is wildcarded - and the
    // whole sentence is optional, since the backend only includes it for single-application
    // submissions and omits it entirely for batched ones. Everything else in the message is
    // pinned down word-for-word.
    private static final String COMPLETED_MESSAGE_PATTERN =
            "(?:The total references count is \\d+\\. )?Your task with Request ID %s has been completed You can download "
                    + "the file using the following link: Download\\. An email notification has also been sent for your reference\\.";
    private static final String SUBMITTED_MESSAGE_TEMPLATE =
            "Your request with ID %s is now submitted. You can click here to view its current status. "
                    + "Once completed, you will also receive a notification in your inbox.";

    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("ID\\s*(\\d+)");

    private static final By REFERENCE_COUNT_OPTION = By.xpath(
            "//li[@role='option' and contains(.,'" + WORKFLOW_NAME + "') and not(contains(.,'Corresponding RefCheck'))]");

    private static final By REFERENCE_COUNT_BUBBLE = By.xpath(
            "(//span[normalize-space()='" + WORKFLOW_NAME + "'])[last()]");


    private static final By ALL_INSTRUCTIONS = By.xpath("//span[contains(text(),'" + INSTRUCTION_TEXT + "')]");

    private static final By STOP_BUTTON = By.xpath("//*[name()='svg' and @data-testid='StopCircleOutlinedIcon']");


    private static final By ALL_SUBMITTED_MESSAGES = By.xpath("//span[contains(text(),'is now submitted')]");

    private static final By ALL_COMPLETED_MESSAGES = By.xpath("//p[contains(.,'Request ID') and contains(.,'has been completed')]");

    private static final By STATUS_LINK = By.xpath("(//span[contains(text(),'is now submitted')]//span[normalize-space()='click here'])[last()]");

    private static final By CANCELLED_MESSAGE = By.xpath("(//*[normalize-space(text())='" + CANCELLED_TEXT + "'])[last()]");

    // ── Status page (reached via the async "click here" link) ──────────────────
    private static final String EXPECTED_SUBTASK = "Reference Count";

    // ── Synchronous completion path: inline "Download" link inside the chat message ──
    private static final By COMPLETED_DOWNLOAD_LINK = By.xpath("(//p[contains(.,'Request ID') and contains(.,'has been completed')]//a[normalize-space()='Download'])[last()]");

    private static final String CONTINUE_ANCHOR = "//*[contains(text(),'Would you like to continue with " + WORKFLOW_NAME + "')]";

    private static final By CONTINUE_CONFIRMATION = By.xpath("(" + CONTINUE_ANCHOR + ")[last()]");

    private static final By CONTINUE_YES = By.xpath("(" + CONTINUE_ANCHOR + "/ancestor::div" + "//button[normalize-space()='YES' or normalize-space()='Yes'])[last()]");

    private static final By CONTINUE_NO = By.xpath("(" + CONTINUE_ANCHOR + "/ancestor::div" + "//button[normalize-space()='NO' or normalize-space()='No'])[last()]");

    private static final By WORKFLOW_EXITED_MESSAGE = By.xpath("(//*[contains(text(),'Enter your query or select a task to get started')])[last()]");

    private int submittedMessageBaseline = 0;
    private int completedMessageBaseline = 0;

    // Recorded so a full acknowledgement timeout can retry by re-submitting the same query.
    private String lastQuery;

    private final List<String> requestIds = new ArrayList<>();

    private final IdsDropdownHelper dropdown;
    private final QueryInputHelper queryInput;
    private final ContinueDialogHelper continueDialog;
    private final StatusPagePoller statusPagePoller;
    private final StepLog log = new StepLog();

    public referenceCountMenuPage(WebDriver driver) {
        super(driver);
        this.dropdown = new IdsDropdownHelper(driver);
        this.queryInput = new QueryInputHelper(driver);
        this.continueDialog = new ContinueDialogHelper(driver);
        this.statusPagePoller = new StatusPagePoller(driver, EXPECTED_SUBTASK);
    }

    public void clickIdsDropdown() {
        log.step("Open the IDS dropdown");
        log.guardedRun(dropdown::clickIdsDropdown);
    }

    public void selectReferenceCount() {
        log.step("Select '" + WORKFLOW_NAME + "' from the IDS dropdown");
        log.guardedRun(() -> {
            Assert.assertTrue(driver.findElement(REFERENCE_COUNT_OPTION).isDisplayed(), "The workflow option should be visible.");
            wait.until(ExpectedConditions.visibilityOfElementLocated(REFERENCE_COUNT_OPTION)).click();
            log.action("Clicked the dropdown option");
        });
    }

    public void verifyIdsDropdownAvailableAfterSelection() {
        log.step("Check the IDS dropdown offers '" + WORKFLOW_NAME + "' again");
        log.guardedRun(() -> {
            dropdown.verifyDropdownAvailableAfterSelection(REFERENCE_COUNT_OPTION, WORKFLOW_NAME, QUICK_PROBE_TIMEOUT);
        });
    }

    public void verifyReferenceCountBubble() {
        log.step("Check the '" + WORKFLOW_NAME + "' bubble is shown in the chat");
        log.guardedRun(() -> {
            Assert.assertTrue(waitVisible(REFERENCE_COUNT_BUBBLE).isDisplayed(), "'" + WORKFLOW_NAME + "' bubble is not displayed in the transcript after selection");
            log.pass("'{}' bubble is displayed in the chat", WORKFLOW_NAME);
        });
    }

    public int instructionCount() {
        return driver.findElements(ALL_INSTRUCTIONS).size();
    }

    public void verifyNewApplicationNumbersInstruction(int previousCount) {
        log.step("Check the bot asks for application numbers");
        log.guardedRun(() -> checkNewApplicationNumbersInstruction(previousCount));
    }

    private void checkNewApplicationNumbersInstruction(int previousCount) {
        try {
            new WebDriverWait(driver, UI_TIMEOUT).until(d -> d.findElements(ALL_INSTRUCTIONS).size() > previousCount);
        } catch (TimeoutException e) {
            throw new TimeoutException("No NEW application-numbers instruction appeared for " + WORKFLOW_NAME + " - still showing the " + previousCount + " from earlier turns", e);
        }
        List<WebElement> instructions = driver.findElements(ALL_INSTRUCTIONS);
        String instructionText = instructions.get(instructions.size() - 1).getText();
        log.checkText("Application-numbers instruction", INSTRUCTION_TEXT, instructionText);
    }

    public void enterQuery(String query) {
        lastQuery = query;
        log.step("Submit " + query.split("\\R").length + " application number(s): " + query.replaceAll("\\R", ", "));
        log.guardedRun(() -> queryInput.enterQuery(query));
    }

    public void enterIntentAsQuery(String intentText) {
        log.step("Type the intent: " + intentText);
        log.guardedRun(() -> queryInput.enterIntentAsQuery(intentText));
    }

    public void clickSubmitButton() {
        queryInput.clickSubmitButton();
    }


    public void baselineExistingRequestIds() {
        submittedMessageBaseline = driver.findElements(ALL_SUBMITTED_MESSAGES).size();
        completedMessageBaseline = driver.findElements(ALL_COMPLETED_MESSAGES).size();
        Log.debug("Baselined transcript - {} existing 'submitted' message(s), {} existing 'completed' message(s)",
                submittedMessageBaseline, completedMessageBaseline);
    }

    public String awaitSubmissionAcknowledgement() {
        log.step("Wait for the request to be acknowledged in the chat");
        return log.guarded(this::doAwaitSubmissionAcknowledgement);
    }

    private String doAwaitSubmissionAcknowledgement() {
        Acknowledgement ack;
        try {
            ack = waitForNewAcknowledgement();
        } catch (TimeoutException firstAttempt) {
            // Nothing arrived at all in BACKEND_TIMEOUT (not even a late one) - treat this
            // as backend/environment slowness rather than a defect, and retry ONCE by
            // re-submitting the same query rather than failing the whole workflow outright.
            Log.warn("No acknowledgement arrived within {}s for '{}' - retrying once by re-submitting the same query",
                    BACKEND_TIMEOUT.getSeconds(), lastQuery);
            Assert.assertNotNull(lastQuery, "Cannot retry - no query was recorded to resubmit");

            enterQuery(lastQuery);
            clickSubmitButton();

            ack = waitForNewAcknowledgement();
            log.pass("retry succeeded - acknowledgement arrived on the second attempt");
        }

        Assert.assertTrue(ack.requestId.matches("\\d+"), "Request ID should be numeric but was: " + ack.requestId);

        requestIds.add(ack.requestId);

        boolean stillGenerating = !new WebDriverWait(driver, BACKEND_TIMEOUT).until(ExpectedConditions.invisibilityOfElementLocated(STOP_BUTTON));
        Assert.assertFalse(stillGenerating, "Stop button is still present - the request has not finished generating");

        if (ack.isAsync) {
            statusPagePoller.followAsyncStatusFlow(STATUS_LINK, ack.requestId);
        } else {
            log.action("Request ID {} finished right in the chat - downloading from the chat link", ack.requestId);
            statusPagePoller.downloadFromCompletedMessage(COMPLETED_DOWNLOAD_LINK, ack.requestId);
        }
        log.result("Request ID {} acknowledged ({})", ack.requestId, ack.isAsync ? "submitted, status page checked" : "completed in the chat");

        return ack.requestId;
    }

    public List<String> submittedRequestIds() {
        return List.copyOf(requestIds);
    }


    public void clickContinueYes() {
        log.step("Answer YES to 'continue with " + WORKFLOW_NAME + "?'");
        int before = log.guarded(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            log.checkText("Continue prompt", CONTINUE_CONFIRMATION_TEXT, driver.findElement(CONTINUE_CONFIRMATION).getText());
            int count = instructionCount();
            continueDialog.clickYes(CONTINUE_YES, WORKFLOW_NAME);
            return count;
        });

        verifyNewApplicationNumbersInstruction(before);
        log.result("chat is ready for the next request");
    }


    public void clickContinueNo() {
        log.step("Answer NO to 'continue with " + WORKFLOW_NAME + "?'");
        log.guardedRun(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            continueDialog.clickNo(CONTINUE_NO, WORKFLOW_NAME);
            continueDialog.waitUntilNoButtonDisabled(CONTINUE_NO, WORKFLOW_NAME);

            waitVisible(WORKFLOW_EXITED_MESSAGE);
            log.result("workflow exited, the chat is back at its default prompt");
        });
    }


    public void verifyRequestCancelled() {
        log.step("Check the '" + CANCELLED_TEXT + "' message is shown");
        log.guardedRun(() -> {
            Assert.assertTrue(waitVisible(CANCELLED_MESSAGE).isDisplayed(), "Expected a '" + CANCELLED_TEXT + "' message after abandoning the pending prompt");
            log.pass("'{}' message displayed", CANCELLED_TEXT);
        });
    }


    private Acknowledgement waitForNewAcknowledgement() {
        long start = System.currentTimeMillis();
        try {
            Acknowledgement ack = new WebDriverWait(driver, BACKEND_TIMEOUT).until(d -> {
                List<WebElement> submitted = d.findElements(ALL_SUBMITTED_MESSAGES);
                if (submitted.size() > submittedMessageBaseline) {
                    String text = submitted.get(submitted.size() - 1).getText();
                    String id = parseRequestId(text);
                    if (id != null) {
                        return new Acknowledgement(id, true, text);
                    }
                }
                List<WebElement> completed = d.findElements(ALL_COMPLETED_MESSAGES);
                if (completed.size() > completedMessageBaseline) {
                    String text = completed.get(completed.size() - 1).getText();
                    String id = parseRequestId(text);
                    if (id != null) {
                        return new Acknowledgement(id, false, text);
                    }
                }
                return null;
            });
            String context = (ack.isAsync ? "Submitted" : "Completed") + " message (Request ID " + ack.requestId + ")";
            if (ack.isAsync) {
                log.checkText(context, String.format(SUBMITTED_MESSAGE_TEMPLATE, ack.requestId), ack.text);
            } else {
                log.checkTextPattern(context, String.format(COMPLETED_MESSAGE_PATTERN, ack.requestId), ack.text);
            }

            long elapsedMillis = System.currentTimeMillis() - start;
            log.action("Backend acknowledged the request in {} ms ({}s) - {}",
                    elapsedMillis, elapsedMillis / 1000, ack.isAsync ? "async (submitted)" : "sync (completed)");

            if (elapsedMillis > EXPECTED_ACK_SECONDS * 1000) {
                Log.warn("Acknowledgement took {}s - above the expected {}s ceiling", elapsedMillis / 1000, EXPECTED_ACK_SECONDS);
            }

            submittedMessageBaseline = driver.findElements(ALL_SUBMITTED_MESSAGES).size();
            completedMessageBaseline = driver.findElements(ALL_COMPLETED_MESSAGES).size();

            return ack;

        } catch (TimeoutException e) {
            throw new TimeoutException(
                    "Timed out after " + BACKEND_TIMEOUT.getSeconds()
                            + "s waiting for a NEW acknowledgement ('is now submitted' or 'has been completed') "
                            + "(normally arrives in 40-60s).", e);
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

    private static String parseRequestId(String messageText) {
        if (messageText == null) {
            return null;
        }
        Matcher matcher = REQUEST_ID_PATTERN.matcher(messageText);
        return matcher.find() ? matcher.group(1) : null;
    }
}
