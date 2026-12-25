package com.dungeonmod;

import com.dungeonmod.client.render.BoomerangEntityRenderer;
import com.dungeonmod.client.CyclopsCutsceneClient;
import com.dungeonmod.client.DentDeLoupHandler;
import com.dungeonmod.client.AmbientSoundController;
import com.dungeonmod.client.MusicController;
import com.dungeonmod.client.SpinCameraHandler;
import com.dungeonmod.client.SabreAnimationClient;
import com.dungeonmod.client.SubtitleOverlay;
import com.dungeonmod.entity.BoomerangEntity;
import com.dungeonmod.item.BeerStrengthData;
import com.dungeonmod.item.SabreComboData;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import com.dungeonmod.client.SyrinxHandler;
import com.dungeonmod.entity.StoneEntity;
import com.dungeonmod.entity.GoblinEntity;
import com.dungeonmod.entity.GoblinKingEntity;
import com.dungeonmod.entity.GoblinMinibossEntity;
import com.dungeonmod.entity.StoneThrowerGoblinEntity;
import com.dungeonmod.client.render.GoblinBruteModel;
import com.dungeonmod.client.render.GoblinBruteRenderer;
import com.dungeonmod.client.render.GoblinModel;
import com.dungeonmod.client.render.GoblinRenderer;
import com.dungeonmod.network.SubtitlePayload;
import com.dungeonmod.network.TradesPayload;
import com.dungeonmod.screen.ShopScreen;
import com.dungeonmod.screen.ModScreenHandlers;
import com.dungeonmod.screen.SacScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;

