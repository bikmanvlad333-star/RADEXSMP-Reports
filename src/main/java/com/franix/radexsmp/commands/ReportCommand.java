package com.franix.radexsmp.commands;

import com.franix.radexsmp.Main;
import com.franix.radexsmp.models.Report;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * Обработчик команды /report и /reports
 */
public class ReportCommand implements CommandExecutor, TabCompleter {
    
    private final Main plugin;
    
    public ReportCommand(Main plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // /reports — список репортов
        if (command.getName().equalsIgnoreCase("reports")) {
            return handleReportsList(sender);
        }
        
        // /report без аргументов — помощь
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        // Подкоманды для модераторов
        switch (subCommand) {
            case "accept":
                return handleAccept(sender, args);
            case "close":
                return handleClose(sender, args);
            case "clear":
                return handleClear(sender);
            case "list":
                return handleReportsList(sender);
            default:
                // /report <игрок> <причина>
                return handleReport(sender, args);
        }
    }
    
    /**
     * Отправка репорта: /report <игрок> <причина>
     */
    private boolean handleReport(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendMessage(sender, "player-only");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (!player.hasPermission("radexsmp.report")) {
            sendMessage(sender, "no-permission");
            return true;
        }
        
        if (args.length < 2) {
            sendMessage(sender, "report-usage");
            return true;
        }
        
        String targetName = args[0];
        String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        
        // Проверка на себя
        if (targetName.equalsIgnoreCase(player.getName())) {
            sendMessage(sender, "report-self");
            return true;
        }
        
        // Проверка, что игрок онлайн
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            sendMessage(sender, "report-offline", "{player}", targetName);
            return true;
        }
        
        // Проверка длины причины
        int minLength = plugin.getConfig().getInt("min-reason-length", 10);
        if (reason.length() < minLength) {
            sendMessage(sender, "report-reason-short", "{min}", String.valueOf(minLength));
            return true;
        }
        
        // Проверка кулдауна
        if (plugin.getReportManager().isOnCooldown(player.getUniqueId())) {
            long remaining = plugin.getReportManager().getRemainingCooldown(player.getUniqueId());
            sendMessage(sender, "report-cooldown", "{time}", String.valueOf(remaining));
            return true;
        }
        
        // Создание репорта
        Report report = plugin.getReportManager().createReport(
            player.getName(), target.getName(), reason
        );
        plugin.getReportManager().setCooldown(player.getUniqueId());
        
        // Подтверждение репортеру
        sendMessage(sender, "report-sent", "{id}", String.valueOf(report.getId()));
        
        // Уведомление модераторам
        notifyModerators(report);
        
