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
 * Page Object for Document Generation - "Attorney Withdrawal & Address Change Request" flow.
 * Extends {@link JuneChatPage} and encapsulates all UI elements, inputs, radio options,
 * checkboxes, textareas, modal controls, and state verifications for this intent.
 *
 * @author Yash Shrivastava
 */
public class AttorneyWithdrawalPage extends JuneChatPage {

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

	// Practitioners of Record Locators
	private static final By PRACTITIONERS_REG_NUMBERS_RADIO = By.xpath(
			"//input[@type='radio' and (contains(@value, 'registration') or contains(@value, 'Registration') or contains(@name, 'practitionerOption'))] " +
			"| //label[contains(., 'registration numbers') or contains(., 'Registration numbers') or contains(., 'attached paper')]//input[@type='radio'] " +
			"| //label[contains(., 'registration numbers') or contains(., 'Registration numbers') or contains(., 'attached paper')]");

	private static final By PRACTITIONERS_CUSTOMER_NUMBER_RADIO = By.xpath(
			"//input[@type='radio' and (contains(@value, 'customer') or contains(@value, 'Customer') or contains(@name, 'customerOption'))] " +
			"| //label[contains(., 'Customer Number') or contains(., 'customer number')]//input[@type='radio'] " +
			"| //label[contains(., 'Customer Number') or contains(., 'customer number')]");

	private static final By PRACTITIONER_NAME_INPUT = By.xpath(
			"//input[contains(@name, 'practitionerName') or contains(@name, 'attorneyName') or contains(@name, 'name') or contains(@placeholder, 'Practitioner Name') or contains(@placeholder, \"Attorney's name\")] " +
			"| //label[contains(., 'Practitioner Name') or contains(., 'Attorney Name') or contains(., \"Attorney's name\")]/following-sibling::*//input " +
			"| //div[contains(., 'Practitioner Name') or contains(., 'Attorney Name')]/following-sibling::div//input");

	private static final By PRACTITIONER_REG_NUMBER_INPUT = By.xpath(
			"//input[contains(@name, 'registrationNumber') or contains(@name, 'regNumber') or contains(@placeholder, 'Registration Number') or contains(@placeholder, \"Attorney's registration\")] " +
			"| //label[contains(., 'Registration Number') or contains(., \"Attorney's registration\")]/following-sibling::*//input " +
			"| //div[contains(., 'Registration Number')]/following-sibling::div//input");

	private static final By CUSTOMER_NUMBER_INPUT = By.xpath(
			"//input[contains(@name, 'customerNumber') or contains(@name, 'CustomerNumber') or contains(@name, 'custNumber') or contains(@placeholder, 'Customer Number') or contains(@placeholder, 'customer number')] " +
			"| //label[contains(., 'Customer Number') or contains(., 'customer number')]/following-sibling::*//input " +
			"| //div[contains(., 'Customer Number') or contains(., 'customer number')]/following-sibling::div//input");

	private static final By SELECT_ALL_PRACTITIONERS_CHECKBOX = By.xpath(
			"//input[@type='checkbox' and (contains(@name, 'selectAll') or contains(@value, 'all') or contains(@name, 'allPractitioners'))] " +
			"| //label[contains(., 'All practitioners') or contains(., 'all practitioners') or contains(., 'Select all')]//input[@type='checkbox'] " +
			"| //*[contains(text(), 'All practitioners') or contains(text(), 'all practitioners')]/ancestor::label//input");

	private static final By SECTION_11_116_CHECKBOX = By.xpath(
			"//input[@type='checkbox' and (contains(@name, '11.116') or contains(@value, '11.116') or contains(@id, '11.116'))] " +
			"| //label[contains(., '11.116(b)(7)') or contains(., '11.116')]//input[@type='checkbox'] " +
			"| //*[contains(text(), '11.116(b)(7)') or contains(text(), '11.116')]/ancestor::label//input");

