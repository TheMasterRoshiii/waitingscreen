package com.me.master.waitingscreen.command;

import com.me.master.waitingscreen.Waitingscreen;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public class WaitingScreenCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("waitingscreen")
                .requires(s -> s.hasPermission(2))

                .then(Commands.literal("start")
                        .executes(c -> {
                            Waitingscreen.getInstance().startWaiting(4);
                            c.getSource().sendSuccess(() -> Component.literal("§aWaiting started (4 players required)"), true);
                            return 1;
                        })
                        .then(Commands.argument("players", IntegerArgumentType.integer(0, 999))
                                .executes(c -> {
                                    int players = IntegerArgumentType.getInteger(c, "players");
                                    Waitingscreen.getInstance().startWaiting(players);
                                    if (players == 0) {
                                        c.getSource().sendSuccess(() -> Component.literal("§aWaiting started (manual mode - use /waitingscreen stop)"), true);
                                    } else {
                                        c.getSource().sendSuccess(() -> Component.literal("§aWaiting started (" + players + " players required)"), true);
                                    }
                                    return 1;
                                })))

                .then(Commands.literal("stop")
                        .executes(c -> {
                            Waitingscreen.getInstance().stopWaiting();
                            c.getSource().sendSuccess(() -> Component.literal("§aWaiting stopped"), true);
                            return 1;
                        }))

                .then(Commands.literal("playerscount")
                        .then(Commands.argument("count", IntegerArgumentType.integer(0, 999))
                                .executes(c -> {
                                    int count = IntegerArgumentType.getInteger(c, "count");
                                    Waitingscreen.getInstance().setRequiredPlayers(count);
                                    if (count == 0) {
                                        c.getSource().sendSuccess(() -> Component.literal("§aPlayer count set to: " + count + " (manual mode)"), true);
                                    } else {
                                        c.getSource().sendSuccess(() -> Component.literal("§aPlayer count set to: " + count), true);
                                    }
                                    return 1;
                                })))

                .then(Commands.literal("whitelistmode")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(c -> {
                                    boolean enabled = BoolArgumentType.getBool(c, "enabled");
                                    Waitingscreen.getInstance().setWhitelistMode(enabled);
                                    c.getSource().sendSuccess(() -> Component.literal("§aWhitelist mode " + (enabled ? "enabled" : "disabled")), true);
                                    return 1;
                                })))

                .then(Commands.literal("missingnames")
                        .then(Commands.literal("showatmost")
                                .then(Commands.argument("value", IntegerArgumentType.integer(0, 999))
                                        .executes(c -> {
                                            int v = IntegerArgumentType.getInteger(c, "value");
                                            Waitingscreen.getInstance().setShowNamesWhenMissingAtMost(v);
                                            c.getSource().sendSuccess(() -> Component.literal("§aShow missing names when missing <= " + v), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("max")
                                .then(Commands.argument("value", IntegerArgumentType.integer(0, 999))
                                        .executes(c -> {
                                            int v = IntegerArgumentType.getInteger(c, "value");
                                            Waitingscreen.getInstance().setMaxNamesToShow(v);
                                            c.getSource().sendSuccess(() -> Component.literal("§aMax missing names to show = " + v), true);
                                            return 1;
                                        }))))

                .then(Commands.literal("ui")
                        .then(Commands.literal("text")
                                .then(Commands.argument("value", StringArgumentType.greedyString())
                                        .executes(c -> {
                                            String v = StringArgumentType.getString(c, "value");
                                            Waitingscreen.getInstance().setWaitingText(v);
                                            c.getSource().sendSuccess(() -> Component.literal("§aWaiting text updated"), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("color")
                                .then(Commands.argument("value", StringArgumentType.string())
                                        .executes(c -> {
                                            String raw = StringArgumentType.getString(c, "value");
                                            int color = parseColor(raw);
                                            Waitingscreen.getInstance().setWaitingTextColor(color);
                                            c.getSource().sendSuccess(() -> Component.literal("§aWaiting text color set to: " + raw), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("scale")
                                .then(Commands.argument("value", FloatArgumentType.floatArg(0.05f, 20.0f))
                                        .executes(c -> {
                                            float v = FloatArgumentType.getFloat(c, "value");
                                            Waitingscreen.getInstance().setWaitingTextScale(v);
                                            c.getSource().sendSuccess(() -> Component.literal("§aWaiting text scale set to: " + v), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("playercountscale")
                                .then(Commands.argument("value", FloatArgumentType.floatArg(0.05f, 20.0f))
                                        .executes(c -> {
                                            float v = FloatArgumentType.getFloat(c, "value");
                                            Waitingscreen.getInstance().setPlayerCountScale(v);
                                            c.getSource().sendSuccess(() -> Component.literal("§aPlayer count scale set to: " + v), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("pos")
                                .then(Commands.literal("waitingtext")
                                        .then(Commands.argument("x", IntegerArgumentType.integer(-10000, 10000))
                                                .then(Commands.argument("y", IntegerArgumentType.integer(-10000, 10000))
                                                        .executes(c -> {
                                                            int x = IntegerArgumentType.getInteger(c, "x");
                                                            int y = IntegerArgumentType.getInteger(c, "y");
                                                            Waitingscreen.getInstance().setWaitingTextPosition(x, y);
                                                            c.getSource().sendSuccess(() -> Component.literal("§aWaiting text position set to: x=" + x + " y=" + y), true);
                                                            return 1;
                                                        }))))
                                .then(Commands.literal("playercount")
                                        .then(Commands.argument("x", IntegerArgumentType.integer(-10000, 10000))
                                                .then(Commands.argument("y", IntegerArgumentType.integer(-10000, 10000))
                                                        .executes(c -> {
                                                            int x = IntegerArgumentType.getInteger(c, "x");
                                                            int y = IntegerArgumentType.getInteger(c, "y");
                                                            Waitingscreen.getInstance().setPlayerCountPosition(x, y);
                                                            c.getSource().sendSuccess(() -> Component.literal("§aPlayer count position set to: x=" + x + " y=" + y), true);
                                                            return 1;
                                                        }))))
                                .then(Commands.literal("missing")
                                        .then(Commands.argument("x", IntegerArgumentType.integer(-10000, 10000))
                                                .then(Commands.argument("y", IntegerArgumentType.integer(-10000, 10000))
                                                        .executes(c -> {
                                                            int x = IntegerArgumentType.getInteger(c, "x");
                                                            int y = IntegerArgumentType.getInteger(c, "y");
                                                            Waitingscreen.getInstance().setMissingTextPosition(x, y);
                                                            c.getSource().sendSuccess(() -> Component.literal("§aMissing text position set to: x=" + x + " y=" + y), true);
                                                            return 1;
                                                        }))))
                                .then(Commands.literal("esc")
                                        .then(Commands.argument("x", IntegerArgumentType.integer(-10000, 10000))
                                                .then(Commands.argument("y", IntegerArgumentType.integer(-10000, 10000))
                                                        .executes(c -> {
                                                            int x = IntegerArgumentType.getInteger(c, "x");
                                                            int y = IntegerArgumentType.getInteger(c, "y");
                                                            Waitingscreen.getInstance().setEscTextPosition(x, y);
                                                            c.getSource().sendSuccess(() -> Component.literal("§aESC text position set to: x=" + x + " y=" + y), true);
                                                            return 1;
                                                        }))))))

                .then(Commands.literal("playercountcolor")
                        .then(Commands.argument("current", StringArgumentType.string())
                                .then(Commands.argument("required", StringArgumentType.string())
                                        .executes(c -> {
                                            int current = parseColor(StringArgumentType.getString(c, "current"));
                                            int required = parseColor(StringArgumentType.getString(c, "required"));
                                            Waitingscreen.getInstance().setPlayerCountColors(current, required);
                                            c.getSource().sendSuccess(() -> Component.literal("§aPlayer count colors updated"), true);
                                            return 1;
                                        }))))

                .then(Commands.literal("allowesc")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(c -> {
                                    boolean enabled = BoolArgumentType.getBool(c, "enabled");
                                    Waitingscreen.getInstance().setAllowEscMenu(enabled);
                                    c.getSource().sendSuccess(() -> Component.literal("§aESC menu " + (enabled ? "enabled" : "disabled")), true);
                                    return 1;
                                })))

                .then(Commands.literal("blockchat")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(c -> {
                                    boolean enabled = BoolArgumentType.getBool(c, "enabled");
                                    Waitingscreen.getInstance().setBlockChat(enabled);
                                    c.getSource().sendSuccess(() -> Component.literal("§aChat blocking " + (enabled ? "enabled" : "disabled")), true);
                                    return 1;
                                })))

                .then(Commands.literal("protect")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(c -> {
                                    boolean enabled = BoolArgumentType.getBool(c, "enabled");
                                    Waitingscreen.getInstance().setProtectPlayers(enabled);
                                    c.getSource().sendSuccess(() -> Component.literal("§aPlayer protection " + (enabled ? "enabled" : "disabled")), true);
                                    return 1;
                                })))

                .then(Commands.literal("blockinteractions")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(c -> {
                                    boolean enabled = BoolArgumentType.getBool(c, "enabled");
                                    Waitingscreen.getInstance().setBlockInteractions(enabled);
                                    c.getSource().sendSuccess(() -> Component.literal("§aInteraction blocking " + (enabled ? "enabled" : "disabled")), true);
                                    return 1;
                                })))

                .then(Commands.literal("setscreen")
                        .then(Commands.argument("screen", StringArgumentType.string())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        Waitingscreen.getInstance().getAvailableScreens(), b))
                                .executes(c -> {
                                    String name = StringArgumentType.getString(c, "screen");
                                    if (Waitingscreen.getInstance().changeScreen(name)) {
                                        c.getSource().sendSuccess(() -> Component.literal("§aChanged to: " + name), true);
                                    } else {
                                        c.getSource().sendFailure(Component.literal("§cScreen not found: " + name));
                                    }
                                    return 1;
                                })))

                .then(Commands.literal("listscreens")
                        .executes(c -> {
                            c.getSource().sendSuccess(() -> Component.literal("§eAvailable screens:"), false);
                            for (String s : Waitingscreen.getInstance().getAvailableScreens()) {
                                c.getSource().sendSuccess(() -> Component.literal("§7- " + s), false);
                            }
                            return 1;
                        }))

                .then(Commands.literal("reload")
                        .executes(c -> {
                            Waitingscreen.getInstance().reloadScreens();
                            c.getSource().sendSuccess(() -> Component.literal("§aReloaded screens"), true);
                            return 1;
                        }))

                .then(Commands.literal("exempt")
                        .then(Commands.literal("add")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            Waitingscreen.getInstance().addExemptPlayer(p.getUUID());
                                            c.getSource().sendSuccess(() -> Component.literal("§aAdded " + p.getName().getString()), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            Waitingscreen.getInstance().removeExemptPlayer(p.getUUID());
                                            c.getSource().sendSuccess(() -> Component.literal("§aRemoved " + p.getName().getString()), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("list")
                                .executes(c -> {
                                    c.getSource().sendSuccess(() -> Component.literal("§eExempt players:"), false);
                                    Waitingscreen.getInstance().getExemptPlayers().forEach(id ->
                                            c.getSource().sendSuccess(() -> Component.literal("§7" + id), false));
                                    return 1;
                                }))
                        .then(Commands.literal("clear")
                                .executes(c -> {
                                    Waitingscreen.getInstance().clearExemptPlayers();
                                    c.getSource().sendSuccess(() -> Component.literal("§aCleared exempt players"), true);
                                    return 1;
                                })))

                .then(Commands.literal("opbypass")
                        .then(Commands.literal("add")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            Waitingscreen.getInstance().addOpBypass(p.getUUID());
                                            c.getSource().sendSuccess(() -> Component.literal("§a" + p.getName().getString() + " will see waiting screen despite having OP"), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            Waitingscreen.getInstance().removeOpBypass(p.getUUID());
                                            c.getSource().sendSuccess(() -> Component.literal("§aRemoved OP bypass for " + p.getName().getString()), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("list")
                                .executes(c -> {
                                    c.getSource().sendSuccess(() -> Component.literal("§eOPs with bypass (see screen):"), false);
                                    MinecraftServer srv = c.getSource().getServer();
                                    for (UUID id : Waitingscreen.getInstance().getOpsBypassExemption()) {
                                        ServerPlayer p = srv.getPlayerList().getPlayer(id);
                                        String name = p != null ? p.getName().getString() : id.toString();
                                        c.getSource().sendSuccess(() -> Component.literal("§7" + name), false);
                                    }
                                    return 1;
                                })))

                .then(Commands.literal("status")
                        .executes(c -> {
                            Waitingscreen mod = Waitingscreen.getInstance();
                            c.getSource().sendSuccess(() -> Component.literal("§e=== Waiting Screen Status ==="), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eActive: " + mod.isWaitingActive()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§ePlayers: " + mod.getCurrentPlayers() + "/" + mod.getRequiredPlayers()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eWhitelist Mode: " + mod.isWhitelistMode()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eMissing Names: showAtMost=" + mod.getShowNamesWhenMissingAtMost() + ", max=" + mod.getMaxNamesToShow()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eUI Text: " + mod.getWaitingText()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eUI Color: 0x" + Integer.toHexString(mod.getWaitingTextColor()).toUpperCase()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eUI Scale: " + mod.getWaitingTextScale()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§ePlayerCount Scale: " + mod.getPlayerCountScale()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§ePlayerCount Color current: 0x" + Integer.toHexString(mod.getPlayerCurrentColor()).toUpperCase()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§ePlayerCount Color required: 0x" + Integer.toHexString(mod.getPlayerRequiredColor()).toUpperCase()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eUI Pos waitingtext: x=" + mod.getWaitingTextX() + " y=" + mod.getWaitingTextY()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eUI Pos playercount: x=" + mod.getPlayerCountX() + " y=" + mod.getPlayerCountY()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eUI Pos missing: x=" + mod.getMissingTextX() + " y=" + mod.getMissingTextY()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eUI Pos esc: x=" + mod.getEscTextX() + " y=" + mod.getEscTextY()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eCurrent Screen: " + mod.getCurrentScreen()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eESC Menu Allowed: " + mod.isAllowEscMenu()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eChat Blocked: " + mod.isBlockChat()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§ePlayer Protection: " + mod.isProtectPlayers()), false);
                            c.getSource().sendSuccess(() -> Component.literal("§eInteractions Blocked: " + mod.isBlockInteractions()), false);
                            return 1;
                        }))
        );
    }

    private static int parseColor(String raw) {
        try {
            String s = raw.trim();
            if (s.isEmpty()) return 0xFFFFFFFF;

            boolean hex = false;

            if (s.startsWith("#")) {
                s = s.substring(1);
                hex = true;
            }
            if (s.startsWith("0x") || s.startsWith("0X")) {
                s = s.substring(2);
                hex = true;
            }

            if (s.isEmpty()) return 0xFFFFFFFF;

            if (hex) {
                int v = (int) Long.parseLong(s, 16);
                if (s.length() <= 6 || (v & 0xFF000000) == 0) {
                    v |= 0xFF000000;
                }
                return v;
            }

            int v = (int) Long.parseLong(s, 10);
            if ((v & 0xFF000000) == 0) v |= 0xFF000000;
            return v;
        } catch (NumberFormatException e) {
            Waitingscreen.LOGGER.error("Invalid color format: {}", raw, e);
            return 0xFFFFFFFF;
        }
    }
}
