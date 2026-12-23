package fi.dy.masa.litematica.materials;

import java.util.*;
import javax.annotation.Nullable;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import fi.dy.masa.malilib.registry.Registry;
import fi.dy.masa.malilib.util.InventoryUtils;
import fi.dy.masa.malilib.util.data.DataBlockUtils;
import fi.dy.masa.malilib.util.data.DataEntityUtils;
import fi.dy.masa.malilib.util.data.ItemType;
import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.malilib.util.game.BlockUtils;
import fi.dy.masa.malilib.util.nbt.NbtInventory;
import fi.dy.masa.malilib.util.nbt.NbtView;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.data.CachedTagManager;
import fi.dy.masa.litematica.schematic.LitematicaSchematic;
import fi.dy.masa.litematica.schematic.container.LitematicaBlockStateContainer;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import fi.dy.masa.litematica.world.WorldSchematic;

public class MaterialListUtils
{
    public static List<MaterialListEntry> createMaterialListFor(LitematicaSchematic schematic)
    {
        return createMaterialListFor(schematic, schematic.getAreas().keySet());
    }

    /**
     * Creates a material list directly from item types and quantities,
     * bypassing the block-based conversion system. This allows tracking
     * of any item type including non-placeable items like tools and food.
     *
     * @param items  Map of ItemType to quantity
     * @param player Player entity for inventory tracking (can be null)
     * @return List of MaterialListEntry objects
     */
    public static List<MaterialListEntry> createMaterialListFromItems(Map<ItemType, Integer> items, Player player)
    {
        List<MaterialListEntry> list = new ArrayList<>();

        if (items.isEmpty())
        {
            return list;
        }

        Object2IntOpenHashMap<ItemType> playerInvItems = null;
        Object2IntOpenHashMap<ItemType> enderItems = null;

        if (player != null)
        {
            playerInvItems = getInventoryItemCounts(player.getInventory());
            NbtInventory ender = Registry.ENTITY_DATA_REGISTRY.chestTracker().getEnderCache();

            if (Configs.Generic.MATERIAL_LIST_COUNT_ENDER_CACHE.getBooleanValue() && ender != null)
            {
                Container ec = ender.toInventory(NbtInventory.DEFAULT_SIZE);

                if (ec != null)
                {
                    enderItems = getInventoryItemCounts(ec);
                }
            }
        }

        for (Map.Entry<ItemType, Integer> entry : items.entrySet())
        {
            ItemType type = entry.getKey();
            int count = entry.getValue();
            int countAvailable = playerInvItems != null
                                 ? playerInvItems.getInt(type)
                                 : 0;

            countAvailable += enderItems != null ? enderItems.getInt(type) : 0;

            // For custom item lists, total = missing (no placement state to compare against)
            MaterialListEntry matEntry = new MaterialListEntry(type.getStack().copy(),
                                                               count,           // countTotal
                                                               count,           // countMissing (all items are "missing" since nothing is placed)
                                                               0,               // countMismatched (not applicable for custom lists)
                                                               countAvailable   // countAvailable (from player inventory)
            );

            MaterialCache cache = MaterialCache.getInstance();
            MaterialListBlockEntityInfo blockInfo = cache.getReverseBlockEntityInfo(type.getStack());
            MaterialListEntityInfo entityInfo = cache.getReverseEntityInfo(type.getStack());

            if (blockInfo != null)
            {
                matEntry.setData(blockInfo.data().copy());
            }
            else if (entityInfo != null)
            {
                matEntry.setData(entityInfo.data().copy());
            }

            list.add(matEntry);
        }

        return list;
    }

