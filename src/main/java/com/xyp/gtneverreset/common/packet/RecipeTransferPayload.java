package com.xyp.gtneverreset.common.packet;

import java.io.IOException;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.xyp.gtneverreset.common.terminal.DualTerminalGuiObject;
import com.xyp.gtneverreset.utils.enums.PackagedRecipeType;

import appeng.api.storage.data.IAEStack;
import appeng.container.sync.StreamCodec;
import appeng.container.sync.StreamCodecs;
import cpw.mods.fml.common.network.ByteBufUtils;
import io.netty.buffer.ByteBuf;
import lombok.Getter;

/**
 * Complete state needed to atomically transfer an NEI recipe into the pattern
 * terminal. Keeping the optional encode request in the same action guarantees
 * that the server sees the new ingredients before encoding the pattern.
 */
public final class RecipeTransferPayload {

    public static final int SLOT_COUNT = DualTerminalGuiObject.PATTERN_SLOT_COUNT;
    public static final StreamCodec<RecipeTransferPayload> CODEC = StreamCodecs.of(
        "com.xyp.gtneverreset.common.packet.terminal.RecipeTransferPayload",
        RecipeTransferPayload::write,
        RecipeTransferPayload::read);

    @Getter
    private final boolean crafting;
    private final boolean encode;
    @Getter
    private final int processingGridSize;
    @Getter
    private final boolean inverted;
    private final IAEStack<?>[] inputs;
    private final IAEStack<?>[] outputs;
    private final NBTTagList arcaneLayout;
    @Getter
    private final String recipeMapName;
    @Getter
    private final PackagedRecipeType packagedRecipe;

    public RecipeTransferPayload(boolean crafting, boolean encode, int processingGridSize, boolean inverted,
        IAEStack<?>[] inputs, IAEStack<?>[] outputs) {
        this(crafting, encode, processingGridSize, inverted, inputs, outputs, null);
    }

    public RecipeTransferPayload(boolean crafting, boolean encode, int processingGridSize, boolean inverted,
        IAEStack<?>[] inputs, IAEStack<?>[] outputs, NBTTagList arcaneLayout) {
        this(crafting, encode, processingGridSize, inverted, inputs, outputs, arcaneLayout, null);
    }

    public RecipeTransferPayload(boolean crafting, boolean encode, int processingGridSize, boolean inverted,
        IAEStack<?>[] inputs, IAEStack<?>[] outputs, NBTTagList arcaneLayout, String recipeMapName) {
        this(crafting, encode, processingGridSize, inverted, inputs, outputs, arcaneLayout, recipeMapName, null);
    }

    public RecipeTransferPayload(boolean crafting, boolean encode, int processingGridSize, boolean inverted,
        IAEStack<?>[] inputs, IAEStack<?>[] outputs, NBTTagList arcaneLayout, String recipeMapName,
        PackagedRecipeType packagedRecipe) {
        this.crafting = crafting;
        this.encode = encode;
        this.processingGridSize = 4;
        this.inverted = !crafting && this.processingGridSize == 4 && inverted;
        this.inputs = copyToFixedSize(inputs);
        this.outputs = copyToFixedSize(outputs);
        this.arcaneLayout = !crafting && arcaneLayout != null && arcaneLayout.tagCount() == 9
            ? (NBTTagList) arcaneLayout.copy()
            : new NBTTagList();
        boolean processing = !crafting && !hasArcaneLayout();
        this.recipeMapName = processing && recipeMapName != null && recipeMapName.length() <= 256 ? recipeMapName
            : null;
        this.packagedRecipe = processing && recipeMapName == null ? packagedRecipe : null;
    }

    public boolean hasArcaneLayout() {
        return arcaneLayout.tagCount() == 9;
    }

    public NBTTagList getArcaneLayout() {
        return (NBTTagList) arcaneLayout.copy();
    }

    public boolean shouldEncode() {
        return encode;
    }

    public IAEStack<?> getInput(int slot) {
        return copy(inputs[slot]);
    }

    public IAEStack<?> getOutput(int slot) {
        return copy(outputs[slot]);
    }

    private static IAEStack<?>[] copyToFixedSize(IAEStack<?>[] source) {
        IAEStack<?>[] result = new IAEStack<?>[SLOT_COUNT];
        if (source == null) return result;
        int count = Math.min(source.length, SLOT_COUNT);
        for (int slot = 0; slot < count; slot++) {
            result[slot] = copy(source[slot]);
        }
        return result;
    }

    private static IAEStack<?> copy(IAEStack<?> stack) {
        return stack == null ? null : stack.copy();
    }

    private static void write(ByteBuf buffer, RecipeTransferPayload payload) throws IOException {
        buffer.writeBoolean(payload.crafting);
        buffer.writeBoolean(payload.encode);
        buffer.writeByte(payload.processingGridSize);
        buffer.writeBoolean(payload.inverted);
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            IAEStack.writeToPacketGeneric(buffer, payload.inputs[slot]);
        }
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            IAEStack.writeToPacketGeneric(buffer, payload.outputs[slot]);
        }
        NBTTagCompound layout = new NBTTagCompound();
        layout.setTag("Grid", payload.arcaneLayout);
        if (payload.recipeMapName != null) layout.setString("RecipeMap", payload.recipeMapName);
        if (payload.packagedRecipe != null) payload.packagedRecipe.write(layout);
        ByteBufUtils.writeTag(buffer, layout);
    }

    private static RecipeTransferPayload read(ByteBuf buffer) throws IOException {
        boolean crafting = buffer.readBoolean();
        boolean encode = buffer.readBoolean();
        int processingGridSize = buffer.readUnsignedByte();
        boolean inverted = buffer.readBoolean();
        IAEStack<?>[] inputs = new IAEStack<?>[SLOT_COUNT];
        IAEStack<?>[] outputs = new IAEStack<?>[SLOT_COUNT];
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            inputs[slot] = IAEStack.fromPacketGeneric(buffer);
        }
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            outputs[slot] = IAEStack.fromPacketGeneric(buffer);
        }
        NBTTagCompound layout = ByteBufUtils.readTag(buffer);
        return new RecipeTransferPayload(
            crafting,
            encode,
            processingGridSize,
            inverted,
            inputs,
            outputs,
            layout == null ? null : layout.getTagList("Grid", 10),
            layout != null && layout.hasKey("RecipeMap", 8) ? layout.getString("RecipeMap") : null,
            layout == null ? null : PackagedRecipeType.read(layout));
    }
}
