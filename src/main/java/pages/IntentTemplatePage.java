package pages;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import utils.Log;

public class IntentTemplatePage extends BasePage {

	private static final Pattern REQUEST_ID_FROM_MESSAGE = Pattern.compile("Request ID\\s*([A-Za-z0-9-]+)",
			Pattern.CASE_INSENSITIVE);
	private static final Pattern REQUEST_ID_FALLBACK = Pattern.compile("\\b\\d{5,}\\b");
	private static final Pattern STATUS_FALLBACK = Pattern.compile("\\b(SUCCESS|FAILED|FAIL|IN_PROGRESS|PENDING)\\b",
			Pattern.CASE_INSENSITIVE);

	private final By dashboardTile = By.xpath("//img[@alt='JUNE']");
	private final By intentDropdown = By.xpath("//div//span[text()='Bibliographic Data Extraction']");
	private final By chatInput = By.xpath("//*[@placeholder='Enter your query or select a task to get started']");
	private final By submitButton = By.xpath("//*[name()='svg' and @type='submit']");
	private final By chatMessages = By.xpath("//p[not(descendant::img)]");
	private final By requestIdMessages = By.xpath("//p[contains(normalize-space(),'Request ID')]");

	private final By trackTaskMenu = By.xpath("//div//span[text()='Track Task']");
	private final By trackTaskSearchField = By.xpath("//input[@name='searchText']");
	private final By trackTaskRows = By.xpath("//div[contains(normalize-space(), 'Request ID:')]");
	private final By tableHeaders = By.xpath("//thead//th");

	private final By backToChat = By.xpath("//p[contains(text(),'Back to IP Assistant Chat')]");
	private final By confirmYesButton = By.xpath("//button[normalize-space()='Yes' and not(@disabled)]");

	public IntentTemplatePage(WebDriver driver) {
		super(driver);
	}

	public void clickDashboardTile() {
		safeClick(dashboardTile);
	}

	public void selectIntentFromDropdown(String intentName) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		
		// Target option in the Material UI select popover menu
		By optionLocator = By.xpath("//li[@role='option' and contains(normalize-space(), " + toXpathLiteral(intentName) + ")]");

		// Locate combobox header
		WebElement combobox = waitClickable(By.xpath("//div[@role='combobox' and .//span[text()='Bibliographic Data Extraction']]"));
		
		// Check if the dropdown option is already visible/present. If not, or if aria-expanded is false, expand it.
		String isExpanded = combobox.getAttribute("aria-expanded");
		if (isExpanded == null || !isExpanded.equals("true")) {
			try {
				combobox.click();
			} catch (Exception e) {
				try {
					WebElement span = waitClickable(By.xpath("//div//span[text()='Bibliographic Data Extraction']"));
					span.click();
				} catch (Exception ex) {
					((JavascriptExecutor) driver).executeScript("arguments[0].click();", combobox);
				}
			}
			
			// Wait a brief moment for the menu options to load/animate
			try {
				Thread.sleep(1000);
			} catch (InterruptedException ignored) {}
		}

