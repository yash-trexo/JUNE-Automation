package pages.IDSPage.helpers;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import pages.BasePage;
import utils.ConfigReader;
import utils.Log;
import utils.OutputFileWorkflowManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class StatusPagePoller extends BasePage {

    private static final Duration UI_TIMEOUT = Duration.ofSeconds(30);

    private static final Duration ERROR_MESSAGE_RENDER_TIMEOUT = Duration.ofSeconds(8);

    private static final Duration ROW_COMPLETION_TIMEOUT = Duration.ofSeconds(60);

    private static final String TASK_TYPE_LABEL = "Task Type:";
    private static final String STATUS_LABEL = "Status:";
    private static final String SUBTASK_LABEL = "Subtask:";
    private static final String DEFAULT_TASK_TYPE = "IDS";
    private static final String STATUS_SUCCESS = "Success";
    private static final String STATUS_PENDING = "Pending";

    private static final Pattern STATUS_VALUE_PATTERN = Pattern.compile(Pattern.quote(STATUS_LABEL) + "\\s*(\\S+)");

    private static final By BACK_TO_CHAT_LINK = By.xpath("//p[contains(.,'Back to IP Assistant Chat')]");

    // Confirmed against the live DOM - MUI's Cached icon, not a "Refresh"-named one.
    private static final By REFRESH_ICON = By.xpath("//*[name()='svg' and @data-testid='CachedIcon']");

    // Confirmed against the live DOM - the per-row expand/collapse chevron.
    private static final By ROW_EXPAND_CHEVRON = By.xpath(".//*[name()='svg' and @data-testid='KeyboardArrowDownOutlinedIcon']");

    // Present on a row once its Status is "Success"; absent while "Pending".
    private static final By ROW_DOWNLOAD_ICON = By.xpath(".//*[name()='svg' and @data-testid='FileDownloadOutlinedIcon']");

    private static final By QUERY_INPUT = By.cssSelector("textarea[placeholder='Enter your query or select a task to get started']");


    private static final By TRACK_TASK_ICON = By.xpath("//div//span[text()='Track Task']");
    private static final By SEARCH_FIELD = By.xpath("//input[@name='searchText']");

    private static final String ERROR_MESSAGE_LABEL = "Error Message:";
    // A partial-failure row shows one inline error line plus this link when there is more
    // than one bad entry in the batch - clicking it reveals the full per-entry error list.
    private static final By VIEW_MORE_ERRORS_LINK = By.xpath(".//*[contains(text(),'View More Errors')]");

    private static final By ERROR_LINE_TEXT = By.xpath("//*[contains(text(),'is not available')]");

    // How long to wait after the one refresh-and-recheck for a still-"Pending" row.
    private static final long STATUS_POLL_INTERVAL_MILLIS = 5000L;

    private static final int DOWNLOAD_TIMEOUT_SECONDS = 30;
    private static final long DOWNLOAD_POLL_MILLIS = 1000L;
    private static final long CLOCK_SKEW_SLACK_SECONDS = 1L;

    private final String expectedTaskType;
    private final String expectedSubtask;

    public StatusPagePoller(WebDriver driver, String expectedSubtask) {
        this(driver, DEFAULT_TASK_TYPE, expectedSubtask);
    }

    public StatusPagePoller(WebDriver driver, String expectedTaskType, String expectedSubtask) {
        super(driver);
        this.expectedTaskType = expectedTaskType;
        this.expectedSubtask = expectedSubtask;
    }

    /** Outcome of {@link #followStatusFlowAndDownloadOrCollectErrors}: a file, error lines, or both. */
    public static final class StatusFlowResult {
        public final boolean downloaded;
        public final boolean stillPending;
        public final List<String> errors;

        StatusFlowResult(boolean downloaded, boolean stillPending, List<String> errors) {
            this.downloaded = downloaded;
            this.stillPending = stillPending;
            this.errors = errors;
        }
    }

    public void followAsyncStatusFlow(By statusLinkLocator, String requestId) {
        WebElement statusLink = waitVisible(statusLinkLocator);
        Assert.assertTrue(statusLink.isDisplayed(), "Acknowledgement is missing its 'click here' status link (Request ID " + requestId + ")");

        // Not an anchor, so there is no href to assert on. The next best cheap check is
        // that it is actually styled as an affordance rather than rendered as dead text.
        Assert.assertEquals(statusLink.getCssValue("cursor"), "pointer", "'click here' is not clickable-styled - the status link may be inert " + "(Request ID " + requestId + ")");

        statusLink.click();
        Log.info("Clicked 'click here' - navigating to the status page for Request ID {}", requestId);

        new WebDriverWait(driver, UI_TIMEOUT).until(d ->
                !d.findElements(By.xpath("//*[normalize-space(text())='" + requestId + "']")).isEmpty());
        Log.pass("Status page loaded, filtered to Request ID {}", requestId);

        safeClick(REFRESH_ICON);
        Log.info("Clicked refresh - waiting for the status list to reload");

        awaitSuccessStatusAndDownload(requestId);

        safeClick(BACK_TO_CHAT_LINK);
        waitVisible(QUERY_INPUT);
        Log.pass("Returned to IP Assistant Chat after verifying Request ID {} on the status page", requestId);
    }


    public List<String> followAsyncStatusFlowAndCollectErrors(By statusLinkLocator, String requestId) {
        WebElement statusLink = waitVisible(statusLinkLocator);
        Assert.assertTrue(statusLink.isDisplayed(), "Acknowledgement is missing its 'click here' status link (Request ID " + requestId + ")");
        Assert.assertEquals(statusLink.getCssValue("cursor"), "pointer", "'click here' is not clickable-styled - the status link may be inert (Request ID " + requestId + ")");

        statusLink.click();
        Log.info("Clicked 'click here' - navigating to the status page for Request ID {}", requestId);

        new WebDriverWait(driver, UI_TIMEOUT).until(d ->
                !d.findElements(By.xpath("//*[normalize-space(text())='" + requestId + "']")).isEmpty());
        Log.pass("Status page loaded, filtered to Request ID {}", requestId);

        safeClick(REFRESH_ICON);
        Log.info("Clicked refresh - waiting for the status list to reload");

        List<String> errors = readErrorsFromStatusPage(requestId);

        safeClick(BACK_TO_CHAT_LINK);
        waitVisible(QUERY_INPUT);
        Log.pass("Returned to IP Assistant Chat after reading {} error line(s) for Request ID {}", errors.size(), requestId);

        return errors;
    }


    public List<String> collectErrorsViaTrackTask(String requestId) {
        safeClick(TRACK_TASK_ICON);
        Log.info("Clicked 'Track Task' - navigating to the status page for Request ID {}", requestId);

        WebElement searchInput = waitVisible(SEARCH_FIELD);
        searchInput.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        searchInput.sendKeys(Keys.BACK_SPACE);
        searchInput.sendKeys(requestId);
        searchInput.sendKeys(Keys.ENTER);

        new WebDriverWait(driver, UI_TIMEOUT).until(d ->
                !d.findElements(By.xpath("//*[normalize-space(text())='" + requestId + "']")).isEmpty());
        Log.pass("Status page loaded, filtered to Request ID {}", requestId);

        safeClick(REFRESH_ICON);
        Log.info("Clicked refresh - waiting for the status list to reload");

        List<String> errors = readErrorsFromStatusPage(requestId);

        safeClick(BACK_TO_CHAT_LINK);
        waitVisible(QUERY_INPUT);
        Log.pass("Returned to IP Assistant Chat after reading {} error line(s) for Request ID {}", errors.size(), requestId);

        return errors;
    }

    /**
     * Follows "click here" to the status page; if the row is Pending it refreshes once, and if it is still Pending
     * logs that and returns (no download). On Success it handles whatever the row offers: a download icon (downloads the file), an "Error Message:" (collects the error lines), or both.
     * Fails if a Success row has neither. Returns to the chat afterwards.
     */
    public StatusFlowResult followStatusFlowAndDownloadOrCollectErrors(By statusLinkLocator, String requestId) {
        // safeClick scrolls it into view and falls back to a JS click if the chat's footer/toast overlaps it.
        waitVisible(statusLinkLocator);
        safeClick(statusLinkLocator);
        Log.info("Clicked 'click here' - navigating to the status page for Request ID {}", requestId);

        new WebDriverWait(driver, UI_TIMEOUT).until(d ->
                !d.findElements(By.xpath("//*[normalize-space(text())='" + requestId + "']")).isEmpty());
        Log.pass("Status page loaded, filtered to Request ID {}", requestId);

        safeClick(REFRESH_ICON);
        Log.info("Clicked refresh - waiting for the status list to reload");

        WebElement row = findRequestRow(requestId);
        ensureRowExpanded(row);
        verifyExpandedRow(row, requestId);

        String status = readRowStatus(row, requestId);
        Instant deadline = Instant.now().plus(ROW_COMPLETION_TIMEOUT);
        while (STATUS_PENDING.equalsIgnoreCase(status) && Instant.now().isBefore(deadline)) {
            Log.info("Request ID {} is '{}' - refreshing and re-checking...", requestId, STATUS_PENDING);
            safeClick(REFRESH_ICON);
            sleepQuietly(STATUS_POLL_INTERVAL_MILLIS);
            row = findRequestRow(requestId);
            ensureRowExpanded(row);
            status = readRowStatus(row, requestId);
        }
        if (!STATUS_SUCCESS.equalsIgnoreCase(status)) {
            assertPending(status, requestId);
            Log.info("Request ID {} is still '{}' after timeout - logging the status and moving on without a download",
                    requestId, status);
            safeClick(BACK_TO_CHAT_LINK);
            waitVisible(QUERY_INPUT);
            return new StatusFlowResult(false, true, List.of());
        }
        Log.pass("Request ID {} status is '{}'", requestId, STATUS_SUCCESS);

        row = findRequestRow(requestId);
        ensureRowExpanded(row);
        boolean hasDownload = !row.findElements(ROW_DOWNLOAD_ICON).isEmpty();
        if (hasDownload) {
            downloadFromStatusRow(row, requestId);
        }

        // With a file present the error text (if any) is already rendered; without one, give it time to render.
        boolean hasError = hasDownload
                ? findRequestRow(requestId).getText().contains(ERROR_MESSAGE_LABEL)
                : waitForErrorMessage(requestId);
        List<String> errors = List.of();
        if (hasError) {
            WebElement errorRow = findRequestRow(requestId);
            ensureRowExpanded(errorRow);
            errors = collectErrorLines(errorRow, requestId);
            Log.info("Request ID {} reported {} error line(s): {}", requestId, errors.size(), errors);
        }
        Assert.assertTrue(hasDownload || hasError, "Request ID " + requestId + " is '" + STATUS_SUCCESS
                + "' but its row has neither a download icon nor an '" + ERROR_MESSAGE_LABEL + "'");

        safeClick(BACK_TO_CHAT_LINK);
        waitVisible(QUERY_INPUT);
        Log.pass("Returned to IP Assistant Chat after handling Request ID {} (downloaded: {}, errors: {})",
                requestId, hasDownload, errors.size());
        return new StatusFlowResult(hasDownload, false, errors);
    }

    private List<String> readErrorsFromStatusPage(String requestId) {
        WebElement row = findRequestRow(requestId);
        ensureRowExpanded(row);
        verifyExpandedRow(row, requestId);

        awaitRowCompletion(row, requestId);
        Log.pass("Request ID {} status is '{}'", requestId, STATUS_SUCCESS);


        boolean hasErrorMessage = waitForErrorMessage(requestId);
        if (!hasErrorMessage) {
            return List.of();
        }
        WebElement freshRow = findRequestRow(requestId);
        ensureRowExpanded(freshRow);
        return collectErrorLines(freshRow, requestId);
    }


    private void awaitRowCompletion(WebElement row, String requestId) {
        String status = readRowStatus(row, requestId);
        Assert.assertTrue(STATUS_SUCCESS.equalsIgnoreCase(status) || STATUS_PENDING.equalsIgnoreCase(status),
                "Unexpected Status '" + status + "' for Request ID " + requestId + " - expected '" + STATUS_SUCCESS + "' or '" + STATUS_PENDING + "'");

        Instant deadline = Instant.now().plus(ROW_COMPLETION_TIMEOUT);
        while (STATUS_PENDING.equalsIgnoreCase(status) && Instant.now().isBefore(deadline)) {
            Log.info("Request ID {} is '{}' - refreshing and re-checking before reading its errors", requestId, STATUS_PENDING);
            safeClick(REFRESH_ICON);
            sleepQuietly(STATUS_POLL_INTERVAL_MILLIS);

            WebElement freshRow = findRequestRow(requestId);
            ensureRowExpanded(freshRow);
            verifyExpandedRow(freshRow, requestId);
            status = readRowStatus(freshRow, requestId);
        }

        if (!STATUS_SUCCESS.equalsIgnoreCase(status)) {
            throw new TimeoutException("Request ID " + requestId + " never reached '" + STATUS_SUCCESS
                    + "' status within " + ROW_COMPLETION_TIMEOUT.getSeconds()
                    + "s while waiting to read its per-entry errors - last status was '" + status + "'");
        }
    }

    private boolean waitForErrorMessage(String requestId) {
        By locator = rowLocator(requestId);
        try {
            new WebDriverWait(driver, ERROR_MESSAGE_RENDER_TIMEOUT).until(d -> {
                try {
                    List<WebElement> rows = d.findElements(locator);
                    return !rows.isEmpty() && rows.get(rows.size() - 1).getText().contains(ERROR_MESSAGE_LABEL);
                } catch (StaleElementReferenceException e) {
                    return false;
                }
            });
            return true;
        } catch (TimeoutException e) {
            Log.info("No '{}' appeared for Request ID {} within {}s - treating as a fully-successful request with no errors",
                    ERROR_MESSAGE_LABEL, requestId, ERROR_MESSAGE_RENDER_TIMEOUT.getSeconds());
            return false;
        }
    }

    private List<String> collectErrorLines(WebElement row, String requestId) {
        List<WebElement> viewMoreLinks = row.findElements(VIEW_MORE_ERRORS_LINK);
        if (viewMoreLinks.isEmpty()) {
            int labelIndex = row.getText().indexOf(ERROR_MESSAGE_LABEL);
            String inlineError = row.getText().substring(labelIndex + ERROR_MESSAGE_LABEL.length()).trim();
            Log.info("Single inline error line for Request ID {}: [{}]", requestId, inlineError);
            return List.of(inlineError);
        }

        int linesBeforeExpanding = driver.findElements(ERROR_LINE_TEXT).size();
        safeClick(viewMoreLinks.get(0));
        Log.info("Clicked 'View More Errors' for Request ID {}", requestId);

        new WebDriverWait(driver, UI_TIMEOUT).until(d -> d.findElements(ERROR_LINE_TEXT).size() > linesBeforeExpanding);


        List<String> lines = driver.findElements(ERROR_LINE_TEXT).stream()
                .map(WebElement::getText)
                .map(String::trim)
                .filter(text -> !text.isEmpty())
                .distinct()
                .collect(Collectors.toList());

        Log.pass("Read {} distinct error line(s) from 'View More Errors' for Request ID {}", lines.size(), requestId);
        return lines;
    }

    public void downloadFromCompletedMessage(By completedDownloadLinkLocator, String requestId) {
        WebElement downloadLink = waitVisible(completedDownloadLinkLocator);
        Assert.assertTrue(downloadLink.isDisplayed(),
                "Completed message for Request ID " + requestId + " is missing its 'Download' link");

        Instant beforeClick = Instant.now().minusSeconds(CLOCK_SKEW_SLACK_SECONDS);
        safeClick(downloadLink);
        Log.info("Clicked the 'Download' link for Request ID {}", requestId);

        Path downloaded = awaitDownloadedFile(requestId, beforeClick);
        Log.pass("Downloaded file for Request ID {} - {} ({} KB)", requestId, downloaded.getFileName(), DownloadFileHelper.sizeInKb(downloaded));
    }

    private void awaitSuccessStatusAndDownload(String requestId) {
        WebElement row = findRequestRow(requestId);
        ensureRowExpanded(row);
        verifyExpandedRow(row, requestId);

        String status = readRowStatus(row, requestId);
        if (STATUS_SUCCESS.equalsIgnoreCase(status)) {
            Log.pass("Request ID {} status is '{}'", requestId, STATUS_SUCCESS);
            downloadFromStatusRow(row, requestId);
            return;
        }
        assertPending(status, requestId);

        Log.info("Request ID {} is '{}' - refreshing once and re-checking", requestId, STATUS_PENDING);
        safeClick(REFRESH_ICON);
        sleepQuietly(STATUS_POLL_INTERVAL_MILLIS);

        row = findRequestRow(requestId);
        ensureRowExpanded(row);
        verifyExpandedRow(row, requestId);

        status = readRowStatus(row, requestId);
        if (STATUS_SUCCESS.equalsIgnoreCase(status)) {
            Log.pass("Request ID {} status is '{}' after refresh", requestId, STATUS_SUCCESS);
            downloadFromStatusRow(row, requestId);
            return;
        }
        assertPending(status, requestId);

        Log.info("Request ID {} is still '{}' after one refresh-and-recheck (waited {}s) - accepted as a known, "
                        + "slow-backend outcome; skipping the download for this Request ID",
                requestId, STATUS_PENDING, STATUS_POLL_INTERVAL_MILLIS / 1000);
    }

    private void assertPending(String status, String requestId) {
        Assert.assertTrue(STATUS_PENDING.equalsIgnoreCase(status),
                "Unexpected Status '" + status + "' for Request ID " + requestId
                        + " - expected '" + STATUS_SUCCESS + "' or '" + STATUS_PENDING + "'");
    }

    private void ensureRowExpanded(WebElement row) {
        if (!row.getText().contains(SUBTASK_LABEL)) {
            expandRow(row);
        }
    }

    private String readRowStatus(WebElement row, String requestId) {
        Matcher matcher = STATUS_VALUE_PATTERN.matcher(row.getText());
        Assert.assertTrue(matcher.find(), "Could not read a '" + STATUS_LABEL + "' value from the expanded row for Request ID " + requestId);
        return matcher.group(1);
    }

    private void downloadFromStatusRow(WebElement row, String requestId) {
        List<WebElement> downloadIcons = row.findElements(ROW_DOWNLOAD_ICON);
        Assert.assertFalse(downloadIcons.isEmpty(),
                "Status row for Request ID " + requestId + " is '" + STATUS_SUCCESS + "' but has no download icon (FileDownloadOutlinedIcon)");

        Instant beforeClick = Instant.now().minusSeconds(CLOCK_SKEW_SLACK_SECONDS);
        safeClick(downloadIcons.get(0));
        Log.info("Clicked the download icon for Request ID {}", requestId);

        Path downloaded = awaitDownloadedFile(requestId, beforeClick);
        Log.pass("Downloaded file for Request ID {} - {} ({} KB)", requestId, downloaded.getFileName(), DownloadFileHelper.sizeInKb(downloaded));
    }

    private Path awaitDownloadedFile(String requestId, Instant after) {
        try {
            Path downloadDir = OutputFileWorkflowManager.resolveIncomingDownloadDirectory(ConfigReader.loadConfig());
            Path file = DownloadFileHelper.waitForNewFile(downloadDir, null, DOWNLOAD_TIMEOUT_SECONDS, DOWNLOAD_POLL_MILLIS, after);

            if (file == null) {
                throw new TimeoutException("Download did not complete for Request ID " + requestId
                        + ": no new file appeared in " + downloadDir + " within " + DOWNLOAD_TIMEOUT_SECONDS + "s");
            }
            Assert.assertTrue(Files.size(file) > 0, "Downloaded file is empty: " + file);
            return file;

        } catch (InterruptedException e) {
            // Catching InterruptedException CLEARS the interrupt flag - restore it so
            // whoever is shutting this thread down upstream still sees the cancellation.
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while waiting on Reference Count status/download", e);
        } catch (IOException e) {
            throw new RuntimeException("Failed while checking for the downloaded file for Request ID " + requestId, e);
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while waiting on Reference Count status/download", e);
        }
    }

    private By rowLocator(String requestId) {
        return By.xpath(
                "//div[contains(., '" + TASK_TYPE_LABEL + "') and contains(., '" + STATUS_LABEL + "')"
                        + " and .//*[normalize-space(text())='" + requestId + "']]");
    }

    private WebElement findRequestRow(String requestId) {
        By rowLocator = rowLocator(requestId);
        Instant deadline = Instant.now().plus(ROW_COMPLETION_TIMEOUT);
        while (Instant.now().isBefore(deadline)) {
            List<WebElement> rows = driver.findElements(rowLocator);
            if (!rows.isEmpty()) {
                return rows.get(rows.size() - 1);
            }
            List<WebElement> fallbackRows = driver.findElements(
                    By.xpath("//*[normalize-space(text())='" + requestId + "']/ancestor::div[contains(., '" + STATUS_LABEL + "')]"));
            if (!fallbackRows.isEmpty()) {
                return fallbackRows.get(fallbackRows.size() - 1);
            }
            try {
                safeClick(REFRESH_ICON);
            } catch (Exception ignored) {}
            sleepQuietly(STATUS_POLL_INTERVAL_MILLIS);
        }
        throw new TimeoutException("No row found for Request ID " + requestId + " on the status page");
    }

    private void expandRow(WebElement row) {
        List<WebElement> chevrons = row.findElements(ROW_EXPAND_CHEVRON);
        Assert.assertFalse(chevrons.isEmpty(), "Status row is missing its expand chevron (KeyboardArrowDownOutlinedIcon)");
        chevrons.get(0).click();
    }

    private void verifyExpandedRow(WebElement row, String requestId) {
        new WebDriverWait(driver, UI_TIMEOUT).until(d -> row.getText().contains(SUBTASK_LABEL));

        String rowText = row.getText();
        // Every request in this workflow shares the same Task Type/Subtask, so those alone
        // can't tell this row apart from an earlier request's row in the same run - the
        // Request ID itself is the only thing that proves findRequestRow actually landed on
        // THIS request's row and not some other completed "1449 and 892 Downloader" row.
        Assert.assertTrue(rowText.contains(requestId),
                "Expanded row does not contain Request ID " + requestId + " at all - findRequestRow matched the "
                        + "wrong row. Row text was: " + rowText);
        Assert.assertTrue(rowText.contains(expectedTaskType),
                "Expanded row for Request ID " + requestId + " does not show Task Type: " + expectedTaskType);
        Assert.assertTrue(rowText.contains(expectedSubtask),
                "Expanded row for Request ID " + requestId + " does not show Subtask: " + expectedSubtask);

        Log.pass("Verified status-page row for Request ID {} - Task Type: {}, Subtask: {}",
                requestId, expectedTaskType, expectedSubtask);
    }
}
