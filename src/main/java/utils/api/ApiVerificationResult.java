package utils.api;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Result model for API Data vs Output File Verification.
 *
 * @author Yash Shrivastava
 */
public class ApiVerificationResult {

	private final String workflowName;
	private final String scenarioName;
	private final Path outputFilePath;
	private final int totalApiRecords;
	private final int totalFileRecords;
	private final int totalFieldsEvaluated;
	private final int matchedFieldCount;
	private final int mismatchedFieldCount;
	private final double matchPercentage;
	private final boolean passed;
	private final List<Discrepancy> discrepancies;
	private final Path reportPath;
	private final Path excelReportPath;

	public ApiVerificationResult(String workflowName, String scenarioName, Path outputFilePath,
			int totalApiRecords, int totalFileRecords, int totalFieldsEvaluated, int matchedFieldCount,
			int mismatchedFieldCount, double matchPercentage, boolean passed,
			List<Discrepancy> discrepancies, Path reportPath) {
		this(workflowName, scenarioName, outputFilePath, totalApiRecords, totalFileRecords,
				totalFieldsEvaluated, matchedFieldCount, mismatchedFieldCount, matchPercentage,
				passed, discrepancies, reportPath, null);
	}

	public ApiVerificationResult(String workflowName, String scenarioName, Path outputFilePath,
			int totalApiRecords, int totalFileRecords, int totalFieldsEvaluated, int matchedFieldCount,
			int mismatchedFieldCount, double matchPercentage, boolean passed,
			List<Discrepancy> discrepancies, Path reportPath, Path excelReportPath) {
		this.workflowName = workflowName;
		this.scenarioName = scenarioName;
		this.outputFilePath = outputFilePath;
		this.totalApiRecords = totalApiRecords;
		this.totalFileRecords = totalFileRecords;
		this.totalFieldsEvaluated = totalFieldsEvaluated;
		this.matchedFieldCount = matchedFieldCount;
		this.mismatchedFieldCount = mismatchedFieldCount;
		this.matchPercentage = matchPercentage;
		this.passed = passed;
		this.discrepancies = discrepancies != null ? new ArrayList<>(discrepancies) : Collections.emptyList();
		this.reportPath = reportPath;
		this.excelReportPath = excelReportPath;
	}

	public String getWorkflowName() {
		return workflowName;
	}

	public String getScenarioName() {
		return scenarioName;
	}

	public Path getOutputFilePath() {
		return outputFilePath;
	}

	public int getTotalApiRecords() {
		return totalApiRecords;
	}

	public int getTotalFileRecords() {
		return totalFileRecords;
	}

	public int getTotalFieldsEvaluated() {
		return totalFieldsEvaluated;
	}

	public int getMatchedFieldCount() {
		return matchedFieldCount;
	}

	public int getMismatchedFieldCount() {
		return mismatchedFieldCount;
	}

	public double getMatchPercentage() {
		return matchPercentage;
	}

	public boolean isPassed() {
		return passed;
	}

	public List<Discrepancy> getDiscrepancies() {
		return new ArrayList<>(discrepancies);
	}

	public Path getReportPath() {
		return reportPath;
	}

	public Path getExcelReportPath() {
		return excelReportPath;
	}

	public String getFormattedSummary() {
		StringBuilder sb = new StringBuilder();
		sb.append(String.format("====================================================================\n"));
		sb.append(String.format(" API DATA INTEGRATION VERIFICATION RESULT: %s\n", passed ? "PASSED [✓]" : "FAILED [✗]"));
		sb.append(String.format("====================================================================\n"));
		sb.append(String.format(" Workflow       : %s\n", workflowName));
		sb.append(String.format(" Scenario       : %s\n", scenarioName));
		sb.append(String.format(" Output File    : %s\n", outputFilePath != null ? outputFilePath.getFileName() : "N/A"));
		sb.append(String.format(" API Records    : %d | File Records: %d\n", totalApiRecords, totalFileRecords));
		sb.append(String.format(" Fields Evaluated: %d (Matched: %d | Mismatched: %d)\n", totalFieldsEvaluated, matchedFieldCount, mismatchedFieldCount));
		sb.append(String.format(" Match Score    : %.2f%%\n", matchPercentage));
		if (reportPath != null) {
			sb.append(String.format(" HTML Report    : %s\n", reportPath.toAbsolutePath()));
		}
		if (excelReportPath != null) {
			sb.append(String.format(" Excel Report   : %s\n", excelReportPath.toAbsolutePath()));
		}
		if (!discrepancies.isEmpty()) {
			sb.append("--------------------------------------------------------------------\n");
			sb.append(String.format(" Discrepancies (%d):\n", discrepancies.size()));
			int count = 0;
			for (Discrepancy d : discrepancies) {
				count++;
				sb.append(String.format("   [%d] Record '%s' -> Field '%s': API='%s' vs File='%s' (%s)\n",
						count, d.getRecordKey(), d.getFieldName(), d.getApiValue(), d.getFileValue(), d.getDetails()));
				if (count >= 20) {
					sb.append(String.format("   ... and %d more discrepancies omitted.\n", discrepancies.size() - 20));
					break;
				}
			}
		}
		sb.append(String.format("===================================================================="));
		return sb.toString();
	}

	public static class Discrepancy {
		private final String recordKey;
		private final String fieldName;
		private final String apiValue;
		private final String fileValue;
		private final String details;

		public Discrepancy(String recordKey, String fieldName, String apiValue, String fileValue, String details) {
			this.recordKey = recordKey != null ? recordKey : "N/A";
			this.fieldName = fieldName != null ? fieldName : "N/A";
			this.apiValue = apiValue != null ? apiValue : "";
			this.fileValue = fileValue != null ? fileValue : "";
			this.details = details != null ? details : "Value mismatch";
		}

		public String getRecordKey() {
			return recordKey;
		}

		public String getFieldName() {
			return fieldName;
		}

		public String getApiValue() {
			return apiValue;
		}

		public String getFileValue() {
			return fileValue;
		}

		public String getDetails() {
			return details;
		}

		@Override
		public String toString() {
			return String.format("[%s] Field '%s': API='%s' | File='%s' (%s)",
					recordKey, fieldName, apiValue, fileValue, details);
		}
	}
}
