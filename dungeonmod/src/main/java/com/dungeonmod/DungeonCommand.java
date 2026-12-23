package com.dungeonmod;

import com.dungeonmod.worldgen.DungeonPlacer;
import com.dungeonmod.worldgen.DungeonWorldManager;
import com.dungeonmod.item.BeerStrengthData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * Commandes de dev/test du mod, regroupées sous {@code /donjon}.
 * Toutes sont réservées aux opérateurs (niveau 2).
 */
public final class DungeonCommand {
    private DungeonCommand() {}

    private static final Predicate<ServerCommandSource> OP = source -> source.hasPermissionLevel(2);
    private static final int DEFAULT_MAX_ROOMS = 40;

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("donjon")
            .executes(ctx -> showHelp(ctx.getSource()))
            .then(literal("generer")
                .executes(ctx -> generateFresh(ctx.getSource(), DEFAULT_MAX_ROOMS))
                .then(arg("salles", IntegerArgumentType.integer(1, 40))
                    .suggests((ctx, builder) -> {
                        builder.suggest(20);
                        builder.suggest(30);
                        builder.suggest(40);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> generateFresh(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "salles")))))
            .then(literal("seed")
                .then(arg("graine", LongArgumentType.longArg())
                    .executes(ctx -> generateFromSeed(ctx.getSource(),
                        LongArgumentType.getLong(ctx, "graine")))))
            .then(literal("regenerer")
                .executes(ctx -> regenerate(ctx.getSource())))
            .then(literal("aller")
                .then(arg("salle", StringArgumentType.word())
                    .suggests(suggestRooms())
                    .executes(ctx -> teleportToRoom(ctx.getSource(),
                        StringArgumentType.getString(ctx, "salle"), null))
                    .then(arg("index", IntegerArgumentType.integer(1))
                        .suggests(suggestRoomIndexes())
                        .executes(ctx -> teleportToRoom(ctx.getSource(),
                            StringArgumentType.getString(ctx, "salle"),
                            IntegerArgumentType.getInteger(ctx, "index"))))))
            .then(literal("item")
                .then(arg("id", StringArgumentType.word())
                    .suggests(suggestItems())
                    .executes(ctx -> giveItem(ctx.getSource(),
                        StringArgumentType.getString(ctx, "id")))))
            .then(literal("stats")
                .executes(ctx -> showStats(ctx.getSource())))
            .then(literal("etat")
                .executes(ctx -> showState(ctx.getSource())))
            .then(literal("vie")
                .then(arg("points", FloatArgumentType.floatArg(0.5f, 20.0f))
                    .suggests((ctx, builder) -> {
                        builder.suggest("1");
                        builder.suggest("5");
                        builder.suggest("10");
                        return builder.buildFuture();
                    })
                    .executes(ctx -> setHealth(ctx.getSource(),
                        FloatArgumentType.getFloat(ctx, "points")))))
            .then(literal("hub")
                .executes(ctx -> placeHub(ctx.getSource())))
            .then(literal("lobby")
                .executes(ctx -> teleportToLobby(ctx.getSource())))
            .then(literal("aide")
                .executes(ctx -> showHelp(ctx.getSource())))
        );
    }

    private static LiteralArgumentBuilder<ServerCommandSource> literal(String name) {
        return CommandManager.literal(name).requires(OP);
    }

    private static <T> RequiredArgumentBuilder<ServerCommandSource, T> arg(String name,
                                                                          com.mojang.brigadier.arguments.ArgumentType<T> type) {
        return CommandManager.argument(name, type).requires(OP);
    }

    private static ServerPlayerEntity requirePlayer(ServerCommandSource source) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) source.sendError(Text.literal("§cCommande réservée aux joueurs."));
        return player;
    }

    private static int showHelp(ServerCommandSource source) {
        source.sendFeedback(() -> Text.literal("§6§lCommandes /donjon"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon generer [salles] §7— génère un donjon et t'y téléporte"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon seed <graine> §7— génère autour de toi avec une graine précise"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon regenerer §7— régénère le donjon courant au même endroit"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon aller <salle> [n°] §7— téléporte vers une salle du donjon"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon item <id> §7— donne un item custom"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon stats §7— détaille l'item tenu en main"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon etat §7— vie, nourriture, boost et dernière graine"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon vie <points> §7— règle tes points de vie (max 10)"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon hub §7— place la salle Centrale de test"), false);
        source.sendFeedback(() -> Text.literal("§e/donjon lobby §7— retourne au lobby (overworld)"), false);
        return 1;
    }

    // ===================== Génération =====================

    private static int generateFresh(ServerCommandSource source, int maxRooms) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;
        if (!generateInFreshWorld(source, 0, maxRooms)) return 0;
        source.sendFeedback(() -> Text.literal("§7Nouvelle instance de donjon créée (§e" + maxRooms
            + " salles§7) — graine : §e" + DungeonPlacer.getLastSeed()), true);
        return 1;
    }

    private static int generateFromSeed(ServerCommandSource source, long seed) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;
        if (!generateInFreshWorld(source, seed, DEFAULT_MAX_ROOMS)) return 0;
        source.sendFeedback(() -> Text.literal("§7Instance de donjon générée avec la graine §e"
            + DungeonPlacer.getLastSeed()), true);
        return 1;
    }

    private static int regenerate(ServerCommandSource source) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;
        if (DungeonWorldManager.getCurrentDungeonWorld(source.getServer()) == null) {
            source.sendError(Text.literal("§cAucune instance de donjon active. Lance d'abord /donjon generer."));
            return 0;
        }
        if (!generateInFreshWorld(source, 0, DEFAULT_MAX_ROOMS)) return 0;
        source.sendFeedback(() -> Text.literal("§7Donjon régénéré dans une nouvelle instance — graine : §e"
            + DungeonPlacer.getLastSeed()), true);
        return 1;
    }

    /** Supprime l'ancien donjon (multi inclus), ouvre une instance neuve et y génère le donjon. */
    private static boolean generateInFreshWorld(ServerCommandSource source, long seed, int maxRooms) {
        // Nettoyer les Sacs AVANT de vider/renvoyer les joueurs de l'ancien donjon
        // (après resetForNewGeneration, plus personne n'est dans la dimension).
        removeSacItemsInDungeon(source);
        DungeonWorldManager.resetForNewGeneration(source.getServer());
        ServerWorld world = DungeonWorldManager.getOrCreateDungeonWorld(source.getServer(), seed);
        BlockPos origin = DungeonWorldManager.defaultOrigin();
        return runGeneration(source, world, origin, maxRooms, seed);
    }

    /** Génère, applique les règles du donjon, soigne/téléporte le joueur. */
    private static boolean runGeneration(ServerCommandSource source, ServerWorld world, BlockPos origin,
                                         int maxRooms, long seed) {
        try {
            if (!DungeonPlacer.generateRandomCave(world, origin, maxRooms, seed)) {
                source.sendError(Text.literal("§cAucun donjon valide généré. Réessaie."));
                return false;
            }
            applyDungeonRules(world);
            ServerPlayerEntity player = source.getPlayer();
            if (player != null) {
                resetPlayerForDungeon(player);
                teleportToDeparture(player, world, origin.getY());
            }
            return true;
        } catch (Exception e) {
            source.sendError(Text.literal("§cErreur de génération : " + e.getMessage()));
            return false;
        }
    }

    private static void removeSacItemsInDungeon(ServerCommandSource source) {
        for (ServerPlayerEntity player : source.getServer().getPlayerManager().getPlayerList()) {
            boolean inside = DungeonWorldManager.isDungeonWorld(player.getServerWorld())
                || DungeonMod.dungeons.stream().anyMatch(d ->
                    d.worldKey.equals(player.getWorld().getRegistryKey().getValue())
                        && Math.abs(player.getBlockX() - d.origin.getX()) < 320
                        && Math.abs(player.getBlockZ() - d.origin.getZ()) < 320);
            if (!inside) continue;
            PlayerInventory inv = player.getInventory();
            for (int i = 0; i < inv.main.size(); i++) {
                if (inv.main.get(i).getItem() instanceof com.dungeonmod.item.SacItem) {
                    inv.main.set(i, ItemStack.EMPTY);
                }
            }
            for (int i = 0; i < inv.offHand.size(); i++) {
                if (inv.offHand.get(i).getItem() instanceof com.dungeonmod.item.SacItem) {
                    inv.offHand.set(i, ItemStack.EMPTY);
                }
            }
        }
    }

    private static void applyDungeonRules(ServerWorld world) {
        GameRules rules = world.getGameRules();
        rules.get(GameRules.DO_MOB_SPAWNING).set(false, null);
        rules.get(GameRules.DO_MOB_LOOT).set(false, null);
        rules.get(GameRules.DO_TILE_DROPS).set(false, null);
        rules.get(GameRules.DO_ENTITY_DROPS).set(false, null);
        rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false, null);
        rules.get(GameRules.DO_WEATHER_CYCLE).set(false, null);
        rules.get(GameRules.DO_INSOMNIA).set(false, null);
        rules.get(GameRules.DO_MOB_GRIEFING).set(false, null);
        rules.get(GameRules.DO_FIRE_TICK).set(false, null);
        rules.get(GameRules.DO_VINES_SPREAD).set(false, null);
        rules.get(GameRules.DROWNING_DAMAGE).set(false, null);
        rules.get(GameRules.FALL_DAMAGE).set(true, null);
        rules.get(GameRules.FIRE_DAMAGE).set(true, null);
        rules.get(GameRules.FREEZE_DAMAGE).set(false, null);
        rules.get(GameRules.KEEP_INVENTORY).set(false, null);
        rules.get(GameRules.NATURAL_REGENERATION).set(false, null);
        rules.get(GameRules.DISABLE_RAIDS).set(true, null);
        rules.get(GameRules.DO_PATROL_SPAWNING).set(false, null);
        rules.get(GameRules.DO_TRADER_SPAWNING).set(false, null);
        rules.get(GameRules.DO_WARDEN_SPAWNING).set(false, null);
        world.setTimeOfDay(18000);
        world.setWeather(0, 0, false, false);
    }

    private static void resetPlayerForDungeon(ServerPlayerEntity player) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        var maxHealth = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (maxHealth != null) {
            if (state.dungeonSavedMaxHealth == null) state.dungeonSavedMaxHealth = maxHealth.getBaseValue();
            maxHealth.setBaseValue(10.0);
        }
        player.setHealth(10.0f);
    }

    private static void teleportToDeparture(ServerPlayerEntity player, ServerWorld world, int originY) {
        double x = DungeonPlacer.getLastDepartX() + 0.5;
        double z = DungeonPlacer.getLastDepartZ() + 0.5;
        player.teleportTo(new TeleportTarget(world, new Vec3d(x, originY + 4.0, z),
            Vec3d.ZERO, 0.0f, 0.0f, TeleportTarget.NO_OP));
    }

    // ===================== Téléportation dans une salle =====================

    private static SuggestionProvider<ServerCommandSource> suggestRooms() {
        return (ctx, builder) -> {
            Set<String> names = availableRoomNames();
            for (String name : names) builder.suggest(name);
            return builder.buildFuture();
        };
    }

    private static Set<String> availableRoomNames() {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (DungeonPlacer.SpecialRoomEntry room : DungeonPlacer.lastSpecialRooms) {
            if (room.type >= 0 && room.type < DungeonPlacer.TYPE_NAMES.length) {
                names.add(DungeonPlacer.TYPE_NAMES[room.type]);
            }
        }
        if (names.isEmpty()) {
            names.addAll(List.of(DungeonPlacer.TYPE_NAMES));
        }
        return names;
    }

    private static SuggestionProvider<ServerCommandSource> suggestRoomIndexes() {
        return (ctx, builder) -> {
            String query = StringArgumentType.getString(ctx, "salle");
            Integer type = resolveRoomType(query);
            if (type != null) {
                int count = countRooms(type);
                for (int i = 1; i <= count; i++) builder.suggest(i);
            }
            return builder.buildFuture();
        };
    }

    private static Integer resolveRoomType(String query) {
        if (query == null || query.isBlank()) return null;
        String q = query.toLowerCase(Locale.ROOT);
        Map<String, Integer> types = DungeonPlacer.getLabelToType();
        Integer exact = types.get(query);
        if (exact != null) return exact;
        String prefixMatch = null;
        Integer prefixType = null;
        String containsMatch = null;
        Integer containsType = null;
        for (Map.Entry<String, Integer> entry : types.entrySet()) {
            String name = entry.getKey().toLowerCase(Locale.ROOT);
            if (name.startsWith(q) && (prefixMatch == null || name.compareTo(prefixMatch) < 0)) {
                prefixMatch = name;
                prefixType = entry.getValue();
            }
            if (name.contains(q) && (containsMatch == null || name.compareTo(containsMatch) < 0)) {
                containsMatch = name;
                containsType = entry.getValue();
            }
        }
        return prefixType != null ? prefixType : containsType;
    }

    private static List<DungeonPlacer.SpecialRoomEntry> findRooms(Integer type) {
        List<DungeonPlacer.SpecialRoomEntry> rooms = new ArrayList<>();
        for (DungeonPlacer.SpecialRoomEntry room : DungeonPlacer.lastSpecialRooms) {
            if (room.type == type) rooms.add(room);
        }
        return rooms;
    }

    private static int countRooms(Integer type) {
        return findRooms(type).size();
    }

    private static int teleportToRoom(ServerCommandSource source, String query, Integer oneBasedIndex) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;

        Integer type = resolveRoomType(query);
        if (type == null) {
            source.sendError(Text.literal("§cType de salle inconnu : " + query + " (tab pour la liste)."));
            return 0;
        }
        List<DungeonPlacer.SpecialRoomEntry> rooms = findRooms(type);
        if (rooms.isEmpty()) {
            source.sendError(Text.literal("§cAucune salle « " + DungeonPlacer.TYPE_NAMES[type]
                + " » dans le donjon courant."));
            return 0;
        }
        int index = oneBasedIndex == null ? 0 : oneBasedIndex - 1;
        if (index < 0 || index >= rooms.size()) {
            source.sendError(Text.literal("§cIndex invalide (1 à " + rooms.size() + ")."));
            return 0;
        }
        DungeonPlacer.SpecialRoomEntry room = rooms.get(index);
        int y = room.teleportY > 0 ? room.teleportY : fallbackTeleportY(room, DungeonPlacer.getLastOriginY());
        ServerWorld world = DungeonWorldManager.getCurrentDungeonWorld(source.getServer());
        if (world == null) {
            source.sendError(Text.literal("§cAucune instance de donjon active."));
            return 0;
        }
        player.teleportTo(new TeleportTarget(world,
            new Vec3d(room.worldX + 5.0, y, room.worldZ + 5.0),
            Vec3d.ZERO, 0.0f, 0.0f, TeleportTarget.NO_OP));
        String name = DungeonPlacer.TYPE_NAMES[type];
        source.sendFeedback(() -> Text.literal("§7Téléporté vers §e" + name + " §7(" + (index + 1)
            + "/" + rooms.size() + ")"), true);
        return 1;
    }

    /** Ancienne heuristique pour les sauvegardes sans Y de salle. */
    private static int fallbackTeleportY(DungeonPlacer.SpecialRoomEntry room, int originY) {
        if (room.type == DungeonPlacer.CENTRALE) return originY + 15;
        String key = room.typeKey == null ? "" : room.typeKey;
        boolean upper = room.type > 50 || key.equals("Chapelle1") || key.equals("Chapelle2")
            || key.equals("Crypte1") || key.equals("Crypte2")
            || key.startsWith("PrisonC") || key.startsWith("PorteGob") || key.startsWith("PuitG")
            || key.startsWith("MarchG") || key.startsWith("ArmG") || key.startsWith("TresorG")
            || key.startsWith("MG") || key.startsWith("CDG") || key.startsWith("CG1") || key.startsWith("GI");
        return originY + (upper ? 14 : 4);
    }

    // ===================== Items / stats / état =====================

    private static SuggestionProvider<ServerCommandSource> suggestItems() {
        return (ctx, builder) -> {
            ModItems.getIds().stream().sorted().forEach(builder::suggest);
            builder.suggest("bout_tissu");
            return builder.buildFuture();
        };
    }

    private static int giveItem(ServerCommandSource source, String itemId) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;

        String normId = itemId.toLowerCase(Locale.ROOT);
        if (normId.equals("bout_tissu")) {
            // Item enregistré à part (classe BoutTissuItem) : pas dans ModItems.
            ItemStack cloth = new ItemStack(DungeonMod.BOUT_TISSU);
            cloth.set(DataComponentTypes.CUSTOM_NAME, Text.literal("§7Bout de tissu"));
            player.giveItemStack(cloth);
            source.sendFeedback(() -> Text.literal("§7Bout de tissu §7donné."), true);
            return 1;
        }
        com.dungeonmod.item.CustomItem item = ModItems.get(normId);
        if (item == null) {
            source.sendError(Text.literal("§cItem inconnu : " + itemId + ". Utilise la tabulation pour voir les ids."));
            return 0;
        }
        player.giveItemStack(item.createStack());
        source.sendFeedback(() -> Text.literal("§a" + item.displayName + " §7donné."), true);
        return 1;
    }

    private static int showStats(ServerCommandSource source) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;

        ItemStack stack = player.getMainHandStack();
        if (stack.isEmpty()) {
            source.sendError(Text.literal("§cAucun item en main."));
            return 0;
        }

        double damage = 1.0;
        double speed = 4.0;
        double range = 3.0;
        AttributeModifiersComponent modifiers = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (modifiers != null) {
            for (var entry : modifiers.modifiers()) {
                if (entry.slot() != net.minecraft.component.type.AttributeModifierSlot.MAINHAND) continue;
                EntityAttributeModifier modifier = entry.modifier();
                if (modifier.operation() != EntityAttributeModifier.Operation.ADD_VALUE) continue;
                var attribute = entry.attribute();
                if (attribute.value() == EntityAttributes.ATTACK_DAMAGE.value()) damage += modifier.value();
                else if (attribute.value() == EntityAttributes.ATTACK_SPEED.value()) speed += modifier.value();
                else if (attribute.value() == EntityAttributes.ENTITY_INTERACTION_RANGE.value()) range += modifier.value();
            }
        }

        int knockback = 0;
        var enchantments = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (enchantments != null) {
            for (var entry : enchantments.getEnchantments()) {
                Optional<Identifier> id = entry.getKey().map(key -> key.getValue());
                if (id.isPresent() && id.get().getPath().equals("knockback")) {
                    knockback = enchantments.getLevel(entry);
                    break;
                }
            }
        }

        double cooldown = speed > 0 ? 1.0 / speed : 0.0;
        String title = "§6§l" + stack.getName().getString();
        String line1 = String.format(Locale.ROOT,
            "§7Dégâts : §e%.1f §8(%.1f cœurs§8) — §7Vitesse : §e%.2f§8/§es §7(cooldown §e%.3fs§7)",
            damage, damage / 2.0, speed, cooldown);
        String line2 = String.format(Locale.ROOT,
            "§7Portée : §e%.1f §8blocs §7— §7Knockback : §e%s",
            range, knockback > 0 ? "niveau " + knockback : "aucun");
        source.sendFeedback(() -> Text.literal(title), false);
        source.sendFeedback(() -> Text.literal(line1), false);
        source.sendFeedback(() -> Text.literal(line2), false);
        return 1;
    }

    private static int showState(ServerCommandSource source) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;

        float beerBoost = BeerStrengthData.getMultiplier(player);
        String boost = beerBoost != 1.0f
            ? String.format(Locale.ROOT, "+%d%%", Math.round((beerBoost - 1.0f) * 100.0f))
            : "aucun";
        long seed = DungeonPlacer.getLastSeed();
        source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
            "§7Vie : §e%.1f§8/§e%.1f §7— Nourriture : §e%d§8/§e20 §7— Boost bière : §e%s §7— Graine : §e%s",
            player.getHealth(), player.getMaxHealth(), player.getHungerManager().getFoodLevel(),
            boost, seed == 0 ? "aucune" : Long.toString(seed))), false);
        return 1;
    }

    private static int setHealth(ServerCommandSource source, float points) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;
        float clamped = Math.min(points, player.getMaxHealth());
        player.setHealth(clamped);
        source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
            "§7Vie réglée à §e%.1f §7points (§e%.1f §7cœur%s§7).",
            clamped, clamped / 2.0f, clamped >= 2.0f ? "s" : "")), true);
        return 1;
    }

    private static int teleportToLobby(ServerCommandSource source) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;
        DungeonWorldManager.teleportPlayerToLobby(player);
        return 1;
    }

    // ===================== Hub de test =====================

    private static int placeHub(ServerCommandSource source) {
        ServerPlayerEntity player = requirePlayer(source);
        if (player == null) return 0;

        ServerWorld world = player.getServerWorld();
        BlockPos pos = player.getBlockPos();
        DungeonPlacer.initTestHub();
        if (DungeonPlacer.getCentraleData() == null) {
            source.sendError(Text.literal("§cDonnées de la Centrale introuvables."));
            return 0;
        }
        int[] ports = DungeonPlacer.getRoomPorts(DungeonPlacer.CENTRALE);
        int entranceDir = ports.length > 0 ? ports[0] : 3;
        String[] dirNames = {"Est", "Sud", "Ouest", "Nord"};
        DungeonPlacer.placeCentraleTest(world, pos.getX(), pos.getY(), pos.getZ(), entranceDir);
        source.sendFeedback(() -> Text.literal("§7Centrale placée — entrée vers le §e"
            + dirNames[entranceDir] + "§7."), true);
        return 1;
    }
}
