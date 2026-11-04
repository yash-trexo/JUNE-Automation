package utils;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Thread-safe reporting repository for Live API Data Verification results.
 * Manages API-level validation data and renders structured Extent Report sections
 * segmented cleanly alongside Document Comparison results.
 *
 * @author Yash Shrivastava
 */
public final class ApiComparisonReportStore {

	private static final List<ApiScenarioReport> RESULTS = Collections.synchronizedList(new ArrayList<>());
	private static final List<Path> API_COMPARISON_REPORTS = Collections.synchronizedList(new ArrayList<>());

	private ApiComparisonReportStore() {
	}

	public static synchronized void clear() {
		RESULTS.clear();
		API_COMPARISON_REPORTS.clear();
	}

	public static synchronized void record(ApiScenarioReport result) {
		RESULTS.add(result);
	}

	public static synchronized void recordApiComparisonReport(Path reportPath) {
		if (reportPath != null && !API_COMPARISON_REPORTS.contains(reportPath)) {
			API_COMPARISON_REPORTS.add(reportPath);
		}
	}

	public static synchronized List<Path> getApiComparisonReports() {
		return new ArrayList<>(API_COMPARISON_REPORTS);
	}

	public static synchronized List<ApiScenarioReport> getResults() {
		return new ArrayList<>(RESULTS);
	}

	public static synchronized boolean hasFailures() {
		return RESULTS.stream().anyMatch(r -> !r.isMatch());
	}

	public static synchronized String buildEmailSummary() {
		if (RESULTS.isEmpty()) {
			return "";
		}

		StringBuilder summary = new StringBuilder();
		summary.append("========================================\n");
		summary.append("🔍 LIVE API AUTHORITY DATA VALIDATION & COMPARISON SUMMARY\n");
		summary.append("========================================\n\n");

		Map<String, List<ApiScenarioReport>> byWorkflow = new LinkedHashMap<>();
		for (ApiScenarioReport r : RESULTS) {
			byWorkflow.computeIfAbsent(r.getWorkflowKey(), k -> new ArrayList<>()).add(r);
		}

		for (Map.Entry<String, List<ApiScenarioReport>> entry : byWorkflow.entrySet()) {
			String wf = entry.getKey();
			List<ApiScenarioReport> reports = entry.getValue();
			String intent = reports.get(0).getIntentName();
			boolean allMatch = reports.stream().allMatch(ApiScenarioReport::isMatch);
			int totalMatched = reports.stream().mapToInt(ApiScenarioReport::getTotalMatched).sum();
			int totalMismatches = reports.stream().mapToInt(ApiScenarioReport::getTotalMismatches).sum();
			Path reportFile = reports.stream()
					.map(ApiScenarioReport::getReportPath)
					.filter(Objects::nonNull)
					.findFirst()
					.orElse(null);

			summary.append("Workflow: ").append(intent).append(" (").append(wf).append(")\n");
			summary.append("  • Authority: USPTO Open Data Portal Live REST API (api.uspto.gov)\n");
			summary.append("  • Status: ").append(allMatch ? "✅ PASSED" : "❌ FAILED").append("\n");
			summary.append("  • Total Matched Fields: ").append(totalMatched).append("\n");
			summary.append("  • Total Mismatches: ").append(totalMismatches).append("\n");
			if (reportFile != null) {
				summary.append("  • Attached Report: ").append(reportFile.getFileName().toString()).append("\n");
			}

			summary.append("  • Detailed Scenario API Comparisons:\n");
			for (ApiScenarioReport r : reports) {
				String statusStr = (r.isMatch() ? "✅ PASS" : "❌ FAIL")
						+ " (Match Pct: " + String.format("%.1f%%", r.getMatchPercentage()) + ")";
				summary.append("    - ").append(r.getScenarioName()).append(": ")
						.append(statusStr)
						.append(" [Matched: ").append(r.getTotalMatched()).append("/").append(r.getTotalMatched() + r.getTotalMismatches()).append(" fields]")
						.append("\n");
			}
			summary.append("\n");
		}
		return summary.toString();
	}

