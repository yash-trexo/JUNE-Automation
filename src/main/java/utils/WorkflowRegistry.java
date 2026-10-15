package utils;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Data-driven registry mapping workflow keys to metadata, display titles, and report types.
 * Enables scalable multi-intent reporting without hardcoded conditional logic.
 *
 * @author Yash Shrivastava
 */
public final class WorkflowRegistry {

	public static class WorkflowInfo {
		private final String workflowKey;
		private final String intentName;
		private final String jumpName;
		private final String defaultReportType;

		public WorkflowInfo(String workflowKey, String intentName, String jumpName, String defaultReportType) {
			this.workflowKey = workflowKey;
			this.intentName = intentName;
			this.jumpName = jumpName;
			this.defaultReportType = defaultReportType;
		}

		public String getWorkflowKey() { return workflowKey; }
		public String getIntentName() { return intentName; }
		public String getJumpName() { return jumpName; }
		public String getDefaultReportType() { return defaultReportType; }
	}

	private static final Map<String, WorkflowInfo> REGISTRY = new LinkedHashMap<>();

	static {
		register(new WorkflowInfo("uspatent", "US_Patent", "US Patent", "EXCEL"));
		register(new WorkflowInfo("ustrademark", "US_Trademark", "US Trademark", "EXCEL"));
		register(new WorkflowInfo("aupatent", "AU_Patent", "AU Patent", "EXCEL"));
		register(new WorkflowInfo("autrademark", "AU_Trademark", "AU Trademark", "EXCEL"));
		register(new WorkflowInfo("eppatent", "EP_Patent", "EP Patent", "EXCEL"));
		register(new WorkflowInfo("globalpatent", "Global_Patent", "Global Patent", "EXCEL"));
		register(new WorkflowInfo("ustmimagedownload", "USTM Image Download", "Image Download", "IMAGE"));
		register(new WorkflowInfo("cfrdocgen", "37 CFR Document Generation", "37 CFR", "PDF"));
		register(new WorkflowInfo("attorneywithdrawal", "Attorney_Withdrawal_And_Address_Change_Request", "Attorney Withdrawal", "PDF"));
		register(new WorkflowInfo("changeofaddress", "Change_Of_Correspondence_Address_Application", "Change of Address (Application)", "PDF"));
		register(new WorkflowInfo("changeofaddresspatent", "Change_Of_Correspondence_Address_Patent", "Change of Address (Patent)", "PDF"));
		register(new WorkflowInfo("correctorupdateapplicantname146", "Correct_Or_Update_Applicant_Name_1_46", "Correct or Update Applicant Name (1.46)", "PDF"));
		register(new WorkflowInfo("updateapplicantname146", "Correct_Or_Update_Applicant_Name_1_46", "Correct or Update Applicant Name (1.46)", "PDF"));
		register(new WorkflowInfo("rcetransmittal", "RCE_Transmittal", "RCE Transmittal", "PDF"));
		register(new WorkflowInfo("rcetransmittalefs", "RCE_Transmittal_EFS", "RCE Transmittal (EFS)", "PDF"));
		register(new WorkflowInfo("poagpoa", "POA_GPOA", "POA / GPOA", "PDF"));
		register(new WorkflowInfo("poarevocationaddresschange", "PoA_Revocation_Of_PoA_Correspondence_Add_Change", "POA / Revocation of POA", "PDF"));
	}

	private WorkflowRegistry() {
	}

	public static synchronized void register(WorkflowInfo info) {
		if (info != null && info.getWorkflowKey() != null) {
			REGISTRY.put(info.getWorkflowKey().toLowerCase(), info);
		}
	}

	public static synchronized WorkflowInfo get(String workflowKey) {
		if (workflowKey == null) return null;
		return REGISTRY.get(workflowKey.toLowerCase());
	}

	public static synchronized String resolveIntentName(String workflowKey, String defaultName) {
		WorkflowInfo info = get(workflowKey);
		return info != null ? info.getIntentName() : (defaultName != null ? defaultName : workflowKey);
	}

	public static synchronized String resolveJumpName(String workflowKey) {
		WorkflowInfo info = get(workflowKey);
		return info != null ? info.getJumpName() : workflowKey;
	}

	public static synchronized String mapClassNameToWorkflowKey(String className) {
		if (className == null) return "unknown";
		String lower = className.toLowerCase();
		if (lower.contains("poarevocation") || (lower.contains("poa") && lower.contains("revocation"))) {
			return "poarevocationaddresschange";
		}
		if (lower.contains("poagpoa") || lower.contains("gpoa") || lower.contains("poa")) {
			return "poagpoa";
		}
		if (lower.contains("applicant")) {
			return "correctorupdateapplicantname146";
		}
		if (lower.contains("patent") && (lower.contains("correspondence") || lower.contains("changeofaddress") || lower.contains("addresspatent"))) {
			return "changeofaddresspatent";
		}
		if (lower.contains("application") && (lower.contains("correspondence") || lower.contains("changeofaddress"))) {
			return "changeofaddress";
		}
		if (lower.contains("changeofaddresspatent")) {
			return "changeofaddresspatent";
		}
		if (lower.contains("changeofcorrespondenceaddress") || lower.contains("changeofaddress")) {
			return "changeofaddress";
		}
		if (lower.contains("cfr37") || lower.contains("cfr")) return "cfrdocgen";
		if (lower.contains("attorney")) return "attorneywithdrawal";
		if (lower.contains("rcetransmittalefs") || (lower.contains("rce") && lower.contains("efs"))) return "rcetransmittalefs";
		if (lower.contains("rce")) return "rcetransmittal";
		if (lower.contains("image")) return "ustmimagedownload";
		for (String key : REGISTRY.keySet()) {
			if (lower.contains(key)) {
				return key;
			}
		}
		return "utility";
	}

	public static synchronized Map<String, WorkflowInfo> getAll() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(REGISTRY));
	}
}
