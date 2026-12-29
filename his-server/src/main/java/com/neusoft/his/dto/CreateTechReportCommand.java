package com.neusoft.his.dto;

import java.util.List;

public record CreateTechReportCommand(Long techOrderId, String reportTitle, String findings,
                                      String conclusion, List<ReportRowCommand> rows) {
}
