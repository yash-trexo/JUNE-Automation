package pages;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import utils.Log;

/**
 * Shared base class for all JUNE Chat workflow Page Objects.
 * Contains all common UI interactions (input, messages, track task, download, logout).
 * Subclasses only need to override {@link #selectDropdownOptionByLabel(String, String)}
 * and provide a constructor.
 *
 * @author Yash Shrivastava
 */
public abstract class JuneChatPage extends BasePage {

	// ──────────────────────────────────────────────────────────
	//  Shared Locators (single source of truth)
	// ──────────────────────────────────────────────────────────
	protected static final By DASHBOARD_TILE = By.xpath("//img[@alt='JUNE']");
	protected static final By BIBLIO_DROPDOWN = By.xpath("//div//span[text()='Bibliographic Data Extraction']");
	protected static final By QUERY_INPUT = By.xpath("//*[@placeholder='Enter your query or select a task to get started'] | //textarea[contains(@placeholder,'query') or contains(@placeholder,'started')]");
	protected static final By SUBMIT_BUTTON = By.xpath("//button[@type='submit'] | //*[local-name()='svg' and @data-testid='SendIcon']/ancestor::button | //*[local-name()='svg' and @data-testid='SendIcon'] | //*[name()='svg' and @type='submit']/ancestor::button | //*[name()='svg' and @type='submit'] | //button[contains(@class, 'send') or contains(@class, 'Submit')]");
	protected static final By TRACK_TASK_LINK = By.xpath("//div//span[text()='Track Task'] | //*[contains(normalize-space(),'Track Task') and (name()='span' or name()='button' or name()='a' or name()='p')]");
	protected static final By SEARCH_FIELD = By.xpath("//input[@name='searchText'] | //input[contains(@placeholder,'Search') or @type='search']");
	protected static final By DOWNLOAD_ICON = By.xpath("(//*[name()='svg' and contains(@data-testid,'FileDownloadOutlinedIcon')])[1]");
	protected static final By BACK_TO_CHAT = By.xpath("//p[contains(text(),'Back to IP Assistant Chat')]");
	protected static final By YES_BUTTON = By.xpath("//button[(normalize-space()='Yes' or normalize-space()='YES') and not(@disabled)]");
	protected static final By PROFILE_ICON = By.xpath("//*[name()='svg' and @data-testid='PersonIcon']/ancestor::button | //*[name()='svg' and @data-testid='PersonIcon'] | //button[@data-testid='profile-button']");
	protected static final By LOGOUT_BUTTON = By.xpath("//div//span[text()='Logout']");

	private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("Request ID\\s*(\\d+)");

	protected JuneChatPage(WebDriver driver) {
		super(driver);
	}

	// ──────────────────────────────────────────────────────────
	//  Dashboard & Navigation
	// ──────────────────────────────────────────────────────────

