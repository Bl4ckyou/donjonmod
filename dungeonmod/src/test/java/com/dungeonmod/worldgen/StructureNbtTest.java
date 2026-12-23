package com.dungeonmod.worldgen;

import com.dungeonmod.TestBootstrap;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Vérifie que les plans NBT se chargent et que chaque PNJ de taverne a un seul marqueur. */
class StructureNbtTest {

    @BeforeAll
    static void boot() {
        TestBootstrap.ensure();
        StructureLibrary.loadAll();
    }

    private static int countMarker(BlockState[][][] data, net.minecraft.block.Block block) {
        int count = 0;
        for (BlockState[][] slice : data) {
            for (BlockState[] row : slice) {
                if (row == null) continue;
                for (BlockState state : row) {
                    if (state != null && state.isOf(block)) count++;
                }
            }
        }
        return count;
    }

    @Test
    void tavernMarkersAreValidAndUniqueAcrossDungeon() {
        for (String id : new String[]{"T1", "T2", "T3", "T4"}) {
            assertNotNull(StructureLibrary.getData(id), "plan tavern manquant : " + id);
        }
        assertEquals(1, countMarker(StructureLibrary.getData("T1"), Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA),
            "Gaspard doit avoir exactement un marqueur (T1)");
        assertEquals(1, countMarker(StructureLibrary.getData("T2"), Blocks.GRAY_GLAZED_TERRACOTTA),
            "Elias doit avoir exactement un marqueur (T2)");
        assertEquals(1, countMarker(StructureLibrary.getData("T3"), Blocks.WHITE_GLAZED_TERRACOTTA),
            "Mira doit avoir exactement un marqueur (T3)");

        int gaspard = 0, elias = 0, mira = 0;
        for (String id : new String[]{"T1", "T2", "T3", "T4"}) {
            BlockState[][][] data = StructureLibrary.getData(id);
            gaspard += countMarker(data, Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA);
            elias += countMarker(data, Blocks.GRAY_GLAZED_TERRACOTTA);
            mira += countMarker(data, Blocks.WHITE_GLAZED_TERRACOTTA);
        }
        assertEquals(1, gaspard, "un seul Gaspard par donjon");
        assertEquals(1, elias, "un seul Elias par donjon");
        assertEquals(1, mira, "une seule Mira par donjon");
        // Le marqueur est bien sur un sol avec de l'air au-dessus (position d'apparition valide).
        BlockState[][][] t1 = StructureLibrary.getData("T1");
        assertTrue(t1[5][0][5].isOf(Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA));
        assertTrue(t1[5][1][5].isAir());
        BlockState[][][] t2 = StructureLibrary.getData("T2");
        assertTrue(t2[5][0][6].isOf(Blocks.GRAY_GLAZED_TERRACOTTA));
        assertTrue(t2[5][1][6].isAir());
    }
}
