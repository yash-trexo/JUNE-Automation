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
 * Page Object for Document Generation - "RCE Transmittal (EFS)" / "RCE Transmittal" flow.
 * Extends {@link JuneChatPage} and encapsulates all UI elements, inputs, radio options,
 * checkboxes, textareas, modal dialogs, and mandatory state validations.
 *
 * Modeled after {@link AttorneyWithdrawalPage} for consistent modal and form handling.
 *
 * @author Yash Shrivastava
 */
public class RceTransmittalEfsPage extends JuneChatPage {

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

	// Signature & Submit Locators
	private static final By SIGNATURE_CHECKBOX = By.xpath(
			"//input[@type='checkbox' and (contains(@name, 'signature') or contains(@name, 'Signature') or contains(@id, 'signature'))] " +
			"| //label[contains(., 'Signature') or contains(., 'signature') or contains(., 'Sign')]//input[@type='checkbox'] " +
			"| //*[contains(text(), 'Signature') or contains(text(), 'signature')]/ancestor::label//input");

	private static final By SUBMIT_MODAL_BUTTON = By.xpath(
			"//button[@type='submit' and not(contains(@class, 'send'))] " +
			"| //div[@role='dialog']//button[contains(normalize-space(), 'Submit') or contains(normalize-space(), 'Generate') or contains(normalize-space(), 'Save')] " +
			"| //button[contains(normalize-space(), 'Submit Request') or contains(normalize-space(), 'Generate Document') or contains(normalize-space(), 'Submit')]");

	private static final By DISABLED_SUBMIT_MODAL_BUTTON = By.xpath(
			"//button[contains(@class, 'Mui-disabled') and (contains(normalize-space(), 'Submit') or @disabled)] " +
			"| //button[@disabled and contains(normalize-space(), 'Submit')]");

	// Practitioner / Signatory Fields
	private static final By PRACTITIONER_NAME_INPUT = By.xpath(
			"//input[contains(@name, 'practitionerName') or contains(@name, 'attorneyName') or contains(@name, 'name') or contains(@placeholder, 'Practitioner Name') or contains(@placeholder, \"Attorney's name\")] " +
			"| //label[contains(., 'Practitioner Name') or contains(., 'Attorney Name') or contains(., \"Attorney's name\") or contains(., 'Name')]/following-sibling::*//input " +
			"| //div[contains(., 'Practitioner Name') or contains(., 'Attorney Name')]/following-sibling::div//input");

	private static final By PRACTITIONER_REG_NUMBER_INPUT = By.xpath(
			"//input[contains(@name, 'registrationNumber') or contains(@name, 'regNumber') or contains(@placeholder, 'Registration Number') or contains(@placeholder, \"Attorney's registration\")] " +
			"| //label[contains(., 'Registration Number') or contains(., \"Attorney's registration\") or contains(., 'Reg')]/following-sibling::*//input " +
			"| //div[contains(., 'Registration Number')]/following-sibling::div//input");

	// Section 1: "Please choose how you want to update the Applicant Address:"
	private static final By APPLICANT_ADDRESS_SECTION = By.xpath(
			"//*[contains(text(), 'how you want to update the Applicant Address') or contains(text(), 'Applicant Address')]" +
			"/ancestor::div[contains(@class, 'MuiBox-root') or contains(@class, 'MuiGrid-root') or contains(@class, 'MuiPaper-root') or contains(@class, 'MuiCard-root') or contains(@class, 'MuiFormControl-root')][1]");

	private static final By APPLICANT_ADDRESS_RADIOS = By.xpath(
			"//*[contains(text(), 'how you want to update the Applicant Address') or contains(text(), 'Applicant Address')]" +
			"/ancestor::div[contains(@class, 'MuiBox-root') or contains(@class, 'MuiGrid-root') or contains(@class, 'MuiPaper-root') or contains(@class, 'MuiCard-root') or contains(@class, 'MuiFormControl-root')][1]" +
			"//input[@type='radio']");

	// Section 2: "Please recognize or change the correspondence address for the above-identified patent to:"
	private static final By CORRESPONDENCE_ADDRESS_SECTION = By.xpath(
			"//*[contains(text(), 'correspondence address for the above-identified') or contains(text(), 'correspondence address') or contains(text(), 'Correspondence Address')]" +
			"/ancestor::div[contains(@class, 'MuiBox-root') or contains(@class, 'MuiGrid-root') or contains(@class, 'MuiPaper-root') or contains(@class, 'MuiCard-root') or contains(@class, 'MuiFormControl-root')][1]");

	private static final By CORRESPONDENCE_ADDRESS_RADIOS = By.xpath(
			"//*[contains(text(), 'correspondence address for the above-identified') or contains(text(), 'correspondence address') or contains(text(), 'Correspondence Address')]" +
			"/ancestor::div[contains(@class, 'MuiBox-root') or contains(@class, 'MuiGrid-root') or contains(@class, 'MuiPaper-root') or contains(@class, 'MuiCard-root') or contains(@class, 'MuiFormControl-root')][1]" +
			"//input[@type='radio']");

