package com.xyp.gtneverreset.common.projector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

import com.gtnewhorizon.gtnhlib.util.map.ItemStackMap;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Material;
import com.xyp.gtneverreset.config.ProjectorConfig;

final class ProjectorMaterialPlan {

    private final ProjectorBuildSite site;
    private final ProjectorBuildSite.Cell cell = new ProjectorBuildSite.Cell();
    private final Map<ItemStack, Integer> demand = new ItemStackMap<>(true);
    private int next;
    private boolean incomplete;

    ProjectorMaterialPlan(ProjectorStructure shape, ProjectorPlan plan) {
        site = new ProjectorBuildSite(plan, shape, plan.isBatch());
    }

    boolean advance(EntityPlayerMP player, long deadline) {
        if (!site.advance(deadline)) return false;
        int range = ProjectorConfig.buildRange;
        if (!site.valid() || range > 0 && site.distanceSq(player) > (double) range * range) {
            incomplete = true;
            return true;
        }
        if (!site.inspect(player.worldObj, deadline)) return false;
        while (next < site.size()) {
            if (System.nanoTime() >= deadline) return false;
            if (!site.select(next++, cell) || !cell.requiresBlock() || cell.fluid != null) continue;
            var state = site.state(player.worldObj, cell);
            switch (state) {
                case UNLOADED -> {
                    incomplete = true;
                    return true;
                }
                case OBSTACLE, OPEN -> {
                    if (cell.item == null || !ProjectorBlockRemoval.canEdit(player, cell.x, cell.y, cell.z, cell.item))
                        continue;
                    if (ProjectorBlockRemoval.protectedTile(player.worldObj.getTileEntity(cell.x, cell.y, cell.z)))
                        continue;
                    if (state == ProjectorBuildSite.State.OBSTACLE
                        && !ProjectorBlockRemoval.canClear(player.worldObj, cell.x, cell.y, cell.z)) continue;
                    demand.merge(cell.item, 1, Integer::sum);
                }
                default -> {}
            }
        }
        return true;
    }

    List<Material> outstanding() {
        if (incomplete || !site.hatchesCompatible()) return null;
        List<Material> result = new ArrayList<>();
        demand.forEach((stack, count) -> result.add(new Material(stack, count)));
        return result;
    }

    static List<Material> materials(ProjectorStructure shape, ProjectorPlan plan) {
        if (shape == null || shape.isEmpty()
            || !shape.settings.equals(plan.batchProjection ? plan.batchSettings() : plan.settings())
            || !shape.failure.isEmpty()
            || !shape.limit.isEmpty()) return Collections.emptyList();
        if (!plan.isBatch()) return shape.materials;
        if (!ProjectorBatchCells.fitsPreview(shape, plan.batch)) return Collections.emptyList();

        var layout = new ProjectorBatch.Layout(plan, shape, plan.facing);
        if (!layout.solve()) return Collections.emptyList();

        var batch = ProjectorBatchCells.collect(shape, plan, plan.facing, layout, null);
        return batch.compatible() ? batch.materials(shape) : Collections.emptyList();
    }
}