	public static synchronized void addApiValidationSection(ExtentReports extent) {
		if (RESULTS.isEmpty()) {
			return;
		}

		ExtentTest section = extent.createTest("Centralized Live API Data Validation & Comparison Results");

		Map<String, List<ApiScenarioReport>> byWorkflow = new LinkedHashMap<>();
		for (ApiScenarioReport r : RESULTS) {
			byWorkflow.computeIfAbsent(r.getWorkflowKey(), k -> new ArrayList<>()).add(r);
		}

		for (Map.Entry<String, List<ApiScenarioReport>> entry : byWorkflow.entrySet()) {
			String wf = entry.getKey();
			List<ApiScenarioReport> wfReports = entry.getValue();
			String intent = wfReports.get(0).getIntentName();
			boolean allMatch = wfReports.stream().allMatch(ApiScenarioReport::isMatch);
			int totalMatched = wfReports.stream().mapToInt(ApiScenarioReport::getTotalMatched).sum();
			int totalMismatches = wfReports.stream().mapToInt(ApiScenarioReport::getTotalMismatches).sum();
			Path reportFile = wfReports.stream()
					.map(ApiScenarioReport::getReportPath)
					.filter(Objects::nonNull)
					.findFirst()
					.orElse(null);

			ExtentTest node = section.createNode("Workflow: " + intent + " (" + wf + ")");

			StringBuilder html = new StringBuilder();
			html.append("<div style='font-family:\"Segoe UI\",Arial,sans-serif; margin:10px 0;'>");

			String statusBadge = allMatch
					? "<span style='background-color:#d4edda; color:#155724; padding:6px 12px; border-radius:20px; font-weight:bold; font-size:12px; border:1px solid #c3e6cb;'>✅ PASSED</span>"
					: "<span style='background-color:#f8d7da; color:#721c24; padding:6px 12px; border-radius:20px; font-weight:bold; font-size:12px; border:1px solid #f5c6cb;'>❌ FAILED</span>";

			html.append("<table style='width:100%; border-collapse:collapse; margin-bottom:15px; font-size:13px; box-shadow:0 1px 3px rgba(0,0,0,0.1);'>");
			html.append("<tr style='background-color:#f8f9fa; border-bottom:1px solid #dee2e6;'>");
			html.append("<th style='padding:8px 12px; text-align:left; width:250px; color:#495057;'>Property</th>");
			html.append("<th style='padding:8px 12px; text-align:left; color:#495057;'>Details</th>");
			html.append("</tr>");

			html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
			html.append("<td style='padding:8px 12px; font-weight:bold; color:#6c757d;'>Overall API Verification Status</td>");
			html.append("<td style='padding:8px 12px;'>").append(statusBadge).append("</td>");
			html.append("</tr>");

			html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
			html.append("<td style='padding:8px 12px; font-weight:bold; color:#6c757d;'>Authority Endpoint Source</td>");
			html.append("<td style='padding:8px 12px; font-family:monospace; color:#0056b3;'>USPTO Open Data Portal Live REST API (api.uspto.gov)</td>");
			html.append("</tr>");

			html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
			html.append("<td style='padding:8px 12px; font-weight:bold; color:#6c757d;'>Total Matched Fields</td>");
			html.append("<td style='padding:8px 12px; color:#155724; font-weight:bold;'>").append(totalMatched).append("</td>");
			html.append("</tr>");

			html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
			html.append("<td style='padding:8px 12px; font-weight:bold; color:#6c757d;'>Total Discrepancies</td>");
			html.append("<td style='padding:8px 12px; color:#c10000; font-weight:bold;'>").append(totalMismatches).append("</td>");
			html.append("</tr>");

			if (reportFile != null) {
				String relReportPath;
				try {
					Path projectRoot = java.nio.file.Paths.get("").toAbsolutePath().normalize();
					Path relFromRoot = projectRoot.relativize(reportFile.toAbsolutePath().normalize());
					relReportPath = relFromRoot.toString().replace('\\', '/');
				} catch (Exception e) {
					relReportPath = "output/API_Comparision/" + reportFile.getFileName().toString();
				}
				html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
				html.append("<td style='padding:8px 12px; font-weight:bold; color:#6c757d;'>API Comparison Report (.xlsx)</td>");
				html.append("<td style='padding:8px 12px;'><a href='../").append(relReportPath)
						.append("' style='font-family:monospace; color:#0056b3; text-decoration:underline; font-weight:bold;' target='_blank'>")
						.append(reportFile.getFileName().toString()).append("</a></td>");
				html.append("</tr>");

				html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
				html.append("<td style='padding:8px 12px; font-weight:bold; color:#6c757d;'>Absolute Location (Folder)</td>");
				html.append("<td style='padding:8px 12px; font-family:monospace; font-size:11px; color:#495057;'>").append(reportFile.toAbsolutePath().toString()).append("</td>");
				html.append("</tr>");
			}

			html.append("</table>");

			// Scenario breakdown table
			html.append("<h5 style='margin-top:15px; color:#333;'>API Scenario Comparison Breakdown:</h5>");
			html.append("<table style='width:100%; border-collapse:collapse; font-size:12px;'>");
			html.append("<tr style='background-color:#e9ecef; border-bottom:1px solid #dee2e6; font-weight:bold;'>");
			html.append("<td style='padding:6px; width:25%;'>Scenario</td>");
			html.append("<td style='padding:6px; width:15%;'>Status</td>");
			html.append("<td style='padding:6px; width:15%;'>Match Pct</td>");
			html.append("<td style='padding:6px; width:20%;'>Evaluated / Matched</td>");
			html.append("<td style='padding:6px; width:25%;'>Details / Outcome</td>");
			html.append("</tr>");

			for (ApiScenarioReport r : wfReports) {
				String scStatus = r.isMatch() ? "<span style='color:green;font-weight:bold;'>MATCH</span>" : "<span style='color:red;font-weight:bold;'>MISMATCH</span>";
				html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
				html.append("<td style='padding:6px;'><b>").append(r.getScenarioName()).append("</b></td>");
				html.append("<td style='padding:6px;'>").append(scStatus).append("</td>");
				html.append("<td style='padding:6px;'>").append(String.format("%.1f%%", r.getMatchPercentage())).append("</td>");
				html.append("<td style='padding:6px;'>").append(r.getTotalMatched()).append(" / ").append(r.getTotalMatched() + r.getTotalMismatches()).append("</td>");
				html.append("<td style='padding:6px; color:#555;'>").append(r.getDetails()).append("</td>");
				html.append("</tr>");
			}
			html.append("</table>");
			html.append("</div>");

			if (allMatch) {
				node.pass(html.toString());
			} else {
				node.fail(html.toString());
			}
		}
	}

