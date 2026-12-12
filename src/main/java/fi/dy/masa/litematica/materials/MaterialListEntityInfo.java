package fi.dy.masa.litematica.materials;

import javax.annotation.Nullable;
import org.apache.commons.lang3.tuple.Pair;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.malilib.util.data.DataEntityUtils;
import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.malilib.util.nbt.NbtView;
import fi.dy.masa.litematica.data.EntityDataManager;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import fi.dy.masa.litematica.world.WorldSchematic;

public record MaterialListEntityInfo(Vec3 pos, CompoundData data, ItemStack pickStack, boolean hasData)
{
    @Nullable
    public static MaterialListEntityInfo create(Level level, Entity entity)
    {
        if (entity != null)
        {
            if (level instanceof WorldSchematic ws)
            {
                return createFromSchematic(ws, entity);
            }

            ItemStack pickStack = entity.getPickResult();

            if (pickStack != null && !pickStack.isEmpty())
            {
                final int entityId = entity.getId();
                Pair<Entity, CompoundData> pair = EntityDataManager.getInstance().requestEntity(level, entityId);
                CompoundData data;

                if (pair != null)
                {
                    data = pair.getRight();
                    EntityType<?> type = entity.getType();

                    if (type != null && !data.isEmpty())
                    {
                        return new MaterialListEntityInfo(entity.position(), data.copy(), pickStack.copy(), true);
                    }
                }
                else
                {
                    NbtView view = NbtView.getWriter(level.registryAccess());

                    if (entity.save(view.getWriter()))
                    {
                        data = view.readData();

                        if (data != null && !data.isEmpty())
                        {
                            return new MaterialListEntityInfo(entity.position(), data.copy(), pickStack.copy(), false);
                        }
                    }
                }
            }
        }

        return null;
    }

    @Nullable
    public static MaterialListEntityInfo createFromSchematic(WorldSchematic level, Entity entity)
    {
        if (entity != null)
        {
            ItemStack pickStack = entity.getPickResult();

            if (pickStack != null && !pickStack.isEmpty())
            {
                NbtView view = NbtView.getWriter(level.registryAccess());

                if (entity.save(view.getWriter()))
                {
                    CompoundData data = view.readData();

                    if (data != null && !data.isEmpty())
                    {
                        return new MaterialListEntityInfo(entity.position(), data.copy(), pickStack.copy(), true);
                    }
                }
            }
        }

        return null;
    }

    public MaterialListInfoResult compare(MaterialListEntityInfo o)
    {
        if (this.pos().equals(o.pos()))
        {
            EntityType<?> type = DataEntityUtils.getEntityType(this.data());
            EntityType<?> oType = DataEntityUtils.getEntityType(o.data());

            // We really can't check anything else reliably here.
            if ((type != null && oType != null) && type.equals(oType))
            {
                if (this.hasData() && o.hasData())
                {
                    return this.compareData(type, oType, o.data());
                }
                else if (this.hasData() != o.hasData())
                {
                    return MaterialListInfoResult.MISMATCH_DATA;
                }

                return MaterialListInfoResult.MATCHED_NO_DATA;
            }

            return MaterialListInfoResult.WRONG_TYPE;
        }

        return MaterialListInfoResult.WRONG_POS;
    }

    public MaterialListInfoResult compare(Entity o, boolean hasData)
    {
        if (this.pos().equals(o.position()))
        {
            EntityType<?> type = DataEntityUtils.getEntityType(this.data());
            EntityType<?> oType = o.getType();

            // We really can't check anything else reliably here.
            if (type != null && type.equals(oType))
            {
                RegistryAccess registry = SchematicWorldHandler.INSTANCE.getRegistryManager();

                if (registry != null)
                {
                    if (this.hasData() && hasData)
                    {
                        NbtView view = NbtView.getWriter(registry);

                        if (o.save(view.getWriter()))
                        {
                            CompoundData data = view.readData();

                            if (data != null && !data.isEmpty())
                            {
                                return this.compareData(type, oType, data);
                            }
                        }
                    }
                    else if (this.hasData() != hasData)
                    {
                        return MaterialListInfoResult.MISMATCH_DATA;
                    }
                }

                return MaterialListInfoResult.MATCHED_NO_DATA;
            }

            return MaterialListInfoResult.WRONG_TYPE;
        }

        return MaterialListInfoResult.WRONG_POS;
    }

    public MaterialListInfoResult compareData(EntityType<?> type, EntityType<?> oType, CompoundData o)
    {
        if (!this.compareInv(type, oType, o))
        {
            return MaterialListInfoResult.MISMATCH_INVENTORY;
        }

        // TODO - Terrible Matching method
        if (this.data().size() != o.size() ||
                this.data().sizeInBytes() != o.sizeInBytes())
        {
            return MaterialListInfoResult.WRONG_DATA;
        }

        // Potentially exact match anyway without a deeper check
        return MaterialListInfoResult.MATCHED;
    }

    // TODO -- Compare Inv
    public boolean compareInv(EntityType<?> type, EntityType<?> oType, CompoundData o)
    {
        return true;
    }

    @Override
    public boolean equals(Object o)
    {
        if (o == this) { return true; }
        if (!(o instanceof MaterialListEntityInfo other)) { return false; }
        return this.compare(other) == MaterialListInfoResult.MATCHED;
    }

    @Override
    public int hashCode()
    {
        int hash = 7;

        hash = 31 * hash + this.pos().hashCode();
        hash = 31 * hash + this.data().hashCode();
        hash = 31 * hash + this.pickStack().getItem().hashCode();
        hash = 31 * hash + this.pickStack().getCount();
        hash = 31 * hash + this.pickStack().getComponents().hashCode();
//        hash = 31 * hash + Boolean.hashCode(this.hasData());

        return hash;
    }
}