	public void clickDashboardTile(String tileText) {
		safeClick(DASHBOARD_TILE);
		try {
			Thread.sleep(3000);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/**
	 * Opens the Bibliographic Data Extraction dropdown and selects a workflow option.
	 * Subclasses override this to select their specific workflow.
	 */
	public abstract void selectDropdownOptionByLabel(String fieldLabel, String optionText);

	/**
	 * Helper: opens the Biblio dropdown and clicks the specified option.
	 * Subclasses call this from their {@link #selectDropdownOptionByLabel} override.
	 */
	protected void openDropdownAndSelect(String optionText) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		
		// Target option in the Material UI select popover menu
		By optionLocator = By.xpath("//li[@role='option' and contains(normalize-space(), '" + optionText + "')]");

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
			
			try {
				Thread.sleep(1500);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}

		// Click the option in the dropdown list
		WebElement option = waitClickable(optionLocator);
		try {
			option.click();
		} catch (Exception e) {
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", option);
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Input Box & Submit
	// ──────────────────────────────────────────────────────────

	public void enterInputValueByLabel(String fieldLabel, String value) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 60);

		try {
			wait.until(ExpectedConditions.visibilityOfElementLocated(QUERY_INPUT));
		} catch (Exception notVis) {
			Log.warn("[JuneChatPage] QUERY_INPUT not visible in enterInputValueByLabel, attempting recovery...");
			ensureInputReadyWithFallback();
		}

		WebElement input = wait.until(ExpectedConditions.visibilityOfElementLocated(QUERY_INPUT));
		wait.until(d -> {
			WebElement el = d.findElement(QUERY_INPUT);
			return el.isDisplayed() && el.isEnabled();
		});

		// Normalize value: replace all commas with newlines
		String normalizedValue = value.replace(",", "\n");

		String[] lines = normalizedValue.split("\n", -1);

		try {
			input.click();
			// Clear existing content via JS to avoid interactability issues
			((JavascriptExecutor) driver).executeScript(
				"var el = arguments[0];" +
				"el.focus();" +
				"var setter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;" +
				"if (!setter) setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;" +
				"setter.call(el, '');" +
				"el.dispatchEvent(new Event('input', { bubbles: true }));",
				input);

			if (lines.length > 50) {
				// Large input: use execCommand('insertText') which triggers React's InputEvent pipeline
				// and works correctly in headless Chrome regardless of element visual height
				Log.info("[JuneChatPage] Large input detected (" + lines.length + " lines). Using JS execCommand insertText strategy.");
				boolean inserted = (Boolean) ((JavascriptExecutor) driver).executeScript(
					"var el = arguments[0];" +
					"var val = arguments[1];" +
					"el.focus();" +
					"return document.execCommand('insertText', false, val);",
					input, normalizedValue);
				if (!inserted) {
					Log.warn("[JuneChatPage] execCommand insertText returned false, falling back to React setter...");
					String jsScript =
						"var input = arguments[0];" +
						"var value = arguments[1];" +
						"var nativeInputValueSetter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;" +
						"nativeInputValueSetter.call(input, value);" +
						"input.dispatchEvent(new Event('input', { bubbles: true }));" +
						"input.dispatchEvent(new Event('change', { bubbles: true }));";
					((JavascriptExecutor) driver).executeScript(jsScript, input, normalizedValue);
				}
				try { Thread.sleep(500); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
			} else {
				input.sendKeys(Keys.chord(Keys.CONTROL, "a"));
				input.sendKeys(Keys.BACK_SPACE);
				for (int i = 0; i < lines.length; i++) {
					input.sendKeys(lines[i]);
					if (i < lines.length - 1) {
						input.sendKeys(Keys.chord(Keys.SHIFT, Keys.ENTER));
					}
				}
			}
		} catch (Exception e) {
			Log.warn("[JuneChatPage] Primary input failed, using React setter fallback: " + e.getMessage());
			String jsScript =
					"var input = arguments[0];" +
					"var value = arguments[1];" +
					"var setter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;" +
					"if (!setter) setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;" +
					"setter.call(input, value);" +
					"input.dispatchEvent(new Event('input', { bubbles: true }));" +
					"input.dispatchEvent(new Event('change', { bubbles: true }));" +
					"input.dispatchEvent(new KeyboardEvent('keydown', { bubbles: true, cancelable: true }));" +
					"input.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, cancelable: true }));";
			((JavascriptExecutor) driver).executeScript(jsScript, input, normalizedValue);
			try {
				Thread.sleep(500);
			} catch (InterruptedException ignored2) {}
		}


		try {
			Thread.sleep(800); // Let React event handlers process and settle
		} catch (InterruptedException ignored) {}

		// Wait until the submit button is enabled
		try {
			new WebDriverWait(driver, Duration.ofSeconds(20))
				.until(d -> {
					WebElement btn = d.findElement(SUBMIT_BUTTON);
					String disabledAttr = btn.getAttribute("disabled");
					return disabledAttr == null;
				});
		} catch (Exception e) {
			Log.warn("[JuneChatPage] Timeout waiting for submit button to be enabled: " + e.getMessage());
		}

		safeClick(SUBMIT_BUTTON);

		// Fallback: If the textarea is still not empty after 2 seconds, retry submit via JS
		try {
			Thread.sleep(2000);
			WebElement textEl = driver.findElement(QUERY_INPUT);
			String textVal = textEl.getAttribute("value");
			if (textVal != null && !textVal.trim().isEmpty()) {
				Log.info("[JuneChatPage] Textarea is not empty, retrying submit click via JS...");
				WebElement btn = driver.findElement(SUBMIT_BUTTON);
				((JavascriptExecutor) driver).executeScript(
						"arguments[0].dispatchEvent(new MouseEvent('click', {bubbles: true, cancelable: true, view: window}));", btn);
			}
		} catch (Exception ignored) {}
	}


	// ──────────────────────────────────────────────────────────
	//  Message Waiting & Parsing
	// ──────────────────────────────────────────────────────────

	public void waitForPrompt(String expectedText) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		String xpathExpression;
		if (expectedText.contains("'")) {
			xpathExpression = "//*[contains(., \"" + expectedText + "\") or contains(normalize-space(), \"" + expectedText + "\")]";
		} else {
			xpathExpression = "//*[contains(., '" + expectedText + "') or contains(normalize-space(), '" + expectedText + "')]";
		}
		By promptLocator = By.xpath(xpathExpression);
		new WebDriverWait(driver, Duration.ofSeconds(60))
			.until(ExpectedConditions.visibilityOfElementLocated(promptLocator));
	}


	public String waitForMessageText(By messageLocator, int timeoutSeconds) {
		return new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds)).until(d -> {
			WebElement message = d.findElement(messageLocator);
			String text = message.getText().trim();
			return text.isEmpty() ? null : text;
		});
	}

	public String waitForMessageContaining(By messageLocator, String expectedSnippet, int timeoutSeconds) {
		return new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds)).until(d -> {
			WebElement message = d.findElement(messageLocator);
			String text = message.getText().trim();
			if (!text.isEmpty() && text.contains(expectedSnippet)) {
				return text;
			}
			return null;
		});
	}

	public String waitForLatestMessageContaining(By messageLocator, String expectedSnippet, int timeoutSeconds) {
		return new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds)).until(d -> {
			List<WebElement> messages = d.findElements(messageLocator);
			if (messages.isEmpty()) {
				return null;
			}

			String lastMatchingText = null;
			for (WebElement message : messages) {
				String text = message.getText().trim();
				if (!text.isEmpty() && text.contains(expectedSnippet)) {
					lastMatchingText = text;
				}
			}
			return lastMatchingText;
		});
	}

	public int getMessageCount(By messageLocator) {
		return driver.findElements(messageLocator).size();
	}

	public String getLastMessageText(By messageLocator) {
		List<WebElement> messages = driver.findElements(messageLocator);
		if (messages.isEmpty()) {
			return null;
		}
		return messages.get(messages.size() - 1).getText().trim();
	}

	public String waitForLatestMessageContaining(By messageLocator, String expectedSnippet, int timeoutSeconds,
			int previousCount) {
		return new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds)).until(d -> {
			List<WebElement> messages = d.findElements(messageLocator);
			if (messages.size() <= previousCount) {
				return null;
			}

			WebElement last = messages.get(messages.size() - 1);
			String text = last.getText().trim();
			if (!text.isEmpty() && text.contains(expectedSnippet)) {
				return text;
			}
			return null;
		});
	}

	public String waitForLatestMessageContaining(By messageLocator, String expectedSnippet, int timeoutSeconds,
			int previousCount, String previousLastText) {
		return new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds)).until(d -> {
			List<WebElement> messages = d.findElements(messageLocator);
			if (messages.isEmpty()) {
				By fallbackLocator = By.xpath("//*[contains(normalize-space(),'" + expectedSnippet + "')]");
				List<WebElement> fallback = d.findElements(fallbackLocator);
				if (fallback.isEmpty()) {
					return null;
				}
				WebElement lastFallback = fallback.get(fallback.size() - 1);
				String fallbackText = lastFallback.getText().trim();
				if (previousLastText != null && fallbackText.equals(previousLastText)) {
					return null;
				}
				return (!fallbackText.isEmpty() && fallbackText.contains(expectedSnippet)) ? fallbackText : null;
			}

			if (messages.size() > previousCount) {
				WebElement last = messages.get(messages.size() - 1);
				String text = last.getText().trim();
				if (!text.isEmpty() && text.contains(expectedSnippet)) {
					return text;
				}
				return null;
			}

			WebElement last = messages.get(messages.size() - 1);
			String text = last.getText().trim();
			if (previousLastText != null && text.equals(previousLastText)) {
				return null;
			}

			return (!text.isEmpty() && text.contains(expectedSnippet)) ? text : null;
		});
	}

	// ──────────────────────────────────────────────────────────
	//  Request ID Extraction
	// ──────────────────────────────────────────────────────────

	public String extractRequestId(String fullMessageText) {
		Matcher matcher = REQUEST_ID_PATTERN.matcher(fullMessageText);
		if (matcher.find()) {
			return matcher.group(1);
		}
		throw new IllegalStateException("Request ID not found in message: " + fullMessageText);
	}

	protected String lastTrackTaskId = null;

	// ──────────────────────────────────────────────────────────
	//  Track Task & Download
	// ──────────────────────────────────────────────────────────

	public void openTrackTask(String trackTaskText) {
		try {
			((JavascriptExecutor) driver).executeScript(
					"document.querySelectorAll('.MuiBackdrop-root').forEach(b => b.remove());" +
					"document.querySelectorAll('[role=\"dialog\"]').forEach(d => d.remove());"
			);
		} catch (Exception ignored) {}
		safeClick(TRACK_TASK_LINK);
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		if (driver.findElements(SEARCH_FIELD).isEmpty()) {
			safeClick(TRACK_TASK_LINK);
			utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
		}
	}

	public void searchTrackTaskByRequestId(String requestId) {
		this.lastTrackTaskId = requestId;
		int attempts = 0;
		while (attempts < 4) {
			try {
				if (driver.findElements(SEARCH_FIELD).isEmpty()) {
					openTrackTask("Track Task");
				}
				WebElement searchInput = new WebDriverWait(driver, Duration.ofSeconds(12))
						.until(ExpectedConditions.visibilityOfElementLocated(SEARCH_FIELD));
				searchInput.click();
				searchInput.sendKeys(Keys.chord(Keys.CONTROL, "a"));
				searchInput.sendKeys(Keys.BACK_SPACE);
				searchInput.sendKeys(requestId);
				searchInput.sendKeys(Keys.ENTER);
				utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);

				By requestRow = By.xpath("//*[contains(normalize-space(),'" + requestId + "')]");
				new WebDriverWait(driver, Duration.ofSeconds(10))
					.until(ExpectedConditions.visibilityOfElementLocated(requestRow));
				return;
			} catch (Exception e) {
				attempts++;
				if (attempts >= 4) {
					throw e;
				}
				Log.info("[JuneChatPage] Request ID " + requestId + " not found on Track Task yet. Retrying in 10 seconds... (Attempt " + attempts + "/4)");
				try {
					Thread.sleep(10000);
				} catch (InterruptedException ie) {
					Thread.currentThread().interrupt();
				}
			}
		}
	}

	public void clickDownloadButton(String buttonText) {
		String targetId = this.lastTrackTaskId;
		Log.info("[JuneChatPage] Waiting to click download button" + (targetId != null ? " for Request ID: " + targetId : "") + "...");

		Instant deadline = Instant.now().plusSeconds(90);

		while (Instant.now().isBefore(deadline)) {
			try {
				// 1 + 2. Failure check, row-specific icon, then filtered global icon
				if (tryClickDownloadIconOnce(targetId)) {
					return;
				}

				// 3. Not visible yet, wait briefly
				Thread.sleep(5000);

				// Re-apply or refresh search filter without resetting the page
				if (targetId != null && !targetId.isBlank()) {
					try {
						WebElement searchInput = driver.findElement(SEARCH_FIELD);
						String currentVal = searchInput.getAttribute("value");
						if (currentVal == null || !currentVal.contains(targetId)) {
							searchInput.click();
							searchInput.sendKeys(Keys.chord(Keys.CONTROL, "a"));
							searchInput.sendKeys(Keys.BACK_SPACE);
							searchInput.sendKeys(targetId);
							searchInput.sendKeys(Keys.ENTER);
						} else {
							List<WebElement> refreshBtns = driver.findElements(By.xpath("//*[name()='svg' and contains(@data-testid,'Refresh')] | //button[.//svg[contains(@data-testid,'Refresh')]]"));
							if (!refreshBtns.isEmpty()) {
								safeClick(refreshBtns.get(0));
							} else {
								searchInput.sendKeys(Keys.ENTER);
							}
						}
						utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
					} catch (Exception ignored) {}
				}
			} catch (IllegalStateException ise) {
				throw ise;
			} catch (Exception e) {
				try { Thread.sleep(5000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
			}
		}

		throw new org.openqa.selenium.TimeoutException("[JuneChatPage] Timed out after 90 seconds waiting for download icon" + (targetId != null ? " for Request ID: " + targetId : ""));
	}

	/**
	 * Single, non-blocking attempt to click the download icon for the given Request ID.
	 *
	 * @return true if a download icon was clicked
	 * @throws IllegalStateException if Track Task shows the task as FAILED
	 */
	private boolean tryClickDownloadIconOnce(String targetId) {
		// 1. If targetId is known, check for row failure first
		if (targetId != null && !targetId.isBlank()) {
			By failedLocator = By.xpath("//*[contains(normalize-space(), '" + targetId + "')]/ancestor::*[contains(., 'Failed') or contains(., 'FAIL')][1]");
			if (!driver.findElements(failedLocator).isEmpty()) {
				throw new IllegalStateException("Track Task indicates task FAILED for Request ID: " + targetId);
			}

			// Try locating download icon within the card/row containing targetId
			By idDownloadIcon = By.xpath("//*[contains(normalize-space(), '" + targetId + "')]/ancestor::div[contains(@class,'MuiPaper') or contains(@class,'MuiBox') or contains(@class,'MuiCard') or contains(@class,'MuiAccordion') or contains(@class,'MuiTableRow') or contains(@class,'row') or position()=1][1]//*[name()='svg' and contains(@data-testid,'FileDownloadOutlinedIcon')]");
			List<WebElement> idIcons = driver.findElements(idDownloadIcon);
			if (!idIcons.isEmpty() && idIcons.get(0).isDisplayed()) {
				safeClick(idIcons.get(0));
				Log.info("[JuneChatPage] Clicked download icon specific to Request ID: " + targetId);
				return true;
			}
		}

		// 2. Fall back to global DOWNLOAD_ICON only if search box is confirmed filtered to targetId (or targetId is null)
		List<WebElement> icons = driver.findElements(DOWNLOAD_ICON);
		if (!icons.isEmpty() && icons.get(0).isDisplayed()) {
			boolean filterMatches = true;
			if (targetId != null && !targetId.isBlank()) {
				try {
					WebElement searchInput = driver.findElement(SEARCH_FIELD);
					String val = searchInput.getAttribute("value");
					filterMatches = (val != null && val.contains(targetId));
				} catch (Exception ignored) {
					filterMatches = false;
				}
			}
			if (filterMatches) {
				safeClick(icons.get(0));
				Log.info("[JuneChatPage] Clicked filtered download icon.");
				return true;
			}
		}
		return false;
	}

	/** @return true if the Track Task screen (search field) is currently displayed. */
	public boolean isTrackTaskPageOpen() {
		return !driver.findElements(SEARCH_FIELD).isEmpty();
	}

	/**
	 * Waits for a (possibly Pending) Track Task request to complete and clicks its download icon.
	 * Polls every 5 seconds and performs a full page refresh every {@code refreshIntervalSeconds},
	 * re-opening Track Task and re-applying the Request ID filter after each refresh.
	 *
	 * @param requestId              the Request ID to download
	 * @param maxWaitSeconds         total time to wait for the task to leave Pending state
	 * @param refreshIntervalSeconds interval between page refreshes
	 */
	public void clickDownloadButtonWithRefresh(String requestId, int maxWaitSeconds, int refreshIntervalSeconds) {
		this.lastTrackTaskId = requestId;
		Log.info(String.format("[JuneChatPage] Waiting up to %ds (refresh every %ds) for download of Request ID: %s",
				maxWaitSeconds, refreshIntervalSeconds, requestId));

		Instant deadline = Instant.now().plusSeconds(maxWaitSeconds);
		Instant nextRefresh = Instant.now().plusSeconds(refreshIntervalSeconds);
		int refreshCount = 0;

		while (Instant.now().isBefore(deadline)) {
			try {
				if (tryClickDownloadIconOnce(requestId)) {
					return;
				}
			} catch (IllegalStateException ise) {
				throw ise;
			} catch (Exception ignored) {
				// transient DOM issue; retry
			}

			if (Instant.now().isAfter(nextRefresh)) {
				refreshCount++;
				Log.info(String.format("[JuneChatPage] Request ID %s still pending. Refreshing page (refresh #%d)...",
						requestId, refreshCount));
				refreshTrackTask(requestId);
				nextRefresh = Instant.now().plusSeconds(refreshIntervalSeconds);
			} else {
				try { Thread.sleep(5000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); return; }
			}
		}

		throw new org.openqa.selenium.TimeoutException(String.format(
				"[JuneChatPage] Request ID %s still not downloadable after %ds (%d page refreshes).",
				requestId, maxWaitSeconds, refreshCount));
	}

	/** Full browser refresh, then navigate back to Track Task and re-filter by Request ID. */
	private void refreshTrackTask(String requestId) {
		try {
			driver.navigate().refresh();
			try { Thread.sleep(3000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
			utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 20);

			if (!isTrackTaskPageOpen()) {
				if (driver.findElements(TRACK_TASK_LINK).isEmpty() && !driver.findElements(DASHBOARD_TILE).isEmpty()) {
					clickDashboardTile("JUNE");
				}
				if (!driver.findElements(TRACK_TASK_LINK).isEmpty()) {
					safeClick(TRACK_TASK_LINK);
				}
			}
			searchTrackTaskByRequestId(requestId);
		} catch (Exception e) {
			Log.warn("[JuneChatPage] Refresh/re-search of Track Task failed (will keep polling): " + e.getMessage());
		}
	}

	public Path waitForDownloadedFile(Path downloadDir, String filenameContains, int timeoutSeconds)
			throws InterruptedException, IOException {
		Instant deadline = Instant.now().plusSeconds(timeoutSeconds);
		while (Instant.now().isBefore(deadline)) {
			Path downloadedFile;
			try (Stream<Path> fileStream = Files.list(downloadDir)) {
				downloadedFile = fileStream.filter(Files::isRegularFile)
						.filter(path -> {
							String fn = path.getFileName().toString().toLowerCase();
							return !fn.endsWith(".crdownload") 
									&& !fn.endsWith(".tmp") 
									&& !fn.endsWith(".part")
									&& !fn.startsWith(".") 
									&& !fn.startsWith("~$")
									&& !fn.contains("chrome") 
									&& !fn.contains("google")
									&& !fn.contains("edge")
									&& !fn.contains("chromium");
						})
						.filter(path -> filenameContains == null || filenameContains.isBlank()
								|| path.getFileName().toString().contains(filenameContains))
						.max(Comparator.comparingLong(path -> path.toFile().lastModified()))
						.orElse(null);
			}

			if (downloadedFile != null) {
				return downloadedFile;
			}
			Thread.sleep(1000);
		}
		return null;
	}

	// ──────────────────────────────────────────────────────────
	//  Back to Chat & Confirm
	// ──────────────────────────────────────────────────────────

	public void backToIPAssistantChatAndConfirm() {
		if (!driver.findElements(BACK_TO_CHAT).isEmpty()) {
			try {
				wait.until(ExpectedConditions.elementToBeClickable(BACK_TO_CHAT));
				safeClick(BACK_TO_CHAT);
				utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
			} catch (Exception ignored) {
				// If click fails, continue to yes/fallback handling below.
			}
		}

		if (!driver.findElements(BACK_TO_CHAT).isEmpty() && driver.findElements(YES_BUTTON).isEmpty()) {
			try {
				safeClick(BACK_TO_CHAT);
			} catch (Exception ignored) {}
		}

		try {
			wait.until(ExpectedConditions.elementToBeClickable(YES_BUTTON));
		} catch (Exception ignored) {
		}

		boolean clickedYes = false;
		if (!driver.findElements(YES_BUTTON).isEmpty()) {
			try {
				safeClick(YES_BUTTON);
				clickedYes = true;
				utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
			} catch (Exception ignored) {
				clickedYes = false;
			}
		}

		String wfName = getWorkflowName();
		if (clickedYes && wfName != null && !wfName.isBlank() && !wfName.equalsIgnoreCase("Template")) {
			try {
				Log.info("[JuneChatPage] Reset confirmed. Re-selecting workflow: " + wfName);
				if (!driver.findElements(DASHBOARD_TILE).isEmpty()) {
					clickDashboardTile("JUNE");
				}
				if (wfName.contains("Patent") || wfName.contains("Trademark") || wfName.contains("Image")) {
					selectDropdownOptionByLabel("Bibliographic Data Extraction", wfName);
				} else {
					selectDropdownOptionByLabel("Document Generation", wfName);
				}
				utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
			} catch (Exception e) {
				Log.warn("[JuneChatPage] Could not automatically re-select workflow " + wfName + ": " + e.getMessage());
			}
		}

		ensureInputReadyWithFallback();
	}

	/**
	 * Returns the workflow name used for fallback recovery (e.g., "US Trademark", "EP Patent").
	 * Subclasses override to provide their workflow-specific name.
	 */
	protected abstract String getWorkflowName();

	private void ensureInputReadyWithFallback() {
		try {
			wait.until(ExpectedConditions.visibilityOfElementLocated(QUERY_INPUT));
			return;
		} catch (Exception ignored) {
			// fall through to recovery
		}

		Log.info("[JuneChatPage] Input not visible, attempting page refresh to recover chat state...");
		try {
			driver.navigate().refresh();
			try { Thread.sleep(3000); } catch (InterruptedException ignored2) {}
			utils.WaitUtils.waitForPageToLoadCompletely(driver, 10);
			if (!driver.findElements(DASHBOARD_TILE).isEmpty()) {
				clickDashboardTile("JUNE");
				try { Thread.sleep(1500); } catch (InterruptedException ignored2) {}
			}
			String wfName = getWorkflowName();
			if (wfName != null && !wfName.isBlank() && !wfName.equalsIgnoreCase("Template")) {
				try {
					if (wfName.contains("Patent") || wfName.contains("Trademark") || wfName.contains("Image")) {
						selectDropdownOptionByLabel("Bibliographic Data Extraction", wfName);
					} else {
						selectDropdownOptionByLabel("Document Generation", wfName);
					}
				} catch (Exception ex) {
					Log.warn("[JuneChatPage] Re-selection during recovery warning: " + ex.getMessage());
				}
			}
			wait.until(ExpectedConditions.visibilityOfElementLocated(QUERY_INPUT));
		} catch (Exception e) {
			Log.error("[JuneChatPage] Failed to recover input state after refresh: " + e.getMessage());
			throw e;
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Logout
	// ──────────────────────────────────────────────────────────

	public void logoutFromProfileMenu(String logoutText) {
		try {
			((JavascriptExecutor) driver).executeScript(
					"document.querySelectorAll('.MuiBackdrop-root').forEach(b => b.remove());" +
					"document.querySelectorAll('[role=\"dialog\"]').forEach(d => d.remove());"
			);
		} catch (Exception ignored) {}
		safeClick(PROFILE_ICON);
		wait.until(ExpectedConditions.visibilityOfElementLocated(LOGOUT_BUTTON));
		safeClick(LOGOUT_BUTTON);
	}

	// ──────────────────────────────────────────────────────────
	//  Utility: Clear query input
	// ──────────────────────────────────────────────────────────

	public void clearQueryInput() {
		WebElement input = wait.until(ExpectedConditions.visibilityOfElementLocated(QUERY_INPUT));
		input.click();
		input.sendKeys(Keys.chord(Keys.CONTROL, "a"));
		input.sendKeys(Keys.BACK_SPACE);
	}

	/**
	 * Hook method called after query input submission.
	 * Default implementation is a no-op. Subclasses can override if needed.
	 */
	public void postSubmitHook() {
		// No-op by default
	}
}
