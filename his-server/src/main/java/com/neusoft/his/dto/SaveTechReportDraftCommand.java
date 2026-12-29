package com.neusoft.his.dto;

import java.util.List;

public record SaveTechReportDraftCommand(String reportTitle, String findings,
                                         String conclusion, List<ReportRowCommand> rows) {
}
