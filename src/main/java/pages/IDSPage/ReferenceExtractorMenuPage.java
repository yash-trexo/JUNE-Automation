package pages.IDSPage;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import pages.BasePage;
import pages.IDSPage.helpers.ContinueDialogHelper;
import pages.IDSPage.helpers.IdsDropdownHelper;
import pages.IDSPage.helpers.StatusPagePoller;
import pages.IDSPage.helpers.StepLog;
import utils.Log;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ReferenceExtractorMenuPage extends BasePage {

    // ── Timeouts ──────────────────────────────────────────────────────────────
    private static final Duration UI_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration QUICK_PROBE_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration OPTION_VISIBLE_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration BUBBLE_RETRY_PROBE_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration RETRY_SETTLE_BUFFER = Duration.ofSeconds(2);
    private static final int MAX_SELECTION_ATTEMPTS = 3;

    private static final Duration BACKEND_TIMEOUT = Duration.ofSeconds(90);
    private static final long EXPECTED_ACK_SECONDS = 60L;

    // Constants
    private static final String WORKFLOW_NAME = "Reference Extractor";
    private static final String UPLOAD_INSTRUCTION_TEXT = "Upload DOC/DOCX or PDF to extract References.";
    private static final String EXPECTED_SUBTASK = "Reference Extractor";

    // Exact live wording, harvested from a real run.
    private static final String UPLOAD_INSTRUCTION_FULL = UPLOAD_INSTRUCTION_TEXT + "(Maximum: 25MB)";
    private static final String CONTINUE_CONFIRMATION_TEXT = "Would you like to continue with " + WORKFLOW_NAME + "?";
    private static final String ATTACHED_BUBBLE_TEMPLATE = "1 file attached %s";
    private static final String SUBMITTED_MESSAGE_TEMPLATE =
            "Your request with ID %s is now submitted. You can click here to view its current status. "
                    + "Once completed, you will also receive a notification in your inbox.";

    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("ID\\s*(\\d+)");

    // Sidebar locators
    private static final By REFERENCE_EXTRACTOR_OPTION = By.xpath(
            "//li[@role='option' and contains(.,'" + WORKFLOW_NAME + "')]");

    // Chat transcript: workflow selection bubble
    private static final By ALL_REFERENCE_EXTRACTOR_BUBBLES = By.xpath(
            "//span[normalize-space()='" + WORKFLOW_NAME + "'][not(ancestor::li[@role='option'])]");

    // Bot prompt: asking to upload a file
    private static final By UPLOAD_INSTRUCTION = By.xpath("//*[contains(text(),\"" + UPLOAD_INSTRUCTION_TEXT + "\")]");

    // File upload

    private static final By FILE_INPUT = By.cssSelector("input[type='file']");

    private static final By ALL_ATTACHED_FILE_BUBBLES = By.xpath("//span[contains(text(),'file attached')]");

    // ── Submission acknowledgement (async only - no synchronous shape observed) ──
    private static final By ALL_SUBMITTED_MESSAGES = By.xpath("//span[contains(text(),'is now submitted')]");

    private static final By STATUS_LINK = By.xpath(
            "(//span[contains(text(),'is now submitted')]//span[normalize-space()='click here'])[last()]");

    // Continue dialog: scoped by WORKFLOW NAME
    private static final String CONTINUE_ANCHOR = "//*[contains(text(),'Would you like to continue with " + WORKFLOW_NAME + "')]";

    private static final By CONTINUE_CONFIRMATION = By.xpath("(" + CONTINUE_ANCHOR + ")[last()]");

    private static final By CONTINUE_YES = By.xpath("(" + CONTINUE_ANCHOR + "/ancestor::div" + "//button[normalize-space()='YES' or normalize-space()='Yes'])[last()]");

    private static final By CONTINUE_NO = By.xpath("(" + CONTINUE_ANCHOR + "/ancestor::div" + "//button[normalize-space()='NO' or normalize-space()='No'])[last()]");

    // ── State ─────────────────────────────────────────────────────────────────
    private int bubbleCountBeforeSelection = 0;
    private int attachedBubbleBaseline = 0;
    private int submittedMessageBaseline = 0;
    private String lastAcknowledgementText;
    private final List<String> requestIds = new ArrayList<>();

    private final IdsDropdownHelper dropdown;
    private final ContinueDialogHelper continueDialog;
    private final StatusPagePoller statusPagePoller;
    private final StepLog log = new StepLog();

    public ReferenceExtractorMenuPage(WebDriver driver) {
        super(driver);
        this.dropdown = new IdsDropdownHelper(driver);
        this.continueDialog = new ContinueDialogHelper(driver);
        this.statusPagePoller = new StatusPagePoller(driver, EXPECTED_SUBTASK);
    }

    // ── Sidebar actions ───────────────────────────────────────────────────────

    public void clickIdsDropdown() {
        log.step("Open the IDS dropdown");
        log.guardedRun(dropdown::clickIdsDropdown);
    }

    public void selectReferenceExtractor() {
        log.step("Select '" + WORKFLOW_NAME + "' from the IDS dropdown");
        log.guardedRun(this::doSelectReferenceExtractor);
    }

    private void doSelectReferenceExtractor() {
        bubbleCountBeforeSelection = driver.findElements(ALL_REFERENCE_EXTRACTOR_BUBBLES).size();

        for (int attempt = 1; attempt <= MAX_SELECTION_ATTEMPTS; attempt++) {
            boolean clicked = tryClickReferenceExtractorOption();
            if (clicked && newBubbleAppearedWithin(BUBBLE_RETRY_PROBE_TIMEOUT)) {
                return;
            }

            if (attempt == MAX_SELECTION_ATTEMPTS) {
                break; // exhausted retries - verifyReferenceExtractorBubble() reports the final failure
            }

            Log.warn("No '{}' bubble within {}s of attempt {}/{} - forcing the dropdown closed and " +
                            "reopening before retrying (known app-side glitch can replay a different IDS " +
                            "workflow instead of switching)",
                    WORKFLOW_NAME, BUBBLE_RETRY_PROBE_TIMEOUT.getSeconds(), attempt, MAX_SELECTION_ATTEMPTS);
            dropdown.closeDropdown();
            sleepUninterruptibly(RETRY_SETTLE_BUFFER);
            dropdown.clickIdsDropdown();
        }
    }

    private boolean tryClickReferenceExtractorOption() {
        try {
            new WebDriverWait(driver, OPTION_VISIBLE_TIMEOUT)
                    .until(ExpectedConditions.visibilityOfElementLocated(REFERENCE_EXTRACTOR_OPTION));

            // The option can report visible within milliseconds of the dropdown opening -
            // before the app has finished settling. Give it a real beat before trusting it,
            // same fix already applied to referenceDownloaderMenuPage.
            sleepUninterruptibly(RETRY_SETTLE_BUFFER);

            WebElement option = new WebDriverWait(driver, QUICK_PROBE_TIMEOUT)
                    .until(ExpectedConditions.elementToBeClickable(REFERENCE_EXTRACTOR_OPTION));
            Log.debug("Clicking IDS dropdown option with text: '{}'", option.getText());
            safeClick(option);
            log.action("Clicked the dropdown option");
            return true;
        } catch (TimeoutException e) {
            Log.warn("'{}' option did not become visible/clickable within {}s", WORKFLOW_NAME, OPTION_VISIBLE_TIMEOUT.getSeconds());
            return false;
        }
    }

    private boolean newBubbleAppearedWithin(Duration timeout) {
        try {
            new WebDriverWait(driver, timeout)
                    .until(d -> d.findElements(ALL_REFERENCE_EXTRACTOR_BUBBLES).size() > bubbleCountBeforeSelection);
            return true;
        } catch (TimeoutException e) {
            return false;
        }
    }

    public void verifyIdsDropdownAvailableAfterSelection() {
        log.step("Check the IDS dropdown offers '" + WORKFLOW_NAME + "' again");
        log.guardedRun(() -> {
            dropdown.verifyDropdownAvailableAfterSelection(REFERENCE_EXTRACTOR_OPTION, WORKFLOW_NAME, QUICK_PROBE_TIMEOUT);
        });
    }

    public void verifyUploadInstructionShown() {
        log.step("Check the bot asks for the file");
        log.guardedRun(() -> {
            WebElement instruction = waitVisible(UPLOAD_INSTRUCTION);
            Assert.assertTrue(instruction.isDisplayed(),
                    "Upload instruction is not displayed for " + WORKFLOW_NAME);
            log.checkText("Upload instruction", UPLOAD_INSTRUCTION_FULL, instruction.getText());
        });
    }

    // ── File upload & submission ─────────────────────────────────────────────

    public void baselineExistingState() {
        attachedBubbleBaseline = driver.findElements(ALL_ATTACHED_FILE_BUBBLES).size();
        submittedMessageBaseline = driver.findElements(ALL_SUBMITTED_MESSAGES).size();
        Log.debug("Baselined transcript - {} existing 'file attached' bubble(s), {} existing 'submitted' message(s)",
                attachedBubbleBaseline, submittedMessageBaseline);
    }

    public void uploadFile(Path file) {
        log.step("Upload 1 file: " + file.getFileName());
        log.guardedRun(() -> {
            sleepUninterruptibly(RETRY_SETTLE_BUFFER);
            WebElement input = new WebDriverWait(driver, QUICK_PROBE_TIMEOUT)
                    .until(ExpectedConditions.presenceOfElementLocated(FILE_INPUT));
            input.sendKeys(file.toAbsolutePath().toString());
            log.action("Attached file: {}", file.getFileName());
        });
    }

    // Continues the "Upload 1 file" step - it runs right after the submit click.
    public void verifyFileAttachedBubble(String fileName) {
        log.guardedRun(() -> checkFileAttachedBubble(fileName));
    }

    private void checkFileAttachedBubble(String fileName) {
        try {
            new WebDriverWait(driver, UI_TIMEOUT)
                    .until(d -> d.findElements(ALL_ATTACHED_FILE_BUBBLES).size() > attachedBubbleBaseline);
        } catch (TimeoutException e) {
            throw new TimeoutException("No NEW 'file attached' bubble appeared after uploading " + fileName, e);
        }
        List<WebElement> bubbles = driver.findElements(ALL_ATTACHED_FILE_BUBBLES);
        String lastBubbleText = bubbles.get(bubbles.size() - 1).getText();
        Assert.assertTrue(lastBubbleText.contains(fileName),
                "Attached-file bubble does not contain '" + fileName + "'. Actual: " + lastBubbleText);
        log.checkText("Attached-file bubble for " + fileName, String.format(ATTACHED_BUBBLE_TEMPLATE, fileName), lastBubbleText);
        attachedBubbleBaseline = bubbles.size();
        log.pass("'{}' attached and shown in the chat", fileName);
    }

    public void clickSubmitButton() {
        safeClick(By.xpath("//*[name()='svg' and @data-testid='SendOutlinedIcon']"));
        log.action("Submitted the query");
    }

    public String awaitSubmissionAcknowledgement() {
        log.step("Wait for the request to be acknowledged in the chat");
        return log.guarded(this::doAwaitSubmissionAcknowledgement);
    }

    private String doAwaitSubmissionAcknowledgement() {
        String requestId = waitForNewAcknowledgement();
        log.checkText("Submitted message (Request ID " + requestId + ")", String.format(SUBMITTED_MESSAGE_TEMPLATE, requestId), lastAcknowledgementText);
        Assert.assertTrue(requestId.matches("\\d+"), "Request ID should be numeric but was: " + requestId);
        requestIds.add(requestId);

        statusPagePoller.followAsyncStatusFlow(STATUS_LINK, requestId);
        log.result("Request ID {} acknowledged and checked on the status page", requestId);

        return requestId;
    }

    private String waitForNewAcknowledgement() {
        long start = System.currentTimeMillis();
        try {
            String requestId = new WebDriverWait(driver, BACKEND_TIMEOUT).until(d -> {
                List<WebElement> submitted = d.findElements(ALL_SUBMITTED_MESSAGES);
                if (submitted.size() <= submittedMessageBaseline) {
                    return null;
                }
                String text = submitted.get(submitted.size() - 1).getText();
                String id = parseRequestId(text);
                if (id != null) {
                    lastAcknowledgementText = text;
                }
                return id;
            });

            long elapsedMillis = System.currentTimeMillis() - start;
            log.action("Backend acknowledged the request in {} ms ({}s)", elapsedMillis, elapsedMillis / 1000);
            if (elapsedMillis > EXPECTED_ACK_SECONDS * 1000) {
                Log.warn("Acknowledgement took {}s - above the expected {}s ceiling", elapsedMillis / 1000, EXPECTED_ACK_SECONDS);
            }

            submittedMessageBaseline = driver.findElements(ALL_SUBMITTED_MESSAGES).size();
            return requestId;

        } catch (TimeoutException e) {
            throw new TimeoutException(
                    "Timed out after " + BACKEND_TIMEOUT.getSeconds()
                            + "s waiting for a NEW 'is now submitted' acknowledgement for " + WORKFLOW_NAME, e);
        }
    }

    public List<String> submittedRequestIds() {
        return List.copyOf(requestIds);
    }

    // Continue dialog

    public void clickContinueYes() {
        log.step("Answer YES to 'continue with " + WORKFLOW_NAME + "?'");
        log.guardedRun(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            log.checkText("Continue prompt", CONTINUE_CONFIRMATION_TEXT, driver.findElement(CONTINUE_CONFIRMATION).getText());
            continueDialog.clickYes(CONTINUE_YES, WORKFLOW_NAME);

            waitVisible(UPLOAD_INSTRUCTION);
            log.result("chat is ready for the next file");
        });
    }

    public void clickContinueNo() {
        log.step("Answer NO to 'continue with " + WORKFLOW_NAME + "?'");
        log.guardedRun(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            continueDialog.clickNo(CONTINUE_NO, WORKFLOW_NAME);
            continueDialog.waitUntilNoButtonDisabled(CONTINUE_NO, WORKFLOW_NAME);
            log.result("workflow exited");
        });
    }

    //Private helpers

    private static void sleepUninterruptibly(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Log.warn("Interrupted while waiting before retrying the '{}' selection", WORKFLOW_NAME);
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
