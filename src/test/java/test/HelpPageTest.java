package test;

import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import annotations.IntentPriority;
import base.BaseTest;
import pages.LoginPage;
import pages.help.HelpPage;
import utils.WaitUtils;

@IntentPriority(90)
public class helpPageTest extends BaseTest {

    private HelpPage helpPage;

    @BeforeClass
    public void setUpHelpPage() {
        LoginPage loginPage = new LoginPage(getDriver());
        loginPage.enterUsername(config.getProperty("username"));
        loginPage.enterPassword(config.getProperty("password"));
        loginPage.clickSignin();
        WaitUtils.waitForPageToLoadCompletely(getDriver(), 10);
        helpPage = new HelpPage(getDriver());
        helpPage.verifyLoggedIn();
    }

    @Test(priority = 1, description = "Verify all Help menu options are displayed")
    public void testHelpPage() {
        System.out.println("Starting test case 1 for helpPage");
        helpPage.clickJuneIcon();
        helpPage.clickHelpIcon();
        helpPage.checkHelpMenuOptions();
    }

    @Test(priority = 2, description = "Verify Feedback form opens and can be cancelled")
    public void testFeedbackPage() {
        System.out.println("Starting test case 2 for feedback page");
        helpPage.clickHelpIcon();
        helpPage.clickAndVerifyFeedback();
    }

    @Test(priority = 3, description = "Verify Release Notes with month mapping")
    public void testReleaseNote() {
        System.out.println("Starting test case 3 for Release Note");
        helpPage.clickHelpIcon();
        helpPage.clickAndVerifyReleaseNotes();
        helpPage.clickHelpIcon();
        helpPage.clickAndSearchReleaseNotes();
    }

    @Test(priority = 4, description = "Verify FAQs page with categories, questions and answers")
    public void testFAQsPage() {
        System.out.println("Starting test case 4 for FAQs page");
        helpPage.clickHelpIcon();
        helpPage.clickAndVerifyFAQs();
    }

    @Test(priority = 5, description = "Verify Tutorial page with categories and video/coming-soon content")
    public void testTutorialPage() {
        System.out.println("Starting test case 5 for Tutorial page");
        helpPage.clickHelpIcon();
        helpPage.clickAndVerifyTutorial();
    }
}
