package test.ids;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import pages.IDSPage.IdsPage;
import test.AbstractWorkflowTest;

import java.nio.file.Path;
import java.util.List;

public class Downloader1449And892Test extends AbstractWorkflowTest {

    private static final String DOWNLOADER_NAME = "1449 and 892 Downloader";

    private static final String APP_SINGLE_FIRST = "16999215";
    private static final String APP_BATCH_A = "17954142";
    private static final String APP_BATCH_B = "18139333";
    private static final String APP_SINGLE_SECOND = "18210779";

    // Negative-path test data - values harvested from a real run against the live app.
    private static final String APP_WHITESPACE_ONLY = "   ";
    private static final String APP_NON_NUMERIC = "dasdsafsafeqa";
    private static final String APP_WRONG_LENGTH = "123456789012345";
    private static final String APP_SPECIAL_CHARACTERS = "1111@111111";
    private static final String APP_WELLFORMED_NONEXISTENT = "99999999";
    private static final String APP_DUPLICATE_BATCH = APP_SINGLE_FIRST + "," + APP_SINGLE_FIRST + "," + APP_SINGLE_FIRST;
    private static final String APP_MIXED_VALID = "17742516";
    private static final List<String> APP_MIXED_INVALID = List.of("22222111", "99999999");
    private static final String APP_MIXED_BATCH = APP_MIXED_VALID + "," + String.join(",", APP_MIXED_INVALID);

    private IdsPage idsDownloaderPage;

    @Override
    protected String getWorkflowTag() {
        return "DocumentDownloader";
    }

    @Override
    protected String getWorkflowConfigPrefix() {
        return "documentDownloader";
    }

    @BeforeClass(alwaysRun = true)
    public void setUpIdsDownloaderPage() {
        performLogin();
        idsDownloaderPage = new IdsPage(getDriver());
    }

    @Test(description = "Open June chat, open the IDS dropdown, select '1449 and 892 Downloader', and verify it's selected", groups = "documentDownloader")
    public void selectDocumentDownloader() {
        idsDownloaderPage.clickJuneIcon();
        idsDownloaderPage.selectDocumentDownloader();
        idsDownloaderPage.verifyDocumentDownloaderSelected();
    }

    @Test(description = "Empty submit is rejected with the 'No input detected' popup, workflow state unchanged", groups = "documentDownloader", dependsOnMethods = "selectDocumentDownloader", alwaysRun = true)
    public void rejectsEmptySubmission() {
        idsDownloaderPage.submitAndVerifyNoInputPopup();
    }

    @Test(description = "Whitespace-only submit is rejected with the same 'No input detected' popup", groups = "documentDownloader", dependsOnMethods = "rejectsEmptySubmission", alwaysRun = true)
    public void rejectsWhitespaceOnlySubmission() {
        idsDownloaderPage.submitWhitespaceAndVerifyNoInputPopup(APP_WHITESPACE_ONLY);
    }

    @Test(description = "Non-numeric application number is rejected with the 'invalid' popup", groups = "documentDownloader", dependsOnMethods = "rejectsWhitespaceOnlySubmission", alwaysRun = true)
    public void rejectsNonNumericApplicationNumber() {
        idsDownloaderPage.submitAndVerifyInvalidAppNumberPopup(APP_NON_NUMERIC);
    }

    @Test(description = "Wrong-length numeric application number is rejected with the 'invalid' popup", groups = "documentDownloader", dependsOnMethods = "rejectsNonNumericApplicationNumber", alwaysRun = true)
    public void rejectsWrongLengthApplicationNumber() {
        idsDownloaderPage.submitAndVerifyInvalidAppNumberPopup(APP_WRONG_LENGTH);
    }

    @Test(description = "Application number with special characters is rejected with the 'invalid' popup", groups = "documentDownloader", dependsOnMethods = "rejectsWrongLengthApplicationNumber", alwaysRun = true)
    public void rejectsApplicationNumberWithSpecialCharacters() {
        idsDownloaderPage.submitAndVerifyInvalidAppNumberPopup(APP_SPECIAL_CHARACTERS);
    }

    @Test(description = "Well-formed but non-existent application number reports 'not available', then continue prompt appears", groups = "documentDownloader", dependsOnMethods = "rejectsApplicationNumberWithSpecialCharacters", alwaysRun = true)
    public void reportsNotAvailableForWellFormedNonExistentApplicationNumber() {
        idsDownloaderPage.submitAppNumberAndVerifyNotAvailable(APP_WELLFORMED_NONEXISTENT);
        idsDownloaderPage.clickContinueYes();
    }