        return true;
    }
    
    /**
     * Принятие репорта: /report accept <id>
     */
    private boolean handleAccept(CommandSender sender, String[] args) {
        if (!sender.hasPermission("radexsmp.admin")) {
            sendMessage(sender, "no-permission");
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage(colorize("&7Использование: &e/report accept <id>"));
            return true;
        }
        
        int id;
        try {
            id = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(colorize("&cID должен быть числом!"));
            return true;
        }
        
        Report report = plugin.getReportManager().getReport(id);
        if (report == null) {
            sendMessage(sender, "report-not-found", "{id}", String.valueOf(id));
            return true;
        }
        
        if (report.getStatus() == Report.Status.CLOSED) {
            sendMessage(sender, "report-already-closed");
            return true;
        }
        
        if (!plugin.getReportManager().acceptReport(id, sender.getName())) {
            sendMessage(sender, "report-not-found", "{id}", String.valueOf(id));
            return true;
        }
        
        // Уведомление всем модераторам
        String message = plugin.getConfig().getString("messages.report-accepted")
            .replace("{id}", String.valueOf(id))
            .replace("{moderator}", sender.getName());
        broadcastToStaff(message);
        
        return true;
    }
    
    /**
     * Закрытие репорта: /report close <id>
     */
    private boolean handleClose(CommandSender sender, String[] args) {
        if (!sender.hasPermission("radexsmp.admin")) {
            sendMessage(sender, "no-permission");
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage(colorize("&7Использование: &e/report close <id>"));
            return true;
        }
        
        int id;
        try {
            id = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(colorize("&cID должен быть числом!"));
            return true;
        }
        
        Report report = plugin.getReportManager().getReport(id);
        if (report == null) {
            sendMessage(sender, "report-not-found", "{id}", String.valueOf(id));
            return true;
        }
        
        if (!plugin.getReportManager().closeReport(id)) {
            sendMessage(sender, "report-already-closed");
            return true;
        }
        
        sendMessage(sender, "report-closed", "{id}", String.valueOf(id));
        
        // Уведомление репортеру, если он онлайн
        Player reporter = Bukkit.getPlayerExact(report.getReporter());
        if (reporter != null && reporter.isOnline()) {
            reporter.sendMessage(colorize(
                plugin.getConfig().getString("messages.prefix") + 
                "&aВаша жалоба &e#" + id + " &aбыла рассмотрена и закрыта."
            ));
        }
        
        return true;
    }
    
    /**
     * Очистка закрытых репортов: /report clear
     */
    private boolean handleClear(CommandSender sender) {
        if (!sender.hasPermission("radexsmp.admin")) {
            sendMessage(sender, "no-permission");
            return true;
        }
        
        int cleared = plugin.getReportManager().clearClosedReports();
        sendMessage(sender, "reports-cleared");
        sender.sendMessage(colorize("&7Удалено закрытых жалоб: &e" + cleared));
        
        return true;
    }
    
    /**
     * Список репортов: /reports или /report list
     */
    private boolean handleReportsList(CommandSender sender) {
        if (!sender.hasPermission("radexsmp.admin")) {
            sendMessage(sender, "no-permission");
            return true;
        }
        
        List<Report> openReports = plugin.getReportManager().getOpenReports();
        
        if (openReports.isEmpty()) {
            sendMessage(sender, "no-reports");
            return true;
        }
        
        int maxDisplay = plugin.getConfig().getInt("max-reports-display", 10);
        
        sender.sendMessage(colorize("&c&l=== ЖАЛОБЫ (" + openReports.size() + " активных) ==="));
        
        openReports.stream().limit(maxDisplay).forEach(report -> {
            String statusColor = switch (report.getStatus()) {
                case OPEN -> "&a";
                case IN_PROGRESS -> "&e";
                case CLOSED -> "&c";
            };
            
            sender.sendMessage(colorize(
                "&7#" + report.getId() + " " + statusColor + "[" + report.getStatus() + "] " +
                "&f" + report.getReporter() + " &7→ &f" + report.getTarget()
            ));
            sender.sendMessage(colorize(
                "  &7Причина: &f" + report.getReason()
            ));
            sender.sendMessage(colorize(
                "  &7Время: &f" + report.getFormattedTime() +
                (report.getModerator() != null ? " &7| Модератор: &e" + report.getModerator() : "")
            ));
        });
        
        if (openReports.size() > maxDisplay) {
            sender.sendMessage(colorize("&7... и ещё &e" + (openReports.size() - maxDisplay) + " &7жалоб"));
        }
        
        return true;
    }
    
    /**
     * Уведомление модераторов о новом репорте
     */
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
    
    /**
     * Рассылка сообщения всем модераторам
     */
    private void broadcastToStaff(String message) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission("radexsmp.admin")) {
                player.sendMessage(colorize(message));
            }
        }
    }
    
    /**
     * Отправка сообщения из конфига
     */
    private void sendMessage(CommandSender sender, String key, String... placeholders) {
        String message = plugin.getConfig().getString("messages." + key, "&cСообщение не найдено: " + key);
        
        for (int i = 0; i < placeholders.length - 1; i += 2) {
            message = message.replace(placeholders[i], placeholders[i + 1]);
        }
        
        sender.sendMessage(colorize(message));
    }
    
    /**
     * Преобразование цветовых кодов
     */
    private String colorize(String message) {
        String prefix = plugin.getConfig().getString("messages.prefix", "&8[&cRADEXSMP&8] &7");
        if (!message.contains("\n") && !message.contains("===")) {
            message = prefix + message;
        }
        return LegacyComponentSerializer.legacyAmpersand()
            .serialize(
                LegacyComponentSerializer.legacyAmpersand().deserialize(message)
            );
    }
    
    /**
     * Отправка помощи
     */
    private void sendHelp(CommandSender sender) {
        sender.sendMessage(colorize("&c&l=== RADEXSMP — Система репортов ==="));
        sender.sendMessage(colorize("&e/report <игрок> <причина> &7— отправить жалобу"));
        
        if (sender.hasPermission("radexsmp.admin")) {
            sender.sendMessage(colorize("&e/reports &7— список активных жалоб"));
            sender.sendMessage(colorize("&e/report accept <id> &7— принять жалобу"));
            sender.sendMessage(colorize("&e/report close <id> &7— закрыть жалобу"));
            sender.sendMessage(colorize("&e/report clear &7— очистить закрытые"));
        }
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("reports")) {
            return List.of();
        }
        
        if (args.length == 1) {
            if (sender.hasPermission("radexsmp.admin")) {
                return Stream.of("accept", "close", "clear", "list")
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .toList();
            }
            // Подсказка игроков
            return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase()))
                .toList();
        }
        
        return List.of();
    }
}
