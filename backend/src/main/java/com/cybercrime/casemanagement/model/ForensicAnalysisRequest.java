package com.cybercrime.casemanagement.model;

public record ForensicAnalysisRequest(String observation, String interpretation, String conclusion,
                                      String toolName, String toolVersion, String workflowStatus) { }
