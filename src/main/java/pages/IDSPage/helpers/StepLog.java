package pages.IDSPage.helpers;

import org.testng.Assert;
import utils.Log;

import java.util.function.Supplier;

/**
 * Writes the STEP / Expected / Actual / PASS / RESULT log format that the Patent File Wrapper
 * Downloader page uses, so every workflow's log reads the same way. One instance per page object.
 */
public final class StepLog {

    private String currentStep = "";
    private boolean failLineLogged = false;
    private boolean resultLineLogged = false;

    public void step(String description) {
        currentStep = description;
        failLineLogged = false;
        resultLineLogged = false;
        Log.info("STEP: {}", description);
    }

    // Logs Expected / Actual on two short lines, then asserts (ignoring stray whitespace).
    public void checkText(String what, String expected, String actual) {
        String expectedText = normalize(expected);
        String actualText = normalize(actual);
        Log.info("  Expected: {}", expectedText);
        Log.info("  Actual:   {}", actualText);
        if (!actualText.equals(expectedText)) {
            Log.info("  FAIL: {} text does not match", what);
            failLineLogged = true;
        }
        Assert.assertEquals(actualText, expectedText, what + " - text does not match");
        Log.info("  PASS: {} text matches", what);
    }

    // For messages that are fixed except for one backend-generated value (a count, a date).
    public void checkTextPattern(String what, String expectedPattern, String actual) {
        String actualText = normalize(actual);
        Log.info("  Expected: {}", expectedPattern);
        Log.info("  Actual:   {}", actualText);
        if (!actualText.matches(expectedPattern)) {
            Log.info("  FAIL: {} text does not match the expected format", what);
            failLineLogged = true;
        }
        Assert.assertTrue(actualText.matches(expectedPattern), what + " - text does not match the expected format");
        Log.info("  PASS: {} text matches", what);
    }

    public void pass(String message, Object... args) {
        Log.info("  PASS: " + message, args);
    }

    public void action(String message, Object... args) {
        Log.info("  " + message, args);
    }

    public void result(String message, Object... args) {
        Log.info("RESULT: " + message, args);
    }

    // Any failure inside a step gets a FAIL line (unless a check already wrote one) and one RESULT line, then
    // is rethrown unchanged - the test result and its message are not altered.
    public void guardedRun(Runnable body) {
        guarded(() -> {
            body.run();
            return null;
        });
    }

    public <T> T guarded(Supplier<T> body) {
        try {
            return body.get();
        } catch (RuntimeException | AssertionError e) {
            if (!resultLineLogged) {
                if (!failLineLogged) {
                    String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    Log.info("  FAIL: {}", message.split("\\R", 2)[0].trim());
                }
                Log.info("RESULT: FAILED at step \"{}\"", currentStep);
                resultLineLogged = true;
            }
            throw e;
        }
    }

    private static String normalize(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }
}
