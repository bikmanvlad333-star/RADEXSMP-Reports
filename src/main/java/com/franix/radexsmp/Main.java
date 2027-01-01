package com.franix.radexsmp;

import com.franix.radexsmp.commands.ReportCommand;
import com.franix.radexsmp.gui.GuiListener;
import com.franix.radexsmp.gui.ReportGui;
import com.franix.radexsmp.managers.ReportManager;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class Main extends JavaPlugin implements Listener {
    
    private ReportManager reportManager;
    private ReportGui reportGui;
    
    @Override
    public void onEnable() {
        saveDefaultConfig();
        
        reportManager = new ReportManager(this);
        reportGui = new ReportGui(this);
        
        ReportCommand reportCommand = new ReportCommand(this, reportGui);
        getCommand("report").setExecutor(reportCommand);
        getCommand("report").setTabCompleter(reportCommand);
        getCommand("reports").setExecutor(reportCommand);
        getCommand("reports").setTabCompleter(reportCommand);
        
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new GuiListener(this, reportGui), this);
        
        getLogger().info("§c[RADEXSMP] §aПлагин успешно загружен!");
        getLogger().info("§c[RADEXSMP] §7Автор: §eFranix §7| §7Версия: §e" + getDescription().getVersion());
    }
    
    @Override
    public void onDisable() {
        if (reportManager != null) {
            reportManager.saveReports();
        }
        getLogger().info("§c[RADEXSMP] §7Плагин выключен!");
    }
    
    public ReportManager getReportManager() {
        return reportManager;
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        
        if (!player.hasPermission("radexsmp.notify")) return;
        
        int openCount = reportManager.getOpenReportsCount();
        if (openCount > 0) {
            getServer().getScheduler().runTaskLater(this, () -> {
                String message = getConfig().getString("messages.notify-on-join")
                    .replace("{count}", String.valueOf(openCount));
                player.sendMessage(ChatColor.translateAlternateColorCodes('&', message));
            }, 40L);
        }
    }
}
