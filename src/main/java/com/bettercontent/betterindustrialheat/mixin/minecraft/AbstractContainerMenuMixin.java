package com.bettercontent.betterindustrialheat.mixin.minecraft;

import com.bettercontent.betterindustrialheat.food.FoodStackMergeService;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerMenu.class)
abstract class AbstractContainerMenuMixin {
    @Unique private static final ThreadLocal<MergeCapture> HEAT_SYNC_CAPTURE = new ThreadLocal<>();

    // PICKUP decides whether to swap before Slot.safeInsert gets a chance to fold decay.
    @Redirect(method = "doClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameTags(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean heatSync$matchClick(ItemStack first, ItemStack second) {
        return FoodStackMergeService.canMerge(first, second);
    }

    @Redirect(method = "canItemQuickReplace", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameTags(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean heatSync$matchDragOrCollect(ItemStack first, ItemStack second) {
        return FoodStackMergeService.canMerge(first, second);
    }

    // The first setByPlayer is drag distribution: vanilla replaces the slot with a cursor copy.
    @Redirect(method = "doClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;setByPlayer(Lnet/minecraft/world/item/ItemStack;)V", ordinal = 0))
    private void heatSync$placeDrag(Slot slot, ItemStack replacement) {
        ItemStack before = slot.getItem();
        int moved = replacement.getCount() - before.getCount();
        if (before.isEdible() && moved >= 0) {
            if (moved == 0) return;
            FoodStackMergeService.mergeInto(replacement, before, replacement, moved);
        }
        slot.setByPlayer(replacement);
    }

    // The second tryRemove takes from an output slot onto a nonempty cursor.
    @Redirect(method = "doClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;tryRemove(IILnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;", ordinal = 1))
    private Optional<ItemStack> heatSync$takeOutput(Slot slot, int requested, int limit, Player player) {
        Optional<ItemStack> taken = slot.tryRemove(requested, limit, player);
        taken.ifPresent(this::heatSync$foldIntoCursor);
        return taken;
    }

    // Only PICKUP_ALL, not the earlier THROW call, grows the cursor after safeTake.
    @Redirect(method = "doClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;safeTake(IILnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/item/ItemStack;", ordinal = 1))
    private ItemStack heatSync$collect(Slot slot, int requested, int limit, Player player) {
        ItemStack taken = slot.safeTake(requested, limit, player);
        heatSync$foldIntoCursor(taken);
        return taken;
    }

    @Unique
    private void heatSync$foldIntoCursor(ItemStack taken) {
        ItemStack cursor = ((AbstractContainerMenu) (Object) this).getCarried();
        if (cursor.isEdible()) FoodStackMergeService.mergeInto(cursor, cursor, taken, taken.getCount());
    }

    @Inject(method = "moveItemStackTo", at = @At("HEAD"))
    private void heatSync$clearQuickMoveCapture(ItemStack source, int startIndex, int endIndex, boolean reverseDirection, CallbackInfoReturnable<Boolean> cir) {
        HEAT_SYNC_CAPTURE.remove();
    }

    @Redirect(
            method = "moveItemStackTo",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameTags(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z")
    )
    private boolean heatSync$allowThermalFoodMerge(ItemStack source, ItemStack destination) {
        boolean compatible = FoodStackMergeService.canMerge(source, destination);
        if (compatible) {
            HEAT_SYNC_CAPTURE.set(new MergeCapture(destination.copy(), source.copy()));
        }
        return compatible;
    }

    @Redirect(method = "moveItemStackTo", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;setCount(I)V", ordinal = 1))
    private void heatSync$averageCompleteQuickMove(ItemStack destination, int newCount, ItemStack source, int startIndex, int endIndex, boolean reverseDirection) {
        averageAndSet(destination, newCount, source);
    }

    @Redirect(method = "moveItemStackTo", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;setCount(I)V", ordinal = 2))
    private void heatSync$averagePartialQuickMove(ItemStack destination, int newCount, ItemStack source, int startIndex, int endIndex, boolean reverseDirection) {
        averageAndSet(destination, newCount, source);
    }

    private static void averageAndSet(ItemStack destination, int newCount, ItemStack source) {
        int movedCount = newCount - destination.getCount();
        MergeCapture capture = HEAT_SYNC_CAPTURE.get();
        HEAT_SYNC_CAPTURE.remove();
        if (capture != null) {
            FoodStackMergeService.mergeInto(destination, capture.destination(), capture.source(), movedCount);
        }
        destination.setCount(newCount);
    }

    @Inject(method = "moveItemStackTo", at = @At("RETURN"))
    private void heatSync$clearQuickMoveCaptureOnReturn(ItemStack source, int startIndex, int endIndex, boolean reverseDirection, CallbackInfoReturnable<Boolean> cir) {
        HEAT_SYNC_CAPTURE.remove();
    }

    @Unique private record MergeCapture(ItemStack destination, ItemStack source) {}
}
