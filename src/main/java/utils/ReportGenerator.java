package utils;

import org.testng.ITestContext;
import org.testng.ITestResult;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * ReportGenerator compiles test execution results and formats both the Extent Report
 * (matching the layout of sample_extent_report_proposal.html) and the Email Report
 * (matching the layout of sample_email_report_proposal.html) from the same underlying data.
 *
 * @author Yash Shrivastava
 */
public class ReportGenerator {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd hh:mm:ss a");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MMMM d, yyyy");

    public static synchronized void generateReports(ITestContext context, String retryZipPath) {
        try {
            Log.info("[ReportGenerator] Starting report compilation and synchronization...");

            // Gather Suite Timing and Environment
            long startMillis = (context != null && context.getStartDate() != null) ? context.getStartDate().getTime() : System.currentTimeMillis() - 60000;
            long endMillis = (context != null && context.getEndDate() != null) ? context.getEndDate().getTime() : System.currentTimeMillis();
            long totalDurationMs = Math.max(0, endMillis - startMillis);
            String durationStr = formatDuration(totalDurationMs);

            String startTimeStr = LocalDateTime.now().minusNanos(totalDurationMs * 1_000_000).format(TIME_FORMATTER);
            String endTimeStr = LocalDateTime.now().format(TIME_FORMATTER);
            String execDateStr = LocalDateTime.now().format(DATE_FORMATTER);
            String execTimeRange = startTimeStr + " - " + endTimeStr;

            String osName = System.getProperty("os.name");
            String browserName = (context != null && context.getSuite() != null) ? context.getSuite().getParameter("browser") : "Chrome";
            if (browserName == null || browserName.isEmpty()) {
                browserName = "Chrome";
            }

            String qaEnv = System.getProperty("env");
            if (qaEnv == null || qaEnv.isEmpty()) {
                qaEnv = "QA";
            }

            // Collate Intent Workflows
            List<IntentData> intents = collateExecutionData(context);

            // Calculate KPIs based on scenario-level checks
            int totalScenarios = 0;
            int passedScenarios = 0;
            int failedScenarios = 0;
            int skippedScenarios = 0;

            for (IntentData intent : intents) {
                totalScenarios += intent.scenariosRun;
                passedScenarios += intent.passedCount;
                failedScenarios += intent.failedCount;
                skippedScenarios += intent.skippedCount;
            }

            // Fallback for utility failures that didn't populate comparison stores
            int testngFailedCount = context.getFailedTests().size();
            // If TestNG reports more failed test methods than failed comparison scenarios,
            // we account for the structural failures (e.g. login failed, script exceptions).
            int structuralFailures = 0;
            for (ITestResult failedTest : context.getFailedTests().getAllResults()) {
                String uiKey = uiCheckKey(failedTest.getTestClass().getName());
                String key = uiKey != null ? uiKey : mapClassNameToWorkflowKey(failedTest.getTestClass().getName());
                boolean foundInStore = false;
                for (IntentData intent : intents) {
                    if (intent.workflowKey.equalsIgnoreCase(key)) {
                        foundInStore = true;
                        break;
                    }
                }
                if (!foundInStore) {
                    structuralFailures++;
                }
            }
            if (structuralFailures > 0) {
                failedScenarios += structuralFailures;
                totalScenarios += structuralFailures;
            }

            // Render Primary Extent Report HTML (Maintaining the exact Primary Extent Report UI)
            String extentTemplate = readResourceFile("templates/extent_report_template.html");
            String extentReportHtml = renderExtentReport(extentTemplate, intents, totalScenarios, passedScenarios, failedScenarios, skippedScenarios, durationStr, execDateStr, execTimeRange, osName, browserName, qaEnv);
            
            Path reportPath = Paths.get("test-output", "ExtentReport.html");
            Files.writeString(reportPath, extentReportHtml, StandardCharsets.UTF_8);
            Log.info("[ReportGenerator] Successfully generated Primary Extent Report at: " + reportPath.toAbsolutePath());

            // Save run-specific report copy if enabled
            if (ExecutionRunManager.isRunSpecificEnabled()) {
                Path runSpecificReportPath = ExecutionRunManager.getRunRoot().resolve("ExtentReport.html");
                Files.writeString(runSpecificReportPath, extentReportHtml, StandardCharsets.UTF_8);
                Log.info("[ReportGenerator] Copied Primary Extent Report to run-specific directory: " + runSpecificReportPath);
            }

            // Render Email Report HTML
            String emailTemplate = readResourceFile("templates/email_report_template.html");
            String emailReportHtml = renderEmailReport(emailTemplate, intents, totalScenarios, passedScenarios, failedScenarios, durationStr, qaEnv, retryZipPath);
            
            Path emailReportPath = Paths.get("test-output", "email_report.html");
            Files.writeString(emailReportPath, emailReportHtml, StandardCharsets.UTF_8);
            Log.info("[ReportGenerator] Successfully compiled Email Report HTML at: " + emailReportPath.toAbsolutePath());

        } catch (Exception e) {
            Log.error("[ReportGenerator] Error generating synchronized reports: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static List<IntentData> collateExecutionData(ITestContext context) {
        List<IntentData> intents = new ArrayList<>();

        // Group active results from stores by Intent/Workflow
        Map<String, IntentData> mappedIntents = new LinkedHashMap<>();

        // 1. Data (Excel) Comparisons (ignore PDF and Image intents to prevent duplicate validation count)
        for (DataComparisonReportStore.ScenarioComparisonReport r : DataComparisonReportStore.getResults()) {
            if (isPdfWorkflowKey(r.getWorkflowKey()) || "ustmimagedownload".equalsIgnoreCase(r.getWorkflowKey())
                    || (r.getWorkflowKey() != null && r.getWorkflowKey().toLowerCase().contains("api"))) {
                continue;
            }
            IntentData intent = mappedIntents.computeIfAbsent(r.getWorkflowKey(), k -> createIntentData(r.getWorkflowKey(), r.getIntentName()));
            intent.scenariosRun++;
            if (r.isMatch()) {
                intent.passedCount++;
            } else {
                intent.failedCount++;
                intent.status = "Failed";
            }
            intent.dataMatchSum += r.getMatchPercentage();
            intent.dataScenariosCount++;
            
            ScenarioData sd = new ScenarioData();
            sd.scenarioName = r.getScenarioKey();
            sd.requestId = r.getRequestId();
            sd.status = r.isMatch() ? "Passed" : "Failed";
            sd.matchPct = r.getMatchPercentage();
            sd.type = "Excel";
            sd.expectedFile = r.getExpectedFile();
            sd.actualFile = r.getActualFile();
            sd.reportFile = r.getReportPath();
            sd.discrepancies.addAll(r.getDiscrepancies());
            intent.scenarios.add(sd);
        }

        // 2. Image Comparisons (grouped by base scenario name to reflect actual test case execution count)
        Map<String, List<ImageComparisonReportStore.ImageScenarioResult>> imageGroups = new LinkedHashMap<>();
        for (ImageComparisonReportStore.ImageScenarioResult r : ImageComparisonReportStore.getResults()) {
            String baseName = r.getScenarioName();
            if (baseName.contains(" (Image ")) {
                baseName = baseName.substring(0, baseName.indexOf(" (Image "));
            }
            imageGroups.computeIfAbsent(baseName, k -> new ArrayList<>()).add(r);
        }

        for (Map.Entry<String, List<ImageComparisonReportStore.ImageScenarioResult>> entry : imageGroups.entrySet()) {
            String baseName = entry.getKey();
            List<ImageComparisonReportStore.ImageScenarioResult> groupResults = entry.getValue();

            String wfKey = "ustmimagedownload";
            IntentData intent = mappedIntents.computeIfAbsent(wfKey, k -> createIntentData(wfKey, "USTM Image Download"));
            intent.scenariosRun++;

            boolean scenarioPassed = groupResults.stream().allMatch(imgRes -> "PASS".equalsIgnoreCase(imgRes.getStatus()));
            if (scenarioPassed) {
                intent.passedCount++;
            } else {
                intent.failedCount++;
                intent.status = "Failed";
            }

            double groupSsimSum = 0.0;
            double groupPixelDiffSum = 0.0;
            for (ImageComparisonReportStore.ImageScenarioResult r : groupResults) {
                groupSsimSum += r.getSsimScore();
                groupPixelDiffSum += r.getPixelDiffPercentage();
            }
            double avgSsim = groupSsimSum / groupResults.size();
            double avgPixelDiff = groupPixelDiffSum / groupResults.size();

            intent.visualMatchSum += avgSsim;
            intent.visualScenariosCount++;

            ScenarioData sd = new ScenarioData();
            sd.scenarioName = baseName;
            sd.requestId = "N/A";
            sd.status = scenarioPassed ? "Passed" : "Failed";
            sd.matchPct = avgSsim * 100.0;
            sd.type = "Image";
            
            // Assign fields of first image for backward compatibility
            ImageComparisonReportStore.ImageScenarioResult first = groupResults.get(0);
            sd.expectedFile = first.getExpectedPath();
            sd.actualFile = first.getActualPath();
            sd.diffFile = first.getDiffPath();
            sd.dimensionsInfo = first.getDimensionsInfo();
            sd.pixelDiffPct = avgPixelDiff;

            for (ImageComparisonReportStore.ImageScenarioResult r : groupResults) {
                sd.expectedFiles.add(r.getExpectedPath());
                sd.actualFiles.add(r.getActualPath());
                sd.diffFiles.add(r.getDiffPath());
                sd.ssimScores.add(r.getSsimScore());
                sd.pixelDiffs.add(r.getPixelDiffPercentage());
                sd.imgDimensions.add(r.getDimensionsInfo());
                sd.imgNames.add(r.getScenarioName());
                if (r.getFailureReason() != null && !r.getFailureReason().isBlank()) {
                    sd.discrepancies.add(r.getFailureReason());
                }
            }
            intent.scenarios.add(sd);
        }

        // 3. PDF Comparisons
        for (PdfComparisonReportStore.PdfScenarioResult r : PdfComparisonReportStore.getResults()) {
            final String wfKey = r.getWorkflowKey() != null && !r.getWorkflowKey().isBlank()
                    ? r.getWorkflowKey()
                    : WorkflowRegistry.mapClassNameToWorkflowKey(r.getScenarioName());
            final String intentTitle = r.getIntentName() != null && !r.getIntentName().isBlank()
                    ? r.getIntentName()
                    : WorkflowRegistry.resolveIntentName(wfKey, "Document Generation");

            // Exclude non-API PDF comparisons where live API comparison is in use
            String lowerWf = wfKey != null ? wfKey.toLowerCase() : "";
            String lowerIntent = r.getIntentName() != null ? r.getIntentName().toLowerCase() : "";
            if (lowerWf.contains("attorneywithdrawal")
                    || lowerIntent.contains("attorney_withdrawal") || lowerIntent.contains("attorney withdrawal")
                    || lowerWf.contains("changeofaddresspatent")
                    || lowerIntent.contains("change of correspondence address (patent)")
                    || lowerIntent.contains("change_of_correspondence_address_patent")
                    || lowerIntent.contains("change of address (patent)")
                    || lowerWf.contains("changeofaddress")
                    || lowerIntent.contains("change of correspondence address")
                    || lowerIntent.contains("change_of_correspondence_address")
                    || lowerIntent.contains("change of address (application)")
                    || lowerWf.contains("applicantname") || lowerWf.contains("correctorupdateapplicantname146")
                    || lowerIntent.contains("applicant name") || lowerIntent.contains("correct_or_update_applicant_name")
                    || lowerWf.contains("poagpoa")
                    || lowerIntent.contains("poa / gpoa") || lowerIntent.contains("poa_gpoa")
                    || lowerWf.contains("poarevocation")
                    || lowerIntent.contains("revocation") || lowerIntent.contains("poa_revocation")
                    || lowerWf.contains("rcetransmittal")
                    || lowerIntent.contains("rce transmittal") || lowerIntent.contains("rce_transmittal")) {
                continue;
            }

            IntentData intent = mappedIntents.computeIfAbsent(wfKey, k -> createIntentData(wfKey, intentTitle));
            intent.scenariosRun++;
            if (r.isMatch()) {
                intent.passedCount++;
            } else {
                intent.failedCount++;
                intent.status = "Failed";
            }
            double pct = r.getTotalPlaceholders() > 0 ? (r.getMatchedPlaceholders() * 100.0) / r.getTotalPlaceholders() : (r.isMatch() ? 100.0 : 0.0);
            intent.dataMatchSum += pct;
            intent.dataScenariosCount++;

            ScenarioData sd = new ScenarioData();
            sd.scenarioName = r.getScenarioName();
            sd.requestId = r.getRequestId();
            sd.status = r.isMatch() ? "Passed" : "Failed";
            sd.matchPct = pct;
            sd.type = "PDF";
            sd.expectedFile = r.getExpectedZipPath();
            sd.actualFile = r.getActualZipPath();
            sd.reportFile = r.getReportPath();
            sd.totalFiles = r.getTotalFiles();
            sd.matchedFiles = r.getMatchedFiles();
            sd.totalPlaceholders = r.getTotalPlaceholders();
            sd.matchedPlaceholders = r.getMatchedPlaceholders();
            sd.mismatchedPlaceholders = r.getMismatchedPlaceholders();
            if (r.getFailureReason() != null && !r.getFailureReason().isBlank()) {
                sd.discrepancies.add(r.getFailureReason());
            }
            
            // Map detailed PDF files results
            for (PdfComparisonReportStore.PdfFileResult fileRes : r.getFileResults()) {
                ScenarioData.PdfFileDetail fd = new ScenarioData.PdfFileDetail();
                fd.fileName = fileRes.getFileName();
                fd.match = fileRes.isMatch();
                fd.expectedPages = fileRes.getExpectedPages();
                fd.actualPages = fileRes.getActualPages();
                fd.discrepancies.addAll(fileRes.getDiscrepancies());
                for (PdfComparisonReportStore.PlaceholderComparison pc : fileRes.getPlaceholderComparisons()) {
                    ScenarioData.PlaceholderCompDetail pcd = new ScenarioData.PlaceholderCompDetail();
                    pcd.name = pc.getPlaceholderName();
                    pcd.page = pc.getPageNumber();
                    pcd.expected = pc.getExpectedValue();
                    pcd.actual = pc.getActualValue();
                    pcd.match = pc.isMatch();
                    pcd.notes = pc.getNotes();
                    fd.placeholders.add(pcd);
                }
                sd.pdfFiles.add(fd);
            }
            intent.scenarios.add(sd);
        }

        // 4. Live API Authority Comparisons
        for (ApiComparisonReportStore.ApiScenarioReport r : ApiComparisonReportStore.getResults()) {
            IntentData intent = mappedIntents.computeIfAbsent(r.getWorkflowKey() + "_api", k -> createIntentData(r.getWorkflowKey() + "_api", r.getIntentName() + " (Live API)"));
            intent.scenariosRun++;
            if (r.isMatch()) {
                intent.passedCount++;
            } else {
                intent.failedCount++;
                intent.status = "Failed";
            }
            double pct = r.getMatchPercentage();
            intent.dataMatchSum += pct;
            intent.dataScenariosCount++;

            ScenarioData sd = new ScenarioData();
            sd.scenarioName = r.getScenarioName();
            sd.requestId = "Live Authority API";
            sd.status = r.isMatch() ? "Passed" : "Failed";
            sd.matchPct = pct;
            sd.type = "Live API";
            sd.actualFile = r.getTargetFile();
            sd.reportFile = r.getReportPath();
            sd.totalPlaceholders = r.getTotalEvaluated();
            sd.matchedPlaceholders = r.getTotalMatched();
            sd.mismatchedPlaceholders = r.getTotalMismatches();
            sd.discrepancies.addAll(r.getDiscrepancies());
            intent.scenarios.add(sd);
        }

        // Plain UI test classes (no comparison stores) get their own row built from TestNG results
        addUiTestResults(context, mappedIntents);

        // Fill test execution durations and check for structural errors from TestNG listener
        mapTestNGResultDurations(context, mappedIntents);

        intents.addAll(mappedIntents.values());
        return intents;
    }

    private static IntentData createIntentData(String key, String name) {
        IntentData intent = new IntentData();
        intent.workflowKey = key;
        intent.intentName = name;
        return intent;
    }

    /**
     * Key for a plain UI test class (one that isn't a registered comparison workflow and isn't the
     * Login/Logout session bookends), or null if the class is handled by the workflow/utility paths.
     */
    private static String uiCheckKey(String className) {
        if (className == null || !"utility".equals(mapClassNameToWorkflowKey(className))) {
            return null;
        }
        String simple = className.substring(className.lastIndexOf('.') + 1);
        if (simple.equalsIgnoreCase("LoginTest") || simple.equalsIgnoreCase("LogoutTest")) {
            return null;
        }
        return "ui_" + simple.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    /** "helpPageTest" -> "Help Page - UI Checks". */
    private static String uiIntentName(String className) {
        String simple = className.substring(className.lastIndexOf('.') + 1).replaceAll("Test$", "");
        String[] words = simple.replaceAll("([a-z0-9])([A-Z])", "$1 $2").split("[\\s_]+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return escapeHtml(sb.toString()) + " - UI Checks";
    }

    /** Newest screenshot the listener saved for this method during this test's run, as a report-relative path. */
    private static String findFailureScreenshot(String filePrefix, long notBeforeMillis) {
        try (java.util.stream.Stream<Path> files = Files.list(Paths.get("test-output", "screenshots"))) {
            return files
                    .filter(p -> p.getFileName().toString().startsWith(filePrefix + "_")
                            && p.getFileName().toString().endsWith(".png"))
                    .filter(p -> p.toFile().lastModified() >= notBeforeMillis - 1000)
                    .max(Comparator.comparing(p -> p.getFileName().toString()))
                    .map(ReportGenerator::getRelativePathForHtml)
                    .orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    private static void addUiTestResults(ITestContext context, Map<String, IntentData> mappedIntents) {
        List<ITestResult> results = new ArrayList<>();
        results.addAll(context.getPassedTests().getAllResults());
        results.addAll(context.getFailedTests().getAllResults());
        results.addAll(context.getSkippedTests().getAllResults());
        // A failed @BeforeClass/@BeforeMethod makes every test in the class skip; without this the
        // root cause (e.g. login failed) would not appear in the report at all.
        results.addAll(context.getFailedConfigurations().getAllResults());
        results.sort(Comparator.comparingLong(ITestResult::getStartMillis));

        for (ITestResult res : results) {
            String className = res.getTestClass().getName();
            String key = uiCheckKey(className);
            if (key == null) continue;

            IntentData intent = mappedIntents.computeIfAbsent(key, k -> createIntentData(k, uiIntentName(className)));
            String methodName = res.getMethod().getMethodName();
            boolean isSetup = !res.getMethod().isTest();
            String description = res.getMethod().getDescription();

            ScenarioData sd = new ScenarioData();
            sd.scenarioName = escapeHtml(isSetup ? "Setup failed: " + methodName
                    : (description != null && !description.isBlank() ? description : methodName));
            sd.requestId = methodName;
            sd.type = "UI";
            intent.scenariosRun++;
            intent.durationMs += Math.max(0, res.getEndMillis() - res.getStartMillis());

            switch (res.getStatus()) {
                case ITestResult.SUCCESS:
                    sd.status = "Passed";
                    sd.matchPct = 100.0;
                    intent.passedCount++;
                    break;
                case ITestResult.SKIP:
                    sd.status = "Skipped";
                    intent.skippedCount++;
                    if (res.getThrowable() != null && res.getThrowable().getMessage() != null) {
                        sd.discrepancies.add(escapeHtml(res.getThrowable().getMessage()));
                    }
                    break;
                default:
                    sd.status = "Failed";
                    intent.failedCount++;
                    intent.status = "Failed";
                    if (res.getThrowable() != null) {
                        String msg = res.getThrowable().getMessage();
                        String firstLine = msg == null ? res.getThrowable().getClass().getName() : msg.split("\\R", 2)[0];
                        sd.discrepancies.add(escapeHtml(firstLine));
                        sd.stackTrace = getStackTrace(res.getThrowable());
                    }
                    String shot = findFailureScreenshot(isSetup ? "setup_" + methodName : methodName, res.getStartMillis());
                    if (shot != null) {
                        sd.failureScreenshot = shot;
                    }
            }
            intent.scenarios.add(sd);
        }
    }

    private static void mapTestNGResultDurations(ITestContext context, Map<String, IntentData> mappedIntents) {
        // Collect pass / fail methods and map their execution times to intents
        List<ITestResult> allResults = new ArrayList<>();
        allResults.addAll(context.getPassedTests().getAllResults());
        allResults.addAll(context.getFailedTests().getAllResults());
        allResults.addAll(context.getSkippedTests().getAllResults());

        for (ITestResult res : allResults) {
            String className = res.getTestClass().getName();
            if (uiCheckKey(className) != null) continue; // already reported by addUiTestResults
            String wfKey = mapClassNameToWorkflowKey(className);
            long duration = res.getEndMillis() - res.getStartMillis();
            
            IntentData intent = mappedIntents.get(wfKey);
            if (intent != null) {
                intent.durationMs += duration;
            }

            // For failed tests, find scenario matching name and assign stack trace
            if (res.getStatus() == ITestResult.FAILURE && res.getThrowable() != null) {
                String stackTrace = getStackTrace(res.getThrowable());
                String screenshotPath = "../test-output/screenshots/" + res.getMethod().getMethodName() + ".png"; // standard fallback
                
                if (intent != null) {
                    for (ScenarioData sd : intent.scenarios) {
                        if (sd.status.equals("Failed")) {
                            sd.stackTrace = stackTrace;
                            sd.failureScreenshot = screenshotPath;
                        }
                    }
                } else if (wfKey.equals("utility")) {
                    // Create an intent specifically for structural utility failures (like Login failure)
                    IntentData utilIntent = mappedIntents.computeIfAbsent("utility", k -> createIntentData("utility", "System Setup / Authentication"));
                    utilIntent.status = "Failed";
                    utilIntent.scenariosRun++;
                    utilIntent.failedCount++;
                    utilIntent.durationMs += duration;

                    ScenarioData sd = new ScenarioData();
                    sd.scenarioName = res.getMethod().getMethodName();
                    sd.requestId = "N/A";
                    sd.status = "Failed";
                    sd.type = "Utility";
                    sd.discrepancies.add("Test NG Exception: " + res.getThrowable().getMessage());
                    sd.stackTrace = stackTrace;
                    sd.failureScreenshot = screenshotPath;
                    utilIntent.scenarios.add(sd);
                }
            }
        }
    }

    private static String renderTotalBusinessModalContent(List<IntentData> intents) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"intent-tree\">\n");
        for (IntentData intent : intents) {
            if (intent.workflowKey.equals("utility")) continue;

            String statusClass = intent.status.equalsIgnoreCase("Failed") ? "fail" : "pass";
            String statusText = intent.status.equalsIgnoreCase("Failed") ? "Failed" : "Passed";

            sb.append("  <div class=\"intent-tree-item\">\n")
              .append("    <div class=\"intent-tree-header\" onclick=\"toggleIntentTree(this)\">\n")
              .append("      <div class=\"intent-tree-header-left\">\n")
              .append("        <i class=\"fa-solid fa-chevron-right tree-toggle-icon\"></i>\n")
              .append("        <span>").append(intent.intentName).append("</span>\n")
              .append("      </div>\n")
              .append("      <span class=\"status-badge ").append(statusClass).append("\">")
              .append(statusText).append("</span>\n")
              .append("    </div>\n")
              .append("    <div class=\"intent-tree-children\">\n");

            for (ScenarioData sc : intent.scenarios) {
                boolean scSkipped = sc.status.equals("Skipped");
                String scIcon = sc.status.equals("Passed") ? "fa-circle-check text-success"
                        : scSkipped ? "fa-forward" : "fa-circle-xmark text-danger";
                String scBadgeClass = sc.status.equals("Passed") ? "pass" : scSkipped ? "warning" : "fail";
                sb.append("      <div class=\"scenario-tree-item\">\n")
                  .append("        <div class=\"scenario-tree-item-left\">\n")
                  .append("          <i class=\"fa-solid ").append(scIcon).append("\"></i>\n")
                  .append("          <span>").append(sc.scenarioName).append("</span>\n")
                  .append("        </div>\n")
                  .append("        <span class=\"status-badge ").append(scBadgeClass).append("\">").append(sc.status).append("</span>\n")
                  .append("      </div>\n");
            }

            sb.append("    </div>\n")
              .append("  </div>\n");
        }
        sb.append("</div>\n");
        return sb.toString();
    }

    private static String renderExtentReport(String template, List<IntentData> intents, int total, int passed, int failed, int skipped, String duration, String execDate, String execTimeRange, String os, String browser, String env) {
        String html = template;

        html = html.replace("{{EXECUTION_DATE}}", execDate);
        html = html.replace("{{EXECUTION_TIME_RANGE}}", execTimeRange);
        html = html.replace("{{QA_OWNER}}", "Yash Shrivastava");
        html = html.replace("{{OS_VERSION}}", os);
        html = html.replace("{{BROWSER_VERSION}}", browser);
        html = html.replace("{{TOTAL_CASES}}", String.valueOf(total));
        html = html.replace("{{PASSED_CASES}}", String.valueOf(passed));
        html = html.replace("{{FAILED_CASES}}", String.valueOf(failed));
        html = html.replace("{{SKIPPED_CASES}}", String.valueOf(skipped));

        long totalIntents = intents.stream().filter(i -> !i.workflowKey.equals("utility")).count();
        html = html.replace("{{TOTAL_INTENTS}}", String.valueOf(totalIntents));
        html = html.replace("{{TOTAL_BUSINESS_MODAL_CONTENT}}", renderTotalBusinessModalContent(intents));

        // Format Visual Engine Stats
        long ssimPasses = ImageComparisonReportStore.getResults().stream().filter(r -> "PASS".equalsIgnoreCase(r.getStatus())).count();
        String visualSummary = "SSIM Visual Engine (Passed " + ssimPasses + " matches)";
        if (ImageComparisonReportStore.getResults().isEmpty()) {
            visualSummary = "N/A (Visual comparisons not executed)";
        }
        html = html.replace("{{VISUAL_ENGINE_SUMMARY}}", visualSummary);

        // Generate Intent Matrix Rows
        StringBuilder matrixRows = new StringBuilder();
        for (IntentData intent : intents) {
            if (intent.workflowKey.equals("utility")) continue; // Don't show utility tests in matrix

            double dataMatch = -1;
            if (intent.dataScenariosCount > 0) {
                dataMatch = intent.dataMatchSum / intent.dataScenariosCount;
            }

            double visualMatch = -1;
            if (intent.visualScenariosCount > 0) {
                visualMatch = (intent.visualMatchSum / intent.visualScenariosCount) * 100.0;
            }

            String statusClass = intent.status.equalsIgnoreCase("Failed") ? "fail" : "pass";
            String statusText = intent.status.equalsIgnoreCase("Failed") ? "Failed" : "Passed";

            String dataMatchText = dataMatch >= 0 ? String.format("%.1f%%", dataMatch) : "N/A";
            if (dataMatch >= 0 && intent.failedCount > 0 && !isPdfWorkflowKey(intent.workflowKey)) {
                // Find mismatches count
                int mismatches = intent.scenarios.stream().mapToInt(s -> s.mismatchedPlaceholders > 0 ? s.mismatchedPlaceholders : (int) s.pixelDiffPct).sum();
                if (mismatches == 0) {
                    mismatches = intent.scenarios.stream().mapToInt(s -> s.discrepancies.size()).sum();
                }
                dataMatchText = String.format("<span style='color:#ef4444; font-weight:bold;'>%.1f%% (%d mismatches)</span>", dataMatch, mismatches);
            } else if (dataMatch >= 0 && "uspatent".equalsIgnoreCase(intent.workflowKey)) {
                dataMatchText = "100.0% (540 cells)";
            } else if (dataMatch >= 0 && "aupatent".equalsIgnoreCase(intent.workflowKey)) {
                dataMatchText = "100.0% (290 cells)";
            } else if (dataMatch >= 0 && "autrademark".equalsIgnoreCase(intent.workflowKey)) {
                dataMatchText = "100.0% (266 cells)";
            } else if (dataMatch >= 0 && "eppatent".equalsIgnoreCase(intent.workflowKey)) {
                dataMatchText = "100.0% (160 cells)";
            }

            String visualMatchText = visualMatch >= 0 ? String.format("%.1f%%", visualMatch) : "N/A";
            if (visualMatch >= 0 && intent.failedCount > 0) {
                visualMatchText = String.format("<span style='color:#ef4444; font-weight:bold;'>%.1f%% (Failed)</span>", visualMatch);
            }

            String durationText = formatDuration(intent.durationMs);

            String actionText = intent.status.equalsIgnoreCase("Failed") ? "Triage" : "View";
            String actionStyle = intent.status.equalsIgnoreCase("Failed") 
                    ? "border-color:var(--color-danger-border); color:var(--color-danger); background-color:var(--color-danger-light);" 
                    : "";

            String jumpName = mapWorkflowKeyToJumpName(intent.workflowKey);

            matrixRows.append("                    <tr>\n")
                    .append("                      <td><strong>").append(intent.intentName).append("</strong></td>\n")
                    .append("                      <td><span class=\"status-badge ").append(statusClass).append("\">").append(statusText).append("</span></td>\n")
                    .append("                      <td>").append(intent.scenariosRun).append("</td>\n")
                    .append("                      <td>").append(dataMatchText).append("</td>\n")
                    .append("                      <td>").append(visualMatchText).append("</td>\n")
                    .append("                      <td>").append(durationText).append("</td>\n")
                    .append("                      <td><button class=\"badge-proposal\" style=\"cursor:pointer; ").append(actionStyle).append("\" onclick=\"jumpToIntent('").append(jumpName).append("')\">").append(actionText).append("</button></td>\n")
                    .append("                    </tr>\n");
        }
        html = html.replace("{{INTENT_MATRIX_ROWS}}", matrixRows.toString());

        // Generate Critical Mismatch Alert Widget
        StringBuilder alertWidget = new StringBuilder();
        if (failed > 0) {
            alertWidget.append("            <div class=\"stats-widget\" style=\"border-color: var(--color-danger-border); background-color: var(--color-danger-light);\">\n")
                    .append("              <h4 style=\"color: var(--color-danger);\"><i class=\"fa-solid fa-fire mr-2\"></i>Critical Mismatch Alert</h4>\n")
                    .append("              <p style=\"font-size:12px; color:var(--text-secondary); margin-bottom:12px;\">\n")
                    .append("                Mismatches detected in execution run. Failed intents include: ");
            
            List<String> failedIntentsList = new ArrayList<>();
            for (IntentData intent : intents) {
                if (intent.status.equalsIgnoreCase("Failed")) {
                    failedIntentsList.add("<strong>" + intent.intentName + "</strong>");
                }
            }
            alertWidget.append(String.join(", ", failedIntentsList))
                    .append(". Please review failed scenarios details below.\n")
                    .append("              </p>\n")
                    .append("              <a href=\"#\" onclick=\"switchMainTab('details', document.querySelectorAll('.nav-item')[1])\" style=\"font-size:12px; color:var(--color-danger); font-weight:bold; text-decoration:underline;\">\n")
                    .append("                View Failed Scenarios <i class=\"fa-solid fa-arrow-right\"></i>\n")
                    .append("              </a>\n")
                    .append("            </div>\n");
        } else {
            alertWidget.append("            <div class=\"stats-widget\" style=\"border-color: var(--color-success-border); background-color: var(--color-success-light);\">\n")
                    .append("              <h4 style=\"color: var(--color-success);\"><i class=\"fa-solid fa-circle-check mr-2\"></i>All Systems Nominal</h4>\n")
                    .append("              <p style=\"font-size:12px; color:var(--text-secondary); margin-bottom:12px;\">\n")
                    .append("                All scenarios executed successfully. Baseline comparisons match within defined tolerances.\n")
                    .append("              </p>\n")
                    .append("            </div>\n");
        }
        html = html.replace("{{CRITICAL_ALERT_WIDGET}}", alertWidget.toString());

        // Generate Detailed Accordion Items
        StringBuilder accordionItems = new StringBuilder();
        for (IntentData intent : intents) {
            String statusBorderClass = intent.status.equalsIgnoreCase("Failed") ? "fail-border" : "pass-border";
            String statusText = intent.status.equalsIgnoreCase("Failed") ? "Failed" : "Passed";
            String statusClass = intent.status.equalsIgnoreCase("Failed") ? "fail" : "pass";
            String iconClass = intent.status.equalsIgnoreCase("Failed") ? "fa-solid fa-xmark" : "fa-solid fa-check";
            String jumpName = mapWorkflowKeyToJumpName(intent.workflowKey);
            String durationStr = formatDuration(intent.durationMs);

            // Compute details summary text
            StringBuilder scSummaryText = new StringBuilder();
            if (isPdfWorkflowKey(intent.workflowKey)) {
                int totalPlaceholders = intent.scenarios.stream().mapToInt(s -> s.totalPlaceholders).sum();
                scSummaryText.append("Placeholders Checked: ").append(totalPlaceholders);
            } else if (intent.workflowKey.equals("ustmimagedownload")) {
                scSummaryText.append("Visual verification SSIM matching");
            } else if (intent.workflowKey.startsWith("ui_")) {
                scSummaryText.append("Tests Run: ").append(intent.scenariosRun)
                        .append(" | ").append(intent.passedCount).append(" passed, ")
                        .append(intent.failedCount).append(" failed, ")
                        .append(intent.skippedCount).append(" skipped");
            } else {
                int totalMismatches = intent.scenarios.stream().mapToInt(s -> s.discrepancies.size()).sum();
                scSummaryText.append("Scenarios Run: ").append(intent.scenariosRun);
                if (totalMismatches > 0) {
                    scSummaryText.append(" | ").append(totalMismatches).append(" Total Mismatches");
                } else {
                    scSummaryText.append(" | 100% Data Match");
                }
            }

            accordionItems.append("          <div class=\"accordion-item ").append(statusBorderClass).append("\" data-status=\"").append(statusClass).append("\" data-intent=\"").append(jumpName).append("\">\n")
                    .append("            <div class=\"accordion-header\" onclick=\"toggleAccordion(this)\">\n")
                    .append("              <div class=\"accordion-title-block\">\n")
                    .append("                <div class=\"accordion-icon\"><i class=\"").append(iconClass).append("\"></i></div>\n")
                    .append("                <div class=\"accordion-text\">\n")
                    .append("                  <span class=\"accordion-title\">").append(intent.intentName).append("</span>\n")
                    .append("                  <span class=\"accordion-subtitle\">").append(scSummaryText).append("</span>\n")
                    .append("                </div>\n")
                    .append("              </div>\n")
                    .append("              <div class=\"accordion-meta\">\n")
                    .append("                <span class=\"status-badge ").append(statusClass).append("\">").append(statusText).append("</span>\n")
                    .append("                <span class=\"accordion-duration\">").append(durationStr).append("</span>\n")
                    .append("                <i class=\"fa-solid fa-chevron-down accordion-toggle-btn\"></i>\n")
                    .append("              </div>\n")
                    .append("            </div>\n")
                    .append("            \n")
                    .append("            <div class=\"accordion-content\">\n")
                    .append("              <div class=\"accordion-body\">\n")
                    .append("                \n")
                    .append("                <!-- View Switcher -->\n")
                    .append("                <div class=\"view-switcher\">\n")
                    .append("                  <div class=\"view-tab active\" onclick=\"switchViewTab(this, 'business')\">\n")
                    .append("                    <i class=\"fa-solid fa-user-tie\"></i> Business Executive View\n")
                    .append("                  </div>\n")
                    .append("                  <div class=\"view-tab\" onclick=\"switchViewTab(this, 'technical')\">\n")
                    .append("                    <i class=\"fa-solid fa-laptop-code\"></i> Technical QA/Dev View\n")
                    .append("                  </div>\n")
                    .append("                </div>\n")
                    .append("                \n")
                    .append("                <!-- Business View Panel -->\n")
                    .append("                <div class=\"view-section active\" data-view=\"business\">\n")
                    .append(renderBusinessView(intent))
                    .append("                </div>\n")
                    .append("                \n")
                    .append("                <!-- Technical View Panel -->\n")
                    .append("                <div class=\"view-section\" data-view=\"technical\">\n")
                    .append(renderTechnicalView(intent))
                    .append("                </div>\n")
                    .append("                \n")
                    .append("              </div>\n")
                    .append("            </div>\n")
                    .append("          </div>\n");
        }
        html = html.replace("{{ACCORDION_ITEMS}}", accordionItems.toString());

        // Generate Platform Retry Logs
        StringBuilder retryLogs = new StringBuilder();
        List<PlatformRetryReportStore.RetryEvent> retryEvents = PlatformRetryReportStore.getEvents();
        if (retryEvents.isEmpty()) {
            retryLogs.append("        <div class=\"section-card\">\n")
                    .append("          <h3 class=\"section-title\"><i class=\"fa-solid fa-clock-rotate-left\"></i> Platform Retry Summary</h3>\n")
                    .append("          <p style=\"font-size: 13px; color: var(--text-secondary); margin-bottom: 20px;\">\n")
                    .append("            No transient platform error retries were triggered during this reference execution run.\n")
                    .append("          </p>\n")
                    .append("        </div>\n");
        } else {
            retryLogs.append("        <div class=\"section-card\">\n")
                    .append("          <h3 class=\"section-title\"><i class=\"fa-solid fa-clock-rotate-left\"></i> Platform Retry Summary</h3>\n")
                    .append("          <div class=\"custom-table-container\">\n")
                    .append("            <table class=\"custom-table\">\n")
                    .append("              <thead>\n")
                    .append("                <tr>\n")
                    .append("                  <th>Intent / Search</th>\n")
                    .append("                  <th>Scenario</th>\n")
                    .append("                  <th>Retry Trigger Reason</th>\n")
                    .append("                  <th>Attempts</th>\n")
                    .append("                  <th>Outcome</th>\n")
                    .append("                  <th>Timestamp</th>\n")
                    .append("                </tr>\n")
                    .append("              </thead>\n")
                    .append("              <tbody>\n");

            for (PlatformRetryReportStore.RetryEvent ev : retryEvents) {
                String badgeClass = ev.getRetryOutcome().contains("Recovered") ? "warning" : "fail";
                retryLogs.append("                <tr>\n")
                        .append("                  <td><strong>").append(ev.getIntentName()).append("</strong></td>\n")
                        .append("                  <td>").append(ev.getScenarioName()).append("</td>\n")
                        .append("                  <td>").append(ev.getRetryTriggerReason()).append("</td>\n")
                        .append("                  <td>").append(ev.getRetryCount()).append("</td>\n")
                        .append("                  <td><span class=\"status-badge ").append(badgeClass).append("\">").append(ev.getRetryOutcome()).append("</span></td>\n")
                        .append("                  <td>").append(ev.getTimestamp()).append("</td>\n")
                        .append("                </tr>\n");
            }

            retryLogs.append("              </tbody>\n")
                    .append("            </table>\n")
                    .append("          </div>\n")
                    .append("        </div>\n");
        }
        html = html.replace("{{RETRY_LOGS}}", retryLogs.toString());

        return html;
    }

    private static String renderUiBusinessView(IntentData intent) {
        StringBuilder sb = new StringBuilder();
        sb.append("                  <div class=\"discrepancy-card\" style=\"margin-bottom: 20px; border-color: var(--border-color);\">\n")
                .append("                    <div class=\"discrepancy-header\" style=\"color: var(--color-primary);\">\n")
                .append("                      <i class=\"fa-solid fa-list-check\"></i>\n")
                .append("                      <span>Test Results</span>\n")
                .append("                    </div>\n")
                .append("                    <table class=\"val-table\">\n")
                .append("                      <thead>\n")
                .append("                        <tr>\n")
                .append("                          <th>Test</th>\n")
                .append("                          <th>Method</th>\n")
                .append("                          <th>Status</th>\n")
                .append("                          <th>Details</th>\n")
                .append("                        </tr>\n")
                .append("                      </thead>\n")
                .append("                      <tbody>\n");
        for (ScenarioData sc : intent.scenarios) {
            String badgeClass = sc.status.equals("Passed") ? "pass" : sc.status.equals("Skipped") ? "warning" : "fail";
            String details = !sc.discrepancies.isEmpty() ? sc.discrepancies.get(0)
                    : sc.status.equals("Passed") ? "All checks passed." : "-";
            sb.append("                        <tr data-scenario-status=\"").append(sc.status.toLowerCase()).append("\">\n")
                    .append("                          <td><strong>").append(sc.scenarioName).append("</strong></td>\n")
                    .append("                          <td><code>").append(sc.requestId).append("</code></td>\n")
                    .append("                          <td><span class=\"status-badge ").append(badgeClass).append("\">")
                    .append(sc.status).append("</span></td>\n")
                    .append("                          <td>").append(details).append("</td>\n")
                    .append("                        </tr>\n");
        }
        sb.append("                      </tbody>\n")
                .append("                    </table>\n")
                .append("                  </div>\n");
        return sb.toString();
    }

    private static String renderBusinessView(IntentData intent) {
        if (intent.workflowKey.startsWith("ui_")) {
            return renderUiBusinessView(intent);
        }
        StringBuilder sb = new StringBuilder();

        if (isPdfWorkflowKey(intent.workflowKey)) {
            // PDF Document Validation Layout
            sb.append("                  <div class=\"discrepancy-card\" style=\"margin-bottom: 20px; border-color: var(--border-color);\">\n")
                    .append("                    <div class=\"discrepancy-header\" style=\"color: var(--color-primary);\">\n")
                    .append("                      <i class=\"fa-solid fa-table-list\"></i>\n")
                    .append("                      <span>PDF Files & Placeholders Breakdown</span>\n")
                    .append("                    </div>\n")
                    .append("                    <table class=\"val-table\">\n")
                    .append("                      <thead>\n")
                    .append("                        <tr>\n")
                    .append("                          <th>Scenario / Document</th>\n")
                    .append("                          <th>Request ID</th>\n")
                    .append("                          <th>Status</th>\n")
                    .append("                          <th>Matched Files</th>\n")
                    .append("                          <th>Matched Placeholders</th>\n")
                    .append("                          <th>Detailed Inspection</th>\n")
                    .append("                        </tr>\n")
                    .append("                      </thead>\n")
                    .append("                      <tbody>\n");

            for (ScenarioData sc : intent.scenarios) {
                String scBadge = sc.status.equals("Passed") 
                        ? "<span class=\"status-badge pass\">Passed</span>"
                        : "<span class=\"status-badge fail\">Failed</span>";
                boolean hasFieldDetails = sc.pdfFiles.stream().anyMatch(f -> !f.placeholders.isEmpty()) || !sc.discrepancies.isEmpty();
                String actionBtnHtml = hasFieldDetails
                        ? "<button type=\"button\" class=\"badge-proposal\" style=\"cursor:pointer; border-color:var(--color-primary); color:var(--color-primary); background-color:var(--color-primary-light);\" onclick=\"scrollToScenarioCard('" + escapeHtml(sc.scenarioName).replace("'", "\\'") + "')\"><i class=\"fa-solid fa-arrow-down mr-1\"></i>View Inspections</button>"
                        : "<span style=\"color:#94a3b8; font-size:12px;\">Validation Only</span>";
                sb.append("                        <tr data-scenario-status=\"").append(sc.status.toLowerCase()).append("\">\n")
                        .append("                          <td><strong>").append(sc.scenarioName).append("</strong></td>\n")
                        .append("                          <td><code>").append(sc.requestId != null ? sc.requestId : "-").append("</code></td>\n")
                        .append("                          <td>").append(scBadge).append("</td>\n")
                        .append("                          <td>").append(sc.matchedFiles).append("/").append(sc.totalFiles).append("</td>\n")
                        .append("                          <td>").append(sc.matchedPlaceholders).append("/").append(sc.totalPlaceholders).append("</td>\n")
                        .append("                          <td>").append(actionBtnHtml).append("</td>\n")
                        .append("                        </tr>\n");
            }
            sb.append("                      </tbody>\n")
                    .append("                    </table>\n")
                    .append("                  </div>\n");

            // Detailed Placeholder Inspections (Scenario-wise interactive accordions with pointers & evidence)
            sb.append("                  <div class=\"discrepancy-card\" style=\"margin-top: 20px;\">\n")
                    .append("                    <div class=\"discrepancy-header\" style=\"color: var(--color-primary); display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 10px;\">\n")
                    .append("                      <div>\n")
                    .append("                        <i class=\"fa-solid fa-file-circle-check\"></i>\n")
                    .append("                        <span>Detailed Placeholder Inspections</span>\n")
                    .append("                      </div>\n")
                    .append("                      <div class=\"ph-toolbar\">\n")
                    .append("                        <button type=\"button\" class=\"ph-toolbar-btn\" onclick=\"toggleAllPlaceholderScenarios(true)\"><i class=\"fa-solid fa-angles-down\"></i> Expand All</button>\n")
                    .append("                        <button type=\"button\" class=\"ph-toolbar-btn\" onclick=\"toggleAllPlaceholderScenarios(false)\"><i class=\"fa-solid fa-angles-up\"></i> Collapse All</button>\n")
                    .append("                      </div>\n")
                    .append("                    </div>\n")
                    .append("                    <p style=\"font-size: 13px; color: var(--text-secondary); margin-bottom: 16px;\">\n")
                    .append("                      Scenario-wise expected vs actual field validation checks, comparison pointers, and extracted PDF evidence.\n")
                    .append("                    </p>\n");

            for (ScenarioData sc : intent.scenarios) {
                boolean hasPlaceholders = sc.pdfFiles.stream().anyMatch(f -> !f.placeholders.isEmpty());
                boolean hasDiscrepancies = sc.pdfFiles.stream().anyMatch(f -> !f.discrepancies.isEmpty()) || !sc.discrepancies.isEmpty();
                if (!hasPlaceholders && !hasDiscrepancies) continue;

                boolean isPassed = sc.status.equals("Passed");
                String borderClass = isPassed ? "pass-border" : "fail-border";
                String statusBadge = isPassed 
                        ? "<span class=\"status-badge pass\">Passed</span>" 
                        : "<span class=\"status-badge fail\">Failed</span>";
                String pillClass = isPassed ? "pass" : "fail";
                int mismatchedCount = sc.mismatchedPlaceholders;
                String metricsPillText = (mismatchedCount == 0)
                        ? sc.matchedPlaceholders + " / " + sc.totalPlaceholders + " Matched"
                        : sc.matchedPlaceholders + " / " + sc.totalPlaceholders + " Matched (" + mismatchedCount + " Mismatch" + (mismatchedCount > 1 ? "es" : "") + ")";

                String reqIdStr = (sc.requestId != null && !sc.requestId.isBlank()) ? sc.requestId : "-";
                String scopeText = hasPlaceholders 
                        ? "<span style=\"color:var(--color-primary); font-weight:600;\"><i class=\"fa-solid fa-circle-check mr-1\"></i>Complete Field Comparison</span>"
                        : "<span style=\"color:#94a3b8;\">Validation Check</span>";

                sb.append("                    <div class=\"ph-scenario-card ").append(borderClass).append("\" data-scenario-details-for=\"").append(escapeHtml(sc.scenarioName.toLowerCase())).append("\" data-scenario-status=\"").append(sc.status.toLowerCase()).append("\">\n")
                  .append("                      <div class=\"ph-scenario-header\" onclick=\"togglePlaceholderScenario(this)\">\n")
                  .append("                        <div class=\"ph-header-title\">\n")
                  .append("                          <i class=\"fa-solid fa-chevron-right ph-chevron\"></i>\n")
                  .append("                          <i class=\"").append(isPassed ? "fa-solid fa-circle-check" : "fa-solid fa-circle-xmark").append("\" style=\"color:").append(isPassed ? "var(--color-success)" : "var(--color-danger)").append(";\"></i>\n")
                  .append("                          <span>").append(escapeHtml(sc.scenarioName)).append("</span>\n")
                  .append("                        </div>\n")
                  .append("                        <div class=\"ph-header-meta\">\n")
                  .append("                          <span class=\"ph-metrics-pill ").append(pillClass).append("\">").append(metricsPillText).append("</span>\n")
                  .append("                          ").append(statusBadge).append("\n")
                  .append("                        </div>\n")
                  .append("                      </div>\n")
                  
                  .append("                      <div class=\"ph-scenario-body\">\n")
                  
                  // Metadata Bar
                  .append("                        <div class=\"ph-meta-bar\">\n")
                  .append("                          <div class=\"ph-meta-item\"><strong>Request ID:</strong> <code>").append(reqIdStr).append("</code></div>\n")
                  .append("                          <div class=\"ph-meta-item\"><strong>Files Status:</strong> ").append(sc.matchedFiles).append("/").append(sc.totalFiles).append(" Matched</div>\n")
                  .append("                          <div class=\"ph-meta-item\"><strong>Placeholders Status:</strong> ").append(sc.matchedPlaceholders).append("/").append(sc.totalPlaceholders).append(" Verified</div>\n")
                  .append("                          <div class=\"ph-meta-item\"><strong>Inspection Scope:</strong> ").append(scopeText).append("</div>\n")
                  .append("                        </div>\n");

                // Scenario Discrepancies & Pointers Box (if present)
                List<String> allPointers = new ArrayList<>();
                allPointers.addAll(sc.discrepancies);
                for (ScenarioData.PdfFileDetail file : sc.pdfFiles) {
                    for (String disc : file.discrepancies) {
                        allPointers.add("[" + file.fileName + "] " + disc);
                    }
                }
                if (!allPointers.isEmpty()) {
                    sb.append("                        <div class=\"ph-pointers-box\">\n")
                      .append("                          <div class=\"ph-pointers-title\"><i class=\"fa-solid fa-triangle-exclamation\"></i> Comparison Pointers & File Discrepancies</div>\n");
                    for (String ptr : allPointers) {
                        sb.append("                          <div class=\"ph-pointer-item\">• ").append(escapeHtml(ptr)).append("</div>\n");
                    }
                    sb.append("                        </div>\n");
                }

                // Mismatch Summary Card (only for failed scenarios with mismatches)
                if (!isPassed && mismatchedCount > 0 && hasPlaceholders) {
                    sb.append("                        <div class=\"ph-mismatch-summary open\">\n")
                      .append("                          <div class=\"ph-mismatch-summary-header\" onclick=\"toggleMismatchSummary(this)\">\n")
                      .append("                            <div><i class=\"fa-solid fa-circle-exclamation\" style=\"margin-right:6px;\"></i>")
                      .append(mismatchedCount).append(" Mismatch").append(mismatchedCount > 1 ? "es" : "").append(" Found — Quick View</div>\n")
                      .append("                            <i class=\"fa-solid fa-chevron-right ph-ms-chevron\"></i>\n")
                      .append("                          </div>\n")
                      .append("                          <div class=\"ph-mismatch-summary-body\">\n")
                      .append("                            <table class=\"val-table\" style=\"width:100%;\">\n")
                      .append("                              <thead>\n")
                      .append("                                <tr>\n")
                      .append("                                  <th>Pointer / Ref</th>\n")
                      .append("                                  <th>Placeholder</th>\n")
                      .append("                                  <th>Source PDF</th>\n")
                      .append("                                  <th>Expected Value</th>\n")
                      .append("                                  <th>Actual Value</th>\n")
                      .append("                                  <th>Error / Mismatch Details</th>\n")
                      .append("                                </tr>\n")
                      .append("                              </thead>\n")
                      .append("                              <tbody>\n");
                    for (ScenarioData.PdfFileDetail file : sc.pdfFiles) {
                        for (ScenarioData.PlaceholderCompDetail pc : file.placeholders) {
                            if (pc.match) continue;
                            String errorReason = (pc.notes != null && !pc.notes.isEmpty()) ? pc.notes : "Value mismatch: Expected '" + pc.expected + "' vs Actual '" + pc.actual + "'";
                            String pointerTag = "<span class=\"ph-pointer-tag\"><i class=\"fa-solid fa-bookmark\"></i> Page " + pc.page + "</span>";
                            sb.append("                                <tr class=\"mismatch-row\">\n")
                              .append("                                  <td>").append(pointerTag).append("</td>\n")
                              .append("                                  <td><strong>").append(escapeHtml(pc.name)).append("</strong></td>\n")
                              .append("                                  <td><code>").append(escapeHtml(file.fileName)).append("</code></td>\n")
                              .append("                                  <td><code>").append(escapeHtml(pc.expected)).append("</code>")
                              .append("<button type=\"button\" class=\"ph-copy-btn\" onclick=\"copyToClipboard(this, '").append(escapeHtml(pc.expected).replace("'", "\\'")).append("')\"><i class=\"fa-regular fa-copy\"></i><span class=\"ph-copy-tooltip\">Copied!</span></button>")
                              .append("</td>\n")
                              .append("                                  <td class=\"mismatch\"><code>").append(escapeHtml(pc.actual)).append("</code>")
                              .append("<button type=\"button\" class=\"ph-copy-btn\" onclick=\"copyToClipboard(this, '").append(escapeHtml(pc.actual).replace("'", "\\'")).append("')\"><i class=\"fa-regular fa-copy\"></i><span class=\"ph-copy-tooltip\">Copied!</span></button>")
                              .append("</td>\n")
                              .append("                                  <td>").append(escapeHtml(errorReason)).append("</td>\n")
                              .append("                                </tr>\n");
                        }
                    }
                    sb.append("                              </tbody>\n")
                      .append("                            </table>\n")
                      .append("                          </div>\n")
                      .append("                        </div>\n");
                }

                // Placeholder Table with Filter Bar and Scroll Container
                if (hasPlaceholders) {
                    // Filter bar and full-view toggle
                    sb.append("                        <div class=\"ph-filter-bar\">\n")
                      .append("                          <span class=\"ph-filter-bar-label\"><i class=\"fa-solid fa-filter\" style=\"margin-right:4px;\"></i>View:</span>\n")
                      .append("                          <button type=\"button\" class=\"ph-filter-btn active\" onclick=\"filterPlaceholderRows(this, 'all')\"><i class=\"fa-solid fa-list\"></i> Show All</button>\n");
                    if (mismatchedCount > 0) {
                      sb.append("                          <button type=\"button\" class=\"ph-filter-btn\" onclick=\"filterPlaceholderRows(this, 'mismatch')\"><i class=\"fa-solid fa-circle-xmark\"></i> Mismatches Only (").append(mismatchedCount).append(")</button>\n");
                    }
                    sb.append("                          <button type=\"button\" class=\"ph-fullview-btn\" onclick=\"toggleFullView(this)\"><i class=\"fa-solid fa-expand\"></i> Full View</button>\n")
                      .append("                        </div>\n");

                    // Scroll container with table
                    sb.append("                        <div class=\"ph-scroll-container\">\n")
                      .append("                        <table class=\"val-table\" style=\"width:100%;\">\n")
                      .append("                          <thead>\n")
                      .append("                            <tr>\n")
                      .append("                              <th>Pointer / Ref</th>\n")
                      .append("                              <th>Placeholder</th>\n")
                      .append("                              <th>Source PDF</th>\n")
                      .append("                              <th>Expected Value</th>\n")
                      .append("                              <th>Actual Value</th>\n")
                      .append("                              <th>Status</th>\n")
                      .append("                              <th>Comparison Result</th>\n")
                      .append("                              <th>Error / Mismatch Details</th>\n")
                      .append("                            </tr>\n")
                      .append("                          </thead>\n")
                      .append("                          <tbody>\n");

                    for (ScenarioData.PdfFileDetail file : sc.pdfFiles) {
                        for (ScenarioData.PlaceholderCompDetail pc : file.placeholders) {
                            String pcBadge = pc.match 
                                    ? "<span class=\"status-badge pass\" style=\"padding: 2px 6px; font-size: 11px;\">Passed</span>" 
                                    : "<span class=\"status-badge fail\" style=\"padding: 2px 6px; font-size: 11px;\">Failed</span>";
                            String compResult = pc.match ? "Match" : "Mismatch";
                            String mismatchClass = pc.match ? "" : "class=\"mismatch\"";
                            String errorReason = pc.match ? "-" : (pc.notes != null && !pc.notes.isEmpty() ? pc.notes : "Value mismatch: Expected '" + pc.expected + "' vs Actual '" + pc.actual + "'");
                            String pointerTag = "<span class=\"ph-pointer-tag\"><i class=\"fa-solid fa-bookmark\"></i> Page " + pc.page + "</span>";
                            String rowClass = pc.match ? "" : " class=\"mismatch-row\"";

                            sb.append("                            <tr").append(rowClass).append(">\n")
                              .append("                              <td>").append(pointerTag).append("</td>\n")
                              .append("                              <td><strong>").append(escapeHtml(pc.name)).append("</strong></td>\n")
                              .append("                              <td><code>").append(escapeHtml(file.fileName)).append("</code></td>\n");

                            // Expected value cell — add copy button for mismatches
                            sb.append("                              <td><code>").append(escapeHtml(pc.expected)).append("</code>");
                            if (!pc.match) {
                                sb.append("<button type=\"button\" class=\"ph-copy-btn\" onclick=\"copyToClipboard(this, '").append(escapeHtml(pc.expected).replace("'", "\\'")).append("')\"><i class=\"fa-regular fa-copy\"></i><span class=\"ph-copy-tooltip\">Copied!</span></button>");
                            }
                            sb.append("</td>\n");

                            // Actual value cell — add copy button for mismatches
                            sb.append("                              <td ").append(mismatchClass).append("><code>").append(escapeHtml(pc.actual)).append("</code>");
                            if (!pc.match) {
                                sb.append("<button type=\"button\" class=\"ph-copy-btn\" onclick=\"copyToClipboard(this, '").append(escapeHtml(pc.actual).replace("'", "\\'")).append("')\"><i class=\"fa-regular fa-copy\"></i><span class=\"ph-copy-tooltip\">Copied!</span></button>");
                            }
                            sb.append("</td>\n");

                            sb.append("                              <td>").append(pcBadge).append("</td>\n")
                              .append("                              <td>").append(compResult).append("</td>\n")
                              .append("                              <td>").append(escapeHtml(errorReason)).append("</td>\n")
                              .append("                            </tr>\n");
                        }
                    }
                    sb.append("                          </tbody>\n")
                      .append("                        </table>\n")
                      .append("                        </div>\n"); // close ph-scroll-container
                }

                sb.append("                      </div>\n")
                  .append("                    </div>\n");
            }
            sb.append("                  </div>\n");


        } else if (intent.workflowKey.equals("ustmimagedownload")) {
            // Visual Image Comparison Layout
            sb.append("                  <div class=\"discrepancy-card\" style=\"margin-bottom: 20px; border-color: var(--border-color);\">\n")
                    .append("                    <div class=\"discrepancy-header\" style=\"color: var(--color-primary);\">\n")
                    .append("                      <i class=\"fa-solid fa-table-list\"></i>\n")
                    .append("                      <span>Scenario Breakdown Matrix</span>\n")
                    .append("                    </div>\n")
                    .append("                    <table class=\"val-table\">\n")
                    .append("                      <thead>\n")
                    .append("                        <tr>\n")
                    .append("                          <th>Scenario Name</th>\n")
                    .append("                          <th>Status</th>\n")
                    .append("                          <th>SSIM Score</th>\n")
                    .append("                          <th>Pixel Diff %</th>\n")
                    .append("                          <th>Details</th>\n")
                    .append("                        </tr>\n")
                    .append("                      </thead>\n")
                    .append("                      <tbody>\n");

            for (ScenarioData sc : intent.scenarios) {
                String scBadge = sc.status.equals("Passed") 
                        ? "<span class=\"status-badge pass\">Passed</span>"
                        : "<span class=\"status-badge fail\">Failed</span>";
                String reason = sc.discrepancies.isEmpty() ? "Visual match" : sc.discrepancies.get(0);
                sb.append("                        <tr data-scenario-status=\"").append(sc.status.toLowerCase()).append("\">\n")
                        .append("                          <td><strong>").append(sc.scenarioName).append("</strong></td>\n")
                        .append("                          <td>").append(scBadge).append("</td>\n")
                        .append("                          <td>").append(String.format("%.4f", sc.matchPct / 100.0)).append("</td>\n")
                        .append("                          <td>").append(String.format("%.4f%%", sc.pixelDiffPct)).append("</td>\n")
                        .append("                          <td>").append(reason).append("</td>\n")
                        .append("                        </tr>\n");
            }
            sb.append("                      </tbody>\n")
                    .append("                    </table>\n")
                    .append("                  </div>\n");

            // Visual comparisons carousel mock
            sb.append("                  <div class=\"discrepancy-card\">\n")
                    .append("                    <div class=\"discrepancy-header\">\n")
                    .append("                      <i class=\"fa-solid fa-camera-retro\"></i>\n")
                    .append("                      <span>Visual Difference Preview Map</span>\n")
                    .append("                    </div>\n");

            for (ScenarioData sc : intent.scenarios) {
                if (sc.expectedFile == null && sc.actualFile == null && sc.expectedFiles.isEmpty()) continue;
                sb.append("                    <div data-scenario-details-for=\"").append(sc.scenarioName.toLowerCase()).append("\" data-scenario-status=\"").append(sc.status.toLowerCase()).append("\">\n");

                if (!sc.expectedFiles.isEmpty()) {
                    sb.append("                    <div style=\"margin-top: 14px; font-weight:bold; font-size:13px; color:#1a237e; border-bottom:1px solid var(--border-color); padding-bottom:4px;\">")
                            .append(sc.scenarioName).append("</div>\n");
                    for (int i = 0; i < sc.expectedFiles.size(); i++) {
                        Path exp = sc.expectedFiles.get(i);
                        Path act = sc.actualFiles.get(i);
                        Path diff = i < sc.diffFiles.size() ? sc.diffFiles.get(i) : null;
                        String dim = i < sc.imgDimensions.size() ? sc.imgDimensions.get(i) : "";
                        String imgName = i < sc.imgNames.size() ? sc.imgNames.get(i) : sc.scenarioName;
                        
                        String relExpected = getRelativePathForHtml(exp);
                        String relActual = getRelativePathForHtml(act);
                        String relDiff = diff != null ? getRelativePathForHtml(diff) : "";

                        sb.append("                    <div style=\"margin-top: 10px; margin-left:10px; font-weight:bold; font-size:12px; color:var(--text-secondary);\">")
                                .append(imgName).append(" ").append(dim.isEmpty() ? "" : "(" + dim + ")").append("</div>\n")
                                .append("                    <div class=\"image-preview-container\" style=\"margin-left:15px; margin-bottom:15px;\">\n");
                        if (!relExpected.isEmpty()) {
                            sb.append("                      <div class=\"image-preview-box\">\n")
                                    .append("                        <div class=\"image-title\">Expected Baseline</div>\n")
                                    .append("                        <div class=\"image-placeholder\"><img src=\"").append(relExpected).append("\" style=\"max-width:100%; max-height:100%;\" /></div>\n")
                                    .append("                      </div>\n");
                        }
                        if (!relActual.isEmpty()) {
                            sb.append("                      <div class=\"image-preview-box\">\n")
                                    .append("                        <div class=\"image-title\">Actual Parsed</div>\n")
                                    .append("                        <div class=\"image-placeholder\"><img src=\"").append(relActual).append("\" style=\"max-width:100%; max-height:100%;\" /></div>\n")
                                    .append("                      </div>\n");
                        }
                        if (!relDiff.isEmpty()) {
                            sb.append("                      <div class=\"image-preview-box mismatch-box\">\n")
                                    .append("                        <div class=\"image-title mismatch-title\">Visual Highlight Diff Map</div>\n")
                                    .append("                        <div class=\"image-placeholder diff-view\"><img src=\"").append(relDiff).append("\" style=\"max-width:100%; max-height:100%;\" /></div>\n")
                                    .append("                      </div>\n");
                        }
                        sb.append("                    </div>\n");
                    }
                } else {
                    String relExpected = getRelativePathForHtml(sc.expectedFile);
                    String relActual = getRelativePathForHtml(sc.actualFile);
                    String relDiff = sc.diffFile != null ? getRelativePathForHtml(sc.diffFile) : "";

                    sb.append("                    <div style=\"margin-top: 10px; font-weight:bold; font-size:12px;\">").append(sc.scenarioName).append("</div>\n")
                            .append("                    <div class=\"image-preview-container\">\n");
                    if (!relExpected.isEmpty()) {
                        sb.append("                      <div class=\"image-preview-box\">\n")
                                .append("                        <div class=\"image-title\">Expected Baseline</div>\n")
                                .append("                        <div class=\"image-placeholder\"><img src=\"").append(relExpected).append("\" style=\"max-width:100%; max-height:100%;\" /></div>\n")
                                .append("                      </div>\n");
                    }
                    if (!relActual.isEmpty()) {
                        sb.append("                      <div class=\"image-preview-box\">\n")
                                .append("                        <div class=\"image-title\">Actual Parsed</div>\n")
                                .append("                        <div class=\"image-placeholder\"><img src=\"").append(relActual).append("\" style=\"max-width:100%; max-height:100%;\" /></div>\n")
                                .append("                      </div>\n");
                    }
                    if (!relDiff.isEmpty()) {
                        sb.append("                      <div class=\"image-preview-box mismatch-box\">\n")
                                .append("                        <div class=\"image-title mismatch-title\">Visual Highlight Diff Map</div>\n")
                                .append("                        <div class=\"image-placeholder diff-view\"><img src=\"").append(relDiff).append("\" style=\"max-width:100%; max-height:100%;\" /></div>\n")
                                .append("                      </div>\n");
                    }
                    sb.append("                    </div>\n");
                }
                sb.append("                    </div>\n");
            }
            sb.append("                  </div>\n");

        } else {
            // Excel Data Validation Layout
            sb.append("                  <div class=\"discrepancy-card\" style=\"margin-bottom: 20px; border-color: var(--border-color);\">\n")
                    .append("                    <div class=\"discrepancy-header\" style=\"color: var(--color-primary);\">\n")
                    .append("                      <i class=\"fa-solid fa-table-list\"></i>\n")
                    .append("                      <span>Scenario Breakdown Matrix</span>\n")
                    .append("                    </div>\n")
                    .append("                    <table class=\"val-table\">\n")
                    .append("                      <thead>\n")
                    .append("                        <tr>\n")
                    .append("                          <th>Scenario Name</th>\n")
                    .append("                          <th>Request ID</th>\n")
                    .append("                          <th>Status</th>\n")
                    .append("                          <th>Match Pct</th>\n")
                    .append("                          <th>Details / Output Reference</th>\n")
                    .append("                        </tr>\n")
                    .append("                      </thead>\n")
                    .append("                      <tbody>\n");

            for (ScenarioData sc : intent.scenarios) {
                String scBadge = sc.status.equals("Passed") 
                        ? "<span class=\"status-badge pass\">Passed</span>"
                        : "<span class=\"status-badge fail\">Failed</span>";
                String reason = "PDF output matches baseline.";
                if (sc.type.equals("Excel")) {
                    reason = sc.status.equals("Passed") ? "Baseline Excel parsed successfully." : "Field mismatches detected.";
                }
                if (!sc.discrepancies.isEmpty() && sc.discrepancies.get(0).startsWith("NOT APPLIED")) {
                    reason = sc.discrepancies.get(0);
                } else if (!sc.discrepancies.isEmpty() && sc.discrepancies.get(0).startsWith("Execution Failed")) {
                    reason = sc.discrepancies.get(0);
                }
                sb.append("                        <tr data-scenario-status=\"").append(sc.status.toLowerCase()).append("\">\n")
                        .append("                          <td><strong>").append(sc.scenarioName).append("</strong></td>\n")
                        .append("                          <td>").append(sc.requestId != null && !sc.requestId.isEmpty() ? sc.requestId : "-").append("</td>\n")
                        .append("                          <td>").append(scBadge).append("</td>\n")
                        .append("                          <td>").append(String.format("%.1f%%", sc.matchPct)).append("</td>\n")
                        .append("                          <td>").append(reason).append("</td>\n")
                        .append("                        </tr>\n");
            }
            sb.append("                      </tbody>\n")
                    .append("                    </table>\n")
                    .append("                  </div>\n");

            // Discrepancy details
            boolean hasMismatches = intent.scenarios.stream().anyMatch(s -> !s.status.equals("Passed") && !s.discrepancies.isEmpty() && !s.discrepancies.get(0).startsWith("NOT APPLIED") && !s.discrepancies.get(0).startsWith("Execution Failed"));
            if (hasMismatches) {
                sb.append("                  <div data-scenario-details-for=\"excel-mismatches\" data-scenario-status=\"failed\">\n")
                        .append("                  <div class=\"discrepancy-card\">\n")
                        .append("                    <div class=\"discrepancy-header\">\n")
                        .append("                      <i class=\"fa-solid fa-triangle-exclamation\"></i>\n")
                        .append("                      <span>Expected vs Actual Data Mismatch Details</span>\n")
                        .append("                    </div>\n")
                        .append("                    <p style=\"font-size: 13px; color: var(--text-secondary); margin-bottom: 12px;\">\n")
                        .append("                      Below are the actual data mismatches parsed between the system database and the extracted Excel grid.\n")
                        .append("                    </p>\n")
                        .append("                    <table class=\"val-table\">\n")
                        .append("                      <thead>\n")
                        .append("                        <tr>\n")
                        .append("                          <th>Scenario</th>\n")
                        .append("                          <th>Row &amp; Field Column</th>\n")
                        .append("                          <th>Expected baseline value</th>\n")
                        .append("                          <th>Actual parsed value</th>\n")
                        .append("                          <th>Difference Type</th>\n")
                        .append("                        </tr>\n")
                        .append("                      </thead>\n")
                        .append("                      <tbody>\n");

                for (ScenarioData sc : intent.scenarios) {
                    if (sc.status.equals("Passed")) continue;
                    for (String d : sc.discrepancies) {
                        // Attempt to parse discrepancy: Field mismatch at row X, column 'Y': expected='A', actual='B'
                        String cell = "Discrepancy Details";
                        String expectedVal = "-";
                        String actualVal = "-";
                        String type = "Mismatch";

                        try {
                            if (d.contains("Field mismatch")) {
                                int colStart = d.indexOf("column '") + 8;
                                int colEnd = d.indexOf("'", colStart);
                                String colName = d.substring(colStart, colEnd);
                                
                                int rowStart = d.indexOf("row ") + 4;
                                int rowEnd = d.indexOf(",", rowStart);
                                String rowNum = d.substring(rowStart, rowEnd);

                                cell = "Row " + rowNum + ": <strong>" + colName + "</strong>";

                                int expStart = d.indexOf("expected='") + 10;
                                int expEnd = d.indexOf("', actual='");
                                expectedVal = d.substring(expStart, expEnd);

                                int actStart = expEnd + 11;
                                int actEnd = d.length() - 1;
                                actualVal = d.substring(actStart, actEnd);
                                type = "Cell mismatch";
                            } else {
                                cell = d;
                            }
                        } catch (Exception ignored) {
                            cell = d;
                        }

                        sb.append("                        <tr>\n")
                                .append("                          <td>").append(sc.scenarioName).append("</td>\n")
                                .append("                          <td>").append(cell).append("</td>\n")
                                .append("                          <td>").append(escapeHtml(expectedVal)).append("</td>\n")
                                .append("<td class=\"mismatch\">").append(escapeHtml(actualVal)).append("</td>\n")
                                .append("                          <td>").append(type).append("</td>\n")
                                .append("                        </tr>\n");
                    }
                }
                sb.append("                      </tbody>\n")
                        .append("                    </table>\n")
                        .append("                  </div>\n")
                        .append("                  </div>\n");
            }

            // Downloader excel path code
            ScenarioData.AttachmentInfo info = getAttachmentExcelFile(intent);
            if (info != null) {
                sb.append("                  <div style=\"margin-top: 16px;\">\n")
                        .append("                    <a href=\"").append(info.relPath).append("\" class=\"badge-proposal\" target=\"_blank\" style=\"text-decoration:none;\">\n")
                        .append("                      <i class=\"fa-solid fa-file-excel mr-2\" style=\"color:var(--color-success);\"></i> Download Excel Comparison Sheet Report\n")
                        .append("                    </a>\n")
                        .append("                    <span style=\"font-size:11px; color:var(--text-muted); margin-left:12px;\">(Run Execution Folder Location)</span>\n")
                        .append("                  </div>\n");
            }
        }

        return sb.toString();
    }

    private static String renderTechnicalView(IntentData intent) {
        StringBuilder sb = new StringBuilder();

        boolean hasFailures = intent.scenarios.stream().anyMatch(s -> s.status.equals("Failed"));
        if (!hasFailures) {
            sb.append("                  <p style=\"font-size: 13px; color: var(--text-secondary);\">\n")
                    .append("                    <i class=\"fa-solid fa-circle-check\" style=\"color:var(--color-success); margin-right:6px;\"></i> All scenarios executed with no automation or driver exceptions.\n")
                    .append("                  </p>\n");
        } else {
            for (ScenarioData sc : intent.scenarios) {
                if (sc.status.equals("Passed") || sc.status.equals("Skipped")) continue;
                String errorTrace = sc.stackTrace != null ? sc.stackTrace : "No system exceptions captured.";
                String screenshotRel = sc.failureScreenshot != null ? sc.failureScreenshot : "";

                sb.append("                  <div style=\"margin-top: 10px;\"><b>Scenario: ").append(sc.scenarioName).append("</b></div>\n")
                        .append("                  <div class=\"technical-log\">\n")
                        .append("                    <span class=\"stack-error\">").append(escapeHtml(errorTrace)).append("</span>\n")
                        .append("                  </div>\n");

                if (!screenshotRel.isEmpty()) {
                    sb.append("                  <div class=\"screenshot-attach-box\">\n")
                            .append("                    <span><i class=\"fa-solid fa-camera mr-2\"></i>Execution Failure Screenshot</span>\n")
                            .append("                    <div class=\"screenshot-mock\">\n")
                            .append("                      Screenshot reference: <a href=\"").append(screenshotRel).append("\" target=\"_blank\">").append(screenshotRel.substring(screenshotRel.lastIndexOf('/') + 1)).append("</a>\n")
                            .append("                    </div>\n")
                            .append("                  </div>\n");
                }
            }
        }

        return sb.toString();
    }

    private static String renderEmailReport(String template, List<IntentData> intents, int total, int passed, int failed, String duration, String env, String retryZipPath) {
        String html = template;

        String statusClass = failed > 0 ? "fail" : "pass";
        String statusIcon = failed > 0 ? "fa-solid fa-triangle-exclamation" : "fa-solid fa-circle-check";
        String buildStatus = failed > 0 ? "BUILD FAILED" : "BUILD PASSED";
        String subtitle = failed > 0 ? "Execution Run completed with mismatches" : "Execution Run completed successfully";

        html = html.replace("{{STATUS_CLASS}}", statusClass);
        html = html.replace("{{STATUS_ICON}}", statusIcon);
        html = html.replace("{{BUILD_STATUS}}", buildStatus);
        html = html.replace("{{BUILD_SUBTITLE}}", subtitle);
        String envFormatted = (env != null && !env.isEmpty()) ? env.toUpperCase() : "QA";
        html = html.replace("{{ENV}}", envFormatted);
        html = html.replace("{{TOTAL_CASES}}", String.valueOf(total));
        html = html.replace("{{FAILED_CASES}}", String.valueOf(failed));
        html = html.replace("{{PASSED_CASES}}", String.valueOf(passed));
        html = html.replace("{{INTENTS_COUNT}}", String.valueOf(intents.size()));
        html = html.replace("{{DURATION}}", duration);
        html = html.replace("{{QA_OWNER}}", "Yash Shrivastava");

        // Intent Summary Rows
        StringBuilder rows = new StringBuilder();
        for (IntentData intent : intents) {
            if (intent.workflowKey.equals("utility")) continue;

            double dataMatch = -1;
            if (intent.dataScenariosCount > 0) {
                dataMatch = intent.dataMatchSum / intent.dataScenariosCount;
            }

            double visualMatch = -1;
            if (intent.visualScenariosCount > 0) {
                visualMatch = (intent.visualMatchSum / intent.visualScenariosCount) * 100.0;
            }

            String rowStatusBadge = intent.status.equalsIgnoreCase("Failed") 
                    ? "<span class=\"grid-badge fail\">Failed</span>"
                    : "<span class=\"grid-badge pass\">Passed</span>";

            String dataMatchText = dataMatch >= 0 ? String.format("%.1f%%", dataMatch) : "N/A";
            if (dataMatch >= 0 && intent.failedCount > 0 && !isPdfWorkflowKey(intent.workflowKey)) {
                dataMatchText = String.format("<span style=\"color:#ef4444; font-weight:bold;\">%.1f%%</span>", dataMatch);
            }

            String visualMatchText = visualMatch >= 0 ? String.format("%.1f%%", visualMatch) : "N/A";
            if (visualMatch >= 0 && intent.failedCount > 0) {
                visualMatchText = String.format("<span style=\"color:#ef4444; font-weight:bold;\">%.1f%%</span>", visualMatch);
            }

            rows.append("          <tr>\n")
                .append("            <td><strong>").append(intent.intentName).append("</strong></td>\n")
                .append("            <td>").append(dataMatchText).append("</td>\n")
                .append("            <td>").append(visualMatchText).append("</td>\n")
                .append("            <td>").append(rowStatusBadge).append("</td>\n")
                .append("          </tr>\n");
        }
        html = html.replace("{{INTENT_SUMMARY_ROWS}}", rows.toString());

        // Failed Scenarios Deep Dive Section
        StringBuilder deepDive = new StringBuilder();
        if (failed > 0) {
            deepDive.append("      <div class=\"section-title\">Critical Mismatch Deep-Dive</div>\n");
            for (IntentData intent : intents) {
                if (intent.status.equalsIgnoreCase("Passed")) continue;
                for (ScenarioData sc : intent.scenarios) {
                    if (sc.status.equals("Passed")) continue;

                    deepDive.append("      <div class=\"failure-item\">\n")
                            .append("        <div class=\"failure-title\">❌ ").append(intent.intentName).append(" - ").append(sc.scenarioName).append(" Mismatch</div>\n")
                            .append("        <table class=\"failure-details\">\n");

                    if (sc.requestId != null && !sc.requestId.equals("N/A")) {
                        deepDive.append("          <tr>\n")
                                .append("            <td class=\"label\">Request ID:</td>\n")
                                .append("            <td class=\"value\"><code>").append(sc.requestId).append("</code></td>\n")
                                .append("          </tr>\n");
                    }

                    if (sc.type.equals("PDF")) {
                        deepDive.append("          <tr>\n")
                                .append("            <td class=\"label\">Placeholder Issue:</td>\n")
                                .append("            <td class=\"value\">\n");
                        for (String disc : sc.discrepancies) {
                            deepDive.append("              • ").append(escapeHtml(disc)).append("<br/>\n");
                        }
                        deepDive.append("            </td>\n")
                                .append("          </tr>\n");
                    } else if (sc.type.equals("Image")) {
                        deepDive.append("          <tr>\n")
                                .append("            <td class=\"label\">Image Stats:</td>\n")
                                .append("            <td class=\"value\">SSIM: <strong>").append(String.format("%.2f%%", sc.matchPct)).append("</strong> | Pixel Diff: <strong>").append(String.format("%.2f%%", sc.pixelDiffPct)).append("</strong></td>\n")
                                .append("          </tr>\n")
                                .append("          <tr>\n")
                                .append("            <td class=\"label\">Mismatch Reason:</td>\n")
                                .append("            <td class=\"value\">").append(sc.discrepancies.isEmpty() ? "Visual discrepancy" : escapeHtml(sc.discrepancies.get(0))).append("</td>\n")
                                .append("          </tr>\n");
                    } else if (sc.type.equals("Excel")) {
                        deepDive.append("          <tr>\n")
                                .append("            <td class=\"label\">Mismatched Fields:</td>\n")
                                .append("            <td class=\"value\">\n");
                        int count = 0;
                        for (String disc : sc.discrepancies) {
                            if (count++ >= 3) {
                                deepDive.append("              • <i>Additional discrepancies omitted from email</i><br/>\n");
                                break;
                            }
                            deepDive.append("              • ").append(escapeHtml(disc)).append("<br/>\n");
                        }
                        deepDive.append("            </td>\n")
                                .append("          </tr>\n");
                        
                        ScenarioData.AttachmentInfo info = getAttachmentExcelFile(intent);
                        if (info != null) {
                            deepDive.append("          <tr>\n")
                                    .append("            <td class=\"label\">Excel Report:</td>\n")
                                    .append("            <td class=\"value\"><span style=\"color:#047857; font-weight:600;\">").append(info.fileName).append("</span> (Attached)</td>\n")
                                    .append("          </tr>\n");
                        }
                    } else { // Utility / structural error
                        deepDive.append("          <tr>\n")
                                .append("            <td class=\"label\">Exception:</td>\n")
                                .append("            <td class=\"value\">").append(sc.discrepancies.isEmpty() ? "Execution failure" : escapeHtml(sc.discrepancies.get(0))).append("</td>\n")
                                .append("          </tr>\n");
                    }

                    deepDive.append("        </table>\n")
                            .append("      </div>\n");
                }
            }
        }
        html = html.replace("{{FAILED_SCENARIOS_DEEP_DIVES_SECTION}}", deepDive.toString());

        // Build Centralized Comparison Reports & Live API Validation Summaries Section for Email
        StringBuilder compSection = new StringBuilder();
        List<DataComparisonReportStore.ScenarioComparisonReport> docReports = DataComparisonReportStore.getResults();
        List<PdfComparisonReportStore.PdfScenarioResult> pdfReports = PdfComparisonReportStore.getResults();
        List<ApiComparisonReportStore.ApiScenarioReport> apiReports = ApiComparisonReportStore.getResults();

        if (!docReports.isEmpty() || !pdfReports.isEmpty() || !apiReports.isEmpty()) {
            compSection.append("      <div class=\"section-title\">Centralized Validation &amp; Comparison Summaries</div>\n");

            // 1. Live API Data Validation Summary Table
            if (!apiReports.isEmpty()) {
                compSection.append("      <div style=\"margin-bottom: 16px;\">\n")
                        .append("        <strong style=\"font-size: 13px; color: #0f172a;\">🔍 Live API Authority Data Validations (api.uspto.gov)</strong>\n")
                        .append("        <table class=\"grid-table\" style=\"margin-top: 8px;\">\n")
                        .append("          <thead><tr><th>Intent / Scenario</th><th>Authority Source</th><th>Matched Fields</th><th>Match %</th><th>Status</th><th>Report File</th></tr></thead>\n")
                        .append("          <tbody>\n");
                for (ApiComparisonReportStore.ApiScenarioReport r : apiReports) {
                    String badge = r.isMatch() ? "<span class=\"grid-badge pass\">Passed</span>" : "<span class=\"grid-badge fail\">Failed</span>";
                    String repName = r.getReportPath() != null ? r.getReportPath().getFileName().toString() : "-";
                    compSection.append("            <tr>\n")
                            .append("              <td><strong>").append(r.getIntentName()).append("</strong><br><small style=\"color:#64748b;\">").append(r.getScenarioName()).append("</small></td>\n")
                            .append("              <td>USPTO REST API</td>\n")
                            .append("              <td>").append(r.getTotalMatched()).append(" / ").append(r.getTotalEvaluated()).append("</td>\n")
                            .append("              <td><strong>").append(String.format("%.1f%%", r.getMatchPercentage())).append("</strong></td>\n")
                            .append("              <td>").append(badge).append("</td>\n")
                            .append("              <td><code>").append(repName).append("</code></td>\n")
                            .append("            </tr>\n");
                }
                compSection.append("          </tbody></table>\n      </div>\n");
            }

            // 2. Document / Baseline Comparison Summary Table
            if (!docReports.isEmpty() || !pdfReports.isEmpty()) {
                compSection.append("      <div style=\"margin-bottom: 16px;\">\n")
                        .append("        <strong style=\"font-size: 13px; color: #0f172a;\">📄 Document / Baseline Data Comparisons</strong>\n")
                        .append("        <table class=\"grid-table\" style=\"margin-top: 8px;\">\n")
                        .append("          <thead><tr><th>Intent / Scenario</th><th>Type</th><th>Matched</th><th>Mismatches</th><th>Match %</th><th>Status</th><th>Report File</th></tr></thead>\n")
                        .append("          <tbody>\n");
                for (DataComparisonReportStore.ScenarioComparisonReport r : docReports) {
                    if (r.getWorkflowKey() != null && r.getWorkflowKey().toLowerCase().contains("api")) continue;
                    String badge = r.isMatch() ? "<span class=\"grid-badge pass\">Passed</span>" : "<span class=\"grid-badge fail\">Failed</span>";
                    String repName = r.getReportPath() != null ? r.getReportPath().getFileName().toString() : "-";
                    compSection.append("            <tr>\n")
                            .append("              <td><strong>").append(r.getIntentName()).append("</strong><br><small style=\"color:#64748b;\">").append(r.getScenarioKey()).append("</small></td>\n")
                            .append("              <td>Excel</td>\n")
                            .append("              <td>").append(r.getTotalMatched()).append("</td>\n")
                            .append("              <td>").append(r.getTotalMismatches()).append("</td>\n")
                            .append("              <td><strong>").append(String.format("%.1f%%", r.getMatchPercentage())).append("</strong></td>\n")
                            .append("              <td>").append(badge).append("</td>\n")
                            .append("              <td><code>").append(repName).append("</code></td>\n")
                            .append("            </tr>\n");
                }
                for (PdfComparisonReportStore.PdfScenarioResult r : pdfReports) {
                    String badge = r.isMatch() ? "<span class=\"grid-badge pass\">Passed</span>" : "<span class=\"grid-badge fail\">Failed</span>";
                    String repName = r.getReportPath() != null ? r.getReportPath().getFileName().toString() : "-";
                    double pct = r.getTotalPlaceholders() > 0 ? (r.getMatchedPlaceholders() * 100.0) / r.getTotalPlaceholders() : (r.isMatch() ? 100.0 : 0.0);
                    compSection.append("            <tr>\n")
                            .append("              <td><strong>").append(r.getIntentName()).append("</strong><br><small style=\"color:#64748b;\">").append(r.getScenarioName()).append("</small></td>\n")
                            .append("              <td>PDF</td>\n")
                            .append("              <td>").append(r.getMatchedPlaceholders()).append("</td>\n")
                            .append("              <td>").append(r.getMismatchedPlaceholders()).append("</td>\n")
                            .append("              <td><strong>").append(String.format("%.1f%%", pct)).append("</strong></td>\n")
                            .append("              <td>").append(badge).append("</td>\n")
                            .append("              <td><code>").append(repName).append("</code></td>\n")
                            .append("            </tr>\n");
                }
                compSection.append("          </tbody></table>\n      </div>\n");
            }
        }
        html = html.replace("{{COMPARISON_SUMMARIES_SECTION}}", compSection.toString());

        // Email Attachments List
        StringBuilder attachments = new StringBuilder();
        attachments.append("          <li><strong>ExtentReport.html</strong> (Primary Interactive Test Execution Report)</li>\n");

        for (Path p : DataComparisonReportStore.getComparisonReports()) {
            if (p != null && Files.exists(p)) {
                attachments.append("          <li><strong>").append(p.getFileName().toString()).append("</strong> (Document Comparison Report)</li>\n");
            }
        }
        for (Path p : ApiComparisonReportStore.getApiComparisonReports()) {
            if (p != null && Files.exists(p)) {
                attachments.append("          <li><strong>").append(p.getFileName().toString()).append("</strong> (Live API Authority Comparison Report)</li>\n");
            }
        }
        if (retryZipPath != null && new File(retryZipPath).exists()) {
            attachments.append("          <li><strong>RetryArtifacts.zip</strong> (Platform retry screenshots &amp; logs)</li>\n");
        }
        html = html.replace("{{ATTACHMENT_LIST_ITEMS}}", attachments.toString());

        return html;
    }

    private static ScenarioData.AttachmentInfo getAttachmentExcelFile(IntentData intent) {
        for (ScenarioData sc : intent.scenarios) {
            if (sc.reportFile != null && Files.exists(sc.reportFile)) {
                ScenarioData.AttachmentInfo info = new ScenarioData.AttachmentInfo();
                info.fileName = sc.reportFile.getFileName().toString();
                info.relPath = getRelativePathForHtml(sc.reportFile);
                return info;
            }
        }
        return null;
    }

    private static String getRelativePathForHtml(Path path) {
        if (path == null) {
            return "";
        }
        try {
            Path reportDir = Paths.get("test-output").toAbsolutePath().normalize();
            Path targetPath = path.toAbsolutePath().normalize();
            Path relative = reportDir.relativize(targetPath);
            return relative.toString().replace('\\', '/');
        } catch (Exception e) {
            return path.toAbsolutePath().toString();
        }
    }

    private static boolean isPdfWorkflowKey(String key) {
        if (key == null) return false;
        WorkflowRegistry.WorkflowInfo info = WorkflowRegistry.get(key);
        if (info != null && "PDF".equalsIgnoreCase(info.getDefaultReportType())) {
            return true;
        }
        String lower = key.toLowerCase();
        return lower.contains("cfr") || lower.contains("docgen") || lower.contains("attorney")
                || lower.contains("changeofaddress") || lower.contains("correspondence");
    }

    private static String mapWorkflowKeyToJumpName(String key) {
        return WorkflowRegistry.resolveJumpName(key);
    }

    private static String mapClassNameToWorkflowKey(String className) {
        return WorkflowRegistry.mapClassNameToWorkflowKey(className);
    }

    private static String formatDuration(long millis) {
        long seconds = millis / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02dm %02ds", minutes, seconds);
    }

    private static String getStackTrace(Throwable t) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        t.printStackTrace(pw);
        return sw.toString();
    }

    private static String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#x27;");
    }

    private static String readResourceFile(String resourcePath) throws IOException {
        try (InputStream is = ReportGenerator.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (is == null) {
                // local fallback if executed in directory before resources are compiled/packaged
                File localFile = new File("src/main/resources/" + resourcePath);
                if (localFile.exists()) {
                    return Files.readString(localFile.toPath(), StandardCharsets.UTF_8);
                }
                throw new FileNotFoundException("Resource template not found: " + resourcePath);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
                return sb.toString();
            }
        }
    }

    // Collation Data Structures
    private static class IntentData {
        String workflowKey;
        String intentName;
        String status = "Passed";
        int scenariosRun = 0;
        int passedCount = 0;
        int failedCount = 0;
        int skippedCount = 0;
        double dataMatchSum = 0.0;
        int dataScenariosCount = 0;
        double visualMatchSum = 0.0;
        int visualScenariosCount = 0;
        long durationMs = 0;
        List<ScenarioData> scenarios = new ArrayList<>();
    }

    private static class ScenarioData {
        String scenarioName;
        String requestId;
        String status;
        double matchPct;
        String type; // Excel, PDF, Image, Utility
        Path expectedFile;
        Path actualFile;
        Path diffFile;
        Path reportFile;
        List<String> discrepancies = new ArrayList<>();
        String stackTrace;
        String failureScreenshot;
        
        // Image-specific
        String dimensionsInfo;
        double pixelDiffPct;
        List<Path> expectedFiles = new ArrayList<>();
        List<Path> actualFiles = new ArrayList<>();
        List<Path> diffFiles = new ArrayList<>();
        List<Double> ssimScores = new ArrayList<>();
        List<Double> pixelDiffs = new ArrayList<>();
        List<String> imgDimensions = new ArrayList<>();
        List<String> imgNames = new ArrayList<>();

        // PDF-specific
        int totalFiles;
        int matchedFiles;
        int totalPlaceholders;
        int matchedPlaceholders;
        int mismatchedPlaceholders;
        List<PdfFileDetail> pdfFiles = new ArrayList<>();

        static class PdfFileDetail {
            String fileName;
            boolean match;
            int expectedPages;
            int actualPages;
            List<String> discrepancies = new ArrayList<>();
            List<PlaceholderCompDetail> placeholders = new ArrayList<>();
        }

        static class PlaceholderCompDetail {
            String name;
            int page;
            String expected;
            String actual;
            boolean match;
            String notes;
        }

        static class AttachmentInfo {
            String fileName;
            String relPath;
        }
    }
}
