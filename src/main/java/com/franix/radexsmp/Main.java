package com.franix.radexsmp;

import com.franix.radexsmp.commands.ReportCommand;
import com.franix.radexsmp.managers.ReportManager;
import com.franix.radexsmp.models.Report;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Основной класс плагина RADEXSMP
 * @author Franix
 * @version 1.21.11
 */
public class Main extends JavaPlugin implements Listener {
    
    private ReportManager reportManager;
    
    @Override
    public void onEnable() {
        // Сохранение конфига по умолчанию
        saveDefaultConfig();
        
        // Инициализация менеджера репортов
        reportManager = new ReportManager(this);
        
        // Регистрация команд
        ReportCommand reportCommand = new ReportCommand(this);
        getCommand("report").setExecutor(reportCommand);
        getCommand("report").setTabCompleter(reportCommand);
        getCommand("reports").setExecutor(reportCommand);
        getCommand("reports").setTabCompleter(reportCommand);
        
        // Регистрация слушателя
        getServer().getPluginManager().registerEvents(this, this);
        
        getLogger().info("§c[RADEXSMP] §aПлагин успешно загружен!");
        getLogger().info("§c[RADEXSMP] §7Автор: §eFranix §7| §7Версия: §e" + getDescription().getVersion());
    }
    
    @Override
    public void onDisable() {
        // Сохранение репортов при выключении
        if (reportManager != null) {
            reportManager.saveReports();
        }
        getLogger().info("§c[RADEXSMP] §7Плагин выключен!");
    }
    
    public ReportManager getReportManager() {
        return reportManager;
    }
    
    /**
     * При входе модератора — показать количество открытых репортов
     */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        
        if (!player.hasPermission("radexsmp.notify")) {
            return;
        }
        
        int openCount = reportManager.getOpenReportsCount();
        if (openCount > 0) {
            // Задержка, чтобы сообщение пришло после "Игрок вошёл"
            getServer().getScheduler().runTaskLater(this, () -> {
                String message = getConfig().getString("messages.notify-on-join")
                    .replace("{count}", String.valueOf(openCount));
                player.sendMessage(colorize(message));
            }, 40L); // 2 секунды
        }
    }
    
    private String colorize(String message) {
        return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
            .legacyAmpersand()
            .serialize(
                net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                    .legacyAmpersand().deserialize(message)
            );
    }
}
