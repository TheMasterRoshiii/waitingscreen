package com.me.master.waitingScreenPlugin.command;

import com.me.master.waitingScreenPlugin.WaitingScreenPlugin;
import com.me.master.waitingScreenPlugin.WaitingStateManager;
import com.mojang.brigadier.arguments.*;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

@SuppressWarnings("UnstableApiUsage")
@UtilityClass
public class WaitingScreenCommands {

    public static void register(WaitingScreenPlugin plugin, WaitingStateManager manager) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var reg = event.registrar();
            reg.register(Commands.literal("waitingscreen")
                    .requires(s -> s.getSender().isOp() || s.getSender().hasPermission(WaitingStateManager.ADMIN_PERMISSION))

                    .then(Commands.literal("start")
                            .executes(c -> { manager.startWaiting(); c.getSource().getSender().sendMessage("§aWaiting started"); return 1; })
                            .then(Commands.argument("players", IntegerArgumentType.integer(0, 999))
                                    .executes(c -> {
                                        int n = IntegerArgumentType.getInteger(c, "players");
                                        manager.startWaiting(n);
                                        c.getSource().getSender().sendMessage("§aWaiting started (" + n + " players)");
                                        return 1;
                                    })))

                    .then(Commands.literal("stop")
                            .executes(c -> { manager.stopWaiting(); c.getSource().getSender().sendMessage("§aWaiting stopped"); return 1; }))

                    .then(Commands.literal("playerscount")
                            .then(Commands.argument("count", IntegerArgumentType.integer(0, 999))
                                    .executes(c -> {
                                        int n = IntegerArgumentType.getInteger(c, "count");
                                        manager.setRequiredPlayers(n);
                                        c.getSource().getSender().sendMessage("§aPlayer count: " + n);
                                        return 1;
                                    })))

                    .then(Commands.literal("whitelistmode")
                            .then(Commands.argument("enabled", BoolArgumentType.bool())
                                    .executes(c -> {
                                        boolean b = BoolArgumentType.getBool(c, "enabled");
                                        manager.setWhitelistMode(b);
                                        c.getSource().getSender().sendMessage("§aWhitelist mode " + (b ? "enabled" : "disabled"));
                                        return 1;
                                    })))

                    .then(Commands.literal("missingnames")
                            .then(Commands.literal("showatmost")
                                    .then(Commands.argument("value", IntegerArgumentType.integer(0, 999))
                                            .executes(c -> {
                                                int v = IntegerArgumentType.getInteger(c, "value");
                                                manager.setShowNamesWhenMissingAtMost(v);
                                                c.getSource().getSender().sendMessage("§aShow when missing <= " + v);
                                                return 1;
                                            })))
                            .then(Commands.literal("max")
                                    .then(Commands.argument("value", IntegerArgumentType.integer(0, 999))
                                            .executes(c -> {
                                                int v = IntegerArgumentType.getInteger(c, "value");
                                                manager.setMaxNamesToShow(v);
                                                c.getSource().getSender().sendMessage("§aMax names: " + v);
                                                return 1;
                                            }))))

                    .then(Commands.literal("ui")
                            .then(Commands.literal("text")
                                    .then(Commands.argument("value", StringArgumentType.greedyString())
                                            .executes(c -> {
                                                manager.setWaitingText(StringArgumentType.getString(c, "value"));
                                                c.getSource().getSender().sendMessage("§aText updated");
                                                return 1;
                                            })))
                            .then(Commands.literal("color")
                                    .then(Commands.argument("value", StringArgumentType.string())
                                            .executes(c -> {
                                                manager.setWaitingTextColor(ColorParser.parse(StringArgumentType.getString(c, "value")));
                                                c.getSource().getSender().sendMessage("§aColor updated");
                                                return 1;
                                            })))
                            .then(Commands.literal("scale")
                                    .then(Commands.argument("value", FloatArgumentType.floatArg(0.05f, 20.0f))
                                            .executes(c -> {
                                                manager.setWaitingTextScale(FloatArgumentType.getFloat(c, "value"));
                                                c.getSource().getSender().sendMessage("§aScale updated");
                                                return 1;
                                            })))
                            .then(Commands.literal("pos")
                                    .then(Commands.literal("waitingtext")
                                            .then(Commands.argument("x", IntegerArgumentType.integer(-10000, 10000))
                                                    .then(Commands.argument("y", IntegerArgumentType.integer(-10000, 10000))
                                                            .executes(c -> {
                                                                manager.setWaitingTextPosition(IntegerArgumentType.getInteger(c, "x"), IntegerArgumentType.getInteger(c, "y"));
                                                                c.getSource().getSender().sendMessage("§aPosition updated");
                                                                return 1;
                                                            }))))
                                    .then(Commands.literal("playercount")
                                            .then(Commands.argument("x", IntegerArgumentType.integer(-10000, 10000))
                                                    .then(Commands.argument("y", IntegerArgumentType.integer(-10000, 10000))
                                                            .executes(c -> {
                                                                manager.setPlayerCountPosition(IntegerArgumentType.getInteger(c, "x"), IntegerArgumentType.getInteger(c, "y"));
                                                                c.getSource().getSender().sendMessage("§aPosition updated");
                                                                return 1;
                                                            }))))
                                    .then(Commands.literal("missing")
                                            .then(Commands.argument("x", IntegerArgumentType.integer(-10000, 10000))
                                                    .then(Commands.argument("y", IntegerArgumentType.integer(-10000, 10000))
                                                            .executes(c -> {
                                                                manager.setMissingTextPosition(IntegerArgumentType.getInteger(c, "x"), IntegerArgumentType.getInteger(c, "y"));
                                                                c.getSource().getSender().sendMessage("§aPosition updated");
                                                                return 1;
                                                            }))))
                                    .then(Commands.literal("esc")
                                            .then(Commands.argument("x", IntegerArgumentType.integer(-10000, 10000))
                                                    .then(Commands.argument("y", IntegerArgumentType.integer(-10000, 10000))
                                                            .executes(c -> {
                                                                manager.setEscTextPosition(IntegerArgumentType.getInteger(c, "x"), IntegerArgumentType.getInteger(c, "y"));
                                                                c.getSource().getSender().sendMessage("§aPosition updated");
                                                                return 1;
                                                            }))))))

                    .then(Commands.literal("playercountcolor")
                            .then(Commands.argument("current", StringArgumentType.string())
                                    .then(Commands.argument("required", StringArgumentType.string())
                                            .executes(c -> {
                                                manager.setPlayerCountColors(
                                                        ColorParser.parse(StringArgumentType.getString(c, "current")),
                                                        ColorParser.parse(StringArgumentType.getString(c, "required")));
                                                c.getSource().getSender().sendMessage("§aColors updated");
                                                return 1;
                                            }))))

                    .then(Commands.literal("allowesc")
                            .then(Commands.argument("enabled", BoolArgumentType.bool())
                                    .executes(c -> {
                                        boolean b = BoolArgumentType.getBool(c, "enabled");
                                        manager.setAllowEscMenu(b);
                                        c.getSource().getSender().sendMessage("§aESC " + (b ? "enabled" : "disabled"));
                                        return 1;
                                    })))

                    .then(Commands.literal("blockchat")
                            .then(Commands.argument("enabled", BoolArgumentType.bool())
                                    .executes(c -> {
                                        boolean b = BoolArgumentType.getBool(c, "enabled");
                                        manager.setBlockChat(b);
                                        c.getSource().getSender().sendMessage("§aBlockchat " + (b ? "enabled" : "disabled"));
                                        return 1;
                                    })))

                    .then(Commands.literal("protect")
                            .then(Commands.argument("enabled", BoolArgumentType.bool())
                                    .executes(c -> {
                                        boolean b = BoolArgumentType.getBool(c, "enabled");
                                        manager.setProtectPlayers(b);
                                        c.getSource().getSender().sendMessage("§aProtect " + (b ? "enabled" : "disabled"));
                                        return 1;
                                    })))

                    .then(Commands.literal("blockinteractions")
                            .then(Commands.argument("enabled", BoolArgumentType.bool())
                                    .executes(c -> {
                                        boolean b = BoolArgumentType.getBool(c, "enabled");
                                        manager.setBlockInteractions(b);
                                        c.getSource().getSender().sendMessage("§aBlock interactions " + (b ? "enabled" : "disabled"));
                                        return 1;
                                    })))

                    .then(Commands.literal("freezehunger")
                            .then(Commands.argument("enabled", BoolArgumentType.bool())
                                    .executes(c -> {
                                        boolean b = BoolArgumentType.getBool(c, "enabled");
                                        manager.setFreezeHunger(b);
                                        c.getSource().getSender().sendMessage("§aFreeze hunger " + (b ? "enabled" : "disabled"));
                                        return 1;
                                    })))

                    .then(Commands.literal("setscreen")
                            .then(Commands.argument("screen", StringArgumentType.string())
                                    .executes(c -> {
                                        String name = StringArgumentType.getString(c, "screen");
                                        if (manager.changeScreen(name)) {
                                            c.getSource().getSender().sendMessage("§aChanged to: " + name);
                                        } else {
                                            c.getSource().getSender().sendMessage("§cScreen not found: " + name);
                                        }
                                        return 1;
                                    })))

                    .then(Commands.literal("listscreens")
                            .executes(c -> {
                                c.getSource().getSender().sendMessage("§eAvailable screens:");
                                for (String s : manager.getAvailableScreens())
                                    c.getSource().getSender().sendMessage("§7- " + s);
                                return 1;
                            }))

                    .then(Commands.literal("reload")
                            .executes(c -> { manager.reloadScreens(); c.getSource().getSender().sendMessage("§aReloaded"); return 1; }))

                    .then(Commands.literal("exempt")
                            .then(Commands.literal("add")
                                    .then(Commands.argument("player", StringArgumentType.word())
                                            .executes(c -> {
                                                Player p = Bukkit.getPlayerExact(StringArgumentType.getString(c, "player"));
                                                if (p == null) { c.getSource().getSender().sendMessage("§cPlayer not found"); return 0; }
                                                manager.addExemptPlayer(p.getUniqueId());
                                                c.getSource().getSender().sendMessage("§aAdded " + p.getName());
                                                return 1;
                                            })))
                            .then(Commands.literal("remove")
                                    .then(Commands.argument("player", StringArgumentType.word())
                                            .executes(c -> {
                                                Player p = Bukkit.getPlayerExact(StringArgumentType.getString(c, "player"));
                                                if (p == null) { c.getSource().getSender().sendMessage("§cPlayer not found"); return 0; }
                                                manager.removeExemptPlayer(p.getUniqueId());
                                                c.getSource().getSender().sendMessage("§aRemoved " + p.getName());
                                                return 1;
                                            })))
                            .then(Commands.literal("list")
                                    .executes(c -> {
                                        c.getSource().getSender().sendMessage("§eExempt players:");
                                        manager.getExemptPlayers().forEach(id -> c.getSource().getSender().sendMessage("§7" + id));
                                        return 1;
                                    }))
                            .then(Commands.literal("clear")
                                    .executes(c -> { manager.clearExemptPlayers(); c.getSource().getSender().sendMessage("§aCleared"); return 1; })))

                    .then(Commands.literal("status")
                            .executes(c -> {
                                var s = c.getSource().getSender();
                                s.sendMessage("§e=== Waiting Screen Status ===");
                                s.sendMessage("§eActive: " + manager.isWaitingActive());
                                s.sendMessage("§ePlayers: " + manager.getCurrentPlayers() + "/" + manager.getEffectiveRequired() + " (configured " + manager.getRequiredPlayers() + ")");
                                s.sendMessage("§eWhitelist: " + manager.isWhitelistMode());
                                s.sendMessage("§eScreen: " + manager.getCurrentScreen());
                                s.sendMessage("§eESC: " + manager.isAllowEscMenu());
                                s.sendMessage("§eBlockChat: " + manager.isBlockChat());
                                s.sendMessage("§eProtect: " + manager.isProtectPlayers());
                                s.sendMessage("§eBlockInteractions: " + manager.isBlockInteractions());
                                s.sendMessage("§eFreezeHunger: " + manager.isFreezeHunger());
                                s.sendMessage("§eText: " + manager.getWaitingText());
                                s.sendMessage("§eScale: " + manager.getWaitingTextScale());
                                return 1;
                            }))
                    .build());
        });
    }
}