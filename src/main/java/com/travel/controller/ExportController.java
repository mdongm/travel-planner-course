package com.travel.controller;

import com.travel.common.AuthContext;
import com.travel.common.RequireLogin;
import com.travel.model.Plan;
import com.travel.model.PlanDay;
import com.travel.model.PlanItem;
import com.travel.service.PlanService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 导出（模块 7「支持导出 PDF、长图或日历文件」的日历文件那一项）。
 *
 * <p>PDF 走浏览器打印，这里只负责生成 .ics——手机日历、Outlook、Google 日历
 * 都能直接导入，比截图好用。</p>
 */
@RestController
@RequestMapping("/api/plans")
@RequireLogin
public class ExportController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");

    private final PlanService planService;

    public ExportController(PlanService planService) {
        this.planService = planService;
    }

    /** 生成日历文件：每个景点一个事件，时间取自行程里的安排 */
    @GetMapping("/{id}/calendar.ics")
    public ResponseEntity<byte[]> calendar(@PathVariable Long id) {
        Long userId = AuthContext.userId();
        Plan plan = planService.requireReadable(id, userId);
        Map<String, Object> detail = planService.detail(id);

        @SuppressWarnings("unchecked")
        List<PlanDay> days = (List<PlanDay>) detail.get("days");

        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:-//TravelPlanner//CN\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        sb.append("X-WR-CALNAME:").append(escape(plan.getTitle())).append("\r\n");

        @SuppressWarnings("unchecked")
        Map<Integer, List<PlanItem>> itemsByDay = (Map<Integer, List<PlanItem>>) detail.get("itemsByDay");

        for (PlanDay day : days) {
            LocalDate date = day.getPlanDate();
            if (date == null) {
                continue;
            }
            List<PlanItem> items = itemsByDay.get(day.getDayIndex());
            if (items == null) {
                continue;
            }
            for (PlanItem item : items) {
                String name = item.getSpotName() == null || item.getSpotName().isBlank()
                        ? (item.getRemark() == null ? "行程安排" : item.getRemark())
                        : item.getSpotName();
                String start = item.getStartTime() == null ? "0900" : item.getStartTime().replace(":", "");
                String end = item.getEndTime() == null ? "1000" : item.getEndTime().replace(":", "");
                if (start.length() != 4) {
                    start = "0900";
                }
                if (end.length() != 4) {
                    end = "1000";
                }
                sb.append("BEGIN:VEVENT\r\n");
                sb.append("UID:").append(id).append("-").append(item.getId()).append("@travel-planner\r\n");
                sb.append("DTSTAMP:").append(LocalDate.now().format(DATE)).append("T000000Z\r\n");
                sb.append("DTSTART;TZID=Asia/Shanghai:")
                        .append(date.format(DATE)).append("T").append(start).append("00\r\n");
                sb.append("DTEND;TZID=Asia/Shanghai:")
                        .append(date.format(DATE)).append("T").append(end).append("00\r\n");
                sb.append("SUMMARY:").append(escape(name)).append("\r\n");
                sb.append("LOCATION:").append(escape(plan.getCityName() == null ? "" : plan.getCityName())).append("\r\n");
                if (item.getTransportMinutes() != null && item.getTransportMinutes() > 0) {
                    sb.append("DESCRIPTION:").append(escape(
                            "从上一站过来：" + item.getTransportMode() + " " + item.getTransportMinutes() + " 分钟")).append("\r\n");
                }
                sb.append("END:VEVENT\r\n");
            }
        }
        sb.append("END:VCALENDAR\r\n");

        byte[] body = sb.toString().getBytes(StandardCharsets.UTF_8);
        String filename = "plan-" + id + ".ics";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"))
                .body(body);
    }

    /** ics 里逗号、分号、换行都要转义，否则导入会乱 */
    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n");
    }
}
