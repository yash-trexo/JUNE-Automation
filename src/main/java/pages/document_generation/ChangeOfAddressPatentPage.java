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
 * Page Object for Document Generation - "Change of correspondence address (Patent)" flow.
 * Extends {@link JuneChatPage} and encapsulates UI interactions, dropdown selections,
 * prompts, signature confirmations, modal controls, and customer number / address handling.
 *
 * @author Yash Shrivastava
 */
public class ChangeOfAddressPatentPage extends JuneChatPage {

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
			"or contains(normalize-space(), 'The patent number provided is invalid. Please verify and try again.') " +
			"or contains(normalize-space(), 'provided is invalid')]");

	private static final By POPUP_CLOSE_BUTTON = By.xpath(
			"//button[contains(text(),'OK') or contains(text(),'Ok') or contains(text(),'Close') or contains(text(),'Dismiss') or contains(text(),'Agree')] " +
			"| //*[name()='svg' and (contains(@data-testid,'Close') or contains(@class,'close') or contains(@class,'Close'))]");

	private static final By CORRESPONDENCE_CUSTOMER_NUMBER_RADIO = By.xpath(
			"//input[@type='radio' and (contains(@value, 'customer') or contains(@value, 'Customer'))] " +
			"| //label[contains(., 'Customer Number') or contains(., 'customer number')]//input[@type='radio'] " +
			"| //*[contains(text(), 'Customer Number')]/preceding-sibling::input[@type='radio']");

	private static final By CORRESPONDENCE_INDIVIDUAL_ADDRESS_RADIO = By.xpath(
			"//input[@type='radio' and (contains(@value, 'individual') or contains(@value, 'address') or contains(@value, 'below'))] " +
			"| //label[contains(., 'individual') or contains(., 'Individual') or contains(., 'firm') or contains(., 'Address below')]//input[@type='radio'] " +
			"| //*[contains(text(), 'individual') or contains(text(), 'Individual')]/preceding-sibling::input[@type='radio']");

	private static final By CUSTOMER_NUMBER_INPUT = By.xpath(
			"//input[contains(@name, 'customerNumber') or contains(@name, 'CustomerNumber') or contains(@name, 'custNumber') or contains(@placeholder, 'Customer Number') or contains(@placeholder, 'customer number')] " +
			"| //label[contains(., 'Customer Number')]/following-sibling::*//input " +
			"| //div[contains(., 'Customer Number')]/following-sibling::div//input");

	private static final By STREET_INPUT = By.xpath(
			"//input[contains(@name, 'street') or contains(@name, 'address1') or contains(@name, 'addressLine1') or contains(@name, 'address') or contains(@placeholder, 'Street') or contains(@placeholder, 'Address Line 1') or contains(@placeholder, 'Address')] " +
			"| //label[contains(., 'Street') or contains(., 'Address Line 1') or contains(., 'Address')]/following-sibling::*//input");

	private static final By CITY_INPUT = By.xpath(
			"//input[contains(@name, 'city') or contains(@name, 'City') or contains(@placeholder, 'City') or contains(@placeholder, 'city')] " +
			"| //label[contains(., 'City')]/following-sibling::*//input");

	private static final By STATE_INPUT = By.xpath(
			"//input[contains(@name, 'state') or contains(@name, 'State') or contains(@placeholder, 'State') or contains(@placeholder, 'state')] " +
			"| //label[contains(., 'State')]/following-sibling::*//input");

	private static final By ZIP_INPUT = By.xpath(
			"//input[contains(@name, 'zip') or contains(@name, 'postal') or contains(@name, 'zipCode') or contains(@placeholder, 'Zip') or contains(@placeholder, 'Postal Code')] " +
			"| //label[contains(., 'Zip') or contains(., 'Postal')]/following-sibling::*//input");

	private static final By COUNTRY_INPUT = By.xpath(
			"//input[contains(@name, 'country') or contains(@name, 'Country') or contains(@placeholder, 'Country')] " +
			"| //label[contains(., 'Country')]/following-sibling::*//input");

	private static final By EMAIL_INPUT = By.xpath(
			"//input[contains(@name, 'email') or contains(@name, 'Email') or contains(@type, 'email') or contains(@placeholder, 'Email')] " +
			"| //label[contains(., 'Email')]/following-sibling::*//input");

	private static final By PHONE_INPUT = By.xpath(
			"//input[contains(@name, 'phone') or contains(@name, 'Phone') or contains(@name, 'telephone') or contains(@placeholder, 'Phone')] " +
			"| //label[contains(., 'Phone') or contains(., 'Telephone')]/following-sibling::*//input");

	// ──────────────────────────────────────────────────────────
	//  Constructor
	// ──────────────────────────────────────────────────────────

	public ChangeOfAddressPatentPage(WebDriver driver) {
		super(driver);
	}

	// ──────────────────────────────────────────────────────────
	//  Navigation & Dropdown Selection
	// ──────────────────────────────────────────────────────────

	@Override
	public void selectDropdownOptionByLabel(String fieldLabel, String optionText) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);

		By optionLocator = By.xpath("//li[@role='option' and (contains(normalize-space(), '" + optionText + "') or contains(normalize-space(), 'Change of correspondence address (Patent)') or contains(normalize-space(), 'Change of correspondence address'))]");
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
		return "Change of correspondence address (Patent)";
	}

	// ──────────────────────────────────────────────────────────
	//  Interactive Prompts & Action Buttons
	// ──────────────────────────────────────────────────────────

	/**
	 * Waits for initial patent/application number prompt.
	 */
	public void waitForInitialNumberPrompt() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		By promptLocator = By.xpath("//*[contains(translate(., 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'patent number') " +
				"or contains(translate(., 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'application number') " +
				"or contains(translate(., 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'patent') " +
				"or contains(., 'numbers')]");
		new WebDriverWait(driver, Duration.ofSeconds(60))
				.until(ExpectedConditions.visibilityOfElementLocated(promptLocator));
	}

	/**
	 * Clicks the dynamic 'Yes' / 'YES' button when prompted in the chat flow.
	 */
	public void clickYes() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 20);
		By locator = By.xpath("//button[(translate(normalize-space(), 'YES', 'yes')='yes') and not(@disabled)]");
		try {
			new WebDriverWait(driver, Duration.ofSeconds(20))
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
			Thread.sleep(1000);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
	}

	/**
	 * Clicks the dynamic 'No' / 'NO' button when prompted in the chat flow.
	 */
	public void clickNo() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 20);
		By locator = By.xpath("//button[(translate(normalize-space(), 'NO', 'no')='no') and not(@disabled)]");
		try {
			new WebDriverWait(driver, Duration.ofSeconds(20))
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
			Thread.sleep(1000);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
	}

	// ──────────────────────────────────────────────────────────
	//  Alert & Modal Dialog Handlers
	// ──────────────────────────────────────────────────────────

	/**
	 * Checks if an invalid application or patent number popup is currently visible.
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
	 * Retrieves the text of the invalid application or patent popup.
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
				Log.info("[ChangeOfAddressPatentPage] Dismissed alert popup.");
				Thread.sleep(1500);
			} catch (Exception e) {
				Log.warn("[ChangeOfAddressPatentPage] Failed to click close button on alert: " + e.getMessage());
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

	// ──────────────────────────────────────────────────────────
	//  Correspondence Address Options & Inputs (Helpers)
	// ──────────────────────────────────────────────────────────

	/**
	 * Selects Customer Number radio button for Correspondence Address.
	 */
	public void selectCustomerNumberOption() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
		List<WebElement> radios = driver.findElements(CORRESPONDENCE_CUSTOMER_NUMBER_RADIO);
		if (!radios.isEmpty()) {
			WebElement radio = radios.get(radios.size() - 1);
			scrollIntoView(radio);
			try {
				radio.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", radio);
			}
		}
	}

	/**
	 * Fills Customer Number field.
	 */
	public void enterCustomerNumber(String customerNumber) {
		if (customerNumber != null && !customerNumber.isBlank()) {
			WebElement input = waitClickable(CUSTOMER_NUMBER_INPUT);
			input.clear();
			input.sendKeys(customerNumber);
		}
	}

	/**
	 * Selects Individual Address radio button for Correspondence Address.
	 */
	public void selectIndividualAddressOption() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
		List<WebElement> radios = driver.findElements(CORRESPONDENCE_INDIVIDUAL_ADDRESS_RADIO);
		if (!radios.isEmpty()) {
			WebElement radio = radios.get(radios.size() - 1);
			scrollIntoView(radio);
			try {
				radio.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", radio);
			}
		}
	}

	/**
	 * Fills individual address fields.
	 */
	public void fillIndividualAddress(String street, String city, String state, String zip, String country, String email, String phone) {
		if (street != null) {
			WebElement el = waitClickable(STREET_INPUT);
			el.clear();
			el.sendKeys(street);
		}
		if (city != null) {
			WebElement el = waitClickable(CITY_INPUT);
			el.clear();
			el.sendKeys(city);
		}
		if (state != null) {
			WebElement el = waitClickable(STATE_INPUT);
			el.clear();
			el.sendKeys(state);
		}
		if (zip != null) {
			WebElement el = waitClickable(ZIP_INPUT);
			el.clear();
			el.sendKeys(zip);
		}
		if (country != null) {
			WebElement el = waitClickable(COUNTRY_INPUT);
			el.clear();
			el.sendKeys(country);
		}
		if (email != null) {
			WebElement el = waitClickable(EMAIL_INPUT);
			el.clear();
			el.sendKeys(email);
		}
		if (phone != null) {
			WebElement el = waitClickable(PHONE_INPUT);
			el.clear();
			el.sendKeys(phone);
		}
	}
}
