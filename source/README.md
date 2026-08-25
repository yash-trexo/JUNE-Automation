# Source Directory Structure

This folder contains expected baseline/source files used for value comparisons across workflows:

## Subfolders

### 1. `source/Bibliographic Data Extraction/`
Contains all expected Excel data comparison sheets and image download ZIP bundles for bibliographic workflows:
- `<Intent_Name>_Scenario_<Scenario_Number>.xlsx`
  - Examples:
    - `US_Patent_Scenario_1.xlsx`, `US_Patent_Scenario_3.xlsx`
    - `US_Trademark_Scenario_1.xlsx`, `US_Trademark_Scenario_3.xlsx`
    - `AU_Patent_Scenario_1.xlsx`, `AU_Patent_Scenario_3.xlsx`
    - `AU_Trademark_Scenario_1.xlsx`, `AU_Trademark_Scenario_3.xlsx`
    - `EP_Patent_Scenario_1.xlsx`, `EP_Patent_Scenario_3.xlsx`
    - `Global_Patent_Scenario_1.xlsx`, `Global_Patent_Scenario_4.xlsx`
- `USTMImageDownload_Scenario_<Number>_<Format>.zip`
  - Examples:
    - `USTMImageDownload_Scenario_1_JPG.zip`, `USTMImageDownload_Scenario_1_PNG.zip`
    - `USTMImageDownload_Scenario_3_JPG.zip`, `USTMImageDownload_Scenario_3_PNG.zip`

### 2. `source/Document Generation/`
Contains all expected reference ZIP bundles for 37 CFR Document Generation workflows:
- `37 CFR Valid inputs with signature.zip`
- `37 CFR Valid inputs without signature.zip`
- `37 CFR Mixed inputs with signature.zip`
- `37 CFR Mixed inputs without signature.zip`
- `37 CFR POA With GPOA Attachment (...).zip`
- `37 CFR POA Generate Without GPOA (...).zip`

### 3. Shared Inputs
- `MaxLimit.txt` — 500+ Patent input numbers for stress/limit testing.
- `GPOA.pdf` — Sample General Power of Attorney document for upload testing.

---

## Comparison Behavior
- Generated output files are captured under `output/generated/` (or `ExecutionResults/<Run_ID>/Downloads/generated/`) and matched by Request ID.
- Rows are compared without depending on row order (`workflow.ignoreRowOrder=true`, `workflow.primaryKeyColumn=1`).
