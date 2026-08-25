This folder is retained for backward compatibility only.

Use the project-level `source/Bibliographic Data Extraction/` folder for expected Excel and Image baseline files.

### Structure:
- `source/Bibliographic Data Extraction/`
  - `<Intent_Name>_Scenario_<Scenario_Number>.xlsx`
    - `source/Bibliographic Data Extraction/US_Patent_Scenario_1.xlsx`
    - `source/Bibliographic Data Extraction/US_Trademark_Scenario_3.xlsx`
    - `source/Bibliographic Data Extraction/AU_Patent_Scenario_1.xlsx`
    - `source/Bibliographic Data Extraction/AU_Trademark_Scenario_3.xlsx`
    - `source/Bibliographic Data Extraction/EP_Patent_Scenario_1.xlsx`
    - `source/Bibliographic Data Extraction/Global_Patent_Scenario_1.xlsx`
  - `source/Bibliographic Data Extraction/USTMImageDownload_Scenario_*.zip`

- `source/Document Generation/`
  - `37 CFR *.zip`

Generated files are captured under `output/generated/` and matched with the captured Request ID from each UI scenario.

Data rows are compared using key-based unordered matching (`workflow.ignoreRowOrder=true`, `workflow.primaryKeyColumn=1`).
