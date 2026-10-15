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
 * Page Object for Document Generation - "PoA/Revocation of PoA/Correspondence Add Change" flow
 * (37 CFR § 1.32, § 1.33, § 1.36, § 3.73(c)).
 *
 * <p>Extends {@link JuneChatPage} and encapsulates all UI elements, inputs, radio options,
 * checkboxes, textareas, modal controls, and state verifications for this intent.</p>
 *
 * @author Yash Shrivastava
 */
public class PoaRevocationAddressChangePage extends JuneChatPage {

	// ──────────────────────────────────────────────────────────
	//  Locators
	// ──────────────────────────────────────────────────────────

	// Modal / Dialog Locators
	private static final By MODAL_DIALOG = By.xpath(
			"//div[@role='dialog'] | //div[contains(@class,'MuiDialog-paper') or contains(@class,'modal-content') or contains(@class,'modal')]");
	private static final By MODAL_CLOSE_BUTTON = By.xpath(
			"//button[@aria-label='close' or @aria-label='Close' or contains(@class,'close')] " +
			"| //div[@role='dialog']//button[contains(@class,'close') or .//*[local-name()='svg' and @data-testid='CloseIcon']] " +
			"| //*[local-name()='svg' and @data-testid='CloseIcon']/ancestor::button " +
			"| //button[contains(@class, 'modal-close') or contains(@class, 'close-button')]");

	// Invalid application number popup
	private static final By INVALID_ALERT_POPUP = By.xpath(
			"//*[contains(normalize-space(), 'The application number provided is invalid. Please verify and try again.') " +
			"or contains(normalize-space(), 'The patent number provided is invalid. Please verify and try again.') " +
			"or contains(normalize-space(), 'provided is invalid')]");

	private static final By POPUP_CLOSE_BUTTON = By.xpath(
			"//button[contains(text(),'OK') or contains(text(),'Ok') or contains(text(),'Close') or contains(text(),'Dismiss') or contains(text(),'Agree')] " +
			"| //*[name()='svg' and (contains(@data-testid,'Close') or contains(@class,'close') or contains(@class,'Close'))]");

	// Section 1: Applicant Address Update Locators
	private static final By APPLICANT_ADDRESS_CUSTOMER_NUMBER_RADIO = By.xpath(
			"//div[contains(., 'Applicant Address') or contains(., 'applicant address') or contains(., 'Applicant address')]//input[@type='radio' and (contains(@value, 'customer') or contains(@value, 'Customer'))] " +
			"| //label[contains(., 'Customer Number') and (ancestor::div[contains(., 'Applicant Address') or contains(., 'applicant address')])]//input[@type='radio'] " +
			"| (//div[contains(., 'Applicant Address') or contains(., 'update the Applicant Address')]//input[@type='radio'])[1] " +
			"| (//label[contains(., 'Customer Number')])[1]//input[@type='radio']");

	private static final By APPLICANT_ADDRESS_INDIVIDUAL_RADIO = By.xpath(
			"//div[contains(., 'Applicant Address') or contains(., 'applicant address') or contains(., 'Applicant address')]//input[@type='radio' and (contains(@value, 'individual') or contains(@value, 'address') or contains(@value, 'below'))] " +
			"| //label[(contains(., 'individual') or contains(., 'Individual') or contains(., 'firm') or contains(., 'Address below')) and (ancestor::div[contains(., 'Applicant Address') or contains(., 'applicant address')])]//input[@type='radio'] " +
			"| (//div[contains(., 'Applicant Address') or contains(., 'update the Applicant Address')]//input[@type='radio'])[2]");

	private static final By APPLICANT_CUSTOMER_NUMBER_INPUT = By.xpath(
			"//div[contains(., 'Applicant Address') or contains(., 'applicant address') or contains(., 'update the Applicant Address')]//input[contains(@name, 'customer') or contains(@name, 'Customer') or contains(@placeholder, 'Customer')] " +
			"| (//input[contains(@name, 'customer') or contains(@name, 'Customer') or contains(@placeholder, 'Customer')])[1]");

