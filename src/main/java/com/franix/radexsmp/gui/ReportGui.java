package com.franix.radexsmp.gui;

import com.franix.radexsmp.Main;
import com.franix.radexsmp.models.Report;
import com.franix.radexsmp.models.Report.Status;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Создание GUI для просмотра и управления репортами
 */
public class ReportGui {
    
    private final Main plugin;
    
    public ReportGui(Main plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Открыть главное меню со списком репортов
     */
    public void openReportsMenu(Player player) {
        List<Report> reports = plugin.getReportManager().getOpenReports();
        
        // Размер инвентаря (кратно 9, макс 54)
        int size = Math.min(54, ((reports.size() / 9) + 1) * 9);
        if (size < 9) size = 9;
        
        String title = plugin.getConfig().getString("gui.title", "§c§lЖалобы игроков");
        Inventory gui = Bukkit.createInventory(null, size, title);
        
        // Заполняем репортами
        int slot = 0;
        for (Report report : reports) {
            if (slot >= size) break;
            gui.setItem(slot, createReportItem(report));
            slot++;
        }
        
        // Кнопка очистки закрытых (если есть)
        int closedCount = (int) plugin.getReportManager().getAllReports().stream()
            .filter(r -> r.getStatus() == Status.CLOSED)
            .count();
        
        if (closedCount > 0) {
            ItemStack clearBtn = new ItemStack(Material.BARRIER);
            ItemMeta meta = clearBtn.getItemMeta();
            meta.setDisplayName("§c§lОчистить закрытые");
            List<String> lore = new ArrayList<>();
            lore.add("§7Удалит §e" + closedCount + " §7закрытых жалоб");
            lore.add("");
            lore.add("§e§lКЛИК §7для очистки");
            meta.setLore(lore);
            clearBtn.setItemMeta(meta);
            gui.setItem(size - 1, clearBtn);
        }
        
        // Информационная панель
        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.setDisplayName("§6§lСтатистика");
        List<String> infoLore = new ArrayList<>();
        infoLore.add("§7Открытых: §a" + countByStatus(reports, Status.OPEN));
        infoLore.add("§7В работе: §e" + countByStatus(reports, Status.IN_PROGRESS));
        infoLore.add("§7Всего: §f" + reports.size());
        infoMeta.setLore(infoLore);
        info.setItemMeta(infoMeta);
        gui.setItem(size - 5, info);
        
        player.openInventory(gui);
    }
    
    /**
     * Открыть меню конкретной жалобы
     */
    public void openReportDetails(Player player, Report report) {
        String title = plugin.getConfig().getString("gui.report-title", "§8Жалоба #{id}")
            .replace("{id}", String.valueOf(report.getId()));
        
        Inventory gui = Bukkit.createInventory(null, 27, title);
        
        // Информация о жалобе (центр)
        ItemStack info = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta meta = info.getItemMeta();
        meta.setDisplayName("§e§lЖалоба #" + report.getId());
        
        List<String> lore = new ArrayList<>();
        lore.add("§7");
        lore.add("§7Репортер: §f" + report.getReporter());
        lore.add("§7Нарушитель: §f" + report.getTarget());
        lore.add("§7");
        lore.add("§7Причина:");
        lore.add("§f" + report.getReason());
        lore.add("§7");
        lore.add("§7Время: §f" + report.getFormattedTime());
        lore.add("§7Статус: " + getStatusColor(report.getStatus()) + report.getStatus());
        if (report.getModerator() != null) {
            lore.add("§7Модератор: §e" + report.getModerator());
        }
        meta.setLore(lore);
        info.setItemMeta(meta);
        gui.setItem(13, info);
        
        // Кнопка "Принять" (если не закрыта)
        if (report.getStatus() != Status.CLOSED) {
            ItemStack acceptBtn = new ItemStack(Material.LIME_DYE);
            ItemMeta acceptMeta = acceptBtn.getItemMeta();
            acceptMeta.setDisplayName("§a§lПринять в работу");
            List<String> acceptLore = new ArrayList<>();
            acceptLore.add("§7Взять жалобу в обработку");
            acceptLore.add("");
            acceptLore.add("§e§lКЛИК §7для принятия");
            acceptMeta.setLore(acceptLore);
            acceptBtn.setItemMeta(acceptMeta);
            gui.setItem(11, acceptBtn);
            
            // Кнопка "Закрыть"
            ItemStack closeBtn = new ItemStack(Material.RED_DYE);
            ItemMeta closeMeta = closeBtn.getItemMeta();
            closeMeta.setDisplayName("§c§lЗакрыть жалобу");
            List<String> closeLore = new ArrayList<>();
            closeLore.add("§7Завершить рассмотрение");
            closeLore.add("");
            closeLore.add("§e§lКЛИК §7для закрытия");
            closeMeta.setLore(closeLore);
            closeBtn.setItemMeta(closeMeta);
            gui.setItem(15, closeBtn);
        } else {
            // Жалоба закрыта — показываем инфо
            ItemStack closed = new ItemStack(Material.GRAY_DYE);
            ItemMeta closedMeta = closed.getItemMeta();
            closedMeta.setDisplayName("§7§lЖалоба закрыта");
            closed.setItemMeta(closedMeta);
            gui.setItem(11, closed);
            gui.setItem(15, closed);
        }
        
        // Кнопка "Назад"
        ItemStack backBtn = new ItemStack(Material.ARROW);
        ItemMeta backMeta = backBtn.getItemMeta();
        backMeta.setDisplayName("§c§l← Назад");
        List<String> backLore = new ArrayList<>();
        backLore.add("§7Вернуться к списку жалоб");
        backMeta.setLore(backLore);
        backBtn.setItemMeta(backMeta);
        gui.setItem(22, backBtn);
        
        // Телепорт к репортеру (если онлайн)
        Player reporter = Bukkit.getPlayerExact(report.getReporter());
        if (reporter != null && reporter.isOnline()) {
            ItemStack tpReporter = new ItemStack(Material.ENDER_PEARL);
            ItemMeta tpMeta = tpReporter.getItemMeta();
            tpMeta.setDisplayName("§d§lТелепорт к репортеру");
            List<String> tpLore = new ArrayList<>();
            tpLore.add("§7Игрок: §f" + report.getReporter());
            tpLore.add("");
            tpLore.add("§e§lКЛИК §7для телепортации");
            tpMeta.setLore(tpLore);
            tpReporter.setItemMeta(tpMeta);
            gui.setItem(3, tpReporter);
        }
        
        // Телепорт к нарушителю (если онлайн)
        Player target = Bukkit.getPlayerExact(report.getTarget());
        if (target != null && target.isOnline()) {
            ItemStack tpTarget = new ItemStack(Material.ENDER_EYE);
            ItemMeta tpMeta = tpTarget.getItemMeta();
            tpMeta.setDisplayName("§5§lТелепорт к нарушителю");
            List<String> tpLore = new ArrayList<>();
            tpLore.add("§7Игрок: §f" + report.getTarget());
            tpLore.add("");
            tpLore.add("§e§lКЛИК §7для телепортации");
            tpMeta.setLore(tpLore);
            tpTarget.setItemMeta(tpMeta);
            gui.setItem(5, tpTarget);
        }
        
        player.openInventory(gui);
    }
    
    /**
     * Создание предмета для репорта в списке
     */
    private ItemStack createReportItem(Report report) {
        String materialName = plugin.getConfig().getString(
            "gui.materials." + report.getStatus().name().toLowerCase().replace("_", "-"),
            "WHITE_WOOL"
        );
        
        Material material;
        try {
            material = Material.valueOf(materialName);
        } catch (IllegalArgumentException e) {
            material = Material.PAPER;
        }
        
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        
        meta.setDisplayName(getStatusColor(report.getStatus()) + "§lЖалоба #" + report.getId());
        
        List<String> lore = new ArrayList<>();
        lore.add("§7");
        lore.add("§7Репортер: §f" + report.getReporter());
        lore.add("§7Нарушитель: §f" + report.getTarget());
        lore.add("§7Статус: " + getStatusColor(report.getStatus()) + report.getStatus());
        lore.add("§7");
        lore.add("§7Причина: §f" + truncate(report.getReason(), 40));
        lore.add("§7");
        lore.add("§e§lКЛИК §7для подробностей");
        
        meta.setLore(lore);
        item.setItemMeta(meta);
        
        return item;
    }
    
    private String getStatusColor(Status status) {
        return switch (status) {
            case OPEN -> "§a";
            case IN_PROGRESS -> "§e";
            case CLOSED -> "§c";
        };
    }
    
    private int countByStatus(List<Report> reports, Status status) {
        return (int) reports.stream().filter(r -> r.getStatus() == status).count();
    }
    
    private String truncate(String text, int maxLength) {
        if (text.length() <= maxLength) return text;
        return text.substring(0, maxLength - 3) + "...";
    }
}
