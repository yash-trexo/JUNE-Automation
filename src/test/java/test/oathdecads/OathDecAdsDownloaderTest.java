package test.oathdecads;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import pages.help.HelpMenuPage;
import pages.oathdecads.OathDecAdsDownloaderPage;
import test.AbstractWorkflowTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class OathDecAdsDownloaderTest extends AbstractWorkflowTest {

    private static final String APP_SINGLE = "18205011";
    private static final List<String> APPS_MULTI = List.of("17718052", "18450994", "18377738");
    private static final List<String> APPS_AT_LIMIT = List.of(
            "18377725", "18364994", "18207141", "18192032", "18191267",
            "18185580", "18168188", "18159933", "18159894", "18158038");

    // Negative-path input.
    private static final String APP_WHITESPACE_ONLY = "   ";
    private static final String APP_NON_NUMERIC = "dasdsafsafeqa";
    private static final String APP_WRONG_LENGTH = "123456789012345";
    private static final String APP_SPECIAL_CHARACTERS = "1111@111111";

    private HelpMenuPage helpMenu;
    private OathDecAdsDownloaderPage oathDecAds;

    @Override
    protected String getWorkflowTag() {
        return "OathDecAdsDownloader";
    }

    @Override
    protected String getWorkflowConfigPrefix() {
        return "oathDecAdsDownloader";
    }

    @BeforeClass(alwaysRun = true)
    public void setUpOathDecAdsPage() {
        performLogin();
        helpMenu = new HelpMenuPage(getDriver());
        oathDecAds = new OathDecAdsDownloaderPage(getDriver());
    }

    @Test(description = "Open June chat, select 'Oath/Dec & ADS Downloader' from the side menu and verify the instruction (Maximum: 10)", groups = "oathDecAds")
    public void selectOathDecAdsDownloader() {
        helpMenu.clickJuneIcon();
        oathDecAds.selectWorkflow();
        oathDecAds.verifyApplicationNumbersInstruction();
    }

    @Test(description = "Empty submit is rejected with the 'No input detected' error pop-up, workflow state unchanged", groups = "oathDecAds", dependsOnMethods = "selectOathDecAdsDownloader", alwaysRun = true)
    public void rejectsEmptySubmission() {
        oathDecAds.submitEmptyAndVerifyNoInputPopup();
    }

    @Test(description = "Whitespace-only submit is rejected with the same 'No input detected' error pop-up", groups = "oathDecAds", dependsOnMethods = "rejectsEmptySubmission", alwaysRun = true)
    public void rejectsWhitespaceOnlySubmission() {
        oathDecAds.submitWhitespaceAndVerifyNoInputPopup(APP_WHITESPACE_ONLY);
    }

    @Test(description = "Non-numeric application number is rejected with the 'invalid' error pop-up", groups = "oathDecAds", dependsOnMethods = "rejectsWhitespaceOnlySubmission", alwaysRun = true)
    public void rejectsNonNumericApplicationNumber() {
        oathDecAds.submitAndVerifyInvalidAppNumberPopup(APP_NON_NUMERIC);
    }

    @Test(description = "Wrong-length numeric application number is rejected with the 'invalid' error pop-up", groups = "oathDecAds", dependsOnMethods = "rejectsNonNumericApplicationNumber", alwaysRun = true)
    public void rejectsWrongLengthApplicationNumber() {
        oathDecAds.submitAndVerifyInvalidAppNumberPopup(APP_WRONG_LENGTH);
    }

    @Test(description = "Application number with special characters is rejected with the 'invalid' error pop-up", groups = "oathDecAds", dependsOnMethods = "rejectsWrongLengthApplicationNumber", alwaysRun = true)
    public void rejectsApplicationNumberWithSpecialCharacters() {
        oathDecAds.submitAndVerifyInvalidAppNumberPopup(APP_SPECIAL_CHARACTERS);
    }

    @Test(description = "More than 10 application numbers is rejected with the 'Only 10 application numbers allowed per request' error pop-up", groups = "oathDecAds", dependsOnMethods = "rejectsApplicationNumberWithSpecialCharacters", alwaysRun = true)
    public void rejectsMoreThanMaximumApplicationNumbers() {
        List<String> overLimit = new ArrayList<>(APPS_AT_LIMIT);
        overLimit.add(APP_SINGLE);
        Assert.assertEquals(overLimit.size(), OathDecAdsDownloaderPage.MAX_APPLICATION_NUMBERS + 1,
                "Test data must hold exactly one more than the maximum");

        oathDecAds.submitAndVerifyLimitExceededPopup(String.join("\n", overLimit));
    }

    @Test(description = "Submit a single application number and download the zip", groups = "oathDecAds", dependsOnMethods = "rejectsMoreThanMaximumApplicationNumbers", alwaysRun = true)
    public void submitSingleAppNumberAndDownloadZip() {
        Path zip = oathDecAds.submitAndDownloadZip(APP_SINGLE);

        Assert.assertTrue(Files.exists(zip), "Downloaded zip is missing: " + zip);
    }

    @Test(description = "Continue the workflow, submit several application numbers and download the zip", groups = "oathDecAds", dependsOnMethods = "submitSingleAppNumberAndDownloadZip", alwaysRun = true)
    public void continueAndSubmitMultipleAppNumbers() {
        oathDecAds.clickContinueYes();

        Path zip = oathDecAds.submitAndDownloadZip(String.join("\n", APPS_MULTI));

        Assert.assertTrue(Files.exists(zip), "Downloaded zip is missing: " + zip);
    }

    @Test(description = "Continue and submit exactly 10 application numbers (the maximum) - accepted, zip downloaded", groups = "oathDecAds", dependsOnMethods = "continueAndSubmitMultipleAppNumbers", alwaysRun = true)
    public void continueAndSubmitMaximumAppNumbers() {
        Assert.assertEquals(APPS_AT_LIMIT.size(), OathDecAdsDownloaderPage.MAX_APPLICATION_NUMBERS,
                "Test data must hold exactly the maximum number of application numbers");
        oathDecAds.clickContinueYes();

        Path zip = oathDecAds.submitAndDownloadZip(String.join("\n", APPS_AT_LIMIT));

        Assert.assertTrue(Files.exists(zip), "Downloaded zip is missing: " + zip);
    }

    @Test(description = "Decline to continue and exit the workflow", groups = "oathDecAds", dependsOnMethods = "continueAndSubmitMaximumAppNumbers", alwaysRun = true)
    public void declineToContinue() {
        oathDecAds.clickContinueNo();
    }

    @Test(description = "Re-select the workflow from the side menu once it has exited", groups = "oathDecAds", dependsOnMethods = "declineToContinue", alwaysRun = true)
    public void reSelectOathDecAdsDownloaderAfterExit() {
        oathDecAds.selectWorkflow();
        oathDecAds.verifyApplicationNumbersInstruction();
    }
}