		safeClick(optionLocator);
	}

	public void sendPrompt(String inputText) {
		WebElement input = waitVisible(chatInput);
		wait.until(d -> {
			WebElement el = d.findElement(chatInput);
			return el.isDisplayed() && el.isEnabled();
		});

		// Normalize value: replace all commas with newlines
		String normalizedValue = inputText.replace(",", "\n");

		try {
			input.click();
			input.sendKeys(Keys.chord(Keys.CONTROL, "a"));
			input.sendKeys(Keys.BACK_SPACE);

			String[] lines = normalizedValue.split("\n", -1);
			for (int i = 0; i < lines.length; i++) {
				input.sendKeys(lines[i]);
				if (i < lines.length - 1) {
					input.sendKeys(Keys.chord(Keys.SHIFT, Keys.ENTER));
				}
			}
		} catch (Exception e) {
			((JavascriptExecutor) driver).executeScript(
					"arguments[0].value = arguments[1]; " +
					"arguments[0].dispatchEvent(new Event('input', {bubbles: true})); " +
					"arguments[0].dispatchEvent(new Event('change', {bubbles: true})); " +
					"arguments[0].dispatchEvent(new Event('blur', {bubbles: true}));",
					input, normalizedValue);
		}

		Log.info("[sendPrompt] Value after typing: '" + input.getAttribute("value") + "'");

		// Wait until the submit button is enabled
		try {
			new WebDriverWait(driver, Duration.ofSeconds(20))
				.until(d -> {
					WebElement btn = d.findElement(submitButton);
					String disabledAttr = btn.getAttribute("disabled");
					return disabledAttr == null;
				});
		} catch (Exception e) {
			Log.warn("[IntentTemplatePage] Timeout waiting for submit button to be enabled: " + e.getMessage());
		}

		safeClick(submitButton);

		// Fallback: If the input is still not empty after 2 seconds, retry submit via JS
		try {
			Thread.sleep(2000);
			WebElement textEl = driver.findElement(chatInput);
			String textVal = textEl.getAttribute("value");
			if (textVal != null && !textVal.trim().isEmpty()) {
				Log.info("[IntentTemplatePage] Input field is not empty, retrying submit click via JS...");
				WebElement btn = driver.findElement(submitButton);
				((JavascriptExecutor) driver).executeScript(
						"arguments[0].dispatchEvent(new MouseEvent('click', {bubbles: true, cancelable: true, view: window}));", btn);
			}
		} catch (Exception ignored) {}
	}

	public int getMessageCount() {
		return driver.findElements(chatMessages).size();
	}

	public String waitForNextMessage(int previousMessageCount, String promptText, int timeoutSeconds) {
		final String cleanPrompt = promptText.trim();
		Log.info("[waitForNextMessage] Waiting for messages count > " + previousMessageCount + " (perPromptWaitSeconds = " + timeoutSeconds + "). Clean prompt: '" + cleanPrompt + "'");
		return new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds)).until(d -> {
			List<WebElement> messages = d.findElements(chatMessages);
			if (messages.size() <= previousMessageCount) {
				return null;
			}

			// Look at the new messages that appeared after previousMessageCount
			for (int i = previousMessageCount; i < messages.size(); i++) {
				String text = messages.get(i).getText().trim();
				if (text.isEmpty()) {
					text = messages.get(i).getAttribute("textContent").trim();
				}
				if (!text.isEmpty() && !text.equalsIgnoreCase(cleanPrompt)) {
					return text;
				}
			}
			return null;
		});
	}

	public String runIntentConversationAndCaptureRequestId(String intentName, List<String> prompts,
			int perPromptWaitSeconds, int finalRequestWaitSeconds) {
		if (prompts == null || prompts.isEmpty()) {
			throw new IllegalArgumentException("Prompts list cannot be empty.");
		}

		selectIntentFromDropdown(intentName);

		// Wait for loader to disappear and input box to be ready
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		wait.until(d -> {
			WebElement el = d.findElement(chatInput);
			return el.isDisplayed() && el.isEnabled();
		});

		String lastResponse = null;

		for (String prompt : prompts) {
			int beforeCount = getMessageCount();
			sendPrompt(prompt);
			lastResponse = waitForNextMessage(beforeCount, prompt, perPromptWaitSeconds);
		}

		String requestIdFromMessage = extractRequestIdFromText(lastResponse);
		if (requestIdFromMessage == null) {
			int beforeRequestMessageCount = driver.findElements(requestIdMessages).size();
			String requestIdMessage = waitForRequestIdMessage(beforeRequestMessageCount, finalRequestWaitSeconds);
			requestIdFromMessage = extractRequestIdFromText(requestIdMessage);
		}

		String resolvedRequestId = requestIdFromMessage;
		if (resolvedRequestId == null) {
			Log.info("[IntentTemplatePage] Request ID not found in chat messages. Falling back to Track Task...");
			openTrackTask();
			resolvedRequestId = getLatestRequestIdForIntent(intentName, finalRequestWaitSeconds);
		}

		if (resolvedRequestId == null) {
			throw new IllegalStateException("Unable to capture Request ID for intent: " + intentName);
		}

		Log.info("[IntentTemplatePage] Intent '" + intentName + "' mapped to Request ID: " + resolvedRequestId);
		return resolvedRequestId;
	}

	public void openTrackTask() {
		safeClick(trackTaskMenu);
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
	}

	public String getLatestRequestIdForIntent(String intentName, int timeoutSeconds) {
		searchTrackTask(intentName);

		List<WebElement> rows = new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds))
				.until(ExpectedConditions.presenceOfAllElementsLocatedBy(trackTaskRows));

		String intentLower = intentName.toLowerCase(Locale.ENGLISH);
		for (WebElement row : rows) {
			String rowText = normalizeSpaces(row.getText()).toLowerCase(Locale.ENGLISH);
			if (!rowText.contains(intentLower)) {
				continue;
			}

			String requestId = extractRequestIdFromRow(row);
			if (requestId != null) {
				return requestId;
			}
		}

		return null;
	}

	public String getRequestStatusByRequestId(String requestId, int timeoutSeconds) {
		if (driver.findElements(trackTaskSearchField).isEmpty()) {
			openTrackTask();
		}
		searchTrackTask(requestId);

		By matchingRow = By.xpath("//div[contains(normalize-space(), 'Request ID: " + requestId + "')]");
		WebElement row = new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds)).until(d -> {
			try {
				WebElement el = d.findElement(matchingRow);
				if (el.isDisplayed()) {
					return el;
				}
			} catch (Exception ignored) {}
			return null;
		});

		String statusFromHeader = getCellByHeader(row, Arrays.asList("status"));
		if (statusFromHeader != null && !statusFromHeader.isBlank()) {
			return statusFromHeader.trim();
		}

		Matcher statusMatcher = STATUS_FALLBACK.matcher(normalizeSpaces(row.getText()));
		if (statusMatcher.find()) {
			return statusMatcher.group(1).toUpperCase(Locale.ENGLISH);
		}

		throw new IllegalStateException("Status was not found for Request ID: " + requestId);
	}

	public void backToChatFromTrackTaskIfVisible() {
		if (driver.findElements(backToChat).isEmpty()) {
			return;
		}

		safeClick(backToChat);

		if (!driver.findElements(confirmYesButton).isEmpty()) {
			safeClick(confirmYesButton);
		}

		waitVisible(chatInput);
	}

	private String waitForRequestIdMessage(int previousRequestMessageCount, int timeoutSeconds) {
		return new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds)).until(d -> {
			List<WebElement> messages = d.findElements(requestIdMessages);
			if (messages.size() <= previousRequestMessageCount) {
				return null;
			}

			String text = messages.get(messages.size() - 1).getText().trim();
			return text.isEmpty() ? null : text;
		});
	}

	private void searchTrackTask(String value) {
		WebElement searchInput = waitVisible(trackTaskSearchField);
		searchInput.click();
		searchInput.sendKeys(Keys.chord(Keys.CONTROL, "a"));
		searchInput.sendKeys(Keys.BACK_SPACE);
		searchInput.sendKeys(value);
		searchInput.sendKeys(Keys.ENTER);
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
	}

	private String extractRequestIdFromRow(WebElement row) {
		String requestIdCellText = getCellByHeader(row, Arrays.asList("request id", "request"));
		String extractedFromCell = extractRequestIdFromText(requestIdCellText);
		if (extractedFromCell != null) {
			return extractedFromCell;
		}

		return extractRequestIdFromText(row.getText());
	}

	private String extractRequestIdFromText(String text) {
		if (text == null || text.isBlank()) {
			return null;
		}

		String normalized = normalizeSpaces(text);
		Matcher messageMatcher = REQUEST_ID_FROM_MESSAGE.matcher(normalized);
		if (messageMatcher.find()) {
			return messageMatcher.group(1);
		}

		Matcher fallbackMatcher = REQUEST_ID_FALLBACK.matcher(normalized);
		if (fallbackMatcher.find()) {
			return fallbackMatcher.group();
		}

		String compact = normalized.replaceAll("[^A-Za-z0-9-]", "");
		return compact.isBlank() ? null : compact;
	}

	private String getCellByHeader(WebElement row, List<String> headerKeywords) {
		List<WebElement> headers = driver.findElements(tableHeaders);
		if (headers.isEmpty()) {
			return null;
		}

		int headerIndex = -1;
		for (int i = 0; i < headers.size(); i++) {
			String header = headers.get(i).getText().trim().toLowerCase(Locale.ENGLISH);
			for (String keyword : headerKeywords) {
				if (header.contains(keyword.toLowerCase(Locale.ENGLISH))) {
					headerIndex = i;
					break;
				}
			}
			if (headerIndex >= 0) {
				break;
			}
		}

		if (headerIndex < 0) {
			return null;
		}

		for (int retry = 0; retry < 2; retry++) {
			try {
				List<WebElement> cells = row.findElements(By.tagName("td"));
				if (headerIndex < cells.size()) {
					return cells.get(headerIndex).getText().trim();
				}
				return null;
			} catch (StaleElementReferenceException e) {
				// Retry once when table re-renders.
			}
		}

		return null;
	}

	private String normalizeSpaces(String text) {
		return text == null ? "" : text.replaceAll("\\s+", " ").trim();
	}

	private String toXpathLiteral(String value) {
		if (value.contains("'") && value.contains("\"")) {
			StringBuilder sb = new StringBuilder("concat(");
			char[] chars = value.toCharArray();
			for (int i = 0; i < chars.length; i++) {
				String ch = String.valueOf(chars[i]);
				if (i > 0) {
					sb.append(",");
				}
				if ("'".equals(ch)) {
					sb.append("\"").append(ch).append("\"");
				} else {
					sb.append("'").append(ch).append("'");
				}
			}
			sb.append(")");
			return sb.toString();
		}
		if (value.contains("'")) {
			return "\"" + value + "\"";
		}
		return "'" + value + "'";
	}
}