	public static class ApiScenarioReport {
		private final String workflowKey;
		private final String intentName;
		private final String scenarioName;
		private final Path targetFile;
		private final Path reportPath;
		private final double matchPercentage;
		private final int totalMatched;
		private final int totalMismatches;
		private final boolean match;
		private final String details;
		private final List<String> discrepancies;

		public ApiScenarioReport(String workflowKey, String intentName, String scenarioName,
				Path targetFile, Path reportPath, double matchPercentage,
				int totalMatched, int totalMismatches, boolean match, String details,
				List<String> discrepancies) {
			this.workflowKey = workflowKey;
			this.intentName = intentName;
			this.scenarioName = scenarioName;
			this.targetFile = targetFile;
			this.reportPath = reportPath;
			this.matchPercentage = matchPercentage;
			this.totalMatched = totalMatched;
			this.totalMismatches = totalMismatches;
			this.match = match;
			this.details = details != null ? details : "";
			this.discrepancies = discrepancies != null ? new ArrayList<>(discrepancies) : Collections.emptyList();
		}

		public String getWorkflowKey() { return workflowKey; }
		public String getIntentName() { return intentName; }
		public String getScenarioName() { return scenarioName; }
		public Path getTargetFile() { return targetFile; }
		public Path getReportPath() { return reportPath; }
		public double getMatchPercentage() { return matchPercentage; }
		public int getTotalMatched() { return totalMatched; }
		public int getTotalEvaluated() { return totalMatched + totalMismatches; }
		public int getTotalMismatches() { return totalMismatches; }
		public boolean isMatch() { return match; }
		public String getDetails() { return details; }
		public List<String> getDiscrepancies() { return discrepancies; }
	}
}