	private static final By APPLICANT_STREET_INPUT = By.xpath(
			"//div[contains(., 'Applicant Address') or contains(., 'applicant address') or contains(., 'update the Applicant Address')]//input[contains(@name, 'street') or contains(@name, 'address1') or contains(@name, 'addressLine1') or contains(@placeholder, 'Address') or contains(@placeholder, 'Street')] " +
			"| (//input[contains(@name, 'street') or contains(@name, 'address1') or contains(@placeholder, 'Street') or contains(@placeholder, 'Address')])[1]");

	private static final By APPLICANT_CITY_INPUT = By.xpath(
			"//div[contains(., 'Applicant Address') or contains(., 'applicant address') or contains(., 'update the Applicant Address')]//input[contains(@name, 'city') or contains(@name, 'City') or contains(@placeholder, 'City')] " +
			"| (//input[contains(@name, 'city') or contains(@name, 'City') or contains(@placeholder, 'City')])[1]");

	private static final By APPLICANT_STATE_INPUT = By.xpath(
			"//div[contains(., 'Applicant Address') or contains(., 'applicant address') or contains(., 'update the Applicant Address')]//input[contains(@name, 'state') or contains(@name, 'State') or contains(@placeholder, 'State')] " +
			"| (//input[contains(@name, 'state') or contains(@name, 'State') or contains(@placeholder, 'State')])[1]");

	private static final By APPLICANT_ZIP_INPUT = By.xpath(
			"//div[contains(., 'Applicant Address') or contains(., 'applicant address') or contains(., 'update the Applicant Address')]//input[contains(@name, 'zip') or contains(@name, 'postal') or contains(@name, 'zipCode') or contains(@placeholder, 'Zip') or contains(@placeholder, 'Postal Code')] " +
			"| (//input[contains(@name, 'zip') or contains(@name, 'postal') or contains(@placeholder, 'Zip') or contains(@placeholder, 'Postal Code')])[1]");

	private static final By APPLICANT_COUNTRY_INPUT = By.xpath(
			"//div[contains(., 'Applicant Address') or contains(., 'applicant address') or contains(., 'update the Applicant Address')]//input[contains(@name, 'country') or contains(@name, 'Country') or contains(@placeholder, 'Country')] " +
			"| (//input[contains(@name, 'country') or contains(@name, 'Country') or contains(@placeholder, 'Country')])[1]");

