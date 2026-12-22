package com.bettercontent.betterindustrialheat.mixin.minecraft;

import com.bettercontent.betterindustrialheat.food.FoodStackMergeService;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(AbstractFurnaceBlockEntity.class)
abstract class AbstractFurnaceBlockEntityMixin {
    // Use the actual assembled batch, never a preview from canBurn or a second recipe roll.
    @Inject(method = "burn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;grow(I)V"),
            locals = LocalCapture.CAPTURE_FAILHARD)
    private void heatSync$mergeCookedBatch(RegistryAccess registries, Recipe<?> recipe, NonNullList<ItemStack> items,
                                           int limit, CallbackInfoReturnable<Boolean> cir,
                                           ItemStack input, ItemStack batch, ItemStack output) {
        if (output.isEdible()) FoodStackMergeService.mergeInto(output, output, batch, batch.getCount());
    }
}
