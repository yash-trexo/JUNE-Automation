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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Sb08GeneratorMenuPage extends BasePage {

    // ── Timeouts ──────────────────────────────────────────────────────────────
    private static final Duration UI_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration QUICK_PROBE_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration OPTION_VISIBLE_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration BUBBLE_RETRY_PROBE_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration RETRY_SETTLE_BUFFER = Duration.ofSeconds(2);
    private static final int MAX_SELECTION_ATTEMPTS = 3;

    private static final Duration BACKEND_TIMEOUT = Duration.ofSeconds(90);
    private static final long EXPECTED_ACK_SECONDS = 60L;

    private static final int DOWNLOAD_TIMEOUT_SECONDS = 30;
    private static final long DOWNLOAD_POLL_MILLIS = 1000L;
    private static final long CLOCK_SKEW_SLACK_SECONDS = 1L;

    // Confirmed live via the screencast walkthrough: regardless of whether PDF or DOCX is
    // selected, the backend always delivers a ZIP archive (e.g. "10050032-1_IDS_<ts>.zip") -
    // never a bare .pdf/.docx file. Matching on ".pdf"/".docx" would never find a file.
    private static final String DOWNLOAD_FILE_TYPE = ".zip";

    // ── Constants ─────────────────────────────────────────────────────────────
    private static final String WORKFLOW_NAME = "SB-08 Generator";

    private static final String APP_NUMBER_QUESTION_TEXT =
            "Do you have the application number for the SB-08 you want to generate?";
    private static final String APPLICATION_NUMBER_INSTRUCTION = "Please enter the application number.";
    // Exact live wording, harvested from a real run.
    private static final String APPLICATION_NUMBER_INSTRUCTION_FULL = APPLICATION_NUMBER_INSTRUCTION + " (Maximum: 1)";
    private static final String REFERENCE_LIST_INSTRUCTION =
            "Please provide a list of patent references to be filled, with the country code prefixed.";
    private static final String REFERENCE_LIST_INSTRUCTION_FULL = REFERENCE_LIST_INSTRUCTION + " (Maximum: 4000)";
    private static final String FORMAT_QUESTION_TEXT = "Select the format type to generate the form.";

    private static final String CONTINUE_CONFIRMATION_TEXT = "Would you like to continue with " + WORKFLOW_NAME + "?";
    private static final String COMPLETED_MESSAGE_TEMPLATE =
            "Your task with Request ID %s has been completed You can download the file using the following link: "
                    + "Download. An email notification has also been sent for your reference.";

    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("ID\\s*(\\d+)");

    /**
     * The two output formats offered by the "Select the format type to generate the form."
     * prompt. Both formats download as a ZIP archive - see {@link #DOWNLOAD_FILE_TYPE} - so
     * this only drives which button is clicked, not the downloaded file's extension.
     */
    public enum GeneratedFormat {
        PDF("PDF"),
        DOCX("DOCX");

        private final String buttonLabel;

        GeneratedFormat(String buttonLabel) {
            this.buttonLabel = buttonLabel;
        }

        public String buttonLabel() {
            return buttonLabel;
        }
    }

    // ── Sidebar locators ─────────────────────────────────────────────────────
    private static final By SB08_GENERATOR_OPTION = By.xpath(
            "//li[@role='option' and contains(.,'" + WORKFLOW_NAME + "')]");

    private static final By ALL_SB08_GENERATOR_BUBBLES = By.xpath(
            "//span[normalize-space()='" + WORKFLOW_NAME + "'][not(ancestor::li[@role='option'])]");

    // ── Step 1: "Do you have the application number...?" (YES/NO) ──────────────
    private static final String APP_NUMBER_QUESTION_ANCHOR = "//*[contains(text(),\"" + APP_NUMBER_QUESTION_TEXT + "\")]";

    private static final By ALL_APP_NUMBER_QUESTIONS = By.xpath(APP_NUMBER_QUESTION_ANCHOR);

    private static final By APP_NUMBER_QUESTION = By.xpath("(" + APP_NUMBER_QUESTION_ANCHOR + ")[last()]");

    private static final By APP_NUMBER_YES = By.xpath(
            "(" + APP_NUMBER_QUESTION_ANCHOR + "/ancestor::div//button[normalize-space()='YES' or normalize-space()='Yes'])[last()]");

    private static final By APP_NUMBER_NO = By.xpath(
            "(" + APP_NUMBER_QUESTION_ANCHOR + "/ancestor::div//button[normalize-space()='NO' or normalize-space()='No'])[last()]");

    // ── Step 2a (only when YES above): application number, max 1 ───────────────
    private static final By ALL_APPLICATION_NUMBER_INSTRUCTIONS = By.xpath(
            "//span[contains(text(),'" + APPLICATION_NUMBER_INSTRUCTION + "')]");

    // ── Step 2b: patent reference list (comma-separated, country-code prefixed) ─
    private static final By ALL_REFERENCE_LIST_INSTRUCTIONS = By.xpath(
            "//span[contains(text(),'" + REFERENCE_LIST_INSTRUCTION + "')]");

    // ── Step 3: "Select the format type to generate the form." (PDF/DOCX) ──────
    private static final String FORMAT_QUESTION_ANCHOR = "//*[contains(text(),\"" + FORMAT_QUESTION_TEXT + "\")]";

    private static final By ALL_FORMAT_QUESTIONS = By.xpath(FORMAT_QUESTION_ANCHOR);

    // Same case fallback as every YES/NO locator in this file and its sibling IDS pages:
    // these buttons are CSS-uppercased for display, but the underlying DOM text is
    // mixed-case ("Pdf"/"Docx") - matching only 'PDF'/'DOCX' never finds them.
    private static final By FORMAT_PDF_BUTTON = By.xpath(
            "(" + FORMAT_QUESTION_ANCHOR + "/ancestor::div//button[normalize-space()='PDF' or normalize-space()='Pdf'])[last()]");

    private static final By FORMAT_DOCX_BUTTON = By.xpath(
            "(" + FORMAT_QUESTION_ANCHOR + "/ancestor::div//button[normalize-space()='DOCX' or normalize-space()='Docx'])[last()]");

    // ── Completion (synchronous only - no "is now submitted"/status-page shape
    //    observed for this workflow; unlike Reference Count/Corresponding RefCheck,
    //    there is no async branch to handle here) ────────────────────────────────
    private static final By ALL_COMPLETED_MESSAGES = By.xpath(
            "//p[contains(.,'Request ID') and contains(.,'has been completed')]");

    private static final By COMPLETED_DOWNLOAD_LINK = By.xpath(
            "(//p[contains(.,'Request ID') and contains(.,'has been completed')]//a[normalize-space()='Download'])[last()]");

    private static final By ALL_NPL_BUTTONS = By.xpath(
            "//button[contains(normalize-space(),'GENERATE WITHOUT NPL') or contains(translate(normalize-space(),'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'WITHOUT NPL')]");

    // ── Continue dialog: scoped by WORKFLOW NAME ────────────────────────────────
    private static final String CONTINUE_ANCHOR = "//*[contains(.,'Would you like to continue with " + WORKFLOW_NAME + "') or contains(text(),'Would you like to continue with " + WORKFLOW_NAME + "')]";

    private static final By CONTINUE_CONFIRMATION = By.xpath("(" + CONTINUE_ANCHOR + ")[last()]");

    private static final By CONTINUE_YES = By.xpath(
            "(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='YES' or normalize-space()='Yes'])[last()]");

    private static final By CONTINUE_NO = By.xpath(
            "(" + CONTINUE_ANCHOR + "/ancestor::div//button[normalize-space()='NO' or normalize-space()='No'])[last()]");

    private static final By WORKFLOW_EXITED_MESSAGE = By.xpath(
            "(//*[contains(text(),'Enter your query or select a task to get started')])[last()]");

    // ── State ─────────────────────────────────────────────────────────────────
    private int bubbleCountBeforeSelection = 0;
    private int completedMessageBaseline = 0;
    private String lastCompletionText;
    private final List<String> requestIds = new ArrayList<>();

    private final IdsDropdownHelper dropdown;
    private final QueryInputHelper queryInput;
    private final ContinueDialogHelper continueDialog;
    private final StepLog log = new StepLog();

    public Sb08GeneratorMenuPage(WebDriver driver) {
        super(driver);
        this.dropdown = new IdsDropdownHelper(driver);
        this.queryInput = new QueryInputHelper(driver);
        this.continueDialog = new ContinueDialogHelper(driver);
    }

    // ── Sidebar actions ───────────────────────────────────────────────────────

    public void clickIdsDropdown() {
        log.step("Open the IDS dropdown");
        log.guardedRun(dropdown::clickIdsDropdown);
    }

    public void baselineExistingState() {
        completedMessageBaseline = driver.findElements(ALL_COMPLETED_MESSAGES).size();
        Log.debug("Baselined transcript - {} existing 'completed' message(s)", completedMessageBaseline);
    }

    public void selectSb08Generator() {
        log.step("Select '" + WORKFLOW_NAME + "' from the IDS dropdown");
        log.guardedRun(this::doSelectSb08Generator);
    }

    private void doSelectSb08Generator() {
        bubbleCountBeforeSelection = driver.findElements(ALL_SB08_GENERATOR_BUBBLES).size();

        for (int attempt = 1; attempt <= MAX_SELECTION_ATTEMPTS; attempt++) {
            boolean clicked = tryClickSb08GeneratorOption();
            if (clicked && newBubbleAppearedWithin(BUBBLE_RETRY_PROBE_TIMEOUT)) {
                return;
            }

            if (attempt == MAX_SELECTION_ATTEMPTS) {
                break; // exhausted retries - verifyNewApplicationNumberQuestion() reports the final failure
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

    private boolean tryClickSb08GeneratorOption() {
        try {
            new WebDriverWait(driver, OPTION_VISIBLE_TIMEOUT)
                    .until(ExpectedConditions.visibilityOfElementLocated(SB08_GENERATOR_OPTION));

            // The option can report visible within milliseconds of the dropdown opening -
            // before the app has finished settling. Give it a real beat before trusting it,
            // same fix already applied to the other IDS menu pages.
            sleepUninterruptibly(RETRY_SETTLE_BUFFER);

            WebElement option = new WebDriverWait(driver, QUICK_PROBE_TIMEOUT)
                    .until(ExpectedConditions.elementToBeClickable(SB08_GENERATOR_OPTION));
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
                    .until(d -> d.findElements(ALL_SB08_GENERATOR_BUBBLES).size() > bubbleCountBeforeSelection);
            return true;
        } catch (TimeoutException e) {
            return false;
        }
    }

    public void verifyIdsDropdownAvailableAfterSelection() {
        log.step("Check the IDS dropdown offers '" + WORKFLOW_NAME + "' again");
        log.guardedRun(() -> {
            dropdown.verifyDropdownAvailableAfterSelection(SB08_GENERATOR_OPTION, WORKFLOW_NAME, QUICK_PROBE_TIMEOUT);
        });
    }

    // ── Step 1: has-application-number branch ───────────────────────────────────

    public int applicationNumberQuestionCount() {
        return driver.findElements(ALL_APP_NUMBER_QUESTIONS).size();
    }

    public void verifyNewApplicationNumberQuestion(int previousCount) {
        log.step("Check the bot asks whether there is an application number");
        log.guardedRun(() -> checkNewApplicationNumberQuestion(previousCount));
    }

    private void checkNewApplicationNumberQuestion(int previousCount) {
        Instant deadline = Instant.now().plusSeconds(60);
        boolean reclicked = false;
        while (Instant.now().isBefore(deadline)) {
            if (driver.findElements(ALL_APP_NUMBER_QUESTIONS).size() > previousCount) {
                List<WebElement> questions = driver.findElements(ALL_APP_NUMBER_QUESTIONS);
                String text = questions.get(questions.size() - 1).getText();
                log.checkText("Application-number question", APP_NUMBER_QUESTION_TEXT, text);
                return;
            }
            if (!reclicked && Instant.now().isAfter(deadline.minusSeconds(45))) {
                try {
                    List<WebElement> yesBtns = driver.findElements(CONTINUE_YES);
                    if (!yesBtns.isEmpty() && yesBtns.get(0).isDisplayed()) {
                        continueDialog.clickYes(CONTINUE_YES, WORKFLOW_NAME);
                        reclicked = true;
                    }
                } catch (Exception ignored) {}
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new TimeoutException("No NEW application-number question appeared for " + WORKFLOW_NAME
                + " - still showing the " + previousCount + " from earlier turns");
    }

    public int applicationNumberInstructionCount() {
        return driver.findElements(ALL_APPLICATION_NUMBER_INSTRUCTIONS).size();
    }

    private void checkNewApplicationNumberInstruction(int previousCount) {
        try {
            new WebDriverWait(driver, UI_TIMEOUT).until(d -> d.findElements(ALL_APPLICATION_NUMBER_INSTRUCTIONS).size() > previousCount);
        } catch (TimeoutException e) {
            throw new TimeoutException("No NEW application-number instruction appeared for " + WORKFLOW_NAME
                    + " - still showing the " + previousCount + " from earlier turns", e);
        }
        List<WebElement> instructions = driver.findElements(ALL_APPLICATION_NUMBER_INSTRUCTIONS);
        String instructionText = instructions.get(instructions.size() - 1).getText();
        log.checkText("Application-number instruction", APPLICATION_NUMBER_INSTRUCTION_FULL, instructionText);
    }

    public int referenceListInstructionCount() {
        return driver.findElements(ALL_REFERENCE_LIST_INSTRUCTIONS).size();
    }

    private void checkNewReferenceListInstruction(int previousCount) {
        try {
            new WebDriverWait(driver, UI_TIMEOUT).until(d -> d.findElements(ALL_REFERENCE_LIST_INSTRUCTIONS).size() > previousCount);
        } catch (TimeoutException e) {
            throw new TimeoutException("No NEW reference-list instruction appeared for " + WORKFLOW_NAME
                    + " - still showing the " + previousCount + " from earlier turns", e);
        }
        List<WebElement> instructions = driver.findElements(ALL_REFERENCE_LIST_INSTRUCTIONS);
        String instructionText = instructions.get(instructions.size() - 1).getText();
        log.checkText("Reference-list instruction", REFERENCE_LIST_INSTRUCTION_FULL, instructionText);
    }

    /**
     * Answers the "Do you have the application number...?" question, which genuinely
     * branches the flow: YES adds an "enter the application number" round-trip before the
     * references prompt; NO skips straight to the references prompt. Confirmed live via
     * the screencast walkthrough - both branches must be exercised, not just YES.
     */
    public void answerHasApplicationNumber(boolean hasApplicationNumber) {
        log.step("Answer " + (hasApplicationNumber ? "YES" : "NO") + " to 'do you have the application number?'");
        log.guardedRun(() -> doAnswerHasApplicationNumber(hasApplicationNumber));
    }

    private void doAnswerHasApplicationNumber(boolean hasApplicationNumber) {
        WebElement question = waitVisible(APP_NUMBER_QUESTION);
        Assert.assertTrue(question.isDisplayed(), "Application-number question is not displayed for " + WORKFLOW_NAME);
        log.checkText("Application-number question", APP_NUMBER_QUESTION_TEXT, question.getText());

        if (hasApplicationNumber) {
            int before = applicationNumberInstructionCount();
            safeClick(APP_NUMBER_YES);
            log.action("Clicked 'YES'");
            checkNewApplicationNumberInstruction(before);
        } else {
            int before = referenceListInstructionCount();
            safeClick(APP_NUMBER_NO);
            log.action("Clicked 'NO'");
            checkNewReferenceListInstruction(before);
        }
    }

    public void enterApplicationNumber(String applicationNumber) {
        log.step("Submit application number: " + applicationNumber);
        log.guardedRun(() -> {
            int before = referenceListInstructionCount();
            queryInput.enterQuery(applicationNumber);
            queryInput.clickSubmitButton();
            checkNewReferenceListInstruction(before);
        });
    }

    // ── Step 2: references + format ─────────────────────────────────────────────

    public void enterReferences(String commaSeparatedReferences) {
        log.step("Submit " + commaSeparatedReferences.split(",").length + " reference(s): " + commaSeparatedReferences.replace(",", ", "));
        log.guardedRun(() -> {
            int before = formatQuestionCount();
            int nplBefore = driver.findElements(ALL_NPL_BUTTONS).size();
            queryInput.enterQuery(commaSeparatedReferences);
            queryInput.clickSubmitButton();

            // Check if intermediate NPL upload prompt appears, click GENERATE WITHOUT NPL if present
            try {
                WebElement nplBtn = new WebDriverWait(driver, Duration.ofSeconds(12))
                        .until(d -> {
                            List<WebElement> btns = d.findElements(ALL_NPL_BUTTONS);
                            if (btns.size() > nplBefore) {
                                WebElement last = btns.get(btns.size() - 1);
                                return (last.isDisplayed() && last.isEnabled()) ? last : null;
                            }
                            return null;
                        });
                safeClick(nplBtn);
                log.action("Clicked 'GENERATE WITHOUT NPL'");
            } catch (Exception ignored) {
                // If NPL prompt does not appear, continue directly to format question
            }

            checkNewFormatQuestion(before);
        });
    }

    public void enterReferences(List<String> references) {
        enterReferences(String.join(",", references));
    }

    public int formatQuestionCount() {
        return driver.findElements(ALL_FORMAT_QUESTIONS).size();
    }

    private void checkNewFormatQuestion(int previousCount) {
        try {
            new WebDriverWait(driver, UI_TIMEOUT).until(d -> d.findElements(ALL_FORMAT_QUESTIONS).size() > previousCount);
        } catch (TimeoutException e) {
            throw new TimeoutException("No NEW format-selection question appeared for " + WORKFLOW_NAME
                    + " - still showing the " + previousCount + " from earlier turns", e);
        }
        List<WebElement> questions = driver.findElements(ALL_FORMAT_QUESTIONS);
        String text = questions.get(questions.size() - 1).getText();
        log.checkText("Format question", FORMAT_QUESTION_TEXT, text);
    }

    public void selectFormat(GeneratedFormat format) {
        log.step("Choose the output format: " + format.buttonLabel());
        log.guardedRun(() -> {
            By button = (format == GeneratedFormat.PDF) ? FORMAT_PDF_BUTTON : FORMAT_DOCX_BUTTON;
            safeClick(button);
            log.action("Clicked '{}'", format.buttonLabel());
        });
    }

    // ── Completion + download ────────────────────────────────────────────────

    /**
     * Waits for the completion message and downloads the generated file. The download is
     * always a ZIP archive regardless of the PDF/DOCX format selected (see
     * {@link #DOWNLOAD_FILE_TYPE}), so the previous round's leftover file is instead ruled
     * out by requiring the new file's modified time to be after the download-link click.
     */
    public String awaitGenerationAndDownload(GeneratedFormat format) {
        log.step("Wait for the request to complete and download the " + format.buttonLabel() + " result");
        return log.guarded(() -> doAwaitGenerationAndDownload(format));
    }

    private String doAwaitGenerationAndDownload(GeneratedFormat format) {
        String requestId = waitForNewCompletion();
        Assert.assertTrue(requestId.matches("\\d+"), "Request ID should be numeric but was: " + requestId);
        requestIds.add(requestId);

        WebElement downloadLink = waitVisible(COMPLETED_DOWNLOAD_LINK);
        Assert.assertTrue(downloadLink.isDisplayed(),
                "Completed message for Request ID " + requestId + " is missing its 'Download' link");

        Instant beforeClick = Instant.now().minusSeconds(CLOCK_SKEW_SLACK_SECONDS);
        safeClick(downloadLink);
        log.action("Clicked the Download link for Request ID {}", requestId);

        Path downloaded = awaitDownloadedFile(requestId, beforeClick, format);
        log.result("Request ID {} - downloaded {} ({} KB), {} format",
                requestId, downloaded.getFileName(), DownloadFileHelper.sizeInKb(downloaded), format.buttonLabel());

        return requestId;
    }

    private String waitForNewCompletion() {
        long start = System.currentTimeMillis();
        try {
            String requestId = new WebDriverWait(driver, BACKEND_TIMEOUT).until(d -> {
                List<WebElement> completed = d.findElements(ALL_COMPLETED_MESSAGES);
                if (completed.size() <= completedMessageBaseline) {
                    return null;
                }
                String text = completed.get(completed.size() - 1).getText();
                String id = parseRequestId(text);
                if (id != null) {
                    lastCompletionText = text;
                }
                return id;
            });

            long elapsedMillis = System.currentTimeMillis() - start;
            log.action("Backend completed the request in {} ms ({}s)", elapsedMillis, elapsedMillis / 1000);
            log.checkText("Completed message (Request ID " + requestId + ")", String.format(COMPLETED_MESSAGE_TEMPLATE, requestId), lastCompletionText);
            if (elapsedMillis > EXPECTED_ACK_SECONDS * 1000) {
                Log.warn("Completion took {}s - above the expected {}s ceiling", elapsedMillis / 1000, EXPECTED_ACK_SECONDS);
            }

            completedMessageBaseline = driver.findElements(ALL_COMPLETED_MESSAGES).size();
            return requestId;

        } catch (TimeoutException e) {
            throw new TimeoutException(
                    "Timed out after " + BACKEND_TIMEOUT.getSeconds()
                            + "s waiting for a NEW 'has been completed' message for " + WORKFLOW_NAME, e);
        }
    }

    private Path awaitDownloadedFile(String requestId, Instant after, GeneratedFormat format) {
        try {
            Path downloadDir = OutputFileWorkflowManager.resolveIncomingDownloadDirectory(ConfigReader.loadConfig());
            Path file = DownloadFileHelper.waitForNewFile(downloadDir, DOWNLOAD_FILE_TYPE, DOWNLOAD_TIMEOUT_SECONDS, DOWNLOAD_POLL_MILLIS, after);

            if (file == null) {
                throw new TimeoutException("Download did not complete for Request ID " + requestId
                        + ": no new '" + DOWNLOAD_FILE_TYPE + "' file appeared in " + downloadDir
                        + " within " + DOWNLOAD_TIMEOUT_SECONDS + "s (selected format: " + format.buttonLabel() + ")");
            }
            Assert.assertTrue(Files.size(file) > 0, "Downloaded file is empty: " + file);
            return file;

        } catch (InterruptedException e) {
            // Catching InterruptedException CLEARS the interrupt flag - restore it so
            // whoever is shutting this thread down upstream still sees the cancellation.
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
        log.step("Answer YES to 'continue with " + WORKFLOW_NAME + "?'");
        int before = log.guarded(() -> {
            continueDialog.waitForConfirmation(CONTINUE_CONFIRMATION);
            log.checkText("Continue prompt", CONTINUE_CONFIRMATION_TEXT, driver.findElement(CONTINUE_CONFIRMATION).getText());
            int count = applicationNumberQuestionCount();
            continueDialog.clickYes(CONTINUE_YES, WORKFLOW_NAME);
            return count;
        });

        // "Yes" leads back to the FIRST step (has-application-number question), not
        // straight to the references prompt - confirmed live via the screencast walkthrough.
        verifyNewApplicationNumberQuestion(before);
        log.result("chat is ready for the next round");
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

    // ── Private helpers ──────────────────────────────────────────────────────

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
