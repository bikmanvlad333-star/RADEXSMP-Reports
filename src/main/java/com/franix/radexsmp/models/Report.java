package com.franix.radexsmp.models;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Модель жалобы (репорта)
 */
public class Report {
    
    public enum Status {
        OPEN,           // Открыта
        IN_PROGRESS,    // В работе
        CLOSED          // Закрыта
    }
    
    private final int id;
    private final String reporter;      // Кто подал
    private final String target;        // На кого
    private final String reason;        // Причина
    private final long timestamp;       // Время создания
    private Status status;
    private String moderator;           // Кто принял (если в работе)
    
    public Report(int id, String reporter, String target, String reason) {
        this.id = id;
        this.reporter = reporter;
        this.target = target;
        this.reason = reason;
        this.timestamp = System.currentTimeMillis();
        this.status = Status.OPEN;
        this.moderator = null;
    }
    
    // Конструктор для загрузки из конфига
    public Report(int id, String reporter, String target, String reason, 
                  long timestamp, Status status, String moderator) {
        this.id = id;
        this.reporter = reporter;
        this.target = target;
        this.reason = reason;
        this.timestamp = timestamp;
        this.status = status;
        this.moderator = moderator;
    }
    
    public int getId() { return id; }
    public String getReporter() { return reporter; }
    public String getTarget() { return target; }
    public String getReason() { return reason; }
    public long getTimestamp() { return timestamp; }
    public Status getStatus() { return status; }
    public String getModerator() { return moderator; }
    
    public void setStatus(Status status) { this.status = status; }
    public void setModerator(String moderator) { this.moderator = moderator; }
    
    /**
     * Форматированное время создания
     */
    public String getFormattedTime() {
        return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(timestamp));
    }
}
