package utils.api;

import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Request payload model and builder for API-to-File Data Verification.
 *
 * @author Yash Shrivastava
 */
public class ApiVerificationRequest {

	private final String workflowName;
	private final String scenarioName;
	private final List<Map<String, Object>> apiRecords;
	private final Path outputFilePath;
	private final String primaryKey;
	private final Map<String, String> fieldMappings;
	private final boolean caseSensitive;
	private final boolean trimWhitespace;
	private final boolean ignoreMissingApiFields;
	private final boolean ignoreMissingFileFields;
	private final double passThresholdPercent;
	private final int excelSheetIndex;
	private final int excelHeaderRowIndex;

	private ApiVerificationRequest(Builder builder) {
		this.workflowName = builder.workflowName;
		this.scenarioName = builder.scenarioName;
		this.apiRecords = builder.apiRecords != null ? builder.apiRecords : Collections.emptyList();
		this.outputFilePath = builder.outputFilePath;
		this.primaryKey = builder.primaryKey;
		this.fieldMappings = builder.fieldMappings;
		this.caseSensitive = builder.caseSensitive;
		this.trimWhitespace = builder.trimWhitespace;
		this.ignoreMissingApiFields = builder.ignoreMissingApiFields;
		this.ignoreMissingFileFields = builder.ignoreMissingFileFields;
		this.passThresholdPercent = builder.passThresholdPercent;
		this.excelSheetIndex = builder.excelSheetIndex;
		this.excelHeaderRowIndex = builder.excelHeaderRowIndex;
	}

	public static Builder builder() {
		return new Builder();
	}

	public String getWorkflowName() {
		return workflowName;
	}

	public String getScenarioName() {
		return scenarioName;
	}

	public List<Map<String, Object>> getApiRecords() {
		return apiRecords;
	}

	public Path getOutputFilePath() {
		return outputFilePath;
	}

	public String getPrimaryKey() {
		return primaryKey;
	}

	public Map<String, String> getFieldMappings() {
		return fieldMappings;
	}

	public boolean isCaseSensitive() {
		return caseSensitive;
	}

	public boolean isTrimWhitespace() {
		return trimWhitespace;
	}

	public boolean isIgnoreMissingApiFields() {
		return ignoreMissingApiFields;
	}

	public boolean isIgnoreMissingFileFields() {
		return ignoreMissingFileFields;
	}

	public double getPassThresholdPercent() {
		return passThresholdPercent;
	}

	public int getExcelSheetIndex() {
		return excelSheetIndex;
	}

	public int getExcelHeaderRowIndex() {
		return excelHeaderRowIndex;
	}

	public static class Builder {
		private String workflowName = "API Integration Workflow";
		private String scenarioName = "Scenario 1";
		private List<Map<String, Object>> apiRecords;
		private Path outputFilePath;
		private String primaryKey;
		private Map<String, String> fieldMappings = new LinkedHashMap<>();
		private boolean caseSensitive = false;
		private boolean trimWhitespace = true;
		private boolean ignoreMissingApiFields = true;
		private boolean ignoreMissingFileFields = false;
		private double passThresholdPercent = 100.0;
		private int excelSheetIndex = 0;
		private int excelHeaderRowIndex = 0;

		public Builder workflowName(String workflowName) {
			this.workflowName = workflowName;
			return this;
		}

		public Builder scenarioName(String scenarioName) {
			this.scenarioName = scenarioName;
			return this;
		}

		public Builder apiRecords(List<Map<String, Object>> apiRecords) {
			this.apiRecords = apiRecords;
			return this;
		}

		public Builder outputFilePath(Path outputFilePath) {
			this.outputFilePath = outputFilePath;
			return this;
		}

		/**
		 * Primary key used to correlate records between API and file
		 * (e.g., "patent_number" in API -> "Patent Number" in File).
		 */
		public Builder primaryKey(String primaryKey) {
			this.primaryKey = primaryKey;
			return this;
		}

		/**
		 * Explicit mapping between API field key and File column header.
		 * Example: addFieldMapping("application_number", "Application Number")
		 */
		public Builder addFieldMapping(String apiFieldKey, String fileColumnHeader) {
			this.fieldMappings.put(apiFieldKey, fileColumnHeader);
			return this;
		}

		public Builder fieldMappings(Map<String, String> mappings) {
			if (mappings != null) {
				this.fieldMappings.putAll(mappings);
			}
			return this;
		}

		public Builder caseSensitive(boolean caseSensitive) {
			this.caseSensitive = caseSensitive;
			return this;
		}

		public Builder trimWhitespace(boolean trimWhitespace) {
			this.trimWhitespace = trimWhitespace;
			return this;
		}

		public Builder ignoreMissingApiFields(boolean ignore) {
			this.ignoreMissingApiFields = ignore;
			return this;
		}

		public Builder ignoreMissingFileFields(boolean ignore) {
			this.ignoreMissingFileFields = ignore;
			return this;
		}

		public Builder passThresholdPercent(double threshold) {
			this.passThresholdPercent = threshold;
			return this;
		}

		public Builder excelSheetIndex(int sheetIndex) {
			this.excelSheetIndex = sheetIndex;
			return this;
		}

		public Builder excelHeaderRowIndex(int headerRowIndex) {
			this.excelHeaderRowIndex = headerRowIndex;
			return this;
		}

		public ApiVerificationRequest build() {
			if (outputFilePath == null) {
				throw new IllegalStateException("outputFilePath must not be null");
			}
			return new ApiVerificationRequest(this);
		}
	}
}
