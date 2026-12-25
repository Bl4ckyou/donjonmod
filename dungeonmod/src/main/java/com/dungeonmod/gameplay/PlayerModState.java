package com.dungeonmod.gameplay;

import com.dungeonmod.DungeonMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * État de jeu propre à un joueur, porté par une data attachment Fabric.
 * Plus de Maps statiques par UUID : l'état suit le joueur, est libéré avec lui
 * et reste isolé entre joueurs (utile pour le multi).
 */
public final class PlayerModState {

    public static final AttachmentType<PlayerModState> TYPE = AttachmentRegistry.create(
        Identifier.of(DungeonMod.MOD_ID, "player_state"),
        builder -> builder.initializer(PlayerModState::new)
    );

    public static PlayerModState of(PlayerEntity player) {
        return ((AttachmentTarget) (Object) player).getAttachedOrCreate(TYPE);
    }

    // ---------- Armures / effets ----------
    public Double tetralameSavedHealth;
    public boolean inDungeon;
    /** PV max de base hors donjon (sauvegardés à l'entrée pour retrouver les cœurs bonus en sortant). */
    public Double dungeonSavedMaxHealth;
    public BlockPos minerLightPos;
    public Identifier minerLightDim;
    public boolean voyageurSpeed;
    public long hunterCooldown;
    public boolean hadHunterLegs;
    public boolean wasProne;
    public boolean capeJumpHeld;
    public BlockPos torchLightPos;
    public Identifier torchLightDim;
    /** Entités actuellement surlignées par la Dent de loup de ce joueur. */
    public final Set<UUID> dentGlowTargets = new HashSet<>();
    public final Set<String> heavyGiven = new HashSet<>();
    public final Map<String, Float> heavyStored = new HashMap<>();
    public float heavyPendingDamage;

    // ---------- Timers de combat ----------
    /** Délai de grâce avant la fin de la musique de combat (ticks). */
    public int combatTicks;
    /** Dernier état de combat envoyé au client (évite les paquets redondants). */
    public boolean syncedInCombat;
    /** Dernière zone de donjon synchronisée au client (musique/ambiance). */
    public com.dungeonmod.worldgen.DungeonZone syncedDungeonZone;
    public Long flechePauseMs;
    public final List<Long> holyWaterExpirations = new ArrayList<>();
    public long holyWaterLastHeal;

    // ---------- Items ----------
    public Vec3d ancreHook;
    public boolean ancreFirstPull;
    public long ancreAttackCooldown;
    public long baguetteCooldown;
    public AbstractMap.SimpleEntry<UUID, Long> darkLink;
    public final List<com.dungeonmod.item.BeerStrengthData.BeerBoost> beerBoosts = new ArrayList<>();
    /** Dernier multiplicateur de bière envoyé au client (-1 = jamais envoyé). */
    public float syncedBeerMultiplier = -1f;
    public long justCraftedAt;
    public boolean dagueParry;
    public long dagueLastToggle;
    public boolean doubleJumpUsed;
    public final com.dungeonmod.item.EpeeBlockData epeeBlockData = new com.dungeonmod.item.EpeeBlockData();
    public int bouclierBlockedHits;
    public final com.dungeonmod.item.FlecheComboData flecheCombo = new com.dungeonmod.item.FlecheComboData();
    public Integer glaiveStage;
    public long glaiveLastHit;
    public Set<Integer> glaiveSpinHits;
    public UUID hacheTarget;
    public int hacheCombo;
    public int sabreCombo;

    // ---------- Ancre / respawn ----------
    public BlockPos anchorSpawn;

    // ---------- Carte du donjon ----------
    public long mapRunKey;
    public final Set<Long> mapDiscovered = new HashSet<>();
}