	// Section 3: "I am the:"
	private static final By I_AM_THE_SECTION = By.xpath(
			"//*[contains(text(), 'I am the') or contains(text(), 'I am the:')]" +
			"/ancestor::div[contains(@class, 'MuiBox-root') or contains(@class, 'MuiGrid-root') or contains(@class, 'MuiPaper-root') or contains(@class, 'MuiCard-root') or contains(@class, 'MuiFormControl-root')][1]");

	private static final By I_AM_THE_RADIOS = By.xpath(
			"//*[contains(text(), 'I am the') or contains(text(), 'I am the:')]" +
			"/ancestor::div[contains(@class, 'MuiBox-root') or contains(@class, 'MuiGrid-root') or contains(@class, 'MuiPaper-root') or contains(@class, 'MuiCard-root') or contains(@class, 'MuiFormControl-root')][1]" +
			"//input[@type='radio']");

	// ──────────────────────────────────────────────────────────
	//  Constructor
	// ──────────────────────────────────────────────────────────

	public RceTransmittalEfsPage(WebDriver driver) {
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
				"contains(normalize-space(), 'RCE Transmittal (EFS)') or " +
				"contains(normalize-space(), 'RCE Transmittal') or " +
				"contains(normalize-space(), 'RCE (EFS)') or " +
				"contains(normalize-space(), 'RCE')" +
				")]");
		By comboboxLocator = By.xpath("//div[@role='combobox' and (.//span[contains(text(),'Document Generation')] or .//span[text()='" + fieldLabel + "'])]");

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
		return "RCE Transmittal (EFS)";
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
	//  Signature & Submit Controls
	// ──────────────────────────────────────────────────────────

	public void setSignature(boolean check) {
		toggleCheckbox(SIGNATURE_CHECKBOX, check);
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

	public void clickSubmit() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		WebElement submitBtn = new WebDriverWait(driver, Duration.ofSeconds(15))
				.until(ExpectedConditions.elementToBeClickable(SUBMIT_MODAL_BUTTON));
		scrollIntoView(submitBtn);
		safeClick(submitBtn);
		try {
			Thread.sleep(2000);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
	}

	// ──────────────────────────────────────────────────────────
	//  Mandatory (*) Fields Population
	// ──────────────────────────────────────────────────────────

	/**
	 * Populates all visible mandatory fields (marked with '*' in label/placeholder)
	 * or general signatory/practitioner details to ensure valid submission.
	 */
	public void populateMandatoryFields(String practitionerName, String regNumber) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);

		// Fill Practitioner Name & Registration Number if present
		if (!driver.findElements(PRACTITIONER_NAME_INPUT).isEmpty()) {
			safeType(PRACTITIONER_NAME_INPUT, practitionerName != null ? practitionerName : "John Doe");
		}
		if (!driver.findElements(PRACTITIONER_REG_NUMBER_INPUT).isEmpty()) {
			safeType(PRACTITIONER_REG_NUMBER_INPUT, regNumber != null ? regNumber : "12345");
		}

		// Dynamically find and fill all inputs associated with mandatory asterisk labels
		List<WebElement> asteriskLabels = driver.findElements(By.xpath(
				"//label[contains(., '*') or .//*[contains(text(), '*')]]" +
				"| //span[contains(., '*')]" +
				"| //div[contains(., '*') and not(.//div)]"));

		for (WebElement label : asteriskLabels) {
			try {
				if (!label.isDisplayed()) continue;
				// Try finding following input/textarea
				List<WebElement> inputs = label.findElements(By.xpath("./following-sibling::*//input | ./following-sibling::*//textarea | ./ancestor::div[1]//input | ./ancestor::div[1]//textarea"));
				for (WebElement input : inputs) {
					if (input.isDisplayed() && input.isEnabled()) {
						String val = input.getAttribute("value");
						if (val == null || val.trim().isEmpty()) {
							String nameAttr = (input.getAttribute("name") + " " + input.getAttribute("placeholder")).toLowerCase();
							if (nameAttr.contains("name")) {
								safeType(input, practitionerName != null ? practitionerName : "John Doe");
							} else if (nameAttr.contains("reg") || nameAttr.contains("num")) {
								safeType(input, regNumber != null ? regNumber : "12345");
							} else if (nameAttr.contains("email")) {
								safeType(input, "test.rce@example.com");
							} else if (nameAttr.contains("phone")) {
								safeType(input, "555-012-3456");
							} else {
								safeType(input, "Sample Mandatory Data");
							}
						}
					}
				}
			} catch (Exception ignored) {}
		}

