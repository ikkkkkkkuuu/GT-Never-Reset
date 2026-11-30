package com.xyp.gtneverreset.client.projector;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.ObjectValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtnrlib.gui.widget.CycleDropdown;
import com.xyp.gtnrlib.gui.widget.ListRow;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class ProjectorWidgets {

    public static final String MENU = "multiblock_projector_menu_";
    public static final int ROW = 18, BUTTON = 20, SMALL = 16, LINE = 10, CONTROL = 84, MENU_WIDTH = 150;

    private ProjectorWidgets() {}

    public static Flow column() {
        return Flow.column()
            .crossAxisAlignment(Alignment.CrossAxis.START);
    }

    public static Widget<?> text(String text) {
        return IKey.str(text)
            .asWidget()
            .alignment(Alignment.CenterLeft)
            .height(LINE);
    }

    public static ParentWidget<?> overlay(Widget<?> first, Widget<?> second) {
        return new ParentWidget<>().size(CONTROL, SMALL)
            .child(first.pos(0, 0))
            .child(second.pos(0, 0));
    }

    static <T> CycleDropdown<T> optionMenu(String name, Class<T> type, Supplier<T> value, Consumer<T> change,
        Function<T, IWidget> option) {
        return new CycleDropdown<>(MENU + name, type).wheel(true)
            .optionToWidget((item, shown) -> option.apply(item))
            .value(new ObjectValue.Dynamic<>(type, value, change))
            .size(CONTROL, SMALL);
    }

    static ListRow groupedEdit(ProjectorHatchPage hatches, String lang) {
        return new ListRow(
            () -> StatCollector.translateToLocal(lang + (isCasing(hatches) ? "same_casing" : "same_kind")))
                .checkbox(() -> isCasing(hatches) ? hatches.sameCasing() : hatches.sameKind(), () -> {
                    if (isCasing(hatches)) hatches.toggleSameCasing();
                    else hatches.toggleSameKind();
                });
    }

    private static boolean isCasing(ProjectorHatchPage hatches) {
        return ProjectorHatchPage.CASING.equals(hatches.kind());
    }

    public static String trim(String text, int width) {
        return Minecraft.getMinecraft().fontRenderer.trimStringToWidth(text, Math.max(0, width));
    }
}
