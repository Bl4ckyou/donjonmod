package com.dungeonmod.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accès en lecture à la géométrie réelle du conteneur pour ancrer le tooltip à côté de lui. */
@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {

    @Accessor("x")
    int dungeonmod$getGuiX();

    @Accessor("y")
    int dungeonmod$getGuiY();

    @Accessor("backgroundWidth")
    int dungeonmod$getGuiWidth();

    @Accessor("backgroundHeight")
    int dungeonmod$getGuiHeight();

    @Accessor("focusedSlot")
    Slot dungeonmod$getFocusedSlot();
}
