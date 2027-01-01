package com.franix.radexsmp.gui;

import com.franix.radexsmp.Main;
import com.franix.radexsmp.models.Report;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Обработчик кликов по GUI
 */
public class GuiListener implements Listener {
    
    private final Main plugin;
    private final ReportGui reportGui;
    
    public GuiListener(Main plugin, ReportGui reportGui) {
        this.plugin = plugin;
        this.reportGui = reportGui;
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        
        Player player = (Player) event.getWhoClicked();
        Inventory inventory = event.getClickedInventory();
        
        if (inventory == null) return;
        
        String title = ChatColor.stripColor(inventory.getTitle());
        
        // Главное меню репортов
        String mainTitle = ChatColor.stripColor(plugin.getConfig().getString("gui.title", "Жалобы игроков"));
        if (title.equals(mainTitle)) {
            event.setCancelled(true);
            
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || !clicked.hasItemMeta()) return;
            
            ItemMeta meta = clicked.getItemMeta();
            String displayName = meta.getDisplayName();
            
            // Клик по кнопке очистки
            if (displayName.contains("Очистить закрытые")) {
                if (!player.hasPermission("radexsmp.admin")) {
                    player.sendMessage(colorize(plugin.getConfig().getString("messages.no-permission")));
                    return;
                }
                int cleared = plugin.getReportManager().clearClosedReports();
                player.sendMessage(colorize(plugin.getConfig().getString("messages.reports-cleared")));
                player.sendMessage(colorize("§7Удалено закрытых жалоб: §e" + cleared));
                // Обновляем GUI
                Bukkit.getScheduler().runTask(plugin, () -> reportGui.openReportsMenu(player));
                return;
            }
            
            // Клик по репорту — открываем детали
            if (displayName.contains("Жалоба #")) {
                if (!player.hasPermission("radexsmp.admin")) return;
                
                try {
                    String idStr = displayName.replaceAll(".*?(\\d+).*", "$1");
                    int id = Integer.parseInt(idStr);
                    Report report = plugin.getReportManager().getReport(id);
                    if (report != null) {
                        Bukkit.getScheduler().runTask(plugin, () -> reportGui.openReportDetails(player, report));
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        
        // Меню деталей репорта
        if (title.startsWith("Жалоба #")) {
            event.setCancelled(true);
            
            if (!player.hasPermission("radexsmp.admin")) return;
            
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || !clicked.hasItemMeta()) return;
            
            String displayName = clicked.getItemMeta().getDisplayName();
            
            // Извлекаем ID из заголовка инвентаря
            int reportId;
            try {
                reportId = Integer.parseInt(title.replace("Жалоба #", "").trim());
            } catch (NumberFormatException e) {
                return;
            }
            
            Report report = plugin.getReportManager().getReport(reportId);
            if (report == null) {
                player.closeInventory();
                return;
            }
            
            // Кнопка "Назад"
            if (displayName.contains("Назад")) {
                Bukkit.getScheduler().runTask(plugin, () -> reportGui.openReportsMenu(player));
                return;
            }
            
            // Кнопка "Принять"
            if (displayName.contains("Принять в работу")) {
                if (plugin.getReportManager().acceptReport(reportId, player.getName())) {
                    String message = plugin.getConfig().getString("messages.report-accepted")
                        .replace("{id}", String.valueOf(reportId))
                        .replace("{moderator}", player.getName());
                    broadcastToStaff(message);
                    player.closeInventory();
                    player.sendMessage(colorize("§a✔ Вы приняли жалобу §e#" + reportId));
                } else {
                    player.sendMessage(colorize(plugin.getConfig().getString("messages.report-already-closed")));
                }
                return;
            }
            
            // Кнопка "Закрыть"
            if (displayName.contains("Закрыть жалобу")) {
                if (plugin.getReportManager().closeReport(reportId)) {
                    player.sendMessage(colorize(plugin.getConfig().getString("messages.report-closed")
                        .replace("{id}", String.valueOf(reportId))));
                    
                    // Уведомление репортеру
                    Player reporter = Bukkit.getPlayerExact(report.getReporter());
                    if (reporter != null && reporter.isOnline()) {
                        reporter.sendMessage(colorize(
                            plugin.getConfig().getString("messages.prefix") + 
                            "§aВаша жалоба §e#" + reportId + " §aбыла рассмотрена и закрыта."
                        ));
                    }
                    player.closeInventory();
                } else {
                    player.sendMessage(colorize(plugin.getConfig().getString("messages.report-already-closed")));
                }
                return;
            }
            
            // Телепорт к репортеру
            if (displayName.contains("Телепорт к репортеру")) {
                Player target = Bukkit.getPlayerExact(report.getReporter());
                if (target != null && target.isOnline()) {
                    player.teleport(target.getLocation());
                    player.sendMessage(colorize("§aТелепортация к §e" + report.getReporter()));
                    player.closeInventory();
                } else {
                    player.sendMessage(colorize("§cИгрок вышел с сервера!"));
                }
                return;
            }
            
            // Телепорт к нарушителю
            if (displayName.contains("Телепорт к нарушителю")) {
                Player target = Bukkit.getPlayerExact(report.getTarget());
                if (target != null && target.isOnline()) {
                    player.teleport(target.getLocation());
                    player.sendMessage(colorize("§aТелепортация к §e" + report.getTarget()));
                    player.closeInventory();
                } else {
                    player.sendMessage(colorize("§cИгрок вышел с сервера!"));
                }
                return;
            }
        }
    }
    
    private void broadcastToStaff(String message) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.hasPermission("radexsmp.admin")) {
                p.sendMessage(colorize(message));
            }
        }
    }
    
    private String colorize(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }
}
