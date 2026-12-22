package com.bettercontent.betterindustrialheat.mixin.food;

import com.bettercontent.betterindustrialheat.food.FoodStackMergeService;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineEntity", remap = false)
abstract class SauceMachineOutputMixin {
    @Redirect(method = "canOutput", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameTags(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z", remap = true))
    private boolean heatSync$canStack(ItemStack current, ItemStack batch) {
        return FoodStackMergeService.canMerge(current, batch);
    }

    @Redirect(method = "output", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;grow(I)V", remap = true))
    private void heatSync$commitOutput(ItemStack current, int moved, int slot, ItemStack batch) {
        if (current.isEdible()) FoodStackMergeService.mergeInto(current, current, batch, moved);
        current.grow(moved);
    }
}
