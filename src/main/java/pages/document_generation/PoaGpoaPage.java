package pages.document_generation;

import java.time.Duration;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import pages.JuneChatPage;
import utils.Log;

/**
 * Page Object for Document Generation - "POA / GPOA" flow (37 CFR § 1.32 / § 3.73(c) / § 1.46).
 * Extends {@link JuneChatPage} and encapsulates UI interactions, dropdown selections,
 * prompts, signature confirmations, modal controls, and GPOA transmittal / file upload handling.
 *
 * @author Yash Shrivastava
 */
public class PoaGpoaPage extends JuneChatPage {

	public enum GpoaMode {
		NONE,
		WITH_GPOA,
		WITHOUT_GPOA
	}

	// ──────────────────────────────────────────────────────────
	//  Locators
	// ──────────────────────────────────────────────────────────

	private static final By MODAL_DIALOG = By.xpath(
			"//div[@role='dialog'] | //div[contains(@class,'MuiDialog-paper') or contains(@class,'modal-content') or contains(@class,'modal')]");

	private static final By MODAL_CLOSE_BUTTON = By.xpath(
			"//button[@aria-label='close' or @aria-label='Close' or contains(@class,'close')] " +
			"| //div[@role='dialog']//button[contains(@class,'close') or .//*[local-name()='svg' and @data-testid='CloseIcon']] " +
			"| //*[local-name()='svg' and @data-testid='CloseIcon']/ancestor::button " +
			"| //button[contains(@class, 'modal-close') or contains(@class, 'close-button')]");

	private static final By INVALID_ALERT_POPUP = By.xpath(
			"//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.') " +
			"or contains(normalize-space(), 'provided is invalid')]");

	private static final By POPUP_CLOSE_BUTTON = By.xpath(
			"//button[contains(text(),'OK') or contains(text(),'Ok') or contains(text(),'Close') or contains(text(),'Dismiss') or contains(text(),'Agree')] " +
			"| //*[name()='svg' and (contains(@data-testid,'Close') or contains(@class,'close') or contains(@class,'Close'))]");

	private static final By ATTORNEY_NAME_INPUT = By.xpath(
			"//input[contains(@name, 'attorneyName') or contains(@name, 'practitionerName') or contains(@name, 'AttorneyName') or contains(@placeholder, 'Attorney Name') or contains(@placeholder, 'Practitioner Name') or contains(@placeholder, 'attorney name')] " +
			"| //label[contains(., 'Attorney') or contains(., 'attorney') or contains(., 'Practitioner')]/following-sibling::*//input " +
			"| //div[contains(., 'Attorney') or contains(., 'Practitioner')]/following-sibling::div//input");

	private static final By REGISTRATION_NUMBER_INPUT = By.xpath(
			"//input[contains(@name, 'registrationNumber') or contains(@name, 'regNumber') or contains(@name, 'RegistrationNumber') or contains(@placeholder, 'Registration Number') or contains(@placeholder, 'Reg')] " +
			"| //label[contains(., 'Registration') or contains(., 'registration') or contains(., 'Reg')]/following-sibling::*//input " +
			"| //div[contains(., 'Registration') or contains(., 'registration')]/following-sibling::div//input");

	// ──────────────────────────────────────────────────────────
	//  Constructor
	// ──────────────────────────────────────────────────────────

	public PoaGpoaPage(WebDriver driver) {
		super(driver);
	}

	// ──────────────────────────────────────────────────────────
	//  Navigation & Dropdown Selection
	// ──────────────────────────────────────────────────────────