	private static final By SECTION_11_116_NOTES_TEXTAREA = By.xpath(
			"//textarea[contains(@name, '11.116') or contains(@name, 'notes') or contains(@placeholder, 'Notes') or contains(@placeholder, 'notes') or contains(@placeholder, '11.116')] " +
			"| //label[contains(., '11.116') or contains(., 'Notes')]/following-sibling::*//textarea " +
			"| //div[contains(., '11.116') or contains(., 'Notes')]/following-sibling::div//textarea");

	// Applicant Address Update Locators
	private static final By APPLICANT_ADDRESS_UPDATE_DROPDOWN = By.xpath(
			"//div[contains(., 'how you want to update the Applicant Address') or contains(., 'update the Applicant Address')]//div[@role='combobox'] " +
			"| //label[contains(., 'Applicant Address')]/following-sibling::*//div[@role='combobox']");

	private static final By FACTUALLY_CORRECT_CHECKBOX_1 = By.xpath(
			"(//div[contains(., 'factually correct') or contains(., 'Factually Correct') or contains(., 'factually')]//input[@type='checkbox'])[1] " +
			"| (//input[@type='checkbox' and (contains(@name, 'factually') or contains(@value, 'factually'))])[1]");

	private static final By FACTUALLY_CORRECT_CHECKBOX_2 = By.xpath(
			"(//div[contains(., 'factually correct') or contains(., 'Factually Correct') or contains(., 'factually')]//input[@type='checkbox'])[2] " +
			"| (//input[@type='checkbox' and (contains(@name, 'factually') or contains(@value, 'factually'))])[2]");

	private static final By FACTUALLY_CORRECT_CHECKBOX_3 = By.xpath(
			"(//div[contains(., 'factually correct') or contains(., 'Factually Correct') or contains(., 'factually')]//input[@type='checkbox'])[3] " +
			"| (//input[@type='checkbox' and (contains(@name, 'factually') or contains(@value, 'factually'))])[3]");

	private static final By FACTUALLY_CORRECT_TEXTAREA = By.xpath(
			"//div[contains(., 'factually correct') or contains(., 'Factually Correct') or contains(., 'factually')]//textarea " +
			"| //textarea[contains(@name, 'factually') or contains(@placeholder, 'detail') or contains(@placeholder, 'explain') or contains(@placeholder, 'Notes')]");

	// Correspondence Address Locators
	private static final By CHANGE_CORRESPONDENCE_ADDRESS_CHECKBOX = By.xpath(
			"//input[@type='checkbox' and (contains(@name, 'correspondence') or contains(@value, 'correspondence') or contains(@id, 'correspondence'))] " +
			"| //label[contains(normalize-space(), 'Change correspondence address') or contains(normalize-space(), 'Change Correspondence Address')]//input[@type='checkbox'] " +
			"| //*[contains(text(), 'Change correspondence address') or contains(text(), 'Change Correspondence Address')]/ancestor::label//input " +
			"| //*[contains(text(), 'Change correspondence address')]/preceding-sibling::input[@type='checkbox']");

	private static final By CORRESPONDENCE_FIRST_RADIO = By.xpath(
			"//input[@type='radio' and contains(@value, 'customer') and not(contains(@name, 'practitioner'))] " +
			"| //label[contains(., 'Customer Number') and not(contains(., 'Practitioners'))]//input[@type='radio'] " +
			"| //*[contains(text(), 'Customer Number') and not(contains(., 'Practitioners'))]/preceding-sibling::input[@type='radio'] " +
			"| (//label[contains(., 'Change correspondence')]/following::input[@type='radio'])[1] " +
			"| (//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[@type='radio'])[1]");

	private static final By CORRESPONDENCE_SECOND_RADIO = By.xpath(
			"//input[@type='radio' and (contains(@value, 'individual') or contains(@value, 'address') or contains(@value, 'new')) and not(contains(@name, 'practitioner'))] " +
			"| //label[contains(., 'individual') or contains(., 'Individual') or contains(., 'firm') or contains(., 'Address below')]//input[@type='radio'] " +
			"| //*[contains(text(), 'individual') or contains(text(), 'Individual')]/preceding-sibling::input[@type='radio'] " +
			"| (//label[contains(., 'Change correspondence')]/following::input[@type='radio'])[2] " +
			"| (//div[contains(., 'correspondence') or contains(., 'Correspondence')]//input[@type='radio'])[2]");