    @Test(description = "Submit a single application number and validate the downloaded zip", groups = "documentDownloader", dependsOnMethods = "reportsNotAvailableForWellFormedNonExistentApplicationNumber", alwaysRun = true)
    public void submitSingleAppNumberAndValidateZip() {
        idsDownloaderPage.enterQueryAndSubmit(APP_SINGLE_FIRST);

        Path zip = idsDownloaderPage.clickDownloadAndVerifyZip();

        idsDownloaderPage.assertZipContents(zip, APP_SINGLE_FIRST);
    }

    @Test(description = "Continue the workflow, submit two application numbers and validate", groups = "documentDownloader", dependsOnMethods = "submitSingleAppNumberAndValidateZip", alwaysRun = true)
    public void continueAndSubmitMultipleAppNumbers() {
        idsDownloaderPage.clickContinueYes();

        idsDownloaderPage.enterQueryAndSubmit(APP_BATCH_A + "\n" + APP_BATCH_B);

        Path zip = idsDownloaderPage.clickDownloadAndVerifyZip();

        idsDownloaderPage.assertZipContents(zip, APP_BATCH_A, APP_BATCH_B);
    }

    @Test(description = "Continue and submit a batch of duplicate application numbers - accepted, no error", groups = "documentDownloader", dependsOnMethods = "continueAndSubmitMultipleAppNumbers", alwaysRun = true)
    public void continueAndSubmitDuplicateAppNumbers() {
        idsDownloaderPage.clickContinueYes();

        idsDownloaderPage.submitBatchAndFollowAcknowledgement(APP_DUPLICATE_BATCH);
    }

    @Test(description = "Continue and submit a batch mixing a valid and invalid application numbers - partial failure is reported per invalid entry", groups = "documentDownloader", dependsOnMethods = "continueAndSubmitDuplicateAppNumbers", alwaysRun = true)
    public void continueAndSubmitMixedValidAndInvalidAppNumbers() {
        idsDownloaderPage.clickContinueYes();

        List<String> errors = idsDownloaderPage.submitBatchAndCollectPartialErrors(APP_MIXED_BATCH);

        Assert.assertEquals(errors.size(), APP_MIXED_INVALID.size(),
                "Expected one error line per invalid application number in the mixed batch, got: " + errors);
        for (String invalidAppNumber : APP_MIXED_INVALID) {
            // Both APP_MIXED_INVALID entries are well-formed but non-existent application
            // numbers (same shape as APP_WELLFORMED_NONEXISTENT above), so their per-entry
            // error reads "<number> : The input application number is not available" -
            // confirmed live - not "is invalid", which is a different rejection reason.
            Assert.assertTrue(
                    errors.stream().anyMatch(line -> line.contains(invalidAppNumber) && line.contains("is not available")),
                    "Expected an error line for invalid application number " + invalidAppNumber + " but got: " + errors);
        }
    }

    @Test(description = "Decline to continue and exit the downloader workflow", groups = "documentDownloader", dependsOnMethods = "continueAndSubmitMixedValidAndInvalidAppNumbers", alwaysRun = true)
    public void declineToContinue() {
        idsDownloaderPage.clickContinueNo();
    }

    @Test(description = "Re-enter the downloader by typing the intent name in the query box", groups = "documentDownloader", dependsOnMethods = "declineToContinue", alwaysRun = true)
    public void reEnterDownloaderByTypingIntent() {
        idsDownloaderPage.selectDocumentDownloaderByTypingIntent(DOWNLOADER_NAME);
        idsDownloaderPage.verifyApplicationNumbersInstructionShown();
    }

    @Test(description = "Submit a second single application number and validate the downloaded zip", groups = "documentDownloader", dependsOnMethods = "reEnterDownloaderByTypingIntent", alwaysRun = true)
    public void submitSecondSingleAppNumberAndValidateZip() {
        idsDownloaderPage.enterQueryAndSubmit(APP_SINGLE_SECOND);

        Path zip = idsDownloaderPage.clickDownloadAndVerifyZip();

        idsDownloaderPage.assertZipContents(zip, APP_SINGLE_SECOND);
    }

    @Test(description = "Decline to continue and exit the downloader workflow", groups = "documentDownloader", dependsOnMethods = "submitSecondSingleAppNumberAndValidateZip", alwaysRun = true)
    public void exitDownloaderAfterSecondSubmission() {
        idsDownloaderPage.clickContinueNo();
    }

    @Test(description = "IDS dropdown offers '1449 and 892 Downloader' again once the workflow has exited", groups = "documentDownloader", dependsOnMethods = "exitDownloaderAfterSecondSubmission", alwaysRun = true)
    public void verifyDownloaderDropdownAvailableAfterExit() {
        idsDownloaderPage.verifyIdsDropdownAvailableAfterSelection();
    }
}
