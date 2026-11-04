package test.oashelldraft;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import pages.help.HelpMenuPage;
import pages.oashelldraft.OAShellDraftPage;
import test.AbstractWorkflowTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class OAShellDraftTest extends AbstractWorkflowTest {

    private static final String APP_WITHOUT_CLAIMS = "18205011";
    private static final String APP_WITH_CLAIMS = "18192032";

    // Local fixture (kept out of version control) - the claims DOCX uploaded in the with-claims scenario.
    private static final Path CLAIMS_FIXTURE = Paths.get("source", "OAShellDraft", "claims.docx").toAbsolutePath();

    private HelpMenuPage helpMenu;
    private OAShellDraftPage oaShell;

    @Override
    protected String getWorkflowTag() {
        return "OAShellDraft";
    }

    @Override
    protected String getWorkflowConfigPrefix() {
        return "oaShellDraft";
    }

    @BeforeClass(alwaysRun = true)
    public void setUpOAShellDraftPage() {
        performLogin();
        helpMenu = new HelpMenuPage(getDriver());
        oaShell = new OAShellDraftPage(getDriver());
    }

    @Test(description = "Open June chat, select 'OA Shell Draft' from the side menu and verify the application-number prompt", groups = "oaShellDraft")
    public void selectOAShellDraft() {
        Assert.assertTrue(Files.isRegularFile(CLAIMS_FIXTURE), "Claims fixture is missing: " + CLAIMS_FIXTURE);

        helpMenu.clickJuneIcon();
        int before = oaShell.instructionCount();
        oaShell.selectWorkflow();
        oaShell.verifyApplicationNumberInstruction(before);
    }

    @Test(description = "Scenario 1: submit an application number, generate WITHOUT claims and verify the downloaded package", groups = "oaShellDraft", dependsOnMethods = "selectOAShellDraft")
    public void generateWithoutClaims() {
        oaShell.submitApplicationNumber(APP_WITHOUT_CLAIMS);
        oaShell.verifyFilesRetrievedAndClaimsPrompt();

        Path zip = oaShell.generateWithoutClaimsAndDownloadZip(APP_WITHOUT_CLAIMS, CLAIMS_FIXTURE);

        Assert.assertTrue(Files.exists(zip), "Downloaded zip is missing: " + zip);
    }

    @Test(description = "Continue the workflow after the no-claims run - the application-number prompt returns", groups = "oaShellDraft", dependsOnMethods = "generateWithoutClaims")
    public void continueAfterWithoutClaims() {
        oaShell.clickContinueYes();
    }

    @Test(description = "Scenario 2: submit an application number, upload the claims DOCX and verify the downloaded package", groups = "oaShellDraft", dependsOnMethods = "continueAfterWithoutClaims")
    public void generateWithClaims() {
        oaShell.submitApplicationNumber(APP_WITH_CLAIMS);
        oaShell.verifyFilesRetrievedAndClaimsPrompt();

        Path zip = oaShell.uploadClaimsAndDownloadZip(APP_WITH_CLAIMS, CLAIMS_FIXTURE);

        Assert.assertTrue(Files.exists(zip), "Downloaded zip is missing: " + zip);
    }

    @Test(description = "Decline to continue and exit the workflow", groups = "oaShellDraft", dependsOnMethods = "generateWithClaims")
    public void declineToContinue() {
        oaShell.clickContinueNo();
    }
}
