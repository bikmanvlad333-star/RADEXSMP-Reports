package com.franix.radexsmp.managers;

import com.franix.radexsmp.models.Report;
import com.franix.radexsmp.models.Report.Status;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Менеджер для управления репортами и их сохранением
 */
public class ReportManager {
    
    private final JavaPlugin plugin;
    private final Map<Integer, Report> reports = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    private int nextId = 1;
    
    private File reportsFile;
    private FileConfiguration reportsConfig;
    
    public ReportManager(JavaPlugin plugin) {
        this.plugin = plugin;
        loadReportsFile();
        loadReports();
    }
    
    /**
     * Создание нового репорта
     */
    public Report createReport(String reporter, String target, String reason) {
        Report report = new Report(nextId++, reporter, target, reason);
        reports.put(report.getId(), report);
        saveReports();
        return report;
    }
    
    /**
     * Получить репорт по ID
     */
    public Report getReport(int id) {
        return reports.get(id);
    }
    
    /**
     * Получить все открытые репорты
     */
    public List<Report> getOpenReports() {
        return reports.values().stream()
            .filter(r -> r.getStatus() != Status.CLOSED)
            .sorted(Comparator.comparingLong(Report::getTimestamp).reversed())
            .toList();
    }
    
    /**
     * Получить все репорты
     */
    public Collection<Report> getAllReports() {
        return reports.values();
    }
    
    /**
     * Принять репорт в работу
     */
    public boolean acceptReport(int id, String moderator) {
        Report report = reports.get(id);
        if (report == null || report.getStatus() == Status.CLOSED) {
            return false;
        }
        report.setStatus(Status.IN_PROGRESS);
        report.setModerator(moderator);
        saveReports();
        return true;
    }
    
    /**
     * Закрыть репорт
     */
    public boolean closeReport(int id) {
        Report report = reports.get(id);
        if (report == null || report.getStatus() == Status.CLOSED) {
            return false;
        }
        report.setStatus(Status.CLOSED);
        saveReports();
        return true;
    }
    
    /**
     * Очистить все закрытые репорты
     */
    public int clearClosedReports() {
        List<Integer> toRemove = reports.entrySet().stream()
            .filter(e -> e.getValue().getStatus() == Status.CLOSED)
            .map(Map.Entry::getKey)
            .toList();
        
        toRemove.forEach(reports::remove);
        saveReports();
        return toRemove.size();
    }
    
    /**
     * Проверка кулдауна
     */
    public boolean isOnCooldown(UUID playerUuid) {
        if (!cooldowns.containsKey(playerUuid)) return false;
        
        long cooldown = plugin.getConfig().getLong("cooldown", 60) * 1000L;
        long lastReport = cooldowns.get(playerUuid);
        return System.currentTimeMillis() - lastReport < cooldown;
    }
    
    /**
     * Оставшееся время кулдауна
     */
    public long getRemainingCooldown(UUID playerUuid) {
        if (!cooldowns.containsKey(playerUuid)) return 0;
        
        long cooldown = plugin.getConfig().getLong("cooldown", 60) * 1000L;
        long remaining = cooldown - (System.currentTimeMillis() - cooldowns.get(playerUuid));
        return Math.max(0, remaining / 1000);
    }
    
    /**
     * Установить кулдаун
     */
    public void setCooldown(UUID playerUuid) {
        cooldowns.put(playerUuid, System.currentTimeMillis());
    }
    
    /**
     * Количество открытых репортов
     */
    public int getOpenReportsCount() {
        return (int) reports.values().stream()
            .filter(r -> r.getStatus() != Status.CLOSED)
            .count();
    }
    
    // ========== СОХРАНЕНИЕ И ЗАГРУЗКА ==========
    
    private void loadReportsFile() {
        reportsFile = new File(plugin.getDataFolder(), "reports.yml");
        if (!reportsFile.exists()) {
            plugin.getDataFolder().mkdirs();
            try {
                reportsFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Не удалось создать reports.yml!");
            }
        }
        reportsConfig = YamlConfiguration.loadConfiguration(reportsFile);
    }
    
    private void loadReports() {
        if (reportsConfig.getConfigurationSection("reports") == null) {
            return;
        }
        
        int maxId = 0;
        for (String key : reportsConfig.getConfigurationSection("reports").getKeys(false)) {
            try {
                String path = "reports." + key;
                int id = Integer.parseInt(key);
                String reporter = reportsConfig.getString(path + ".reporter");
                String target = reportsConfig.getString(path + ".target");
                String reason = reportsConfig.getString(path + ".reason");
                long timestamp = reportsConfig.getLong(path + ".timestamp");
                Status status = Status.valueOf(reportsConfig.getString(path + ".status", "OPEN"));
                String moderator = reportsConfig.getString(path + ".moderator");
                
                Report report = new Report(id, reporter, target, reason, timestamp, status, moderator);
                reports.put(id, report);
                
                if (id > maxId) maxId = id;
            } catch (Exception e) {
                plugin.getLogger().warning("Ошибка загрузки репорта #" + key);
            }
        }
        
        nextId = maxId + 1;
        plugin.getLogger().info("Загружено репортов: " + reports.size());
    }
    
    public void saveReports() {
        reportsConfig.set("reports", null);
        
        for (Report report : reports.values()) {
            String path = "reports." + report.getId();
            reportsConfig.set(path + ".reporter", report.getReporter());
            reportsConfig.set(path + ".target", report.getTarget());
            reportsConfig.set(path + ".reason", report.getReason());
            reportsConfig.set(path + ".timestamp", report.getTimestamp());
            reportsConfig.set(path + ".status", report.getStatus().name());
            reportsConfig.set(path + ".moderator", report.getModerator());
        }
        
        try {
            reportsConfig.save(reportsFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Не удалось сохранить reports.yml!");
        }
    }
}