public class DungeonModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Les offres de troc sont aussi lues côté client (onglet Troc) : sur un
        // serveur dédié, SELL_TRADE_REGISTRY n'est pas initialisé par le serveur.
        com.dungeonmod.shop.SellTradeRegistry.init();
        MusicController.init();
        AmbientSoundController.init();
        com.dungeonmod.client.ItemTooltipHandler.init();
        HandledScreens.register(ModScreenHandlers.SAC_SCREEN_HANDLER, SacScreen::new);
        HandledScreens.register(ModScreenHandlers.SHOP_SCREEN_HANDLER, ShopScreen::new);
        EntityRendererRegistry.register(BoomerangEntity.BOOMERANG_TYPE, BoomerangEntityRenderer::new);
        EntityRendererRegistry.register(StoneEntity.STONE_TYPE, ctx -> new net.minecraft.client.render.entity.FlyingItemEntityRenderer<>(ctx, 0.7f, false));
        EntityRendererRegistry.register(StoneEntity.CYCLOPS_STONE_TYPE, ctx -> new net.minecraft.client.render.entity.FlyingItemEntityRenderer<>(ctx, 1.0f, true));
        // Gobelins : modèles Blockbench (16 unités = 1 bloc). Les échelles donnent
        // 1,5 bloc aux gobelins de base, 3 blocs au Grand Gobelin et 4 au Roi.
        EntityRendererRegistry.register(GoblinEntity.TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/goblin.geo.json", "textures/entity/goblin_1.png",
                "animations/goblin.animation.json"), 24f / 31f, 0.35f, false));
        EntityRendererRegistry.register(StoneThrowerGoblinEntity.THROWER_TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/goblin_thrower.geo.json", "textures/entity/goblin_2.png",
                "animations/goblin_thrower.animation.json"), 24f / 36f, 0.35f, false));
        EntityRendererRegistry.register(GoblinMinibossEntity.TYPE, ctx -> new GoblinBruteRenderer<>(ctx,
            new GoblinBruteModel<>("geo/goblin_big.geo.json", "textures/entity/goblin_big.png",
                "animations/goblin_big.animation.json"), 48f / 57f, 1.0f));
        EntityRendererRegistry.register(GoblinKingEntity.TYPE, ctx -> new GoblinBruteRenderer<>(ctx,
            new GoblinBruteModel<>("geo/goblin_king.geo.json", "textures/entity/goblin_king.png",
                "animations/goblin_king.animation.json"), 64f / 57f, 1.4f));
        // Squelettes du donjon P3 : modèles Blockbench dédiés, échelles = hauteur cible / hauteur modèle.
        EntityRendererRegistry.register(com.dungeonmod.entity.DungeonSkeletonEntity.TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/squelette.geo.json", "textures/entity/squelette.png",
                "animations/squelette.animation.json"), 40f / 30f, 0.35f, true));
        EntityRendererRegistry.register(com.dungeonmod.entity.DungeonSkeletonEntity.MINI_TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/squelette_mini.geo.json", "textures/entity/squelette_mini.png",
                "animations/squelette_mini.animation.json"), 16f / 22f, 0.3f, true));
        EntityRendererRegistry.register(com.dungeonmod.entity.DungeonSkeletonEntity.LIEUTENANT_TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/squelette_lieutenant.geo.json", "textures/entity/squelette_lieutenant.png",
                "animations/squelette_lieutenant.animation.json"), 32f / 34f, 0.4f, true));
        EntityRendererRegistry.register(com.dungeonmod.entity.DungeonSkeletonEntity.SPEARMAN_TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/squelette_lancier.geo.json", "textures/entity/squelette_lancier.png",
                "animations/squelette_lancier.animation.json"), 32f / 34f, 0.4f, true));
        EntityRendererRegistry.register(com.dungeonmod.entity.DungeonSkeletonEntity.ARCHER_TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/squelette_archer.geo.json", "textures/entity/squelette_archer.png",
                "animations/squelette_archer.animation.json"), 40f / 34f, 0.35f, true));
        EntityRendererRegistry.register(com.dungeonmod.entity.DungeonSkeletonEntity.GENERAL_TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/squelette_general.geo.json", "textures/entity/squelette_general.png",
                "animations/squelette_general.animation.json"), 40f / 38f, 0.7f, true));
        EntityRendererRegistry.register(com.dungeonmod.entity.TerrifieurEntity.TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/terrifieur.geo.json", "textures/entity/terrifieur.png",
                "animations/terrifieur.animation.json"), 56f / 49f, 0.4f, true));
        // Araignée de l'Intendant : retournée au plafond par son renderer dédié.
        EntityRendererRegistry.register(com.dungeonmod.entity.AraigneeEntity.TYPE,
            com.dungeonmod.client.render.AraigneeRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.AraigneeMiniEntity.TYPE, ctx -> new GoblinRenderer<>(ctx,
            new GoblinModel<>("geo/araignee_mini.geo.json", "textures/entity/araignee_mini.png",
                "animations/araignee_mini.animation.json"), 1.0f, 0.32f, true));
        EntityRendererRegistry.register(com.dungeonmod.entity.OgreEntity.TYPE, com.dungeonmod.client.render.OgreRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.MinotaurEntity.TYPE, com.dungeonmod.client.render.MinotaurRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.BarmanEntity.TYPE, com.dungeonmod.client.render.BarmanRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.GaspardEntity.TYPE, com.dungeonmod.client.render.GaspardRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.EliasEntity.TYPE, com.dungeonmod.client.render.EliasRenderer::new);
        // Coffres de récompense : rendu GeckoLib (couvercle animé à l'ouverture/fermeture).
        BlockEntityRendererFactories.register(com.dungeonmod.block.RewardChests.BLOCK_ENTITY_TYPE,
            ctx -> new com.dungeonmod.client.render.RewardChestRenderer());



        SpinCameraHandler.init();
        DentDeLoupHandler.init();
        SyrinxHandler.init();
        SubtitleOverlay.init();
        CyclopsCutsceneClient.init();

        // Receivers enregistrés une seule fois (et non à chaque connexion au monde).
        ClientPlayNetworking.registerGlobalReceiver(TradesPayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                var screen = context.client().currentScreen;
                if (screen instanceof ShopScreen cts && cts.getScreenHandler().syncId == payload.syncId()) {
                    cts.getScreenHandler().npcId = payload.npcId();
                    cts.getScreenHandler().npcName = payload.npcName();
                    cts.getScreenHandler().hasBuyMode = payload.hasBuyMode();
                    cts.getScreenHandler().hasSellMode = payload.hasSellMode();
                    cts.applyNpcConfig();
                    cts.setTrades(payload.trades());
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(SubtitlePayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                SubtitleOverlay.showSubtitles(payload.speakerName(), payload.lines(), payload.canOpenShop());
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(com.dungeonmod.network.BossCutscenePayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                if (payload.start()) CyclopsCutsceneClient.start(payload);
                else CyclopsCutsceneClient.stop();
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(com.dungeonmod.network.BeerStrengthPayload.ID, (payload, context) -> {
            context.client().execute(() -> BeerStrengthData.setClientBeerMultiplier(payload.multiplier()));
        });
        ClientPlayNetworking.registerGlobalReceiver(com.dungeonmod.network.SabreSlashPayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                if (context.client().player != null) SabreAnimationClient.play(context.client().player.getUuid());
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(com.dungeonmod.network.DisarmPayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                if (context.client().player != null) SabreAnimationClient.playDisarm(context.client().player.getUuid());
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(com.dungeonmod.network.CombatStatePayload.ID, (payload, context) -> {
            context.client().execute(() -> MusicController.setCombatActive(payload.inCombat()));
        });
        ClientPlayNetworking.registerGlobalReceiver(com.dungeonmod.network.DungeonZonePayload.ID, (payload, context) -> {
            context.client().execute(() -> MusicController.setDungeonZone(payload.zone()));
        });
        ClientPlayNetworking.registerGlobalReceiver(com.dungeonmod.network.DungeonMapPayload.ID, (payload, context) -> {
            context.client().execute(() -> context.client().setScreen(
                new com.dungeonmod.screen.DungeonMapScreen(payload)));
        });
        ClientPlayNetworking.registerGlobalReceiver(com.dungeonmod.network.EpeeCooldownPayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                if (context.client().player != null) {
                    com.dungeonmod.gameplay.PlayerModState.of(context.client().player)
                        .epeeBlockData.cooldownEnd = System.currentTimeMillis() + payload.durationMs();
                }
            });
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> resetClientState());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            var player = client.player;
            if (client.world == null || player == null) return;
            // Ré-enregistre la couche après une mort/respawn (nouvelle instance de joueur client).
            if (sabreAnimPlayer == player) return;
            sabreAnimPlayer = player;
            SabreComboData.animRegistered = true;
            var animStack = PlayerAnimationAccess.getPlayerAnimLayer(player);
            ModifierLayer<IAnimation> layer = new ModifierLayer<>();
            animStack.addAnimLayer(42, layer);
            SabreAnimationClient.registerLayer(player.getUuid(), layer);
        });

        // Signale au serveur quand la touche ESPACE est pressée/relâchée (cape du voyageur)
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null || client.player == null) { capeJumpSent = false; return; }
            boolean pressed = client.options.jumpKey.isPressed();
            if (pressed != capeJumpSent) {
                capeJumpSent = pressed;
                ClientPlayNetworking.send(new com.dungeonmod.network.JumpStatePayload(pressed));
            }
        });
    }

    private static boolean capeJumpSent = false;
    private static net.minecraft.client.network.ClientPlayerEntity sabreAnimPlayer = null;

    /** Libère les couches d'animation et états HUD liés à l'ancienne session client. */
    private static void resetClientState() {
        MusicController.stop();
        AmbientSoundController.reset();
        capeJumpSent = false;
        SabreComboData.animRegistered = false;
        sabreAnimPlayer = null;
        SabreAnimationClient.clear();
        SpinCameraHandler.reset();
        SyrinxHandler.reset();
        DentDeLoupHandler.reset();
        SubtitleOverlay.stop();
        CyclopsCutsceneClient.stop();
        BeerStrengthData.resetClient();
    }
}