	@Override
	public void selectDropdownOptionByLabel(String fieldLabel, String optionText) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);

		By optionLocator = By.xpath("//li[@role='option' and (" +
				"contains(normalize-space(), '" + optionText + "') or " +
				"contains(normalize-space(), 'POA / GPOA') or " +
				"contains(normalize-space(), 'POA/GPOA') or " +
				"contains(normalize-space(), 'Power of Attorney') or " +
				"contains(normalize-space(), 'POA') or " +
				"contains(normalize-space(), '37 CFR or 3.73(c)') or " +
				"contains(translate(normalize-space(), 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'poa')" +
				")]");
		By comboboxLocator = By.xpath("//div[@role='combobox' and (.//span[contains(text(),'Document Generation')] or .//span[text()='" + fieldLabel + "'])]");

		// If option is not displayed, click combobox
		if (driver.findElements(optionLocator).isEmpty() || !driver.findElement(optionLocator).isDisplayed()) {
			try {
				WebElement combobox = waitClickable(comboboxLocator);
				try {
					combobox.click();
				} catch (Exception e) {
					((JavascriptExecutor) driver).executeScript("arguments[0].click();", combobox);
				}
				Thread.sleep(1500);
			} catch (Exception e) {
				try {
					WebElement span = driver.findElement(By.xpath("//div//span[contains(text(),'Document Generation')]"));
					((JavascriptExecutor) driver).executeScript("arguments[0].click();", span);
					Thread.sleep(1500);
				} catch (Exception ignored) {}
			}
		}

		WebElement option = new WebDriverWait(driver, Duration.ofSeconds(20))
				.until(ExpectedConditions.elementToBeClickable(optionLocator));
		try {
			option.click();
		} catch (Exception e) {
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", option);
		}

		try {
			Thread.sleep(2000);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
	}

	@Override
	protected String getWorkflowName() {
		return "POA / GPOA";
	}

	// ──────────────────────────────────────────────────────────
	//  Interactive Prompts & Action Buttons
	// ──────────────────────────────────────────────────────────

	/**
	 * Clicks the dynamic 'Yes' / 'YES' button when prompted in the chat flow.
	 */
	public void clickYes() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 25);
		By locator = By.xpath("//button[(translate(normalize-space(), 'YES', 'yes')='yes') and not(@disabled)]");
		try {
			new WebDriverWait(driver, Duration.ofSeconds(25))
					.until(ExpectedConditions.presenceOfElementLocated(locator));
		} catch (Exception ignored) {}

		List<WebElement> buttons = driver.findElements(locator);
		if (!buttons.isEmpty()) {
			WebElement btn = buttons.get(buttons.size() - 1);
			scrollIntoView(btn);
			try {
				btn.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", btn);
			}
		} else {
			safeClick(locator);
		}
		try {
			Thread.sleep(1500);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
	}

	/**
	 * Clicks the dynamic 'No' / 'NO' button when prompted in the chat flow.
	 */
	public void clickNo() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 25);
		By locator = By.xpath("//button[(translate(normalize-space(), 'NO', 'no')='no') and not(@disabled)]");
		try {
			new WebDriverWait(driver, Duration.ofSeconds(25))
					.until(ExpectedConditions.presenceOfElementLocated(locator));
		} catch (Exception ignored) {}

		List<WebElement> buttons = driver.findElements(locator);
		if (!buttons.isEmpty()) {
			WebElement btn = buttons.get(buttons.size() - 1);
			scrollIntoView(btn);
			try {
				btn.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", btn);
			}
		} else {
			safeClick(locator);
		}
		try {
			Thread.sleep(1500);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
	}

	/**
	 * Uploads the GPOA PDF attachment into the file input.
	 */
	public void uploadGpoaFile(String absoluteFilePath) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		By fileInputLocator = By.xpath("//input[@type='file']");
		WebElement fileInput;
		try {
			fileInput = new WebDriverWait(driver, Duration.ofSeconds(20))
					.until(ExpectedConditions.presenceOfElementLocated(fileInputLocator));
		} catch (Exception e) {
			fileInput = driver.findElement(fileInputLocator);
		}

		Log.info("[PoaGpoaPage] Uploading GPOA file: " + absoluteFilePath);
		fileInput.sendKeys(absoluteFilePath);

		// Wait dynamically for the attached file preview or filename text to appear
		try {
			new WebDriverWait(driver, Duration.ofSeconds(15))
					.until(ExpectedConditions.visibilityOfElementLocated(
							By.xpath("//*[contains(text(), 'GPOA.pdf') or contains(text(), 'GPOA')]")));
			Log.info("[PoaGpoaPage] GPOA file upload preview detected.");
		} catch (Exception e) {
			Log.warn("[PoaGpoaPage] Timeout waiting for file upload preview: " + e.getMessage() + ". Falling back to sleep.");
			try {
				Thread.sleep(4000);
			} catch (InterruptedException ignored) {}
		}

		try {
			Thread.sleep(1500);
		} catch (InterruptedException ignored) {}

		Log.info("[PoaGpoaPage] Clicking submit button for GPOA upload.");
		safeClick(SUBMIT_BUTTON);
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
	}

	/**
	 * Clicks the 'Generate Without GPOA' / 'Without GPOA' button.
	 */
	public void clickGenerateWithoutGPOA() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		By btnLocator = By.xpath("//button[contains(translate(., 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'without gpoa') and not(@disabled)]");
		try {
			new WebDriverWait(driver, Duration.ofSeconds(25))
					.until(ExpectedConditions.presenceOfElementLocated(btnLocator));
		} catch (Exception ignored) {}

		List<WebElement> buttons = driver.findElements(btnLocator);
		if (buttons.isEmpty()) {
			buttons = driver.findElements(By.xpath("//*[contains(translate(., 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'without gpoa') and (self::button or @role='button') and not(@disabled)]"));
		}

		if (!buttons.isEmpty()) {
			WebElement btn = buttons.get(buttons.size() - 1);
			scrollIntoView(btn);
			try {
				btn.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", btn);
			}
		} else {
			safeClick(btnLocator);
		}
		try {
			Thread.sleep(1500);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
	}

	// ──────────────────────────────────────────────────────────
	//  Alert & Modal Dialog Handlers
	// ──────────────────────────────────────────────────────────

	/**
	 * Checks if an invalid application number popup is currently visible.
	 */
	public boolean isInvalidApplicationPopupVisible() {
		List<WebElement> popups = driver.findElements(INVALID_ALERT_POPUP);
		for (WebElement p : popups) {
			if (p.isDisplayed()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Retrieves the text of the invalid application popup.
	 */
	public String getInvalidPopupText() {
		WebElement popup = new WebDriverWait(driver, Duration.ofSeconds(30))
				.until(ExpectedConditions.visibilityOfElementLocated(INVALID_ALERT_POPUP));
		return popup.getText().trim();
	}

	/**
	 * Dismisses the alert popup by clicking OK/Close.
	 */
	public void dismissAlertPopup() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
		List<WebElement> closeBtns = driver.findElements(POPUP_CLOSE_BUTTON);
		if (!closeBtns.isEmpty()) {
			try {
				WebElement btn = closeBtns.get(closeBtns.size() - 1);
				btn.click();
				Log.info("[PoaGpoaPage] Dismissed alert popup.");
				Thread.sleep(1500);
			} catch (Exception e) {
				Log.warn("[PoaGpoaPage] Failed to click close button on alert: " + e.getMessage());
			}
		}
	}

	/**
	 * Checks if the modal/dialog is visible.
	 */
	public boolean isModalVisible() {
		List<WebElement> dialogs = driver.findElements(MODAL_DIALOG);
		for (WebElement d : dialogs) {
			if (d.isDisplayed()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Closes the modal by clicking the X / Close button.
	 */
	public void clickModalClose() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		WebElement closeBtn = new WebDriverWait(driver, Duration.ofSeconds(15))
				.until(ExpectedConditions.elementToBeClickable(MODAL_CLOSE_BUTTON));
		safeClick(closeBtn);
		try {
			Thread.sleep(1500);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
	}

	/**
	 * Checks if the modal is closed and no longer visible.
	 */
	public boolean isModalClosed() {
		try {
			return new WebDriverWait(driver, Duration.ofSeconds(10))
					.until(ExpectedConditions.invisibilityOfElementLocated(MODAL_DIALOG));
		} catch (Exception e) {
			List<WebElement> dialogs = driver.findElements(MODAL_DIALOG);
			return dialogs.isEmpty() || !dialogs.get(0).isDisplayed();
		}
	}

	/**
	 * Enters attorney / practitioner name if prompted in chat or modal.
	 */
	public void enterAttorneyName(String name) {
		if (name != null && !name.isBlank()) {
			if (!driver.findElements(ATTORNEY_NAME_INPUT).isEmpty()) {
				WebElement input = waitClickable(ATTORNEY_NAME_INPUT);
				input.clear();
				input.sendKeys(name);
			} else {
				enterInputValueByLabel("InputBox", name);
			}
		}
	}

	/**
	 * Enters attorney registration number if prompted in chat or modal.
	 */
	public void enterRegistrationNumber(String regNumber) {
		if (regNumber != null && !regNumber.isBlank()) {
			if (!driver.findElements(REGISTRATION_NUMBER_INPUT).isEmpty()) {
				WebElement input = waitClickable(REGISTRATION_NUMBER_INPUT);
				input.clear();
				input.sendKeys(regNumber);
			} else {
				enterInputValueByLabel("InputBox", regNumber);
			}
		}
	}
}
