package com.dungeonmod.block;

import com.dungeonmod.DungeonMod;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

import java.util.Map;
import java.util.Set;

/** Enregistrement centralisé des 4 coffres de récompense. */
public final class RewardChests {
    private RewardChests() {}

    public static final Block COFFRE_MONSTRE = register("coffre_monstre");
    public static final Block COFFRE_MINIBOSS = register("coffre_miniboss");
    public static final Block COFFRE_MINOTAURE = register("coffre_minotaure");
    public static final Block COFFRE_ROI_GOBELIN = register("coffre_roi_gobelin");
    public static final Block COFFRE_ARAIGNEE = register("coffre_araignee");

    public static final Set<Block> ALL = Set.of(COFFRE_MONSTRE, COFFRE_MINIBOSS, COFFRE_MINOTAURE,
        COFFRE_ROI_GOBELIN, COFFRE_ARAIGNEE);

    public static final BlockEntityType<RewardChestBlockEntity> BLOCK_ENTITY_TYPE = Registry.register(
        Registries.BLOCK_ENTITY_TYPE,
        Identifier.of(DungeonMod.MOD_ID, "coffre_recompense"),
        FabricBlockEntityTypeBuilder.create(RewardChestBlockEntity::new,
            COFFRE_MONSTRE, COFFRE_MINIBOSS, COFFRE_MINOTAURE, COFFRE_ROI_GOBELIN, COFFRE_ARAIGNEE).build());

    private static final Map<Block, String> NAMES = Map.of(
        COFFRE_MONSTRE, "Coffre de salle",
        COFFRE_MINIBOSS, "Coffre de miniboss",
        COFFRE_MINOTAURE, "Coffre du Minotaure",
        COFFRE_ROI_GOBELIN, "Coffre du Roi Gobelin",
        COFFRE_ARAIGNEE, "Coffre de l'Araignée"
    );

    public static void init() {}

    private static Block register(String name) {
        Identifier id = Identifier.of(DungeonMod.MOD_ID, name);
        RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, id);
        AbstractBlock.Settings settings = AbstractBlock.Settings.create()
            .mapColor(MapColor.BLACK)
            .strength(2.6f, 6.0f)
            .sounds(BlockSoundGroup.WOOD)
            .registryKey(key);
        return Registry.register(Registries.BLOCK, id, new RewardChestBlock(settings));
    }

    public static Text displayName(Block block) {
        return Text.literal(NAMES.getOrDefault(block, "Coffre"));
    }

    public static BlockState state(Block block, Direction facing, boolean display) {
        return block.getDefaultState()
            .with(RewardChestBlock.FACING, facing)
            .with(RewardChestBlock.DISPLAY, display);
    }

    public static boolean isRewardChest(Block block) {
        return ALL.contains(block);
    }
}