	// Section 2: Correspondence Address Update Locators
	private static final By CORRESPONDENCE_CUSTOMER_NUMBER_RADIO = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[@type='radio' and (contains(@value, 'customer') or contains(@value, 'Customer'))] " +
			"| //label[contains(., 'Customer Number') and (ancestor::div[contains(., 'correspondence') or contains(., 'Correspondence')])]//input[@type='radio'] " +
			"| (//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[@type='radio'])[1]");

	private static final By CORRESPONDENCE_INDIVIDUAL_RADIO = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[@type='radio' and (contains(@value, 'individual') or contains(@value, 'address') or contains(@value, 'below'))] " +
			"| //label[(contains(., 'individual') or contains(., 'Individual') or contains(., 'firm') or contains(., 'Address below')) and (ancestor::div[contains(., 'correspondence') or contains(., 'Correspondence')])]//input[@type='radio'] " +
			"| (//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[@type='radio'])[2]");

	private static final By CORRESPONDENCE_CUSTOMER_NUMBER_INPUT = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[contains(@name, 'customer') or contains(@name, 'Customer') or contains(@placeholder, 'Customer')] " +
			"| //input[contains(@name, 'corrCustomerNumber') or contains(@name, 'correspondenceCustomerNumber')] " +
			"| (//input[contains(@name, 'customer') or contains(@name, 'Customer') or contains(@placeholder, 'Customer')])[last()]");

	private static final By CORRESPONDENCE_STREET_INPUT = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[contains(@name, 'street') or contains(@name, 'address1') or contains(@name, 'addressLine1') or contains(@placeholder, 'Address') or contains(@placeholder, 'Street')] " +
			"| (//input[contains(@name, 'street') or contains(@name, 'address1') or contains(@placeholder, 'Street') or contains(@placeholder, 'Address')])[last()]");

	private static final By CORRESPONDENCE_CITY_INPUT = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[contains(@name, 'city') or contains(@name, 'City') or contains(@placeholder, 'City')] " +
			"| (//input[contains(@name, 'city') or contains(@name, 'City') or contains(@placeholder, 'City')])[last()]");

	private static final By CORRESPONDENCE_STATE_INPUT = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[contains(@name, 'state') or contains(@name, 'State') or contains(@placeholder, 'State')] " +
			"| (//input[contains(@name, 'state') or contains(@name, 'State') or contains(@placeholder, 'State')])[last()]");

	private static final By CORRESPONDENCE_ZIP_INPUT = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[contains(@name, 'zip') or contains(@name, 'postal') or contains(@name, 'zipCode') or contains(@placeholder, 'Zip') or contains(@placeholder, 'Postal Code')] " +
			"| (//input[contains(@name, 'zip') or contains(@name, 'postal') or contains(@placeholder, 'Zip') or contains(@placeholder, 'Postal Code')])[last()]");

	private static final By CORRESPONDENCE_COUNTRY_INPUT = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[contains(@name, 'country') or contains(@name, 'Country') or contains(@placeholder, 'Country')] " +
			"| (//input[contains(@name, 'country') or contains(@name, 'Country') or contains(@placeholder, 'Country')])[last()]");

	private static final By CORRESPONDENCE_EMAIL_INPUT = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[contains(@name, 'email') or contains(@type, 'email') or contains(@placeholder, 'Email')] " +
			"| //input[contains(@name, 'email') or contains(@type, 'email') or contains(@placeholder, 'Email')]");

	private static final By CORRESPONDENCE_PHONE_INPUT = By.xpath(
			"//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[contains(@name, 'phone') or contains(@placeholder, 'Phone')] " +
			"| //input[contains(@name, 'phone') or contains(@placeholder, 'Phone')]");

	// Section 3: "I am the:" Capacity / Authority Locators
	private static final By I_AM_THE_APPLICANT_RADIO = By.xpath(
			"//input[@type='radio' and (contains(@value, 'applicant') or contains(@value, 'Applicant'))] " +
			"| //label[contains(normalize-space(), 'Applicant') and not(contains(normalize-space(), 'Address'))]//input[@type='radio'] " +
			"| (//div[contains(., 'I am the') or contains(., 'Capacity')]//input[@type='radio'])[1]");

	private static final By I_AM_THE_ASSIGNEE_RADIO = By.xpath(
			"//input[@type='radio' and (contains(@value, 'assignee') or contains(@value, 'Assignee') or contains(@value, '3.73'))] " +
			"| //label[contains(normalize-space(), 'Assignee') or contains(normalize-space(), '3.73')]//input[@type='radio'] " +
			"| (//div[contains(., 'I am the') or contains(., 'Capacity')]//input[@type='radio'])[2]");

	private static final By I_AM_THE_PRACTITIONER_RADIO = By.xpath(
			"//input[@type='radio' and (contains(@value, 'practitioner') or contains(@value, 'Practitioner') or contains(@value, '1.34') or contains(@value, 'attorney'))] " +
			"| //label[contains(normalize-space(), 'Practitioner') or contains(normalize-space(), 'practitioner') or contains(normalize-space(), '1.34')]//input[@type='radio'] " +
			"| (//div[contains(., 'I am the') or contains(., 'Capacity')]//input[@type='radio'])[3]");

	private static final By ASSIGNEE_NAME_INPUT = By.xpath(
			"//input[contains(@name, 'assignee') or contains(@name, 'Assignee') or contains(@placeholder, 'Assignee') or contains(@placeholder, 'assignee')] " +
			"| //label[contains(., 'Assignee')]/following-sibling::*//input");

	private static final By SIGNATORY_TITLE_INPUT = By.xpath(
			"//input[contains(@name, 'title') or contains(@name, 'Title') or contains(@placeholder, 'Title') or contains(@placeholder, 'title')] " +
			"| //label[contains(., 'Title')]/following-sibling::*//input");

	// Section 4: Signature & Mandatory Field Locators
	private static final By SIGNATURE_CHECKBOX = By.xpath(
			"//input[@type='checkbox' and (contains(@name, 'signature') or contains(@name, 'Signature') or contains(@id, 'signature'))] " +
			"| //label[contains(., 'Signature') or contains(., 'signature') or contains(., 'Sign')]//input[@type='checkbox'] " +
			"| //*[contains(text(), 'Signature') or contains(text(), 'signature')]/ancestor::label//input");

	private static final By PRACTITIONER_NAME_INPUT = By.xpath(
			"//input[contains(@name, 'name') or contains(@name, 'practitionerName') or contains(@name, 'attorneyName') or contains(@placeholder, 'Name') or contains(@placeholder, 'Practitioner Name') or contains(@placeholder, \"Attorney's name\") or contains(@placeholder, 'Name of Practitioner')] " +
			"| //label[contains(., 'Name') or contains(., 'Practitioner')]/following-sibling::*//input " +
			"| //div[contains(., 'Practitioner Name') or contains(., 'Name')]/following-sibling::div//input");

	private static final By PRACTITIONER_REG_NUMBER_INPUT = By.xpath(
			"//input[contains(@name, 'registrationNumber') or contains(@name, 'regNumber') or contains(@name, 'regNo') or contains(@placeholder, 'Registration Number') or contains(@placeholder, 'Reg')] " +
			"| //label[contains(., 'Registration') or contains(., 'Reg')]/following-sibling::*//input " +
			"| //div[contains(., 'Registration Number')]/following-sibling::div//input");

	private static final By SUBMIT_MODAL_BUTTON = By.xpath(
			"//button[@type='submit' and not(contains(@class, 'send'))] " +
			"| //div[@role='dialog']//button[contains(normalize-space(), 'Submit') or contains(normalize-space(), 'Generate') or contains(normalize-space(), 'Save')] " +
			"| //button[contains(normalize-space(), 'Submit Request') or contains(normalize-space(), 'Generate Document') or contains(normalize-space(), 'Submit')]");

	private static final By DISABLED_SUBMIT_MODAL_BUTTON = By.xpath(
			"//button[contains(@class, 'Mui-disabled') and (contains(normalize-space(), 'Submit') or @disabled)] " +
			"| //button[@disabled and contains(normalize-space(), 'Submit')]");

	// ──────────────────────────────────────────────────────────
	//  Constructor
	// ──────────────────────────────────────────────────────────

	public PoaRevocationAddressChangePage(WebDriver driver) {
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
				"contains(normalize-space(), 'PoA/Revocation') or " +
				"contains(normalize-space(), 'Revocation of PoA') or " +
				"contains(normalize-space(), 'Correspondence Add Change') or " +
				"contains(normalize-space(), 'PoA / Revocation') or " +
				"contains(normalize-space(), 'PoA/Revocation of PoA/Correspondence Add Change') or " +
				"contains(translate(normalize-space(), 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'revocation')" +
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
		return "PoA/Revocation of PoA/Correspondence Add Change";
	}

	// ──────────────────────────────────────────────────────────
	//  Modal / Cancellation Controls
	// ──────────────────────────────────────────────────────────

	public boolean isModalVisible() {
		List<WebElement> dialogs = driver.findElements(MODAL_DIALOG);
		for (WebElement d : dialogs) {
			if (d.isDisplayed()) {
				return true;
			}
		}
		return false;
	}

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

	public boolean isModalClosed() {
		try {
			return new WebDriverWait(driver, Duration.ofSeconds(10))
					.until(ExpectedConditions.invisibilityOfElementLocated(MODAL_DIALOG));
		} catch (Exception e) {
			List<WebElement> dialogs = driver.findElements(MODAL_DIALOG);
			return dialogs.isEmpty() || !dialogs.get(0).isDisplayed();
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Applicant Address Update Section
	// ──────────────────────────────────────────────────────────

	public void selectApplicantAddressCustomerNumberOption(String customerNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		try {
			WebElement radio = waitClickable(APPLICANT_ADDRESS_CUSTOMER_NUMBER_RADIO);
			safeClick(radio);
		} catch (Exception e) {
			WebElement el = driver.findElement(APPLICANT_ADDRESS_CUSTOMER_NUMBER_RADIO);
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}

		if (customerNumber != null && !driver.findElements(APPLICANT_CUSTOMER_NUMBER_INPUT).isEmpty()) {
			safeType(APPLICANT_CUSTOMER_NUMBER_INPUT, customerNumber);
		}
	}

	public void selectApplicantAddressIndividualOption(String street, String city, String state, String zip, String country) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		try {
			WebElement radio = waitClickable(APPLICANT_ADDRESS_INDIVIDUAL_RADIO);
			safeClick(radio);
		} catch (Exception e) {
			WebElement el = driver.findElement(APPLICANT_ADDRESS_INDIVIDUAL_RADIO);
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}

		if (street != null) {
			safeTypeIfPresent(APPLICANT_STREET_INPUT, street);
		}
		if (city != null) {
			safeTypeIfPresent(APPLICANT_CITY_INPUT, city);
		}
		if (state != null) {
			safeTypeIfPresent(APPLICANT_STATE_INPUT, state);
		}
		if (zip != null) {
			safeTypeIfPresent(APPLICANT_ZIP_INPUT, zip);
		}
		if (country != null) {
			safeTypeIfPresent(APPLICANT_COUNTRY_INPUT, country);
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Correspondence Address Section
	// ──────────────────────────────────────────────────────────

	public void selectCorrespondenceCustomerNumberOption(String customerNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		try {
			WebElement radio = waitClickable(CORRESPONDENCE_CUSTOMER_NUMBER_RADIO);
			safeClick(radio);
		} catch (Exception e) {
			WebElement el = driver.findElement(CORRESPONDENCE_CUSTOMER_NUMBER_RADIO);
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}

		if (customerNumber != null) {
			safeTypeIfPresent(CORRESPONDENCE_CUSTOMER_NUMBER_INPUT, customerNumber);
		}
	}

	public void selectCorrespondenceIndividualOption(String street, String city, String state,
			String zip, String country, String email, String phone) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		try {
			WebElement radio = waitClickable(CORRESPONDENCE_INDIVIDUAL_RADIO);
			safeClick(radio);
		} catch (Exception e) {
			WebElement el = driver.findElement(CORRESPONDENCE_INDIVIDUAL_RADIO);
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}

		if (street != null) {
			safeTypeIfPresent(CORRESPONDENCE_STREET_INPUT, street);
		}
		if (city != null) {
			safeTypeIfPresent(CORRESPONDENCE_CITY_INPUT, city);
		}
		if (state != null) {
			safeTypeIfPresent(CORRESPONDENCE_STATE_INPUT, state);
		}
		if (zip != null) {
			safeTypeIfPresent(CORRESPONDENCE_ZIP_INPUT, zip);
		}
		if (country != null) {
			safeTypeIfPresent(CORRESPONDENCE_COUNTRY_INPUT, country);
		}
		if (email != null) {
			safeTypeIfPresent(CORRESPONDENCE_EMAIL_INPUT, email);
		}
		if (phone != null) {
			safeTypeIfPresent(CORRESPONDENCE_PHONE_INPUT, phone);
		}
	}

	public void selectPractitionersNamedBelowOption(String practitionerName, String regNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		By namedBelowRadio = By.xpath(
				"//input[@type='radio' and (contains(@value, 'named') or contains(@value, 'below'))] " +
				"| //label[contains(., 'named below') or contains(., 'Practitioner(s) named')]//input[@type='radio'] " +
				"| (//div[contains(., 'Applicant Address') or contains(., 'update the Applicant Address')]//input[@type='radio'])[3]");
		try {
			WebElement radio = waitClickable(namedBelowRadio);
			safeClick(radio);
		} catch (Exception e) {
			try {
				WebElement el = driver.findElement(namedBelowRadio);
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
			} catch (Exception ignored) {}
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}

		if (practitionerName != null) {
			safeTypeIfPresent(PRACTITIONER_NAME_INPUT, practitionerName);
		}
		if (regNumber != null) {
			safeTypeIfPresent(PRACTITIONER_REG_NUMBER_INPUT, regNumber);
		}
	}

	// ──────────────────────────────────────────────────────────
	//  "I am the:" Capacity / Authority Section (If present)
	// ──────────────────────────────────────────────────────────

	public void selectCapacityApplicant() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		try {
			if (!driver.findElements(I_AM_THE_APPLICANT_RADIO).isEmpty()) {
				WebElement radio = waitClickable(I_AM_THE_APPLICANT_RADIO);
				safeClick(radio);
			}
		} catch (Exception e) {
			try {
				WebElement el = driver.findElement(I_AM_THE_APPLICANT_RADIO);
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
			} catch (Exception ignored) {}
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}
	}

	public void selectCapacityAssignee(String assigneeName, String title) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		try {
			if (!driver.findElements(I_AM_THE_ASSIGNEE_RADIO).isEmpty()) {
				WebElement radio = waitClickable(I_AM_THE_ASSIGNEE_RADIO);
				safeClick(radio);
			}
		} catch (Exception e) {
			try {
				WebElement el = driver.findElement(I_AM_THE_ASSIGNEE_RADIO);
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
			} catch (Exception ignored) {}
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}

		if (assigneeName != null) {
			safeTypeIfPresent(ASSIGNEE_NAME_INPUT, assigneeName);
		}
		if (title != null) {
			safeTypeIfPresent(SIGNATORY_TITLE_INPUT, title);
		}
	}

	public void selectCapacityPractitioner(String practitionerName, String regNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		try {
			if (!driver.findElements(I_AM_THE_PRACTITIONER_RADIO).isEmpty()) {
				WebElement radio = waitClickable(I_AM_THE_PRACTITIONER_RADIO);
				safeClick(radio);
			}
		} catch (Exception e) {
			try {
				WebElement el = driver.findElement(I_AM_THE_PRACTITIONER_RADIO);
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
			} catch (Exception ignored) {}
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}

		if (practitionerName != null) {
			safeTypeIfPresent(PRACTITIONER_NAME_INPUT, practitionerName);
		}
		if (regNumber != null) {
			safeTypeIfPresent(PRACTITIONER_REG_NUMBER_INPUT, regNumber);
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Signature & Mandatory Validation
	// ──────────────────────────────────────────────────────────

	public void setSignature(boolean check) {
		toggleCheckbox(SIGNATURE_CHECKBOX, check);
	}

	public void enterPractitionerName(String name) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		safeTypeIfPresent(PRACTITIONER_NAME_INPUT, name);
	}

	public void enterPractitionerRegistrationNumber(String regNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		safeTypeIfPresent(PRACTITIONER_REG_NUMBER_INPUT, regNumber);
	}

	private void safeTypeIfPresent(By locator, String text) {
		List<WebElement> els = driver.findElements(locator);
		for (WebElement el : els) {
			try {
				if (el.isDisplayed()) {
					safeType(el, text);
					return;
				}
			} catch (Exception ignored) {}
		}
	}

	public boolean isSubmitButtonEnabled() {
		List<WebElement> submitBtns = driver.findElements(SUBMIT_MODAL_BUTTON);
		if (submitBtns.isEmpty()) {
			submitBtns = driver.findElements(SUBMIT_BUTTON);
		}
		if (submitBtns.isEmpty()) {
			return false;
		}
		WebElement btn = submitBtns.get(submitBtns.size() - 1);
		String disabledAttr = btn.getAttribute("disabled");
		String ariaDisabled = btn.getAttribute("aria-disabled");
		String classAttr = btn.getAttribute("class");
		boolean hasDisabledClass = classAttr != null && (classAttr.contains("disabled") || classAttr.contains("Mui-disabled"));
		boolean isAriaDisabled = "true".equalsIgnoreCase(ariaDisabled);
		boolean hasDisabledAttr = disabledAttr != null && !"false".equalsIgnoreCase(disabledAttr);
		return !hasDisabledAttr && !isAriaDisabled && !hasDisabledClass && btn.isEnabled();
	}

	public boolean isSubmitButtonDisabled() {
		return !isSubmitButtonEnabled();
	}

	public WebElement getDisabledSubmitButton() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		return new WebDriverWait(driver, Duration.ofSeconds(5))
				.until(ExpectedConditions.presenceOfElementLocated(DISABLED_SUBMIT_MODAL_BUTTON));
	}

	/**
	 * Dynamically populates all mandatory fields (marked with * or empty required inputs)
	 * including practitioner details and signature.
	 */
	public void populateMandatoryFields(String practitionerName, String regNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);

		// 1. Practitioner / Signatory details - only type into currently visible inputs
		List<WebElement> nameInputs = driver.findElements(PRACTITIONER_NAME_INPUT);
		for (WebElement input : nameInputs) {
			try {
				if (input.isDisplayed()) {
					safeType(input, practitionerName);
				}
			} catch (Exception ignored) {}
		}
		List<WebElement> regInputs = driver.findElements(PRACTITIONER_REG_NUMBER_INPUT);
		for (WebElement input : regInputs) {
			try {
				if (input.isDisplayed()) {
					safeType(input, regNumber);
				}
			} catch (Exception ignored) {}
		}

		// 2. Ensure Signature is checked
		try {
			setSignature(true);
		} catch (Exception ignored) {}

		// 3. Populate any other empty required input fields inside the modal dialog
		try {
			List<WebElement> emptyInputs = driver.findElements(By.xpath(
					"//div[@role='dialog']//input[not(@type='hidden') and not(@type='checkbox') and not(@type='radio')]"));
			for (WebElement input : emptyInputs) {
				try {
					if (input.isDisplayed()) {
						String val = input.getAttribute("value");
						if (val == null || val.trim().isEmpty()) {
							String placeholder = input.getAttribute("placeholder");
							String nameAttr = input.getAttribute("name");
							String combined = ((placeholder != null ? placeholder : "") + " " + (nameAttr != null ? nameAttr : "")).toLowerCase();
							if (combined.contains("customer") || combined.contains("cust")) {
								safeType(input, "654321");
							} else if (combined.contains("name")) {
								safeType(input, practitionerName);
							} else if (combined.contains("reg")) {
								safeType(input, regNumber);
							} else if (combined.contains("email")) {
								safeType(input, "attorney@example.com");
							} else if (combined.contains("phone")) {
								safeType(input, "555-019-2834");
							} else {
								safeType(input, "Sample Data");
							}
						}
					}
				} catch (Exception ignored) {}
			}
		} catch (Exception e) {
			Log.warn("[PoaRevocationAddressChangePage] Dynamic filling of mandatory inputs: " + e.getMessage());
		}
	}

	public void clickSubmit() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 20);
		List<WebElement> modalBtns = driver.findElements(SUBMIT_MODAL_BUTTON);
		if (!modalBtns.isEmpty()) {
			WebElement btn = modalBtns.get(modalBtns.size() - 1);
			scrollIntoView(btn);
			try {
				new WebDriverWait(driver, Duration.ofSeconds(10))
						.until(ExpectedConditions.elementToBeClickable(btn));
			} catch (Exception ignored) {}
			safeClick(btn);
		} else {
			safeClick(SUBMIT_BUTTON);
		}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
	}

	// ──────────────────────────────────────────────────────────
	//  Helper: Toggle Checkbox
	// ──────────────────────────────────────────────────────────

	private void toggleCheckbox(By locator, boolean shouldBeChecked) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		List<WebElement> elements = driver.findElements(locator);
		if (elements.isEmpty()) {
			Log.warn("[PoaRevocationAddressChangePage] Checkbox locator not found: " + locator);
			return;
		}
		WebElement checkbox = elements.get(elements.size() - 1);
		scrollIntoView(checkbox);
		boolean isCurrentlyChecked = checkbox.isSelected() || "true".equalsIgnoreCase(checkbox.getAttribute("aria-checked"));
		if (isCurrentlyChecked != shouldBeChecked) {
			try {
				checkbox.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", checkbox);
			}
		}
	}
}