    public static List<MaterialListEntry> createMaterialListFor(LitematicaSchematic schematic, Collection<String> subRegions)
    {
        Object2IntOpenHashMap<BlockState> countsTotal = new Object2IntOpenHashMap<>();
        Object2IntOpenHashMap<MaterialListEntityInfo> entitiesTotal = new Object2IntOpenHashMap<>();
        Object2IntOpenHashMap<MaterialListBlockEntityInfo> tilesTotal = new Object2IntOpenHashMap<>();

        for (String regionName : subRegions)
        {
            LitematicaBlockStateContainer container = schematic.getSubRegionContainer(regionName);
            List<LitematicaSchematic.EntityInfo> entities = schematic.getEntityListForRegion(regionName);
            // TODO (Need to finish Task / Verifier shenanigans)
            Map<BlockPos, CompoundData> tiles = schematic.getBlockEntityMapForRegion(regionName);
            HashMap<BlockPos, BlockState> tileToState = new HashMap<>();

            if (container != null)
            {
                Vec3i size = container.getSize();
                final int sizeX = size.getX();
                final int sizeY = size.getY();
                final int sizeZ = size.getZ();

                for (int y = 0; y < sizeY; ++y)
                {
                    for (int z = 0; z < sizeZ; ++z)
                    {
                        for (int x = 0; x < sizeX; ++x)
                        {
                            BlockState state = container.get(x, y, z);

                            if (Configs.Generic.MATERIAL_LIST_BLOCK_ENTITY_DATA.getBooleanValue())
                            {
                                BlockPos pos = new BlockPos(x, y, z);

                                if (state.hasBlockEntity() && tiles != null && tiles.containsKey(pos))
                                {
                                    tileToState.put(pos, state);
                                    continue;
                                }
                            }

                            countsTotal.addTo(state, 1);
                        }
                    }
                }
            }

            WorldSchematic world = SchematicWorldHandler.INSTANCE.getWorld();
            RegistryAccess registry = SchematicWorldHandler.INSTANCE.getRegistryManager();

            if (entities != null && !entities.isEmpty())
            {
                for (LitematicaSchematic.EntityInfo info : entities)
                {
                    CompoundData data = info.nbt();
                    ItemStack pickStack = null;
                    Entity entity = null;

                    if (registry != null && world != null)
                    {
                        NbtView view = NbtView.getReader(data, registry);
                        Optional<Entity> opt = EntityType.create(view.getReader(), world, new EntitySpawnRequest(EntitySpawnReason.LOAD, true));

                        if (opt.isPresent())
                        {
                            entity = opt.get();
                            pickStack = entity.getPickResult();

                            // Ignore entities without a Pick Stack (i.e. Only read Cushions, Item Frames, Paintings, etc.)
                            if (pickStack != null && !pickStack.isEmpty())
                            {
                                entitiesTotal.addTo(new MaterialListEntityInfo(info.posVec(), data, pickStack.copy(), true), 1);
                            }
                        }
                    }
                }
            }

            // todo - Using this can cause massive lag spikes with large storage heavy schematics
            if (Configs.Generic.MATERIAL_LIST_BLOCK_ENTITY_DATA.getBooleanValue())
            {
                if (tiles != null && !tiles.isEmpty())
                {
                    for (Map.Entry<BlockPos, CompoundData> entry : tiles.entrySet())
                    {
                        BlockPos pos = entry.getKey();
                        CompoundData data = entry.getValue();
                        ItemStack pickStack = null;
                        BlockEntity te = null;

                        if (registry != null && world != null)
                        {
                            BlockState state = tileToState.get(pos);
                            BlockEntityType<?> type = DataBlockUtils.getBlockEntityType(data);

                            if (type != null)
                            {
                                pickStack = state.getCloneItemStack(world, pos, true);

                                if (!pickStack.isEmpty() && !data.isEmpty())
                                {
                                    te = type.create(pos, state);
                                    NbtView view = NbtView.getReader(data, registry);
                                    te.loadWithComponents(view.getReader());

                                    if (!Configs.Generic.MATERIAL_LIST_IGNORE_ENTITY_DATA.getBooleanValue() ||
                                        CachedTagManager.isOnEntityDataWhitelist(pickStack.typeHolder()))
                                    {
                                        BlockUtils.setStackNbt(pickStack, te, registry);
                                    }

                                    if (pickStack.getComponentsPatch().size() > 1 && pickStack.has(DataComponents.BLOCK_ENTITY_DATA))
                                    {
                                        pickStack.remove(DataComponents.BLOCK_ENTITY_DATA);
                                    }

                                    // hasData: true for Schematic Sourced
                                    tilesTotal.addTo(new MaterialListBlockEntityInfo(pos, state, data.copy(), pickStack.copy(), true), 1);
                                }
                            }
                        }
                    }
                }
            }
        }

        Minecraft mc = Minecraft.getInstance();

        Litematica.debugLog("createMaterialListFor():Schematic: totalBlocks: {}, totalBlockEntities: {}, totalEntities: {}", countsTotal.size(), tilesTotal.size(), entitiesTotal.size());

        return getMaterialList(countsTotal, countsTotal.clone(), new Object2IntOpenHashMap<>(),
                               entitiesTotal, entitiesTotal.clone(), new Object2IntOpenHashMap<>(),
                               tilesTotal, tilesTotal.clone(), new Object2IntOpenHashMap<>(),
                               mc.player);
    }

