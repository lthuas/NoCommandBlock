package com.example.nocommandblock;

import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.Listener;
import cn.nukkit.event.level.LevelLoadEvent;
import cn.nukkit.event.player.PlayerCommandPreprocessEvent;
import cn.nukkit.event.server.ServerCommandEvent;
import cn.nukkit.level.GameRule;
import cn.nukkit.level.Level;
import cn.nukkit.plugin.PluginBase;

public class NoCommandBlockPlugin extends PluginBase implements Listener {

    private static final int ENFORCE_INTERVAL_TICKS = 200;
    private int taskId = -1;
    private boolean showCoordinatesEnabled = false;

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        this.getServer().getPluginManager().registerEvents(this, this);
        applyConfig();
        this.getLogger().info("NoCommandBlock enabled - command blocks are force-disabled on ALL worlds.");
    }

    @Override
    public void onDisable() {
        stopPeriodicTask();
        this.getLogger().info("NoCommandBlock disabled.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            this.reloadConfig();
            applyConfig();
            sender.sendMessage("§aNoCommandBlock config reloaded.");
            this.getLogger().info("Config reloaded by " + sender.getName());
            return true;
        }
        sender.sendMessage("§eUsage: /ncb reload");
        return true;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLevelLoad(LevelLoadEvent event) {
        Level level = event.getLevel();
        setGameruleDisabled(level, true);
        enforceShowCoordinates(level, true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        String msg = event.getMessage();
        if (isGameruleCommandBlocks(msg)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cCommand blocks are permanently disabled on this server.");
        } else if (showCoordinatesEnabled && isGameruleShowCoordinates(msg)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cShow coordinates gamerule is locked on this server.");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onServerCommand(ServerCommandEvent event) {
        String msg = event.getCommand();
        if (isGameruleCommandBlocks(msg)) {
            event.setCancelled(true);
            event.getSender().sendMessage("§cCommand blocks are permanently disabled on this server.");
        } else if (showCoordinatesEnabled && isGameruleShowCoordinates(msg)) {
            event.setCancelled(true);
            event.getSender().sendMessage("§cShow coordinates gamerule is locked on this server.");
        }
    }

    private void applyConfig() {
        boolean periodicScan = this.getConfig().getBoolean("periodic-scan", true);
        showCoordinatesEnabled = this.getConfig().getBoolean("auto-show-coordinates", false);

        for (Level level : this.getServer().getLevels().values()) {
            setGameruleDisabled(level, true);
            enforceShowCoordinates(level, true);
        }

        stopPeriodicTask();
        if (periodicScan) {
            this.taskId = this.getServer().getScheduler().scheduleDelayedRepeatingTask(this, new Runnable() {
                @Override
                public void run() {
                    for (Level level : getServer().getLevels().values()) {
                        setGameruleDisabled(level, false);
                        enforceShowCoordinates(level, false);
                    }
                }
            }, ENFORCE_INTERVAL_TICKS, ENFORCE_INTERVAL_TICKS).getTaskId();
            this.getLogger().info("Periodic scan enabled (every " + (ENFORCE_INTERVAL_TICKS / 20) + "s)");
        } else {
            this.getLogger().info("Periodic scan disabled (config: periodic-scan: false)");
        }

        if (showCoordinatesEnabled) {
            this.getLogger().info("Auto show-coordinates enabled.");
        }
    }

    private void stopPeriodicTask() {
        if (taskId >= 0) {
            this.getServer().getScheduler().cancelTask(taskId);
            taskId = -1;
        }
    }

    private void setGameruleDisabled(Level level, boolean notify) {
        if (level.getGameRules().getBoolean(GameRule.COMMAND_BLOCKS_ENABLED)) {
            level.getGameRules().setGameRule(GameRule.COMMAND_BLOCKS_ENABLED, false);
            if (notify) {
                this.getLogger().info("Disabled command blocks in world: " + level.getName());
            }
        }
    }

    private void enforceShowCoordinates(Level level, boolean notify) {
        if (!showCoordinatesEnabled) return;
        if (!level.getGameRules().getBoolean(GameRule.SHOW_COORDINATES)) {
            level.getGameRules().setGameRule(GameRule.SHOW_COORDINATES, true);
            if (notify) {
                this.getLogger().info("Enabled show-coordinates in world: " + level.getName());
            }
        }
    }

    private boolean isGameruleCommandBlocks(String message) {
        if (message == null) return false;
        String lower = message.toLowerCase().trim();
        if (!lower.startsWith("/")) {
            lower = "/" + lower;
        }
        String[] parts = lower.split("\\s+");
        if (parts.length < 3) return false;
        return parts[0].equals("/gamerule") && parts[1].equals("commandblocksenabled");
    }

    private boolean isGameruleShowCoordinates(String message) {
        if (message == null) return false;
        String lower = message.toLowerCase().trim();
        if (!lower.startsWith("/")) {
            lower = "/" + lower;
        }
        String[] parts = lower.split("\\s+");
        if (parts.length < 3) return false;
        if (!parts[0].equals("/gamerule")) return false;
        String rule = parts[1].replaceAll("[^a-z]", "");
        return rule.equals("showcoordinates");
    }
}
