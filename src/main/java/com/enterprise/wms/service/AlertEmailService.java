package com.enterprise.wms.service;

import com.enterprise.wms.domain.WmsEnums.AlertType;
import com.enterprise.wms.domain.entity.Alert;
import com.enterprise.wms.domain.entity.AppUser;
import com.enterprise.wms.repository.AlertRepository;
import com.enterprise.wms.repository.AppUserRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AlertEmailService {
    private final AlertRepository alertRepository;
    private final AppUserRepository appUserRepository;
    private final JavaMailSender javaMailSender;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public AlertEmailService(AlertRepository alertRepository,
            AppUserRepository appUserRepository,
            JavaMailSender javaMailSender) {
        this.alertRepository = alertRepository;
        this.appUserRepository = appUserRepository;
        this.javaMailSender = javaMailSender;
    }

    /**
     * REQUIREMENT 3: Alert Summary Report (Daily Email)
     * Runs daily at 8:00 AM to fetch all active alerts, categorize by type,
     * format as HTML email, and send to managers.
     */
    @Scheduled(cron = "0 0 8 * * ?") // Daily at 8:00 AM
    public void sendDailyAlertSummary() {
        try {
            // Fetch all unresolved alerts
            List<Alert> activeAlerts = alertRepository.findByResolvedFalseOrderByCreatedAtDesc();

            if (activeAlerts.isEmpty()) {
                sendDailyAlertSummary("manager@warehouse.local", Collections.emptyList());
                return;
            }

            // Categorize alerts by type
            Map<AlertType, List<Alert>> alertsByType = activeAlerts.stream()
                    .collect(Collectors.groupingBy(Alert::getAlertType));

            // Send email to all managers
            List<AppUser> managers = appUserRepository.findAll().stream()
                    .filter(user -> user.getRoles().stream()
                            .anyMatch(role -> role.getName() == com.enterprise.wms.domain.WmsEnums.RoleName.MANAGER))
                    .toList();

            for (AppUser manager : managers) {
                String email = manager.getUsername() + "@warehouse.local"; // Adjust as needed
                sendDailyAlertSummary(email, alertsByType);
            }

            // If no managers found, send to default admin
            if (managers.isEmpty()) {
                sendDailyAlertSummary("admin@warehouse.local", alertsByType);
            }

        } catch (Exception e) {
            System.err.println("Error sending daily alert summary: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void sendDailyAlertSummary(String recipientEmail, Map<AlertType, List<Alert>> alertsByType)
            throws MessagingException {
        String subject = "WMS Daily Alert Summary - "
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String htmlContent = buildAlertEmailHtml(alertsByType);

        MimeMessage message = javaMailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

        helper.setTo(recipientEmail);
        helper.setSubject(subject);
        helper.setText(htmlContent, true);
        helper.setFrom("wms-alerts@warehouse.local");

        javaMailSender.send(message);
        System.out.println("Alert summary email sent to: " + recipientEmail);
    }

    private String buildAlertEmailHtml(Map<AlertType, List<Alert>> alertsByType) {
        StringBuilder html = new StringBuilder();

        html.append("<!DOCTYPE html>\n");
        html.append("<html>\n");
        html.append("<head>\n");
        html.append("<meta charset=\"UTF-8\">\n");
        html.append("<style>\n");
        html.append("body { font-family: Arial, sans-serif; background-color: #f5f5f5; margin: 0; padding: 20px; }\n");
        html.append(
                ".container { max-width: 800px; margin: 0 auto; background-color: white; border-radius: 8px; box-shadow: 0 2px 8px rgba(0,0,0,0.1); padding: 30px; }\n");
        html.append(".header { border-bottom: 3px solid #007bff; padding-bottom: 15px; margin-bottom: 25px; }\n");
        html.append(".header h1 { color: #333; margin: 0; font-size: 24px; }\n");
        html.append(".header p { color: #666; margin: 5px 0 0 0; font-size: 14px; }\n");
        html.append(".alert-section { margin-bottom: 30px; }\n");
        html.append(
                ".alert-section h2 { color: #007bff; font-size: 18px; margin-top: 0; padding-bottom: 10px; border-bottom: 2px solid #e9ecef; }\n");
        html.append(
                ".alert-item { background-color: #f8f9fa; border-left: 4px solid #ffc107; padding: 15px; margin-bottom: 12px; border-radius: 4px; }\n");
        html.append(".alert-item.low-stock { border-left-color: #dc3545; }\n");
        html.append(".alert-item.expiry { border-left-color: #ffc107; }\n");
        html.append(".alert-item.dead-stock { border-left-color: #6c757d; }\n");
        html.append(".alert-item.replenishment { border-left-color: #17a2b8; }\n");
        html.append(".alert-message { color: #333; margin: 0 0 8px 0; font-weight: 500; }\n");
        html.append(
                ".alert-severity { display: inline-block; padding: 3px 10px; border-radius: 12px; font-size: 12px; font-weight: bold; margin-right: 10px; }\n");
        html.append(".severity-high { background-color: #dc3545; color: white; }\n");
        html.append(".severity-medium { background-color: #ffc107; color: #333; }\n");
        html.append(".severity-low { background-color: #28a745; color: white; }\n");
        html.append(".alert-time { color: #666; font-size: 12px; margin-top: 8px; }\n");
        html.append(
                ".summary { background-color: #e7f3ff; border-left: 4px solid #007bff; padding: 15px; border-radius: 4px; margin-bottom: 20px; }\n");
        html.append(".summary-stat { display: inline-block; margin-right: 30px; }\n");
        html.append(".summary-stat .number { font-size: 24px; font-weight: bold; color: #007bff; }\n");
        html.append(".summary-stat .label { font-size: 12px; color: #666; text-transform: uppercase; }\n");
        html.append(
                ".footer { margin-top: 30px; padding-top: 20px; border-top: 1px solid #e9ecef; color: #666; font-size: 12px; text-align: center; }\n");
        html.append("</style>\n");
        html.append("</head>\n");
        html.append("<body>\n");
        html.append("<div class=\"container\">\n");

        // Header
        html.append("<div class=\"header\">\n");
        html.append("<h1>📦 Warehouse Management System</h1>\n");
        html.append("<p>Daily Alert Summary Report</p>\n");
        html.append("</div>\n");

        // Summary section
        html.append("<div class=\"summary\">\n");
        int totalAlerts = alertsByType.values().stream().mapToInt(List::size).sum();
        html.append(String.format(
                "<div class=\"summary-stat\"><div class=\"number\">%d</div><div class=\"label\">Total Alerts</div></div>\n",
                totalAlerts));
        alertsByType.forEach((type, alerts) -> html.append(String.format(
                "<div class=\"summary-stat\"><div class=\"number\">%d</div><div class=\"label\">%s</div></div>\n",
                alerts.size(), type.name().replace("_", " "))));
        html.append("</div>\n");

        // Alert sections by type
        if (alertsByType.isEmpty()) {
            html.append("<div class=\"alert-section\">\n");
            html.append("<h2>✅ All Clear</h2>\n");
            html.append(
                    "<p style=\"color: #28a745; margin: 10px 0;\">No active alerts at this time. Your warehouse is running smoothly.</p>\n");
            html.append("</div>\n");
        } else {
            for (AlertType type : AlertType.values()) {
                List<Alert> alerts = alertsByType.getOrDefault(type, Collections.emptyList());
                if (alerts.isEmpty())
                    continue;

                html.append("<div class=\"alert-section\">\n");
                html.append(String.format("<h2>%s %s</h2>\n", getAlertIcon(type), type.name().replace("_", " ")));

                for (Alert alert : alerts) {
                    String typeCssClass = type.name().toLowerCase().replace("_", "-");
                    String severityClass = alert.getSeverity() != null ? "severity-" + alert.getSeverity().toLowerCase()
                            : "severity-medium";

                    html.append(String.format("<div class=\"alert-item %s\">\n", typeCssClass));
                    html.append(String.format("<span class=\"alert-severity %s\">%s</span>\n",
                            severityClass, alert.getSeverity() != null ? alert.getSeverity() : "MEDIUM"));
                    html.append(String.format("<p class=\"alert-message\">%s</p>\n", escapeHtml(alert.getMessage())));
                    html.append(String.format("<p class=\"alert-time\">Created: %s</p>\n",
                            alert.getCreatedAt().format(DATE_FORMAT)));
                    html.append("</div>\n");
                }

                html.append("</div>\n");
            }
        }

        // Footer
        html.append("<div class=\"footer\">\n");
        html.append("<p>This is an automated email from your Warehouse Management System (WMS).<br>\n");
        html.append("Please do not reply to this email. For support, contact your system administrator.</p>\n");
        html.append(String.format("<p>Generated: %s</p>\n", LocalDateTime.now().format(DATE_FORMAT)));
        html.append("</div>\n");

        html.append("</div>\n");
        html.append("</body>\n");
        html.append("</html>\n");

        return html.toString();
    }

    private String getAlertIcon(AlertType type) {
        return switch (type) {
            case LOW_STOCK -> "📦";
            case EXPIRY -> "⏰";
            case DEAD_STOCK -> "🗑️";
            case REPLENISHMENT -> "🔄";
            case BILLING -> "💳";
            case RETURN -> "↩️";
        };
    }

    private String escapeHtml(String text) {
        if (text == null)
            return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