    public static List<MaterialListEntry> getMaterialList(Object2IntOpenHashMap<BlockState> countsTotal,
                                                          Object2IntOpenHashMap<BlockState> countsMissing,
                                                          Object2IntOpenHashMap<BlockState> countsMismatch,
                                                          Object2IntOpenHashMap<MaterialListEntityInfo> entitiesTotal,
                                                          Object2IntOpenHashMap<MaterialListEntityInfo> entitiesMissing,
                                                          Object2IntOpenHashMap<MaterialListEntityInfo> entitiesMismatch,
                                                          Object2IntOpenHashMap<MaterialListBlockEntityInfo> blockEntitiesTotal,
                                                          Object2IntOpenHashMap<MaterialListBlockEntityInfo> blockEntitiesMissing,
                                                          Object2IntOpenHashMap<MaterialListBlockEntityInfo> blockEntitiesMismatch,
                                                          Player player)
    {
        List<MaterialListEntry> list = new ArrayList<>();

        if (!countsTotal.isEmpty() || !blockEntitiesTotal.isEmpty() || !entitiesTotal.isEmpty())
        {
            MaterialCache cache = MaterialCache.getInstance();
            Object2IntOpenHashMap<ItemType> itemTypesTotal = new Object2IntOpenHashMap<>();
            Object2IntOpenHashMap<ItemType> itemTypesMissing = new Object2IntOpenHashMap<>();
            Object2IntOpenHashMap<ItemType> itemTypesMismatch = new Object2IntOpenHashMap<>();

            convertStatesToStacks(countsTotal, itemTypesTotal, cache);
            convertStatesToStacks(countsMissing, itemTypesMissing, cache);
            convertStatesToStacks(countsMismatch, itemTypesMismatch, cache);

            convertEntitiesToStacks(entitiesTotal, itemTypesTotal, cache);
            convertEntitiesToStacks(entitiesMissing, itemTypesMissing, cache);
            convertEntitiesToStacks(entitiesMismatch, itemTypesMismatch, cache);

            // todo - Using this can cause massive lag spikes with large storage heavy schematics
            if (Configs.Generic.MATERIAL_LIST_BLOCK_ENTITY_DATA.getBooleanValue())
            {
                convertBlockEntityToStacks(blockEntitiesTotal, itemTypesTotal, cache);
                convertBlockEntityToStacks(blockEntitiesMissing, itemTypesMissing, cache);
                convertBlockEntityToStacks(blockEntitiesMismatch, itemTypesMismatch, cache);
            }

            if (player != null)
            {
                Object2IntOpenHashMap<ItemType> playerInvItems = getInventoryItemCounts(player.getInventory());
                Object2IntOpenHashMap<ItemType> enderItems = null;
                NbtInventory ender = Registry.ENTITY_DATA_REGISTRY.chestTracker().getEnderCache();

                if (Configs.Generic.MATERIAL_LIST_COUNT_ENDER_CACHE.getBooleanValue() && ender != null)
                {
                    Container ec = ender.toInventory(NbtInventory.DEFAULT_SIZE);

                    if (ec != null)
                    {
                        enderItems = getInventoryItemCounts(ec);
                    }
                }

                for (ItemType type : itemTypesTotal.keySet())
                {
//                    final int enderCount = enderItems != null ? enderItems.getInt(type) : 0;
//
//                    list.add(new MaterialListEntry(type.getStack().copy(),
//                                                   itemTypesTotal.getInt(type),
//                                                   itemTypesMissing.getInt(type),
//                                                   itemTypesMismatch.getInt(type),
//                                                   playerInvItems.getInt(type) + enderCount
//                    ));

                    list.add(overrideCountAvailable(itemTypesTotal, itemTypesMissing, itemTypesMismatch, playerInvItems, enderItems, type, cache));
                }
            }
            else
            {
                for (ItemType type : itemTypesTotal.keySet())
                {
//                    list.add(new MaterialListEntry(type.getStack().copy(),
//                                                   itemTypesTotal.getInt(type),
//                                                   itemTypesMissing.getInt(type),
//                                                   itemTypesMismatch.getInt(type),
//                                                   0));

                    list.add(overrideCountAvailable(itemTypesTotal, itemTypesMissing, itemTypesMismatch, null, null, type, cache));
                }
            }
        }

        return list;
    }