		// Ensure signature is checked
		setSignature(true);
	}

	// ──────────────────────────────────────────────────────────
	//  Section 1: Applicant Address Update Radio Group
	// ──────────────────────────────────────────────────────────

	public int getApplicantAddressRadioCount() {
		return driver.findElements(APPLICANT_ADDRESS_RADIOS).size();
	}

	public void selectApplicantAddressRadioByIndex(int index) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		List<WebElement> radios = driver.findElements(APPLICANT_ADDRESS_RADIOS);
		if (index >= 0 && index < radios.size()) {
			WebElement radio = radios.get(index);
			scrollIntoView(radio);
			try {
				radio.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", radio);
			}
			try { Thread.sleep(800); } catch (InterruptedException ignored) {}
			utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
		}
	}

	public void fillApplicantAddressSectionInputs(String sampleData) {
		fillInputsInSection(APPLICANT_ADDRESS_SECTION, sampleData);
	}

	// ──────────────────────────────────────────────────────────
	//  Section 2: Correspondence Address Radio Group
	// ──────────────────────────────────────────────────────────

	public int getCorrespondenceAddressRadioCount() {
		return driver.findElements(CORRESPONDENCE_ADDRESS_RADIOS).size();
	}

	public void selectCorrespondenceAddressRadioByIndex(int index) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		List<WebElement> radios = driver.findElements(CORRESPONDENCE_ADDRESS_RADIOS);
		if (index >= 0 && index < radios.size()) {
			WebElement radio = radios.get(index);
			scrollIntoView(radio);
			try {
				radio.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", radio);
			}
			try { Thread.sleep(800); } catch (InterruptedException ignored) {}
			utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
		}
	}

	public void fillCorrespondenceAddressSectionInputs(String sampleData) {
		fillInputsInSection(CORRESPONDENCE_ADDRESS_SECTION, sampleData);
	}

	// ──────────────────────────────────────────────────────────
	//  Section 3: "I am the:" Radio Group
	// ──────────────────────────────────────────────────────────

	public int getIAmTheRadioCount() {
		return driver.findElements(I_AM_THE_RADIOS).size();
	}

	public void selectIAmTheRadioByIndex(int index) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		List<WebElement> radios = driver.findElements(I_AM_THE_RADIOS);
		if (index >= 0 && index < radios.size()) {
			WebElement radio = radios.get(index);
			scrollIntoView(radio);
			try {
				radio.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", radio);
			}
			try { Thread.sleep(800); } catch (InterruptedException ignored) {}
			utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
		}
	}

	public void fillIAmTheSectionInputs(String sampleData) {
		fillInputsInSection(I_AM_THE_SECTION, sampleData);
	}

	// ──────────────────────────────────────────────────────────
	//  Helper: Fill Inputs Inside Specific Section Container
	// ──────────────────────────────────────────────────────────

	private void fillInputsInSection(By sectionLocator, String defaultText) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		List<WebElement> sections = driver.findElements(sectionLocator);
		if (!sections.isEmpty()) {
			WebElement section = sections.get(0);
			List<WebElement> inputs = section.findElements(By.xpath(
					".//input[not(@type='hidden') and not(@type='checkbox') and not(@type='radio')] | .//textarea"));
			for (WebElement input : inputs) {
				try {
					if (input.isDisplayed() && input.isEnabled()) {
						String val = input.getAttribute("value");
						if (val == null || val.trim().isEmpty()) {
							String placeholder = input.getAttribute("placeholder");
							String nameAttr = input.getAttribute("name");
							String combined = ((placeholder != null ? placeholder : "") + " " + (nameAttr != null ? nameAttr : "")).toLowerCase();
							if (combined.contains("customer")) {
								safeType(input, "123456");
							} else if (combined.contains("reg")) {
								safeType(input, "67890");
							} else if (combined.contains("street") || combined.contains("address")) {
								safeType(input, "100 Innovation Way");
							} else if (combined.contains("city")) {
								safeType(input, "Alexandria");
							} else if (combined.contains("state")) {
								safeType(input, "VA");
							} else if (combined.contains("zip") || combined.contains("postal")) {
								safeType(input, "22314");
							} else if (combined.contains("country")) {
								safeType(input, "United States");
							} else if (combined.contains("email")) {
								safeType(input, "attorney@firm.com");
							} else if (combined.contains("phone")) {
								safeType(input, "555-010-9988");
							} else {
								safeType(input, defaultText != null ? defaultText : "Sample Input Data");
							}
						}
					}
				} catch (Exception ignored) {}
			}
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Helper: Toggle Checkbox
	// ──────────────────────────────────────────────────────────

	private void toggleCheckbox(By locator, boolean shouldBeChecked) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 15);
		List<WebElement> elements = driver.findElements(locator);
		if (elements.isEmpty()) {
			Log.warn("[RceTransmittalEfsPage] Checkbox locator not found: " + locator);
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
