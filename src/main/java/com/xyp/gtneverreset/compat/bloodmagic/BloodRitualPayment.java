package com.xyp.gtneverreset.compat.bloodmagic;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.MinecraftForge;

import WayofTime.alchemicalWizardry.ModItems;
import WayofTime.alchemicalWizardry.api.event.ItemDrainNetworkEvent;
import WayofTime.alchemicalWizardry.api.items.interfaces.IBindable;
import WayofTime.alchemicalWizardry.api.rituals.RitualComponent;
import WayofTime.alchemicalWizardry.api.soulNetwork.SoulNetworkHandler;
import WayofTime.alchemicalWizardry.common.items.ItemRitualDiviner;
import cpw.mods.fml.common.eventhandler.Event;

public final class BloodRitualPayment {

    private final EntityPlayerMP player;
    private final String owner;
    private int stones, maxRune;
    private boolean failed;

    public BloodRitualPayment(EntityPlayerMP player) {
        this.player = player;
        owner = SoulNetworkHandler.getUsername(player);
    }

    public static ItemStack diviner(int maxRune) {
        return new ItemStack(ModItems.itemRitualDiviner, 1, Math.max(0, maxRune - RitualComponent.AIR));
    }

    public static int costPerStone() {
        return ((ItemRitualDiviner) ModItems.itemRitualDiviner).getEnergyUsed();
    }

    public void require(Block block, int meta) {
        if (block != BloodRitualAdapter.stone()) return;
        stones++;
        maxRune = Math.max(maxRune, meta);
    }

    public boolean ready() {
        if (stones == 0 || player.capabilities.isCreativeMode) return true;
        if (findDiviner() == null) return missingDiviner();
        long total = (long) stones * costPerStone();
        if (total > Integer.MAX_VALUE || !SoulNetworkHandler.canSyphonFromOnlyNetwork(owner, (int) total))
            return insufficientLP(total);
        return true;
    }

    public boolean pay(Block block) {
        if (block != BloodRitualAdapter.stone() || player.capabilities.isCreativeMode) return true;
        ItemStack tool = findDiviner();
        if (tool == null || !IBindable.checkAndSetItemOwner(tool, player)
            || !owner.equals(SoulNetworkHandler.getOwnerName(tool))) return missingDiviner();

        // Keep the diviner's drain event, but never substitute player health for missing LP during a batch.
        var event = new ItemDrainNetworkEvent(player, owner, tool, costPerStone());
        if (MinecraftForge.EVENT_BUS.post(event) || event.getResult() == Event.Result.DENY
            || event.shouldDamage
            || event.drainAmount < 0
            || !owner.equals(event.ownerNetwork)) {
            // #tr gtneverreset.projector.build.ritual_denied
            // # Blood Magic did not allow a safe LP payment. Ritual construction stopped.
            // # zh_CN 血魔法未允许安全扣除 LP，仪式搭建已停止。
            return fail("gtneverreset.projector.build.ritual_denied");
        }
        if (event.drainAmount > 0
            && SoulNetworkHandler.syphonFromNetwork(owner, event.drainAmount) != event.drainAmount)
            return insufficientLP(event.drainAmount);
        return true;
    }

    public boolean failed() {
        return failed;
    }

    private ItemStack findDiviner() {
        ItemStack unbound = null;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null || stack.stackSize <= 0 || stack.getItem() != ModItems.itemRitualDiviner) continue;
            var tool = (ItemRitualDiviner) stack.getItem();
            if (RitualComponent.AIR + tool.getMaxRuneDisplacement(stack) < maxRune) continue;
            String binding = stack.hasTagCompound() ? SoulNetworkHandler.getOwnerName(stack) : "";
            if (owner.equals(binding)) return stack;
            if (binding.isEmpty() && unbound == null) unbound = stack;
        }
        return unbound;
    }

    private boolean missingDiviner() {
        // #tr gtneverreset.projector.build.ritual_diviner
        // # Carry a suitable Ritual Diviner bound to you or an unbound one in your inventory.
        // # zh_CN 请在背包里放入等级足够的仪式推测杖，可用绑定自己的杖或未绑定的杖。
        return fail("gtneverreset.projector.build.ritual_diviner");
    }

    private boolean insufficientLP(long amount) {
        // #tr gtneverreset.projector.build.ritual_lp
        // # Your Soul Network needs at least %s LP for this placement.
        // # zh_CN 灵魂网络中的 LP 不足，本次放置至少需要 %s LP。
        return fail("gtneverreset.projector.build.ritual_lp", amount);
    }

    private boolean fail(String key, Object... args) {
        failed = true;
        player.addChatMessage(new ChatComponentTranslation(key, args));
        return false;
    }
}