    private static MaterialListEntry overrideCountAvailable(Object2IntOpenHashMap<ItemType> itemTypesTotal,
                                                            Object2IntOpenHashMap<ItemType> itemTypesMissing,
                                                            Object2IntOpenHashMap<ItemType> itemTypesMismatch,
                                                            @Nullable Object2IntOpenHashMap<ItemType> playerInvItems,
                                                            @Nullable Object2IntOpenHashMap<ItemType> enderItems,
                                                            ItemType entry, MaterialCache cache)
    {
        int playerCount;
        int enderCount;
        ItemStack stack;

        if (Configs.Generic.MATERIAL_LIST_IGNORE_ENTITY_DATA.getBooleanValue() &&
            !entry.getStack().getComponentsPatch().isEmpty() &&
            !CachedTagManager.isOnEntityDataWhitelist(entry.getStack().typeHolder()))
        {
            stack = new ItemStack(entry.getStack().getItem(), entry.getStack().count());
            ItemType overrideEntry = new ItemType(stack, true, false);

            playerCount = playerInvItems != null ? playerInvItems.getInt(overrideEntry) : 0;
            enderCount = enderItems != null ? enderItems.getInt(overrideEntry) : 0;
        }
        else
        {
            stack = entry.getStack();

            playerCount = playerInvItems != null ? playerInvItems.getInt(entry) : 0;
            enderCount = enderItems != null ? enderItems.getInt(entry) : 0;
        }

        MaterialListEntry matEntry = new MaterialListEntry(stack,
                                                           itemTypesTotal.getInt(entry),
                                                           itemTypesMissing.getInt(entry),
                                                           itemTypesMismatch.getInt(entry),
                                                           playerCount + enderCount
        );

        MaterialListBlockEntityInfo blockInfo = cache.getReverseBlockEntityInfo(stack);
        MaterialListEntityInfo entityInfo = cache.getReverseEntityInfo(stack);

        if (blockInfo != null)
        {
            matEntry.setData(blockInfo.data().copy());
        }
        else if (entityInfo != null)
        {
            matEntry.setData(entityInfo.data().copy());
        }

        return matEntry;
    }

    private static void convertEntitiesToStacks(Object2IntOpenHashMap<MaterialListEntityInfo> entitiesIn,
                                                Object2IntOpenHashMap<ItemType> itemTypesOut,
                                                MaterialCache cache)
    {
        for (MaterialListEntityInfo entry : entitiesIn.keySet())
        {
            int count = entitiesIn.getInt(entry);
            ItemStack pickStack = cache.getRequiredBuildItemForEntity(entry);

            if (pickStack != null && !pickStack.isEmpty())
            {
                EntityType<?> type = DataEntityUtils.getEntityType(entry.data());

                boolean skipPickedItem = addEntityTypeOverrides(type, itemTypesOut, pickStack, count);

                if (!skipPickedItem)
                {
                    itemTypesOut.addTo(new ItemType(pickStack, true, false), count * pickStack.getCount());
                }
            }
        }
    }

    private static boolean addEntityTypeOverrides(EntityType<?> type, Object2IntOpenHashMap<ItemType> itemTypesOut, ItemStack pickStack, int count)
    {
        if (type != null)
        {
            if (type.equals(EntityTypes.ITEM_FRAME) && pickStack != null && !pickStack.is(Items.ITEM_FRAME))
            {
                itemTypesOut.addTo(new ItemType(new ItemStack(Items.ITEM_FRAME), true, false), count);
                return Configs.Generic.MATERIAL_LIST_IGNORE_ITEM_FRAME_ITEMS.getBooleanValue();
            }
            else if (type.equals(EntityTypes.GLOW_ITEM_FRAME) && pickStack != null && !pickStack.is(Items.GLOW_ITEM_FRAME))
            {
                itemTypesOut.addTo(new ItemType(new ItemStack(Items.GLOW_ITEM_FRAME), true, false), count);
                return Configs.Generic.MATERIAL_LIST_IGNORE_ITEM_FRAME_ITEMS.getBooleanValue();
            }
        }

        return false;
    }

