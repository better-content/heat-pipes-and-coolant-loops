package com.bettercontent.betterindustrialheat.mixin.food;

import com.bettercontent.betterindustrialheat.food.FoodStackMergeService;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity", remap = false)
abstract class CookingPotOutputMixin {
    @Shadow public abstract ItemStackHandler getInventory();

    @Redirect(method = {"canCook", "moveMealToOutput", "useStoredContainersOnMeal"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameTags(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z", remap = true), require = 3)
    private boolean heatSync$canStackMeal(ItemStack first, ItemStack second) {
        return FoodStackMergeService.canMerge(first, second);
    }

    // Unlike canCook, this comparison is followed immediately by growth of the entire batch.
    @Redirect(method = "processCooking", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameTags(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z", remap = true))
    private boolean heatSync$commitBatch(ItemStack meal, ItemStack batch) {
        if (!FoodStackMergeService.canMerge(meal, batch)) return false;
        FoodStackMergeService.mergeInto(meal, meal, batch, batch.getCount());
        return true;
    }

    // Capture before the meal empties. The other shrink calls consume bowls, not servings.
    @Redirect(method = "moveMealToOutput", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V", remap = true))
    private void heatSync$serveDirect(ItemStack meal, int count) {
        heatSync$serve(meal, count);
    }

    @Redirect(method = "useStoredContainersOnMeal", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V", ordinal = 1, remap = true))
    private void heatSync$serveInContainers(ItemStack meal, int count) {
        heatSync$serve(meal, count);
    }

    private void heatSync$serve(ItemStack meal, int count) {
        ItemStack output = getInventory().getStackInSlot(8);
        FoodStackMergeService.mergeInto(output, output, meal, count);
        meal.shrink(count);
    }
}