	private static final By CORRESPONDENCE_CUST_NUMBER_INPUT = By.xpath(
			"//div[contains(@class, 'correspondence') or contains(@id, 'correspondence') or contains(., 'Correspondence')]//input[contains(@name, 'customer') or contains(@name, 'Customer') or contains(@placeholder, 'Customer') or contains(@placeholder, 'customer')] " +
			"| //input[contains(@name, 'corrCustomerNumber') or contains(@name, 'correspondenceCustomerNumber')] " +
			"| //label[contains(., 'Customer Number') and not(contains(., 'Practitioner'))]/following-sibling::*//input " +
			"| (//label[contains(., 'Change correspondence')]/following::input[not(@type='radio') and not(@type='checkbox')])[1]");

	private static final By CORRESPONDENCE_STREET_INPUT = By.xpath(
			"//input[contains(@name, 'street') or contains(@name, 'address1') or contains(@name, 'addressLine1') or contains(@name, 'address') or contains(@placeholder, 'Street') or contains(@placeholder, 'Address Line 1') or contains(@placeholder, 'Address')] " +
			"| //label[contains(., 'Street') or contains(., 'Address Line 1') or contains(., 'Address')]/following-sibling::*//input");

	private static final By CORRESPONDENCE_CITY_INPUT = By.xpath(
			"//input[contains(@name, 'city') or contains(@name, 'City') or contains(@placeholder, 'City') or contains(@placeholder, 'city')] " +
			"| //label[contains(., 'City')]/following-sibling::*//input");

	private static final By CORRESPONDENCE_STATE_INPUT = By.xpath(
			"//input[contains(@name, 'state') or contains(@name, 'State') or contains(@placeholder, 'State') or contains(@placeholder, 'state')] " +
			"| //label[contains(., 'State')]/following-sibling::*//input");

	private static final By CORRESPONDENCE_ZIP_INPUT = By.xpath(
			"//input[contains(@name, 'zip') or contains(@name, 'postal') or contains(@name, 'zipCode') or contains(@placeholder, 'Zip') or contains(@placeholder, 'Postal Code')] " +
			"| //label[contains(., 'Zip') or contains(., 'Postal')]/following-sibling::*//input");

	private static final By CORRESPONDENCE_COUNTRY_INPUT = By.xpath(
			"//input[contains(@name, 'country') or contains(@name, 'Country') or contains(@placeholder, 'Country')] " +
			"| //label[contains(., 'Country')]/following-sibling::*//input");

	private static final By CORRESPONDENCE_EMAIL_INPUT = By.xpath(
			"//input[contains(@name, 'email') or contains(@name, 'Email') or contains(@type, 'email') or contains(@placeholder, 'Email')] " +
			"| //label[contains(., 'Email')]/following-sibling::*//input");

	private static final By CORRESPONDENCE_PHONE_INPUT = By.xpath(
			"//input[contains(@name, 'phone') or contains(@name, 'Phone') or contains(@name, 'telephone') or contains(@placeholder, 'Phone')] " +
			"| //label[contains(., 'Phone') or contains(., 'Telephone')]/following-sibling::*//input");

	// Signature & Mandatory Locators
	private static final By SIGNATURE_CHECKBOX = By.xpath(
			"//input[@type='checkbox' and (contains(@name, 'signature') or contains(@name, 'Signature') or contains(@id, 'signature'))] " +
			"| //label[contains(., 'Signature') or contains(., 'signature') or contains(., 'Sign')]//input[@type='checkbox'] " +
			"| //*[contains(text(), 'Signature') or contains(text(), 'signature')]/ancestor::label//input");

