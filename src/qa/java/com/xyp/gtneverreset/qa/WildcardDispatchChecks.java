package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternGenerator;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardMaterials;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardModelState;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.StringFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.SimpleIOComponent;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.AEApi;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.storage.data.IAEItemStack;
import appeng.container.ContainerNull;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.common.tileentities.machines.IDualInputHatch;

@Mod(
    modid = "wildcarddispatchqa",
    name = "Wildcard dispatch QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class WildcardDispatchChecks {

    private final List<Station> stations = new ArrayList<>();
    private int ticks;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var result = Path.of(System.getProperty("gtnr.wildcard.server.result"));
        try {
            if (++ticks == 1) {
                var world = server.worldServerForDimension(0);
                world.theChunkProviderServer.loadChunk(0, 0);
                place(world, 1, GTNRItemList.CircuitMEPatternBuffer.get(1), true);
                place(world, 4, GTNRItemList.SuperMTEHatchCraftingInputME.get(1), false);
                place(world, 7, GTNRItemList.CircuitMEPatternBuffer.get(1), false);
                place(world, 10, GTNRItemList.CrossRecipeMEPatternBuffer.get(1), false);
                place(world, 13, ItemList.Hatch_CraftingInput_Bus_ME_ItemOnly.get(1), false);
                return;
            }
            if (ticks < 20 || ticks < 200 && stations.stream()
                .anyMatch(station -> !station.proxy.isActive())) return;
            for (Station station : stations) station.check();
            Files.writeString(result, "PASS\n");
        } catch (Throwable error) {
            Files.writeString(result, "FAIL " + error + "\n");
            error.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private void place(World world, int x, ItemStack machine, boolean rods) throws Exception {
        world.setBlock(x, 80, 4, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, 80, 4);
        tile.setInitialValuesAsNBT(null, (short) machine.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.enableWorking();
        tile.updateEntity();
        var hatch = tile.getMetaTileEntity();
        var proxy = ((IGridProxyable) hatch).getProxy();
        var cell = new TileCreativeEnergyCell();
        cell.setWorldObj(world);
        cell.xCoord = x;
        cell.yCoord = 80;
        cell.zCoord = 2;
        cell.getProxy()
            .onReady();
        proxy.onReady();
        AEApi.instance()
            .createGridConnection(
                cell.getProxy()
                    .getNode(),
                proxy.getNode());

        var pattern = GTNRItemList.WildcardPattern.get(1);
        WildcardPatternGenerator.markAsWildcard(pattern);
        if (rods) {
            PatternRecipeMap.write(pattern, RecipeMaps.extruderRecipes.unlocalizedName);
            WildcardModelState.setFilters(pattern, List.of(new StringFilterComponent("^BlackMetal$", true)));
            WildcardModelState.setInputs(
                pattern,
                List.of(
                    new PrefixIOComponent(OrePrefixes.ingot, 64),
                    new SimpleIOComponent(ItemList.Shape_Extruder_Rod.get(0), 1)));
            WildcardModelState.setOutputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.stick, 128)));
        } else {
            WildcardModelState.setFilters(pattern, List.of(new StringFilterComponent("^(Iron|Copper|Tin)$", true)));
            WildcardModelState.setInputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.ingot, 1)));
            WildcardModelState.setOutputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.plate, 1)));
        }
        hatch.setInventorySlotContents(0, pattern.copy());
        if (!rods) hatch.setInventorySlotContents(1, pattern.copy());
        stations.add(new Station((ICraftingProvider) hatch, proxy, rods));
    }

    private record Station(ICraftingProvider provider, AENetworkProxy proxy, boolean rods) {

        private void check() throws Exception {
            require(proxy.isActive(), "AE grid did not activate");
            proxy.getGrid()
                .postEvent(new MENetworkCraftingPatternChange(provider, proxy.getNode()));
            if (rods) checkRods();
            else checkDispatch();
            System.out.println(
                "[wildcard-dispatch-qa] PASS " + provider.getClass()
                    .getSimpleName() + (rods ? " BlackMetal 64 -> 128" : " iron/copper refill and tin rejection"));
        }

        private void checkDispatch() throws Exception {
            var iron = option(OrePrefixes.plate, "Iron");
            var copper = option(OrePrefixes.plate, "Copper");
            var tin = option(OrePrefixes.plate, "Tin");
            for (int count = 1; count <= 2; count++) {
                require(deliver(iron), "iron delivery " + count);
                require(deliver(copper), "copper delivery " + count);
                require(!deliver(tin), "tin must wait until one of the two slots is empty");
                var slots = ((IDualInputHatch) provider).inventories();
                List<String> stored = new ArrayList<>();
                while (slots.hasNext()) {
                    var items = slots.next()
                        .getItemInputs();
                    require(items.length == 1 && items[0].stackSize == count, "incorrect or mixed slot contents");
                    stored.add(WildcardMaterials.parseItem(items[0]).materialName);
                }
                require(stored.size() == 2 && stored.containsAll(List.of("Iron", "Copper")), "stored " + stored);
            }
            // AE republishes options after a grid change. An empty slot must not steal the remaining copper work.
            var slots = ((IDualInputHatch) provider).inventories();
            while (slots.hasNext()) {
                var item = slots.next()
                    .getItemInputs()[0];
                if ("Iron".equals(WildcardMaterials.parseItem(item).materialName)) item.stackSize = 0;
            }
            proxy.getGrid()
                .postEvent(new MENetworkCraftingPatternChange(provider, proxy.getNode()));
            require(
                deliver(copper) && deliver(iron),
                "refilling after a grid refresh must reuse the active copper slot");
        }

        private void checkRods() throws Exception {
            var option = option(OrePrefixes.stick, "BlackMetal");
            var inputs = option.getAEInputs();
            var outputs = option.getAEOutputs();
            var molds = CircuitPatternCodec.molds(option);
            var die = ItemList.Shape_Extruder_Rod.get(0);
            var ingots = WildcardMaterials.makePrefixStack(OrePrefixes.ingot, "BlackMetal", 64);
            require(
                inputs.length == 1 && inputs[0] instanceof IAEItemStack item
                    && ItemStack.areItemStacksEqual(ingots, item.getItemStack()),
                "AE must request exactly 64 BlackMetal ingots");
            require(outputs.length == 1 && outputs[0].getStackSize() == 128, "AE must advertise 128 rods");
            require(molds.length == 1 && ItemStack.areItemStacksEqual(molds[0], die), "virtual rod die metadata");
            require(deliver(option), "rod delivery");
            var slot = ((CircuitMEPatternBuffer) provider).getPatternSlot(0);
            var stored = slot.getStoredItems();
            require(
                stored.size() == 1 && ItemStack.areItemStacksEqual(
                    ingots,
                    stored.get(0)
                        .getItemStack()),
                "physical ingots only");
            var visible = slot.getItemInputs();
            require(
                visible.length == 2 && Arrays.stream(visible)
                    .anyMatch(stack -> ItemStack.areItemStacksEqual(ingots, stack))
                    && Arrays.stream(visible)
                        .anyMatch(stack -> ItemStack.areItemStacksEqual(die, stack)),
                "machine must see the ingots and a zero-sized die");
        }

        private ICraftingPatternDetails option(OrePrefixes prefix, String material) throws Exception {
            var target = WildcardMaterials.makePrefixStack(prefix, material, 1);
            var options = proxy.getCrafting()
                .getCraftingMultiPatterns()
                .get(AEItemStack.create(target));
            require(options != null && options.size() == 1, "expected one AE option for " + material);
            return options.get(0);
        }

        private boolean deliver(ICraftingPatternDetails details) {
            var inputs = details.getAEInputs();
            var table = new MEInventoryCrafting(new ContainerNull(), inputs.length, 1);
            for (int i = 0; i < inputs.length; i++) table.setInventorySlotContents(i, inputs[i].copy());
            return provider.pushPattern(details, table);
        }

        private void require(boolean ok, String message) {
            if (!ok) throw new AssertionError(
                provider.getClass()
                    .getSimpleName() + " "
                    + message);
        }
    }
}