    private static void convertBlockEntityToStacks(Object2IntOpenHashMap<MaterialListBlockEntityInfo> tilesIn,
                                                   Object2IntOpenHashMap<ItemType> itemTypesOut,
                                                   MaterialCache cache)
    {
        for (MaterialListBlockEntityInfo entry : tilesIn.keySet())
        {
            int count = tilesIn.getInt(entry);
            ItemStack pickStack = cache.getRequiredBuildItemForBlockEntity(entry);

            if (pickStack != null && !pickStack.isEmpty())
            {
                BlockEntityType<?> type = DataBlockUtils.getBlockEntityType(entry.data());

                boolean skipPickedItem = addBlockEntityTypeOverrides(type, itemTypesOut, pickStack, count);

                if (!skipPickedItem)
                {
                    itemTypesOut.addTo(new ItemType(pickStack, true, true), count * pickStack.getCount());
                }
            }
        }
    }

    private static boolean addBlockEntityTypeOverrides(BlockEntityType<?> type, Object2IntOpenHashMap<ItemType> itemTypesOut, ItemStack pickStack, int count)
    {
        return false;
    }

    private static void convertStatesToStacks(
            Object2IntOpenHashMap<BlockState> blockStatesIn,
            Object2IntOpenHashMap<ItemType> itemTypesOut,
            MaterialCache cache)
    {
        for (BlockState state : blockStatesIn.keySet())
        {
            if (state.isAir())
            {
                continue;
            }
            int count = blockStatesIn.getInt(state);
            BlockState stateToConvert = isWaterloggedBlock(state) ? getBaseBlockState(state) : state;

            // Add water bucket for waterlogged blocks
            if (isWaterloggedBlock(state))
            {
                itemTypesOut.addTo(new ItemType(new ItemStack(Items.WATER_BUCKET), false, false), count);
            }

            // Convert block to items
            if (cache.requiresMultipleItems(stateToConvert))
            {
                for (ItemStack stack : cache.getItems(stateToConvert))
                {
                    if (!stack.isEmpty())
                    {
                        itemTypesOut.addTo(new ItemType(stack, true, false), count * stack.getCount());
                    }
                }
            }
            else
            {
                ItemStack stack = cache.getRequiredBuildItemForState(stateToConvert);

                if (!stack.isEmpty())
                {
                    itemTypesOut.addTo(new ItemType(stack, true, false), count * stack.getCount());
                }
            }
        }
    }

    public static void updateAvailableCounts(List<MaterialListEntry> list, Player player)
    {
        if (player == null)
        {
            return;
        }
        Object2IntOpenHashMap<ItemType> playerInvItems = getInventoryItemCounts(player.getInventory());
        Object2IntOpenHashMap<ItemType> enderItems = null;
        NbtInventory ender = Registry.ENTITY_DATA_REGISTRY.chestTracker().getEnderCache();

        if (Configs.Generic.MATERIAL_LIST_COUNT_ENDER_CACHE.getBooleanValue() && ender != null)
        {
            Container ec = ender.toInventory(NbtInventory.DEFAULT_SIZE);

            if (ec != null)
            {
                enderItems = getInventoryItemCounts(ec);
            }
        }

        for (MaterialListEntry entry : list)
        {
//            ItemType type = new ItemType(entry.getStack(), true, true);
//            int countAvailable = enderItems != null
//                                 ? playerInvItems.getInt(type) + enderItems.getInt(type)
//                                 : playerInvItems.getInt(type);
//            entry.setCountAvailable(countAvailable);

            overrideCountAvailable(entry, playerInvItems, enderItems);
        }
    }

    private static void overrideCountAvailable(MaterialListEntry listEntry,
                                               @Nullable Object2IntOpenHashMap<ItemType> playerInvItems,
                                               @Nullable Object2IntOpenHashMap<ItemType> enderItems)
    {
        ItemStack oldEntry = listEntry.getStack();
        ItemStack stack;
        ItemType newEntry;

        if (Configs.Generic.MATERIAL_LIST_IGNORE_ENTITY_DATA.getBooleanValue() &&
            !oldEntry.getComponentsPatch().isEmpty() &&
            !CachedTagManager.isOnEntityDataWhitelist(listEntry.getStack().typeHolder()))
        {
            stack = new ItemStack(oldEntry.getItem(), oldEntry.count());
            newEntry = new ItemType(stack, true, true);
        }
        else
        {
            stack = oldEntry;
            stack.applyComponents(oldEntry.getComponentsPatch());
            newEntry = new ItemType(oldEntry, true, true);
        }

        final int playerCount = playerInvItems != null ? playerInvItems.getInt(newEntry) : 0;
        final int enderCount = enderItems != null ? enderItems.getInt(newEntry) : 0;

        MaterialCache cache = MaterialCache.getInstance();

        MaterialListBlockEntityInfo blockInfo = cache.getReverseBlockEntityInfo(stack);
        MaterialListEntityInfo entityInfo = cache.getReverseEntityInfo(stack);

        if (blockInfo != null && !blockInfo.data().equals(listEntry.getData()))
        {
            listEntry.setData(blockInfo.data().copy());
        }
        else if (entityInfo != null && !entityInfo.data().equals(listEntry.getData()))
        {
            listEntry.setData(entityInfo.data().copy());
        }

        listEntry.setCountAvailable(playerCount + enderCount);
    }

