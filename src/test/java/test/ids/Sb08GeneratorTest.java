package test.ids;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import pages.IDSPage.idsPage;
import pages.IDSPage.sb08GeneratorMenuPage.GeneratedFormat;
import test.AbstractWorkflowTest;

import java.util.HashSet;
import java.util.List;

public class Sb08GeneratorTest extends AbstractWorkflowTest {

    private static final String APPLICATION_NUMBER = "11111111";
    private static final String SINGLE_REFERENCE = "WO2008089627";
    private static final List<String> APP_NUMBER_ROUND_REFERENCES = List.of("WO2008089627", "US20180066055A1");
    private static final List<String> NO_APP_NUMBER_ROUND_REFERENCES = List.of("US20180066055A1", "WO2006101187");

    private idsPage idsDownloaderPage;

    @Override
    protected String getWorkflowTag() { return "Sb08Generator"; }

    @Override
    protected String getWorkflowConfigPrefix() { return "sb08Generator"; }

    @BeforeClass(alwaysRun = true)
    public void setUpIdsDownloaderPage() {
        performLogin();
        idsDownloaderPage = new idsPage(getDriver());
    }

    @Test(description = "Open June chat, open the IDS dropdown, select 'SB-08 Generator', and verify it's selected", groups = "sb08Generator")
    public void selectSb08Generator() {
        idsDownloaderPage.clickJuneIcon();
        int questionsBefore = idsDownloaderPage.sb08GeneratorApplicationNumberQuestionCount();

        idsDownloaderPage.selectSb08Generator();

        idsDownloaderPage.verifySb08GeneratorSelected(questionsBefore);
    }

    @Test(description = "Application number YES, single reference, DOCX format", groups = "sb08Generator", dependsOnMethods = "selectSb08Generator", alwaysRun = true)
    public void submitWithApplicationNumberAndDocx() {
        idsDownloaderPage.answerSb08GeneratorHasApplicationNumber(true);
        idsDownloaderPage.enterSb08GeneratorApplicationNumber(APPLICATION_NUMBER);
        idsDownloaderPage.enterSb08GeneratorReferences(SINGLE_REFERENCE);
        idsDownloaderPage.selectSb08GeneratorFormat(GeneratedFormat.DOCX);

        String requestId = idsDownloaderPage.awaitSb08GeneratorGenerationAndDownload(GeneratedFormat.DOCX);

        Assert.assertTrue(requestId.matches("\\d+"), "SB-08 Generator Request ID should be numeric but was: " + requestId);
    }

    @Test(description = "Continue: application number YES, multiple references, PDF format", groups = "sb08Generator", dependsOnMethods = "submitWithApplicationNumberAndDocx", alwaysRun = true)
    public void continueWithApplicationNumberAndPdf() {
        idsDownloaderPage.clickSb08GeneratorContinueYes();

        idsDownloaderPage.answerSb08GeneratorHasApplicationNumber(true);
        idsDownloaderPage.enterSb08GeneratorApplicationNumber(APPLICATION_NUMBER);
        idsDownloaderPage.enterSb08GeneratorReferences(APP_NUMBER_ROUND_REFERENCES);
        idsDownloaderPage.selectSb08GeneratorFormat(GeneratedFormat.PDF);

        idsDownloaderPage.awaitSb08GeneratorGenerationAndDownload(GeneratedFormat.PDF);
    }

    @Test(description = "Continue: no application number (skips straight to references), multiple references, PDF format", groups = "sb08Generator", dependsOnMethods = "continueWithApplicationNumberAndPdf", alwaysRun = true)
    public void continueWithoutApplicationNumberAndPdf() {
        idsDownloaderPage.clickSb08GeneratorContinueYes();

        idsDownloaderPage.answerSb08GeneratorHasApplicationNumber(false);
        idsDownloaderPage.enterSb08GeneratorReferences(NO_APP_NUMBER_ROUND_REFERENCES);
        idsDownloaderPage.selectSb08GeneratorFormat(GeneratedFormat.PDF);

        idsDownloaderPage.awaitSb08GeneratorGenerationAndDownload(GeneratedFormat.PDF);
    }

    @Test(description = "Every SB-08 Generator submission produced a distinct Request ID", groups = "sb08Generator", dependsOnMethods = "continueWithoutApplicationNumberAndPdf", alwaysRun = true)
    public void sb08GeneratorRequestIdsAreDistinct() {
        List<String> ids = idsDownloaderPage.sb08GeneratorRequestIds();

        Assert.assertEquals(ids.size(), 3, "Expected three SB-08 Generator submissions, got: " + ids);
        Assert.assertEquals(new HashSet<>(ids).size(), ids.size(), "Duplicate Request IDs across SB-08 Generator submissions: " + ids);
    }

    @Test(description = "Decline to continue and exit the SB-08 Generator workflow", groups = "sb08Generator", dependsOnMethods = "sb08GeneratorRequestIdsAreDistinct", alwaysRun = true)
    public void declineToContinueSb08Generator() {
        idsDownloaderPage.clickSb08GeneratorContinueNo();
    }

    @Test(description = "IDS dropdown offers 'SB-08 Generator' again once the workflow has exited", groups = "sb08Generator", dependsOnMethods = "declineToContinueSb08Generator", alwaysRun = true)
    public void verifySb08GeneratorDropdownAvailableAfterExit() {
        idsDownloaderPage.verifySb08GeneratorAvailableInDropdown();
    }
}
