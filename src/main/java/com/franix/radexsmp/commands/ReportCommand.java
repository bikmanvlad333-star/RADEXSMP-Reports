package com.franix.radexsmp.commands;

import com.franix.radexsmp.Main;
import com.franix.radexsmp.gui.ReportGui;
import com.franix.radexsmp.models.Report;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

public class ReportCommand implements CommandExecutor, TabCompleter {
    
    private final Main plugin;
    private final ReportGui reportGui;
    
    public ReportCommand(Main plugin, ReportGui reportGui) {
        this.plugin = plugin;
        this.reportGui = reportGui;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // /reports — открывает GUI
        if (command.getName().equalsIgnoreCase("reports")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(colorize("§cЭту команду может использовать только игрок!"));
                return true;
            }
            if (!sender.hasPermission("radexsmp.admin")) {
                sender.sendMessage(colorize(plugin.getConfig().getString("messages.no-permission")));
                return true;
            }
            reportGui.openReportsMenu((Player) sender);
            return true;
        }
        
        // /report без аргументов
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "accept":
                return handleAccept(sender, args);
            case "close":
                return handleClose(sender, args);
            case "clear":
                return handleClear(sender);
            case "list":
                return handleReportsList(sender);
            case "gui":
                if (!(sender instanceof Player)) {
                    sender.sendMessage(colorize("§cТолько для игроков!"));
                    return true;
                }
                if (!sender.hasPermission("radexsmp.admin")) {
                    sender.sendMessage(colorize(plugin.getConfig().getString("messages.no-permission")));
                    return true;
                }
                reportGui.openReportsMenu((Player) sender);
                return true;
            default:
                return handleReport(sender, args);
        }
    }
    
    private boolean handleReport(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.player-only")));
            return true;
        }
        
        Player player = (Player) sender;
        
        if (!player.hasPermission("radexsmp.report")) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-usage")));
            return true;
        }
        
        String targetName = args[0];
        String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        
        if (targetName.equalsIgnoreCase(player.getName())) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-self")));
            return true;
        }
        
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-offline")
                .replace("{player}", targetName)));
            return true;
        }
        
        int minLength = plugin.getConfig().getInt("min-reason-length", 10);
        if (reason.length() < minLength) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-reason-short")
                .replace("{min}", String.valueOf(minLength))));
            return true;
        }
        
        if (plugin.getReportManager().isOnCooldown(player.getUniqueId())) {
            long remaining = plugin.getReportManager().getRemainingCooldown(player.getUniqueId());
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-cooldown")
                .replace("{time}", String.valueOf(remaining))));
            return true;
        }
        
        Report report = plugin.getReportManager().createReport(player.getName(), target.getName(), reason);
        plugin.getReportManager().setCooldown(player.getUniqueId());
        
        sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-sent")
            .replace("{id}", String.valueOf(report.getId()))));
        
        notifyModerators(report);
        return true;
    }
    
    private boolean handleAccept(CommandSender sender, String[] args) {
        if (!sender.hasPermission("radexsmp.admin")) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage(colorize("§7Использование: §e/report accept <id>"));
            return true;
        }
        
        int id;
        try {
            id = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(colorize("§cID должен быть числом!"));
            return true;
        }
        
        Report report = plugin.getReportManager().getReport(id);
        if (report == null) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-not-found")
                .replace("{id}", String.valueOf(id))));
            return true;
        }
        
        if (report.getStatus() == Report.Status.CLOSED) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-already-closed")));
            return true;
        }
        
        if (!plugin.getReportManager().acceptReport(id, sender.getName())) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-not-found")
                .replace("{id}", String.valueOf(id))));
            return true;
        }
        
        String message = plugin.getConfig().getString("messages.report-accepted")
            .replace("{id}", String.valueOf(id))
            .replace("{moderator}", sender.getName());
        broadcastToStaff(message);
        
        return true;
    }
    
    private boolean handleClose(CommandSender sender, String[] args) {
        if (!sender.hasPermission("radexsmp.admin")) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage(colorize("§7Использование: §e/report close <id>"));
            return true;
        }
        
        int id;
        try {
            id = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(colorize("§cID должен быть числом!"));
            return true;
        }
        
        Report report = plugin.getReportManager().getReport(id);
        if (report == null) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-not-found")
                .replace("{id}", String.valueOf(id))));
            return true;
        }
        
        if (!plugin.getReportManager().closeReport(id)) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-already-closed")));
            return true;
        }
        
        sender.sendMessage(colorize(plugin.getConfig().getString("messages.report-closed")
            .replace("{id}", String.valueOf(id))));
        
        Player reporter = Bukkit.getPlayerExact(report.getReporter());
        if (reporter != null && reporter.isOnline()) {
            reporter.sendMessage(colorize(
                plugin.getConfig().getString("messages.prefix") + 
                "§aВаша жалоба §e#" + id + " §aбыла рассмотрена и закрыта."
            ));
        }
        
        return true;
    }
    
    private boolean handleClear(CommandSender sender) {
        if (!sender.hasPermission("radexsmp.admin")) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }
        
        int cleared = plugin.getReportManager().clearClosedReports();
        sender.sendMessage(colorize(plugin.getConfig().getString("messages.reports-cleared")));
        sender.sendMessage(colorize("§7Удалено закрытых жалоб: §e" + cleared));
        return true;
    }
    
    private boolean handleReportsList(CommandSender sender) {
        if (!sender.hasPermission("radexsmp.admin")) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }
        
        List<Report> openReports = plugin.getReportManager().getOpenReports();
        
        if (openReports.isEmpty()) {
            sender.sendMessage(colorize(plugin.getConfig().getString("messages.no-reports")));
            return true;
        }
        
        int maxDisplay = plugin.getConfig().getInt("max-reports-display", 10);
        
        sender.sendMessage(colorize("§c§l=== ЖАЛОБЫ (" + openReports.size() + " активных) ==="));
        
        openReports.stream().limit(maxDisplay).forEach(report -> {
            String statusColor = switch (report.getStatus()) {
                case OPEN -> "§a";
                case IN_PROGRESS -> "§e";
                case CLOSED -> "§c";
            };
            
            sender.sendMessage(colorize(
                "§7#" + report.getId() + " " + statusColor + "[" + report.getStatus() + "] " +
                "§f" + report.getReporter() + " §7→ §f" + report.getTarget()
            ));
            sender.sendMessage(colorize("  §7Причина: §f" + report.getReason()));
            sender.sendMessage(colorize(
                "  §7Время: §f" + report.getFormattedTime() +
                (report.getModerator() != null ? " §7| Модератор: §e" + report.getModerator() : "")
            ));
        });
        
        if (openReports.size() > maxDisplay) {
            sender.sendMessage(colorize("§7... и ещё §e" + (openReports.size() - maxDisplay) + " §7жалоб"));
        }
        
        return true;
    }
    
    private void notifyModerators(Report report) {
        String message = plugin.getConfig().getString("messages.notify-new-report")
            .replace("{id}", String.valueOf(report.getId()))
            .replace("{reporter}", report.getReporter())
            .replace("{target}", report.getTarget())
            .replace("{reason}", report.getReason());
        
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission("radexsmp.notify")) {
                player.sendMessage(colorize(message));
            }
        }
    }
    
    private void broadcastToStaff(String message) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission("radexsmp.admin")) {
                player.sendMessage(colorize(message));
            }
        }
    }
    
    private void sendHelp(CommandSender sender) {
        sender.sendMessage(colorize("§c§l=== RADEXSMP — Система репортов ==="));
        sender.sendMessage(colorize("§e/report <игрок> <причина> §7— отправить жалобу"));
        
        if (sender.hasPermission("radexsmp.admin")) {
            sender.sendMessage(colorize("§e/reports §7— открыть GUI с жалобами"));
            sender.sendMessage(colorize("§e/report accept <id> §7— принять жалобу"));
            sender.sendMessage(colorize("§e/report close <id> §7— закрыть жалобу"));
            sender.sendMessage(colorize("§e/report clear §7— очистить закрытые"));
            sender.sendMessage(colorize("§e/report list §7— текстовый список"));
        }
    }
    
    private String colorize(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("reports")) return List.of();
        
        if (args.length == 1) {
            if (sender.hasPermission("radexsmp.admin")) {
                return Stream.of("accept", "close", "clear", "list", "gui")
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .toList();
            }
            return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase()))
                .toList();
        }
        
        return List.of();
    }
}
