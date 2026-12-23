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
import com.dungeonmod.entity.StoneThrowerGoblinEntity;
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

public class DungeonModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Les offres de troc sont aussi lues côté client (onglet Troc) : sur un
        // serveur dédié, SELL_TRADE_REGISTRY n'est pas initialisé par le serveur.
        com.dungeonmod.shop.SellTradeRegistry.init();
        MusicController.init();
        AmbientSoundController.init();
        HandledScreens.register(ModScreenHandlers.SAC_SCREEN_HANDLER, SacScreen::new);
        HandledScreens.register(ModScreenHandlers.SHOP_SCREEN_HANDLER, ShopScreen::new);
        EntityRendererRegistry.register(BoomerangEntity.BOOMERANG_TYPE, BoomerangEntityRenderer::new);
        EntityRendererRegistry.register(StoneEntity.STONE_TYPE, ctx -> new net.minecraft.client.render.entity.FlyingItemEntityRenderer<>(ctx, 0.7f, false));
        EntityRendererRegistry.register(StoneEntity.CYCLOPS_STONE_TYPE, ctx -> new net.minecraft.client.render.entity.FlyingItemEntityRenderer<>(ctx, 1.0f, true));
        EntityRendererRegistry.register(StoneThrowerGoblinEntity.THROWER_TYPE, net.minecraft.client.render.entity.ZombieEntityRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.OgreEntity.TYPE, com.dungeonmod.client.render.OgreRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.GoblinMinibossEntity.TYPE, com.dungeonmod.client.render.GoblinMinibossRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.MinotaurEntity.TYPE, com.dungeonmod.client.render.MinotaurRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.BarmanEntity.TYPE, com.dungeonmod.client.render.BarmanRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.GaspardEntity.TYPE, com.dungeonmod.client.render.GaspardRenderer::new);
        EntityRendererRegistry.register(com.dungeonmod.entity.EliasEntity.TYPE, com.dungeonmod.client.render.EliasRenderer::new);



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
            if (SabreComboData.animRegistered) return;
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

    /** Libère les couches d'animation et états HUD liés à l'ancienne session client. */
    private static void resetClientState() {
        MusicController.stop();
        AmbientSoundController.reset();
        capeJumpSent = false;
        SabreComboData.animRegistered = false;
        SabreAnimationClient.clear();
        SpinCameraHandler.reset();
        SyrinxHandler.reset();
        DentDeLoupHandler.reset();
        SubtitleOverlay.stop();
        CyclopsCutsceneClient.stop();
        BeerStrengthData.resetClient();
    }
}
