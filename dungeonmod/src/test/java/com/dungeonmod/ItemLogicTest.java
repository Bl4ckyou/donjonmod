package com.dungeonmod;

import com.dungeonmod.item.CustomItem;
import com.dungeonmod.item.CustomItemComponents;
import com.dungeonmod.shop.SellTradeRegistry;
import com.dungeonmod.util.CustomItemName;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ItemLogicTest {

    @BeforeAll
    static void boot() {
        TestBootstrap.ensure();
    }

    @Test
    void allCustomItemsCreateValidStacks() {
        assertTrue(ModItems.getIds().size() >= 70, "items custom enregistrés");
        for (String id : ModItems.getIds()) {
            CustomItem item = ModItems.get(id);
            assertNotNull(item, id);
            ItemStack stack = item.createStack();
            assertFalse(stack.isEmpty(), id);
            var stored = CustomItemName.idOf(stack);
            assertNotNull(stored, id);
            assertEquals(id, stored.getPath(), id);
            assertTrue(ModItems.matches(id, stack), id);
            assertTrue(CustomItemName.is(stack, id), id);
            assertFalse(CustomItemName.is(stack, id + "_inconnu"), id);
            assertEquals(1, stack.getCount(), id);
            assertNotNull(stack.get(DataComponentTypes.CUSTOM_NAME), id);
        }
    }


    @Test
    void allCustomItemsHavePlainNamesAndTooltips() {
        // Les items du mod n'ont pas de couleur/rareté : aucun code § dans le nom affiché.
        for (String id : ModItems.getIds()) {
            ItemStack stack = ModItems.get(id).createStack();
            String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
            assertFalse(name.contains("§"), id + " a encore une couleur dans son nom : " + name);
            var content = com.dungeonmod.item.ItemTooltips.build(stack);
            assertNotNull(content, "tooltip manquant pour " + id);
            assertEquals(name, content.title(), id);
            assertFalse(content.summary().isBlank(), "résumé vide pour " + id);
            assertTrue(content.details().size() <= 6, "trop de détails pour " + id);
        }
    }

    @Test
    void tooltipContentMatchesUpdatedMechanics() {
        var heros = com.dungeonmod.item.ItemTooltips.build(ModItems.get("plastron_heros").createStack());
        assertFalse(heros.summary().contains("Reflette"));
        assertTrue(heros.summary().contains("renvoie"));
        assertTrue(String.join(" ", heros.details()).contains("devant"));

        var epee = com.dungeonmod.item.ItemTooltips.build(ModItems.get("epee").createStack());
        assertTrue(String.join(" ", epee.stats()).contains("d'affilée"),
            "plus d'anglicisme 'dos à dos' dans les parades");

        var casqueChasseur = com.dungeonmod.item.ItemTooltips.build(ModItems.get("casque_chasseur").createStack());
        assertTrue(String.join(" ", casqueChasseur.details()).contains("nom"));
        assertTrue(String.join(" ", casqueChasseur.details()).contains("dégâts"));

        var chasseur = com.dungeonmod.item.ItemTooltips.build(ModItems.get("jambiere_chasseur").createStack());
        String chasseurDetails = String.join(" ", chasseur.details());
        assertTrue(chasseurDetails.contains("annulés"));
        assertTrue(chasseurDetails.contains("plus attaquer"));
        assertTrue(chasseurDetails.contains("boss"));

        var crane = com.dungeonmod.item.ItemTooltips.build(ModItems.get("crane_squelette").createStack());
        String craneDetails = String.join(" ", crane.details());
        assertTrue(craneDetails.contains("5 blocs") && craneDetails.contains("12 blocs"));
        assertTrue(craneDetails.contains("miniboss"));

        var cape = com.dungeonmod.item.ItemTooltips.build(ModItems.get("cape_du_voyageur").createStack());
        assertFalse((cape.summary() + " " + String.join(" ", cape.details())).toLowerCase().contains("mal de mer"));

        var casqueLourd = com.dungeonmod.item.ItemTooltips.build(ModItems.get("casque_lourd").createStack());
        assertTrue(String.join(" ", casqueLourd.stats()).contains("Absorption"));
        assertTrue(String.join(" ", casqueLourd.details()).contains("ancre"));

        var lance = com.dungeonmod.item.ItemTooltips.build(ModItems.get("lance").createStack());
        String lanceStats = String.join(" ", lance.stats());
        assertTrue(lanceStats.contains("3 cœurs"));
        assertFalse(lanceStats.contains("1,5"));

        var arc = com.dungeonmod.item.ItemTooltips.build(ModItems.get("arc_heros").createStack());
        String arcStats = String.join(" ", arc.stats());
        assertTrue(arcStats.contains("Base : 3 cœurs") && arcStats.contains("Sang I : 5 cœurs")
            && arcStats.contains("Sang II : 7 cœurs"));

        ItemStack sang2 = ModItems.get("fleche").createStack();
        com.dungeonmod.item.FlecheComboData.enterSang2(sang2);
        var fleche = com.dungeonmod.item.ItemTooltips.build(sang2);
        assertEquals("Flèche Sang II", fleche.title());
        assertTrue(String.join(" ", fleche.stats()).contains("7 cœurs"));

        ItemStack baguette = ModItems.get("baguette_feu").createStack();
        com.dungeonmod.item.BaguetteData.setWandType(baguette, "glace");
        var baguetteTip = com.dungeonmod.item.ItemTooltips.build(baguette);
        assertEquals("Baguette de glace", baguetteTip.title());
        assertTrue(String.join(" ", baguetteTip.stats()).contains("1 cœur"));
    }


    @Test
    void tooltipTextDecoratesClicksAndStatsWithIcons() {
        var icons = com.dungeonmod.client.TooltipIcon.class;
        assertEquals("{LMB} tire une boule de feu.", com.dungeonmod.client.TooltipIcon.decorate("Clic gauche : tire une boule de feu."));
        assertEquals("{RMB} maintenu 1 s puis relâcher : lancer.", com.dungeonmod.client.TooltipIcon.decorate("Clic droit maintenu 1 s puis relâcher : lancer."));
        assertEquals("{SWORD} Dégâts : 0,5{HEART}", com.dungeonmod.client.TooltipIcon.decorate("Dégâts : 0,5 cœur"));
        assertEquals("{SWORD} Dégâts : 2{HEART}", com.dungeonmod.client.TooltipIcon.decorate("Dégâts : 2 cœurs"));
        assertEquals("{SHIELD} Protection : 17 %", com.dungeonmod.client.TooltipIcon.decorate("Protection : 17 %"));
        assertEquals("{ABSORB} Absorption : 1{ABSORB}", com.dungeonmod.client.TooltipIcon.decorate("Absorption : 1 cœur"));
        assertEquals("En l'air : {SHIFT} pour plonger.", com.dungeonmod.client.TooltipIcon.decorate("En l'air : SHIFT pour plonger."));
        assertEquals("maintenir {SPACE} pour descendre", com.dungeonmod.client.TooltipIcon.decorate("maintenir ESPACE pour descendre"));
        assertEquals("{STUN} Étourdit 2 s", com.dungeonmod.client.TooltipIcon.decorate("Étourdit 2 s"));
        // Les grandes icônes occupent leur largeur réelle dans le flux du texte.
        assertEquals(15, com.dungeonmod.client.TooltipIcon.SPACE.width());
        assertEquals(17, com.dungeonmod.client.TooltipIcon.SPACE.advance());
        assertEquals(11, com.dungeonmod.client.TooltipIcon.SPEED.width());
        assertEquals(13, com.dungeonmod.client.TooltipIcon.SPEED.advance());
        assertEquals(9, com.dungeonmod.client.TooltipIcon.HEART.width());
        assertEquals(11, com.dungeonmod.client.TooltipIcon.HEART.advance());
        for (com.dungeonmod.client.TooltipIcon icon : com.dungeonmod.client.TooltipIcon.values()) {
            assertEquals(7, icon.height(), icon + " doit faire 7 px de haut comme les capitales");
        }
        assertNotNull(icons);
    }

    @Test
    void torchBurnDurationIsCapped() {
        assertEquals(3.0f, com.dungeonmod.item.TorcheHelper.burnSeconds(1.0f), 0.001f);
        assertEquals(4.5f, com.dungeonmod.item.TorcheHelper.burnSeconds(1.5f), 0.001f);
        assertEquals(6.0f, com.dungeonmod.item.TorcheHelper.burnSeconds(2.5f), 0.001f);
        assertEquals(6.0f, com.dungeonmod.item.TorcheHelper.burnSeconds(10.0f), 0.001f);
    }

    @Test
    void specialItemsArePartOfGlobalRegistry() {
        assertNotNull(ModItems.get("sac"));
        assertNotNull(ModItems.get("bout_tissu"));
        assertTrue(ModItems.get("sac").vanillaItem instanceof com.dungeonmod.item.SacItem);
        assertTrue(ModItems.get("bout_tissu").vanillaItem instanceof com.dungeonmod.item.BoutTissuItem);
    }

    @Test
    void skeletonLootFollowsSharedLootEntryRules() {
        java.util.Random rand = new java.util.Random(20261224L);
        var V = com.dungeonmod.entity.DungeonSkeletonEntity.Variant.class;
        assertTrue(com.dungeonmod.loot.DungeonLoot.rollSkeletonLoot(
            com.dungeonmod.entity.DungeonSkeletonEntity.Variant.GENERAL, rand).isEmpty(),
            "le général squelette ne lâche rien");
        java.util.Set<String> normalIds = new java.util.HashSet<>();
        boolean heart = false, shield = false, lance = false, arrow = false, bow = false, heavy = false;
        for (int i = 0; i < 6000; i++) {
            var normal = com.dungeonmod.loot.DungeonLoot.rollSkeletonLoot(
                com.dungeonmod.entity.DungeonSkeletonEntity.Variant.NORMAL, rand);
            for (var st : normal) {
                String id = CustomItemName.idOf(st) == null ? null : CustomItemName.idOf(st).getPath();
                assertNotNull(id);
                normalIds.add(id);
                if ("coeur".equals(id)) heart = true;
            }
            for (var st : com.dungeonmod.loot.DungeonLoot.rollSkeletonLoot(
                    com.dungeonmod.entity.DungeonSkeletonEntity.Variant.LIEUTENANT, rand)) {
                String id = CustomItemName.idOf(st) == null ? null : CustomItemName.idOf(st).getPath();
                if ("bouclier".equals(id)) shield = true;
                if (id != null && java.util.Set.of("casque_lourd", "plastron_lourd", "jambiere_lourde", "bottes_lourdes").contains(id)) heavy = true;
            }
            for (var st : com.dungeonmod.loot.DungeonLoot.rollSkeletonLoot(
                    com.dungeonmod.entity.DungeonSkeletonEntity.Variant.SPEARMAN, rand)) {
                if ("lance".equals(CustomItemName.idOf(st) == null ? "" : CustomItemName.idOf(st).getPath())) lance = true;
            }
            for (var st : com.dungeonmod.loot.DungeonLoot.rollSkeletonLoot(
                    com.dungeonmod.entity.DungeonSkeletonEntity.Variant.ARCHER, rand)) {
                String id = CustomItemName.idOf(st) == null ? "" : CustomItemName.idOf(st).getPath();
                if ("fleche".equals(id)) arrow = true;
                if ("arc_heros".equals(id)) bow = true;
            }
        }
        assertTrue(normalIds.contains("os"));
        assertTrue(normalIds.contains("poussiere_de_pierre"));
        assertTrue(heart, "les squelettes peuvent lâcher un cœur (hors général)");
        assertTrue(shield && heavy && lance && arrow && bow);
    }

    @Test
    void legacyStacksWithoutComponentStillMatchByName() {
        CustomItem dague = ModItems.get("dague");
        ItemStack old = new ItemStack(dague.vanillaItem);
        old.set(DataComponentTypes.CUSTOM_NAME, net.minecraft.text.Text.literal(dague.displayName));
        assertNull(CustomItemName.idOf(old));
        assertTrue(dague.matches(old));
        assertTrue(CustomItemName.is(old, "dague"));
    }

    @Test
    void cyclopsTradeRewardsExist() {
        for (String id : List.of("os", "pomme_rouge", "bottes_sept_lieues", "ongle_cyclope",
                "biere_brune", "biere_viking", "denier", "conseil", "fiole", "glaive", "hache_fer",
                "cape_du_voyageur", "chope_biere")) {
            assertNotNull(ModItems.get(id), "item référencé manquant : " + id);
        }
    }

    @Test
    void sellOffersInitialisedAndMatchBeers() {
        SellTradeRegistry.init();
        var offers = SellTradeRegistry.getOffers("gaspard");
        assertFalse(offers.isEmpty(), "Gaspard doit avoir une offre de troc");
        ItemStack viking = ModItems.get("biere_viking").createStack();
        ItemStack brune = ModItems.get("biere_brune").createStack();
        assertTrue(SellTradeRegistry.isItemAccepted("gaspard", viking));
        assertTrue(SellTradeRegistry.isItemAccepted("gaspard", brune));
        assertFalse(SellTradeRegistry.isItemAccepted("gaspard", ModItems.get("pomme_rouge").createStack()));
        assertTrue(offers.get(0).matches(viking));
    }

    @Test
    void wandTransformationUpdatesLogicalType() {
        ItemStack feu = ModItems.get("baguette_feu").createStack();
        assertEquals("feu", com.dungeonmod.item.BaguetteData.getWandType(feu));
        com.dungeonmod.item.BaguetteData.setWandType(feu, "glace");
        com.dungeonmod.item.BaguetteData.setWandModel(feu, "glace");
        assertEquals("glace", com.dungeonmod.item.BaguetteData.getWandType(feu),
            "une baguette transformée doit être reconnue comme son nouveau type");
        assertTrue(CustomItemName.is(feu, "baguette_glace"));
        assertFalse(CustomItemName.is(feu, "baguette_feu"));
    }

    @Test
    void modeledItemsExposeCustomItemModel() {
        // Tout item qui possède une définition assets/dungeonmod/items/<id>.json
        // doit être créé avec registerModeled (composant ITEM_MODEL), sinon il
        // affiche le modèle vanilla de son item de base.
        for (String id : ModItems.getIds()) {
            java.nio.file.Path def = java.nio.file.Path.of("src/main/resources/assets/dungeonmod/items", id + ".json");
            if (!java.nio.file.Files.exists(def)) continue;
            ItemStack stack = ModItems.get(id).createStack();
            var model = stack.get(DataComponentTypes.ITEM_MODEL);
            assertNotNull(model, "ITEM_MODEL manquant pour " + id);
            assertEquals(id, model.getPath(), id);
        }
    }

    @Test
    void vanillaAppearanceItemsStayVanilla() {
        // Armures : aucun modèle d'item custom, apparence de l'armure vanilla.
        for (String id : List.of("casque_chasseur", "casque_lourd", "plastron_lourd",
                "jambiere_lourde", "bottes_lourdes")) {
            ItemStack stack = ModItems.get(id).createStack();
            var model = stack.get(DataComponentTypes.ITEM_MODEL);
            assertTrue(model == null || !"dungeonmod".equals(model.getNamespace()),
                id + " doit garder son modèle vanilla");
        }
        // Bâton, os et flèche ont un modèle de charge (using_item) mais uniquement
        // des textures vanilla : aucune texture PNG custom ne doit exister.
        for (String id : List.of("baton", "os", "fleche")) {
            ItemStack stack = ModItems.get(id).createStack();
            var model = stack.get(DataComponentTypes.ITEM_MODEL);
            assertNotNull(model, id + " doit utiliser son modèle de charge");
            assertEquals("dungeonmod", model.getNamespace());
            java.nio.file.Path modelFile = java.nio.file.Path.of(
                "src/main/resources/assets/dungeonmod/models/item", model.getPath() + ".json");
            assertTrue(java.nio.file.Files.exists(modelFile), "modèle manquant : " + modelFile);
            try {
                String json = java.nio.file.Files.readString(modelFile);
                assertTrue(json.contains("minecraft:item/"), id + " doit utiliser une texture vanilla");
            } catch (java.io.IOException e) {
                fail(e);
            }
        }
        for (String id : List.of("casque_chasseur", "casque_lourd", "plastron_lourd",
                "jambiere_lourde", "bottes_lourdes", "baton", "os", "fleche")) {
            assertFalse(java.nio.file.Files.exists(java.nio.file.Path.of(
                "src/main/resources/assets/dungeonmod/textures/item", id + ".png")),
                "texture custom supprimée attendue : " + id);
        }
    }

    @Test
    void whiteKeyDoesNotOpenIronDoors() {
        ItemStack cle = ModItems.get("cle").createStack();
        ItemStack cleBlanche = ModItems.get("cle_blanche").createStack();
        assertTrue(com.dungeonmod.gameplay.ItemChecks.isKey(cle));
        assertFalse(com.dungeonmod.gameplay.ItemChecks.isKey(cleBlanche),
            "la clé blanche est réservée à la porte pale du jardin");
        assertTrue(com.dungeonmod.gameplay.ItemChecks.isWhiteKey(cleBlanche));
    }

    @Test
    void sangDataPreservesOtherCustomData() {
        ItemStack fleche = ModItems.get("fleche").createStack();
        var nbt = new net.minecraft.nbt.NbtCompound();
        nbt.putString("autre", "valeur");
        fleche.set(DataComponentTypes.CUSTOM_DATA, net.minecraft.component.type.NbtComponent.of(nbt));
        com.dungeonmod.item.FlecheComboData.enterSang1(fleche);
        assertTrue(com.dungeonmod.item.FlecheComboData.isSangActive(fleche));
        var cust = fleche.get(DataComponentTypes.CUSTOM_DATA);
        assertNotNull(cust);
        assertEquals("valeur", cust.copyNbt().getString("autre"));
        com.dungeonmod.item.FlecheComboData.revertArrow(fleche);
        cust = fleche.get(DataComponentTypes.CUSTOM_DATA);
        assertNotNull(cust, "les autres données custom doivent survivre au revert");
        assertEquals("valeur", cust.copyNbt().getString("autre"));
        assertEquals(0, com.dungeonmod.item.FlecheComboData.getSangLevel(fleche));
    }

    @Test
    void immortaliteTotemUsesVanillaTotemBase() {
        // Le totem custom doit rester un vrai TOTEM_OF_UNDYING pour que la
        // protection vanilla s'active avant toute mort (et n'entraîne pas de fin de run).
        CustomItem totem = ModItems.get("totem_immortalite");
        assertNotNull(totem);
        assertEquals(net.minecraft.item.Items.TOTEM_OF_UNDYING, totem.vanillaItem);
        ItemStack stack = totem.createStack();
        assertTrue(stack.isOf(net.minecraft.item.Items.TOTEM_OF_UNDYING));
        assertTrue(CustomItemName.is(stack, "totem_immortalite"));
    }

    @Test
    void armorAttackBonusesMatchTheirArmorIds() {
        // Chaque pièce d'armure avec un bonus d'attaque doit exister et être portable.
        for (String id : List.of("casque_chasseur", "plastron_chasseur", "crane_squelette", "casque_lourd",
                "casque_mineur", "jambiere_lourde", "bottes_lourdes", "plastron_glouton",
                "cape_du_voyageur", "jambiere_voyageur", "jambiere_chasseur", "bottes_sept_lieues",
                "bottes_apollon")) {
            assertNotNull(ModItems.get(id), "armure manquante : " + id);
        }
        ItemStack cape = ModItems.get("cape_du_voyageur").createStack();
        assertNotNull(cape.get(DataComponentTypes.EQUIPPABLE), "la cape doit être équipable");
    }

    @Test
    void goblinCrownIsEquippableAndHasDenierEffect() {
        CustomItem crown = ModItems.get("couronne_gobeline");
        assertNotNull(crown, "la Couronne gobeline doit exister");
        ItemStack stack = crown.createStack();
        assertNotNull(stack.get(DataComponentTypes.EQUIPPABLE), "la couronne doit être équipable sur la tête");
        assertTrue(com.dungeonmod.gameplay.GoblinCrown.DENIER_DROP_CHANCE > 0.0
            && com.dungeonmod.gameplay.GoblinCrown.DENIER_DROP_CHANCE < 1.0);
    }

}
