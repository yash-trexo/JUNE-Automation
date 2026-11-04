package pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

public class LoginPage extends BasePage {
	// In this class we are identifying WebElements of LoginPage
	// Author : Yash Shrivastava

	private By emailField = By.xpath("//input[@name='email']");

	public LoginPage(WebDriver driver) {
		super(driver);
	}

	public void enterUsername(String username) {
		WebElement element = waitVisible(emailField);
		scrollIntoView(element);
		element.clear();
		element.sendKeys(username);
		String current = element.getAttribute("value");
		if (current == null || current.isEmpty()) {
			((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
					"arguments[0].value = arguments[1]; " +
					"arguments[0].dispatchEvent(new Event('input', { bubbles: true })); " +
					"arguments[0].dispatchEvent(new Event('change', { bubbles: true }));",
					element, username);
		}
	}

	public void enterPassword(String password) {
		By locator = By.xpath("//input[@name='password']");
		WebElement element = waitVisible(locator);
		scrollIntoView(element);
		element.clear();
		element.sendKeys(password);
		String current = element.getAttribute("value");
		if (current == null || current.isEmpty()) {
			((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
					"arguments[0].value = arguments[1]; " +
					"arguments[0].dispatchEvent(new Event('input', { bubbles: true })); " +
					"arguments[0].dispatchEvent(new Event('change', { bubbles: true }));",
					element, password);
		}
	}

	public void clickSignin() {
		safeClick(By.xpath("//button[@type='submit']"));
	}

	public String checkInvalidLogin() {
		By locator = By.xpath("//div[@role='alert']/div[2]");
		WebElement element = waitVisible(locator);
		return element.getText();
	}
}