    public static Object2IntOpenHashMap<ItemType> getInventoryItemCounts(Container inv)
    {
        Object2IntOpenHashMap<ItemType> map = new Object2IntOpenHashMap<>();
        final int slots = inv.getContainerSize();

        for (int slot = 0; slot < slots; ++slot)
        {
            ItemStack stack = inv.getItem(slot);

            if (stack.isEmpty() == false)
            {
                Item item = stack.getItem();

                if (item instanceof BlockItem &&
                    ((BlockItem) stack.getItem()).getBlock() instanceof ShulkerBoxBlock &&
                    InventoryUtils.shulkerBoxHasItems(stack))
                {
                    Object2IntOpenHashMap<ItemType> boxCounts = getStoredItemCounts(stack);

                    for (ItemType boxType : boxCounts.keySet())
                    {
                        map.addTo(boxType, boxCounts.getInt(boxType));
                    }

                    boxCounts.clear();
                }
                else if (item instanceof BundleItem && InventoryUtils.bundleHasItems(stack))
                {
                    Object2IntOpenHashMap<ItemType> bundleCounts = getBundleItemCounts(stack);

                    for (ItemType bundleType : bundleCounts.keySet())
                    {
                        map.addTo(bundleType, bundleCounts.getInt(bundleType));
                    }

                    bundleCounts.clear();
                }
                else
                {
                    map.addTo(new ItemType(stack, true, true), stack.getCount());
                }
            }
        }

        return map;
    }

    public static Object2IntOpenHashMap<ItemType> getStoredItemCounts(ItemStack stackShulkerBox)
    {
        Object2IntOpenHashMap<ItemType> map = new Object2IntOpenHashMap<>();
        NonNullList<ItemStack> items = InventoryUtils.getStoredItems(stackShulkerBox);
        int multiplier = stackShulkerBox.getCount();

        for (ItemStack boxStack : items)
        {
            if (boxStack.isEmpty() == false)
            {
                // Copy Nested Bundles
                if (boxStack.getItem() instanceof BundleItem && InventoryUtils.bundleHasItems(boxStack))
                {
                    Object2IntOpenHashMap<ItemType> bundleMap = getBundleItemCounts(boxStack);

                    if (!bundleMap.isEmpty())
                    {
                        bundleMap.forEach(map::addTo);
                    }
                }

                map.addTo(new ItemType(boxStack, false, true), boxStack.getCount() * multiplier);
            }
        }

        return map;
    }

    public static Object2IntOpenHashMap<ItemType> getBundleItemCounts(ItemStack stackBundle)
    {
        Object2IntOpenHashMap<ItemType> map = new Object2IntOpenHashMap<>();
        NonNullList<ItemStack> items = InventoryUtils.getBundleItems(stackBundle);

        for (ItemStack bundleStack : items)
        {
            if (bundleStack.isEmpty() == false)
            {
                // Copy Nested Bundles
                if (bundleStack.getItem() instanceof BundleItem && InventoryUtils.bundleHasItems(bundleStack))
                {
                    Object2IntOpenHashMap<ItemType> bundleMap = getBundleItemCounts(bundleStack);

                    if (!bundleMap.isEmpty())
                    {
                        bundleMap.forEach(map::addTo);
                    }
                }

                map.addTo(new ItemType(bundleStack, false, true), bundleStack.getCount());
            }
        }

        return map;
    }

    private static boolean isWaterloggedBlock(BlockState state)
    {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) &&
                state.getValue(BlockStateProperties.WATERLOGGED);
    }

    private static BlockState getBaseBlockState(BlockState state)
    {
        if (state.hasProperty(BlockStateProperties.WATERLOGGED))
        {
            return state.setValue(BlockStateProperties.WATERLOGGED, false);
        }
        return state;
    }
}