	private static final By SUBMIT_MODAL_BUTTON = By.xpath(
			"//button[@type='submit' and not(contains(@class, 'send'))] " +
			"| //div[@role='dialog']//button[contains(normalize-space(), 'Submit') or contains(normalize-space(), 'Generate') or contains(normalize-space(), 'Save')] " +
			"| //button[contains(normalize-space(), 'Submit Request') or contains(normalize-space(), 'Generate Document') or contains(normalize-space(), 'Submit')]");

	// ──────────────────────────────────────────────────────────
	//  Constructor
	// ──────────────────────────────────────────────────────────

	public AttorneyWithdrawalPage(WebDriver driver) {
		super(driver);
	}

	// ──────────────────────────────────────────────────────────
	//  Navigation & Dropdown Selection
	// ──────────────────────────────────────────────────────────

	@Override
	public void selectDropdownOptionByLabel(String fieldLabel, String optionText) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);

		By optionLocator = By.xpath("//li[@role='option' and (contains(normalize-space(), '" + optionText + "') or contains(normalize-space(), 'Attorney Withdrawal'))]");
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
		return "Attorney Withdrawal & Address Change Request";
	}

	// ──────────────────────────────────────────────────────────
	//  Modal / Cancellation Controls
	// ──────────────────────────────────────────────────────────

	/**
	 * Checks if the intent request modal/dialog is currently visible.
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
	 * Closes the modal by clicking the X / Close button in the top-right corner.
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
	 * Asserts that the modal is closed and no longer visible on screen.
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

	// ──────────────────────────────────────────────────────────
	//  Form Fields: Practitioners of Record
	// ──────────────────────────────────────────────────────────

	/**
	 * Selects the "Registration numbers listed on attached paper" radio button option.
	 */
	public void selectPractitionersRegistrationNumbersOption() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		try {
			WebElement radio = waitClickable(PRACTITIONERS_REG_NUMBERS_RADIO);
			safeClick(radio);
		} catch (Exception e) {
			Log.warn("[AttorneyWithdrawalPage] Standard radio click failed, attempting JS click: " + e.getMessage());
			WebElement el = driver.findElement(PRACTITIONERS_REG_NUMBERS_RADIO);
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}
	}

	/**
	 * Selects the "Practitioners associated with Customer Number" radio button option.
	 */
	public void selectPractitionersCustomerNumberOption() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		try {
			WebElement radio = waitClickable(PRACTITIONERS_CUSTOMER_NUMBER_RADIO);
			safeClick(radio);
		} catch (Exception e) {
			Log.warn("[AttorneyWithdrawalPage] Standard radio click failed, attempting JS click: " + e.getMessage());
			WebElement el = driver.findElement(PRACTITIONERS_CUSTOMER_NUMBER_RADIO);
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
		}
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}
	}

	/**
	 * Populates Practitioner details (Name and Registration Number).
	 */
	public void enterPractitionerDetails(String name, String regNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		if (!driver.findElements(PRACTITIONER_NAME_INPUT).isEmpty()) {
			safeType(PRACTITIONER_NAME_INPUT, name);
		}
		if (!driver.findElements(PRACTITIONER_REG_NUMBER_INPUT).isEmpty()) {
			safeType(PRACTITIONER_REG_NUMBER_INPUT, regNumber);
		}
	}

	/**
	 * Enters the Customer Number into the customer number input field.
	 */
	public void enterCustomerNumber(String customerNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		if (!driver.findElements(CUSTOMER_NUMBER_INPUT).isEmpty()) {
			safeType(CUSTOMER_NUMBER_INPUT, customerNumber);
		}
	}

	/**
	 * Selects/checks the "Select all practitioners of record" checkbox.
	 */
	public void selectAllPractitionersCheckbox() {
		toggleCheckbox(SELECT_ALL_PRACTITIONERS_CHECKBOX, true);
	}

	/**
	 * Enables/checks the 11.116(b)(7) with Notes option and enters notes into the textarea.
	 */
	public void enableSection11116WithNotes(String notesText) {
		toggleCheckbox(SECTION_11_116_CHECKBOX, true);
		try { Thread.sleep(800); } catch (InterruptedException ignored) {}
		if (!driver.findElements(SECTION_11_116_NOTES_TEXTAREA).isEmpty()) {
			safeType(SECTION_11_116_NOTES_TEXTAREA, notesText);
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Form Fields: Applicant Address Update Options
	// ──────────────────────────────────────────────────────────

	/**
	 * Selects how to update Applicant Address from dropdown if provided.
	 */
	public void selectApplicantAddressUpdateMode(String mode) {
		if (!driver.findElements(APPLICANT_ADDRESS_UPDATE_DROPDOWN).isEmpty()) {
			WebElement combobox = waitClickable(APPLICANT_ADDRESS_UPDATE_DROPDOWN);
			safeClick(combobox);
			By optionLocator = By.xpath("//li[@role='option' and contains(normalize-space(), '" + mode + "')]");
			WebElement option = waitClickable(optionLocator);
			safeClick(option);
		}
	}

	/**
	 * Toggles the 3 "factually correct" checkboxes and enters text into the notes/details textarea.
	 */
	public void setFactuallyCorrectOptions(boolean option1, boolean option2, boolean option3, String notesText) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		if (!driver.findElements(FACTUALLY_CORRECT_CHECKBOX_1).isEmpty()) {
			toggleCheckbox(FACTUALLY_CORRECT_CHECKBOX_1, option1);
		}
		if (!driver.findElements(FACTUALLY_CORRECT_CHECKBOX_2).isEmpty()) {
			toggleCheckbox(FACTUALLY_CORRECT_CHECKBOX_2, option2);
		}
		if (!driver.findElements(FACTUALLY_CORRECT_CHECKBOX_3).isEmpty()) {
			toggleCheckbox(FACTUALLY_CORRECT_CHECKBOX_3, option3);
		}
		if (notesText != null && !notesText.isBlank() && !driver.findElements(FACTUALLY_CORRECT_TEXTAREA).isEmpty()) {
			safeType(FACTUALLY_CORRECT_TEXTAREA, notesText);
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Form Fields: Change Correspondence Address
	// ──────────────────────────────────────────────────────────

	/**
	 * Toggles "Change correspondence address" checkbox/option.
	 */
	public void toggleChangeCorrespondenceAddress(boolean enable) {
		toggleCheckbox(CHANGE_CORRESPONDENCE_ADDRESS_CHECKBOX, enable);
	}

	/**
	 * Selects the first radio option under Change Correspondence Address (Customer Number) and fills data.
	 */
	public void selectCorrespondenceFirstRadioAndFill(String customerNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		toggleCheckbox(CHANGE_CORRESPONDENCE_ADDRESS_CHECKBOX, true);
		try { Thread.sleep(800); } catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);

		try {
			WebElement radio = waitClickable(CORRESPONDENCE_FIRST_RADIO);
			safeClick(radio);
		} catch (Exception e) {
			WebElement el = driver.findElement(CORRESPONDENCE_FIRST_RADIO);
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
		}
		try { Thread.sleep(800); } catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);

		if (customerNumber != null) {
			List<WebElement> custNumInputs = driver.findElements(CORRESPONDENCE_CUST_NUMBER_INPUT);
			if (!custNumInputs.isEmpty()) {
				WebElement custNumInput = custNumInputs.get(custNumInputs.size() - 1);
				safeType(custNumInput, customerNumber);
			}
		}
	}

	/**
	 * Selects the second radio option under Change Correspondence Address (Individual/New Address) and fills fields.
	 */
	public void selectCorrespondenceSecondRadioAndFill(String street, String city, String state,
			String zip, String country, String email, String phone) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		toggleCheckbox(CHANGE_CORRESPONDENCE_ADDRESS_CHECKBOX, true);
		try { Thread.sleep(500); } catch (InterruptedException ignored) {}

		try {
			WebElement radio = waitClickable(CORRESPONDENCE_SECOND_RADIO);
			safeClick(radio);
		} catch (Exception e) {
			WebElement el = driver.findElement(CORRESPONDENCE_SECOND_RADIO);
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
		}

		if (street != null && !driver.findElements(CORRESPONDENCE_STREET_INPUT).isEmpty()) {
			safeType(CORRESPONDENCE_STREET_INPUT, street);
		}
		if (city != null && !driver.findElements(CORRESPONDENCE_CITY_INPUT).isEmpty()) {
			safeType(CORRESPONDENCE_CITY_INPUT, city);
		}
		if (state != null && !driver.findElements(CORRESPONDENCE_STATE_INPUT).isEmpty()) {
			safeType(CORRESPONDENCE_STATE_INPUT, state);
		}
		if (zip != null && !driver.findElements(CORRESPONDENCE_ZIP_INPUT).isEmpty()) {
			safeType(CORRESPONDENCE_ZIP_INPUT, zip);
		}
		if (country != null && !driver.findElements(CORRESPONDENCE_COUNTRY_INPUT).isEmpty()) {
			safeType(CORRESPONDENCE_COUNTRY_INPUT, country);
		}
		if (email != null && !driver.findElements(CORRESPONDENCE_EMAIL_INPUT).isEmpty()) {
			safeType(CORRESPONDENCE_EMAIL_INPUT, email);
		}
		if (phone != null && !driver.findElements(CORRESPONDENCE_PHONE_INPUT).isEmpty()) {
			safeType(CORRESPONDENCE_PHONE_INPUT, phone);
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Signature & Mandatory Validation
	// ──────────────────────────────────────────────────────────

	/**
	 * Sets the Signature checkbox state.
	 */
	public void setSignature(boolean check) {
		toggleCheckbox(SIGNATURE_CHECKBOX, check);
	}

	/**
	 * Enters the Practitioner / Attorney Name.
	 */
	public void enterPractitionerName(String name) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		if (!driver.findElements(PRACTITIONER_NAME_INPUT).isEmpty()) {
			safeType(PRACTITIONER_NAME_INPUT, name);
		}
	}

	/**
	 * Enters the Practitioner / Attorney Registration Number.
	 */
	public void enterPractitionerRegistrationNumber(String regNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		if (!driver.findElements(PRACTITIONER_REG_NUMBER_INPUT).isEmpty()) {
			safeType(PRACTITIONER_REG_NUMBER_INPUT, regNumber);
		}
	}

	/**
	 * Checks whether the Submit button is enabled.
	 */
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

	private static final By DISABLED_SUBMIT_MODAL_BUTTON = By.xpath(
			"//button[contains(@class, 'Mui-disabled') and (contains(normalize-space(), 'Submit') or @disabled)] " +
			"| //button[@disabled and contains(normalize-space(), 'Submit')]");

	/**
	 * Locates and returns the disabled Submit button element.
	 */
	public WebElement getDisabledSubmitButton() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		return new WebDriverWait(driver, Duration.ofSeconds(5))
				.until(ExpectedConditions.presenceOfElementLocated(DISABLED_SUBMIT_MODAL_BUTTON));
	}

	/**
	 * Checks whether the Submit button is disabled.
	 */
	public boolean isSubmitButtonDisabled() {
		return !isSubmitButtonEnabled();
	}

	/**
	 * Populates all fields under the section:
	 * "I am authorized to sign on behalf of myself and all withdrawing practitioners"
	 * with corresponding random / valid data.
	 */
	public void populateAuthorizedSignatorySection(String practitionerName, String regNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		// 1. Enter Practitioner Name
		if (!driver.findElements(PRACTITIONER_NAME_INPUT).isEmpty()) {
			safeType(PRACTITIONER_NAME_INPUT, practitionerName);
		}
		// 2. Enter Registration Number
		if (!driver.findElements(PRACTITIONER_REG_NUMBER_INPUT).isEmpty()) {
			safeType(PRACTITIONER_REG_NUMBER_INPUT, regNumber);
		}
		// 3. Ensure Signature checkbox is checked
		setSignature(true);

		// 4. Fill any additional input fields inside the authorized signatory container dynamically
		try {
			By sectionHeader = By.xpath(
					"//*[contains(text(), 'authorized to sign') or contains(text(), 'withdrawing practitioners')]" +
					"/ancestor::div[contains(@class, 'MuiBox-root') or contains(@class, 'MuiGrid-root') or contains(@class, 'MuiPaper-root') or contains(@class, 'MuiCard-root') or contains(@class, 'MuiFormControl-root')][1]");
			List<WebElement> sections = driver.findElements(sectionHeader);
			if (!sections.isEmpty()) {
				WebElement sec = sections.get(0);
				List<WebElement> inputs = sec.findElements(By.xpath(".//input[not(@type='hidden') and not(@type='checkbox') and not(@type='radio')] | .//textarea"));
				for (WebElement input : inputs) {
					try {
						String val = input.getAttribute("value");
						if (val == null || val.trim().isEmpty()) {
							String placeholder = input.getAttribute("placeholder");
							String nameAttr = input.getAttribute("name");
							String combined = ((placeholder != null ? placeholder : "") + " " + (nameAttr != null ? nameAttr : "")).toLowerCase();
							if (combined.contains("name")) {
								safeType(input, practitionerName);
							} else if (combined.contains("reg") || combined.contains("num")) {
								safeType(input, regNumber);
							} else if (combined.contains("email")) {
								safeType(input, "attorney.signatory@example.com");
							} else if (combined.contains("phone") || combined.contains("tel")) {
								safeType(input, "555-019-2834");
							} else {
								safeType(input, "Sample Data");
							}
						}
					} catch (Exception ignored) {}
				}
			}
		} catch (Exception e) {
			Log.warn("[AttorneyWithdrawalPage] Dynamic filling of authorized signatory section: " + e.getMessage());
		}
	}

	/**
	 * Populates all default mandatory fields with valid sample data.
	 */
	public void populateMandatoryFields(String practitionerName, String regNumber) {
		populateAuthorizedSignatorySection(practitionerName, regNumber);

		// If Change Correspondence Address checkbox is selected and the first radio button (Customer Number) is selected,
		// make sure the Customer Number field is entered since it is a mandatory field.
		try {
			List<WebElement> corrCheckboxList = driver.findElements(CHANGE_CORRESPONDENCE_ADDRESS_CHECKBOX);
			if (!corrCheckboxList.isEmpty()) {
				WebElement corrCheckbox = corrCheckboxList.get(corrCheckboxList.size() - 1);
				boolean isCorrChecked = corrCheckbox.isSelected() || "true".equalsIgnoreCase(corrCheckbox.getAttribute("aria-checked"));
				if (isCorrChecked) {
					List<WebElement> firstRadioList = driver.findElements(CORRESPONDENCE_FIRST_RADIO);
					if (!firstRadioList.isEmpty()) {
						WebElement firstRadio = firstRadioList.get(firstRadioList.size() - 1);
						boolean isFirstRadioSelected = firstRadio.isSelected() || "true".equalsIgnoreCase(firstRadio.getAttribute("aria-checked"));
						if (isFirstRadioSelected) {
							List<WebElement> custNumInputs = driver.findElements(CORRESPONDENCE_CUST_NUMBER_INPUT);
							if (!custNumInputs.isEmpty()) {
								WebElement custNumInput = custNumInputs.get(custNumInputs.size() - 1);
								String currentVal = custNumInput.getAttribute("value");
								if (currentVal == null || currentVal.trim().isEmpty()) {
									safeType(custNumInput, "654321"); // enter default customer number as it is mandatory
									Log.info("[AttorneyWithdrawalPage] Auto-populated mandatory Correspondence Customer Number field in populateMandatoryFields.");
								}
							}
						}
					}
				}
			}
		} catch (Exception e) {
			Log.warn("[AttorneyWithdrawalPage] Error checking/populating correspondence customer number in populateMandatoryFields: " + e.getMessage());
		}
	}

	/**
	 * Submits the form or chat request.
	 */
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
			Log.warn("[AttorneyWithdrawalPage] Checkbox locator not found: " + locator);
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
