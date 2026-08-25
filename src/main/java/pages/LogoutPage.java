package pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public class LogoutPage extends BasePage {
	// In this class we are identifying WebElements of LogoutPage
	// Author : Yash Shrivastava

	public LogoutPage(WebDriver driver) {
		super(driver);
	}

	public void clickProfileIcon() {
		safeClick(JuneChatPage.PROFILE_ICON);
	}

	public void clickLogoutOption() {
		waitVisible(JuneChatPage.LOGOUT_BUTTON);
		safeClick(JuneChatPage.LOGOUT_BUTTON);
	}
}
