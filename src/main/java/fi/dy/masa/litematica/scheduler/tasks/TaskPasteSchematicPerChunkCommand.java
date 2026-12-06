package fi.dy.masa.litematica.scheduler.tasks;

import java.util.*;
import java.util.function.Consumer;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import com.google.common.collect.Queues;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.malilib.gui.Message.MessageType;
import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.InventoryUtils;
import fi.dy.masa.malilib.util.game.BlockUtils;
import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.malilib.util.position.LayerRange;
import fi.dy.masa.malilib.util.position.PositionUtils;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.mixin.block.IMixinAbstractBlock;
import fi.dy.masa.litematica.render.infohud.InfoHud;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.util.EntityUtils;
import fi.dy.masa.litematica.util.PasteNbtBehavior;
import fi.dy.masa.litematica.util.ReplaceBehavior;
import fi.dy.masa.litematica.world.ChunkSchematic;

public class TaskPasteSchematicPerChunkCommand extends TaskPasteSchematicPerChunkBase
{
    protected final Queue<String> queuedCommands = Queues.newArrayDeque();
    protected final Long2LongOpenHashMap placedPositionTimestamps = new Long2LongOpenHashMap();
    protected final LongArrayList fillVolumes = new LongArrayList();
    protected final BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
    protected final PasteNbtBehavior nbtBehavior;
    protected final String cloneCommand;
    protected final String fillCommand;
    protected final String setBlockCommand;
    protected final String summonCommand;
    protected final String delayCommand;
    protected final int maxBoxVolume;
    protected final boolean useFillCommand;
    protected final boolean useWorldEdit;
    protected int[][][] workArr;
    protected int maxCommandLength = 255;
    protected int sentFillCommands;
    protected int sentSetblockCommands;
    protected String useStrict;

    public TaskPasteSchematicPerChunkCommand(Collection<SchematicPlacement> placements,
                                             LayerRange range,
                                             boolean changedBlocksOnly)
    {
        super(placements, range, changedBlocksOnly);

        this.maxCommandsPerTick = Configs.Generic.COMMAND_LIMIT.getIntegerValue();
        this.maxBoxVolume = Configs.Generic.COMMAND_FILL_MAX_VOLUME.getIntegerValue();
        this.cloneCommand = Configs.Generic.COMMAND_NAME_CLONE.getStringValue();
        this.fillCommand = Configs.Generic.COMMAND_NAME_FILL.getStringValue();
        this.setBlockCommand = Configs.Generic.COMMAND_NAME_SETBLOCK.getStringValue();
        this.summonCommand = Configs.Generic.COMMAND_NAME_SUMMON.getStringValue();
        this.delayCommand = "<TICK_DELAY>";
        this.useFillCommand = Configs.Generic.PASTE_USE_FILL_COMMAND.getBooleanValue();
        this.useWorldEdit = Configs.Generic.COMMAND_USE_WORLDEDIT.getBooleanValue();
        this.useStrict = Configs.Generic.COMMAND_USE_STRICT.getBooleanValue() ? " strict" : "";
        this.nbtBehavior = (PasteNbtBehavior) Configs.Generic.PASTE_NBT_BEHAVIOR.getOptionListValue();

        if (this.useFillCommand)
        {
            this.processBoxBlocksTask = this::processBlocksInCurrentBoxUsingFill;
        }
        else
        {
            this.processBoxBlocksTask = this::processBlocksInCurrentBoxUsingSetBlockOnly;
        }

        this.processBoxEntitiesTask = this::processEntitiesInCurrentBox;
    }

    @Override
    public boolean execute(ProfilerFiller profiler)
    {
        // Nothing to do
        if (this.ignoreBlocks && this.ignoreEntities)
        {
            return true;
        }

        return this.executeMultiPhase(profiler);
    }

    @Override
    public void init()
    {
        super.init();

        if (this.useWorldEdit && this.isInWorld())
        {
            this.sendCommand("/perf neighbors off");
        }
    }

    @Override
    protected void onNextChunkFetched(ChunkPos pos)
    {
        this.startNextBox(pos);
    }

    @Override
    protected void onStartNextBox(IntBoundingBox box)
    {
        if (this.ignoreBlocks == false)
        {
            this.prepareSettingBlocks(box);
        }
        else
        {
            this.prepareSummoningEntities(box);
        }
    }

    protected void prepareSettingBlocks(IntBoundingBox box)
    {
        if (this.useFillCommand)
        {
            this.generateFillVolumes(box);
        }
        else
        {
            this.positionIterator = BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(),
                                                     box.maxX(), box.maxY(), box.maxZ()).iterator();
        }

        this.phase = TaskPhase.PROCESS_BOX_BLOCKS;
    }

    protected void prepareSummoningEntities(IntBoundingBox box)
    {
        AABB bb = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1);
        this.entityIterator = this.schematicWorld.getEntities((Entity) null, bb, (e) -> true).iterator();
        this.phase = TaskPhase.PROCESS_BOX_ENTITIES;
    }

    @Override
    protected void sendQueuedCommands()
    {
        while (this.sentCommandsThisTick < this.maxCommandsPerTick && this.queuedCommands.isEmpty() == false)
        {
            String command = this.queuedCommands.poll();

            if (command.equals(this.delayCommand))
            {
                this.sentCommandsThisTick = this.maxCommandsPerTick;
            }
            else
            {
                this.sendCommand(command);
            }
        }
    }

    protected void processBlocksInCurrentBoxUsingSetBlockOnly()
    {
        ChunkPos chunkPos = this.currentChunkPos;
        if (chunkPos == null || this.positionIterator == null || this.mc.level == null) return;
        ChunkSchematic schematicChunk = this.schematicWorld.getChunkSource().getChunkForLighting(chunkPos.x(), chunkPos.z());
        if (schematicChunk == null || this.currentBox == null) return;
        ChunkAccess clientChunk = this.mc.level.getChunk(chunkPos.x(), chunkPos.z());
        boolean ignoreLimit = Configs.Generic.PASTE_IGNORE_CMD_LIMIT.getBooleanValue();

        while (this.positionIterator.hasNext() &&
               this.queuedCommands.size() < this.maxCommandsPerTick &&
               (ignoreLimit == false || this.sentCommandsThisTick < this.maxCommandsPerTick))
        {
            BlockPos pos = this.positionIterator.next();
            this.pasteBlock(pos, schematicChunk, clientChunk, ignoreLimit);
        }

        this.sendQueuedCommands();

        if (this.positionIterator.hasNext() == false && this.queuedCommands.isEmpty())
        {
            if (this.ignoreEntities)
            {
                this.onFinishedProcessingBox(this.currentChunkPos, this.currentBox);
            }
            else
            {
                this.prepareSummoningEntities(this.currentBox);
            }
        }
    }

    protected void processBlocksInCurrentBoxUsingFill()
    {
        ChunkPos chunkPos = this.currentChunkPos;
        if (chunkPos == null || this.currentBox == null || this.mc.level == null) return;
        final int baseX = chunkPos.x() << 4;
        final int baseZ = chunkPos.z() << 4;
        ChunkSchematic schematicChunk = this.schematicWorld.getChunkSource().getChunkForLighting(chunkPos.x(), chunkPos.z());
        ChunkAccess clientChunk = this.mc.level.getChunk(chunkPos.x(), chunkPos.z());

        while (this.fillVolumes.isEmpty() == false && this.queuedCommands.size() < this.maxCommandsPerTick)
        {
            int index = this.fillVolumes.size() - 1;
            long encodedValue = this.fillVolumes.removeLong(index);
            //System.out.printf("filling encoded: 0x%016X\n", encodedValue);
            this.fillVolume(encodedValue, baseX, baseZ, schematicChunk, clientChunk);
        }

        this.sendQueuedCommands();

        if (this.fillVolumes.isEmpty() && this.queuedCommands.isEmpty())
        {
            if (this.ignoreEntities)
            {
                this.onFinishedProcessingBox(this.currentChunkPos, this.currentBox);
            }
            else
            {
                this.prepareSummoningEntities(this.currentBox);
            }
        }
    }

    protected void processEntitiesInCurrentBox()
    {
        if (this.entityIterator == null || this.currentBox == null || this.mc.level == null) return;
        while (this.entityIterator.hasNext() && this.queuedCommands.size() < this.maxCommandsPerTick)
        {
            this.summonEntity(this.entityIterator.next());
        }

        this.sendQueuedCommands();

        if (this.entityIterator.hasNext() == false && this.queuedCommands.isEmpty())
        {
            this.onFinishedProcessingBox(this.currentChunkPos, this.currentBox);
        }
    }

    protected void pasteBlock(BlockPos pos, LevelChunk schematicChunk, ChunkAccess clientChunk, boolean ignoreLimit)
    {
        BlockState stateSchematic = schematicChunk.getBlockState(pos);
        BlockState stateClient = clientChunk.getBlockState(pos);

        if (this.shouldSetBlock(stateSchematic, stateClient))
        {
            if (this.useSpecialPasting(stateSchematic))
            {
                this.specialPasteBlock(pos, stateSchematic, this.schematicWorld, this.queuedCommands::offer);
                return;
            }

            PasteNbtBehavior nbtBehavior = this.nbtBehavior;
            BlockEntity be = schematicChunk.getBlockEntity(pos);

            if (be != null && nbtBehavior != PasteNbtBehavior.NONE && this.useWorldEdit == false)
            {
                Consumer<String> commandHandler = ignoreLimit ? this::sendCommand : this.queuedCommands::offer;
                Level schematicWorld = schematicChunk.getLevel();

                if (nbtBehavior == PasteNbtBehavior.PLACE_MODIFY)
                {
                    this.setDataViaDataModify(pos, stateSchematic, be, schematicWorld, this.mc.level, commandHandler);
                }
                else if (nbtBehavior == PasteNbtBehavior.PLACE_CLONE)
                {
                    this.placeBlockViaClone(pos, stateSchematic, be, schematicWorld, this.mc.level, commandHandler);
                }
            }
            else
            {
                this.queueSetBlockCommand(pos.getX(), pos.getY(), pos.getZ(), stateSchematic);
            }
        }
    }

    protected boolean useSpecialPasting(BlockState state)
    {
        return this.useWorldEdit == false && (state.is(BlockTags.ALL_SIGNS) || state.is(BlockTags.LEAVES));
    }

    protected boolean shouldSetBlock(BlockState stateSchematic, BlockState stateClient)
    {
        boolean matched = stateClient == stateSchematic;

        if (stateSchematic.hasBlockEntity() && Configs.Generic.PASTE_IGNORE_BE_ENTIRELY.getBooleanValue())
        {
            return false;
        }

        if ((stateSchematic.isAir() && stateClient.isAir()) ||
            (this.changedBlockOnly && matched))
        {
            return false;
        }

        return (this.replace != ReplaceBehavior.NONE || stateClient.isAir()) &&
                (this.replace != ReplaceBehavior.WITH_NON_AIR || stateSchematic.isAir() == false);
    }

    protected void summonEntity(Entity entity)
    {
        // In case the entity belongs to a neighboring chunk.
        if (this.currentBox != null)
        {
            int x = entity.getBlockX();
            int y = entity.getBlockY();
            int z = entity.getBlockZ();

            if (x < this.currentBox.minX() || x > this.currentBox.maxX() ||
                y < this.currentBox.minY() || y > this.currentBox.maxY() ||
                z < this.currentBox.minZ() || z > this.currentBox.maxZ())
            {
                return;
            }
        }

        String id = EntityUtils.getEntityId(entity);

        if (id != null)
        {
            String command = String.format(Locale.ROOT, "%s %s %f %f %f",
                                           this.summonCommand, id, entity.getX(), entity.getY(), entity.getZ());

            if (entity instanceof ItemFrame itemFrame)
            {
                this.handleSummonItemFrame(itemFrame, command, entity.getX(), entity.getY(), entity.getZ());
            }
            else
            {
                this.queuedCommands.offer(command);
            }
        }
    }

    protected void handleSummonItemFrame(ItemFrame itemFrame, String baseSummonCmd, double x, double y, double z)
    {
        ItemStack stack = itemFrame.getItem();
        int facingId = itemFrame.getDirection().get3DDataValue();
        String facingTag = String.format("{Facing:%db}", facingId);

        if (stack.isEmpty())
        {
            this.queuedCommands.offer(baseSummonCmd + " " + facingTag);
            return;
        }

        CompoundTag itemNbt = InventoryUtils.toNbtOrEmpty(stack, this.schematicWorld.registryAccess());
        String fullNbtStr = String.format("{Facing:%db,Item:%s}", facingId, itemNbt.toString());
        String fullCmd = baseSummonCmd + " " + fullNbtStr;

        if (fullCmd.length() <= this.maxCommandLength)
        {
            // Almost never works; but we shall try, yes?
            this.queuedCommands.offer(fullCmd);
        }
        else
        {
            String itemId = itemNbt.getStringOr("id", "");
            CompoundTag visualItemNbt = new CompoundTag();

            if (!itemId.isEmpty())
            {
                visualItemNbt.putString("id", itemId);
            }

            String visualCmd = baseSummonCmd + " " + (itemId.isEmpty() ? facingTag : String.format("{Facing:%db,Item:%s}", facingId, visualItemNbt.toString()));

            if (!itemId.isEmpty() && itemNbt.contains("components"))
            {
                CompoundTag components = itemNbt.getCompoundOrEmpty("components");
                CompoundTag visualComponents = new CompoundTag();
                boolean hasComponents = false;

                // Add Custom Name; only if it fits
                if (components.contains("minecraft:custom_name"))
                {
                    visualComponents.put("minecraft:custom_name", components.get("minecraft:custom_name"));
                    visualItemNbt.put("components", visualComponents);

                    String testCmd = baseSummonCmd + " " + String.format("{Facing:%db,Item:%s}", facingId, visualItemNbt.toString());

                    if (testCmd.length() <= this.maxCommandLength)
                    {
                        visualCmd = testCmd;
                        hasComponents = true;
                    }
                    else
                    {
                        // Too long; --> Remove
                        visualComponents.remove("minecraft:custom_name");
                    }
                }

                // Add Dyed Color; only if it fits
                if (components.contains("minecraft:dyed_color"))
                {
                    visualComponents.put("minecraft:dyed_color", components.get("minecraft:dyed_color"));
                    visualItemNbt.put("components", visualComponents);

                    String testCmd = baseSummonCmd + " " + String.format("{Facing:%db,Item:%s}", facingId, visualItemNbt.toString());

                    if (testCmd.length() <= this.maxCommandLength)
                    {
                        visualCmd = testCmd;
                        hasComponents = true;
                    }
                    else
                    {
                        // Too long; --> Remove
                        visualComponents.remove("minecraft:dyed_color");
                    }
                }

                if (!hasComponents)
                {
                    // Too long; --> Remove
                    visualItemNbt.remove("components");
                }
            }

            String visualNbtStr = itemId.isEmpty() ? facingTag : String.format("{Facing:%db,Item:%s}", facingId, visualItemNbt.toString());
            String dataModifyCmd = String.format(Locale.ROOT,
                                                 "data modify entity @e[type=item_frame,x=%f,y=%f,z=%f,distance=..0.1,limit=1] Item set value %s",
                                                 x, y, z, itemNbt);

            if (!itemId.isEmpty() && dataModifyCmd.length() <= this.maxCommandLength)
            {
                this.queuedCommands.offer(visualCmd);
                this.queuedCommands.offer(this.delayCommand);
                this.queuedCommands.offer(dataModifyCmd);
            }
            else
            {
                // Failure; we need to use no NBT.
                Litematica.LOGGER.error("handleSummonItemFrame: Split command failed. NBT too large for command; using a fallback (visual only) item!");
                this.queuedCommands.offer(visualCmd);
            }
        }
    }

    protected void queueSetBlockCommand(int x, int y, int z, BlockState state)
    {
        this.queueSetBlockCommand(x, y, z, state, this.queuedCommands::offer);
    }

    protected void queueSetBlockCommand(int x, int y, int z, BlockState state, Consumer<String> commandHandler)
    {
        String blockString = BlockStateParser.serialize(state);

        if (this.useWorldEdit)
        {
            commandHandler.accept(String.format("/pos1 %d,%d,%d", x, y, z));
            commandHandler.accept(String.format("/pos2 %d,%d,%d", x, y, z));
            commandHandler.accept("/set " + blockString);
        }
        else
        {
            String cmdName = this.setBlockCommand;
            String cmd = String.format("%s %d %d %d %s%s", cmdName, x, y, z, blockString, this.useStrict);
            commandHandler.accept(cmd);
        }

        ++this.sentSetblockCommands;
    }

    protected void pasteVolume(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state)
    {
        final int minX = Math.min(x1, x2);
        final int minY = Math.min(y1, y2);
        final int minZ = Math.min(z1, z2);
        final int maxX = Math.max(x1, x2);
        final int maxY = Math.max(y1, y2);
        final int maxZ = Math.max(z1, z2);
        final int singleLayerVolume = (maxX - minX + 1) * (maxZ - minZ + 1);
        final int totalVolume = singleLayerVolume * (maxY - minY + 1);

        if (state.is(BlockTags.LEAVES) && Configs.Generic.PASTE_ALWAYS_USE_PERSISTENT.getBooleanValue() && state.getValue(LeavesBlock.PERSISTENT) == false)
        {
            state = state.setValue(LeavesBlock.PERSISTENT, true);
        }

        if (totalVolume <= this.maxBoxVolume || this.useWorldEdit)
        {
            this.queueFillCommandForBox(minX, minY, minZ, maxX, maxY, maxZ, state);
        }
        else
        {
            int singleBoxHeight = this.maxBoxVolume / singleLayerVolume;

            if (singleBoxHeight < 1)
            {
                InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "Error: Calculated single box height was less than 1 block");
                return;
            }

            for (int y = minY; y <= maxY; y += singleBoxHeight)
            {
                int boxMaxY = Math.min(y + singleBoxHeight - 1, maxY);
                this.queueFillCommandForBox(minX, y, minZ, maxX, boxMaxY, maxZ, state);
            }
        }
    }

    protected void queueFillCommandForBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, BlockState state)
    {
        String blockString = BlockStateParser.serialize(state);

        if (this.useWorldEdit)
        {
            this.queuedCommands.offer(String.format("/pos1 %d,%d,%d", minX, minY, minZ));
            this.queuedCommands.offer(String.format("/pos2 %d,%d,%d", maxX, maxY, maxZ));
            this.queuedCommands.offer("/set " + blockString);
        }
        else
        {
            final String cmdName = this.fillCommand;
            String fillCommand = String.format("%s %d %d %d %d %d %d %s",
                                               cmdName, minX, minY, minZ, maxX, maxY, maxZ, blockString);

            if (this.replace == ReplaceBehavior.NONE ||
                (this.replace == ReplaceBehavior.WITH_NON_AIR && state.isAir()))
            {
                fillCommand += " replace air";
            }

            fillCommand += this.useStrict;
            this.queuedCommands.offer(fillCommand);
        }

        ++this.sentFillCommands;
    }

    protected void setDataViaDataModify(BlockPos pos, BlockState state, BlockEntity be,
                                        Level schematicWorld, ClientLevel clientWorld,
                                        Consumer<String> commandHandler)
    {
        BlockPos placementPos = this.placeNbtPickedBlock(pos, state, be, schematicWorld, clientWorld);

        if (placementPos != null)
        {
            this.queueSetBlockCommand(pos.getX(), pos.getY(), pos.getZ(), state, commandHandler);

            try
            {
                Set<String> keys = new HashSet<>(be.saveWithoutMetadata(clientWorld.registryAccess()).keySet());
                keys.remove("id");
                keys.remove("x");
                keys.remove("y");
                keys.remove("z");

                for (String key : keys)
                {
                    String command = String.format("data modify block %d %d %d %s set from block %d %d %d %s",
                                                   pos.getX(), pos.getY(), pos.getZ(),
                                                   key,
                                                   placementPos.getX(), placementPos.getY(), placementPos.getZ(),
                                                   key);

                    commandHandler.accept(this.delayCommand);
                    commandHandler.accept(command);
                }
            }
            catch (Exception ignore) {}

            String cmdName = this.setBlockCommand;
            String command = String.format("%s %d %d %d air%s",
                                           cmdName,
                                           placementPos.getX(), placementPos.getY(), placementPos.getZ(),
                                           this.useStrict);

            commandHandler.accept(command);
        }
    }

    protected void specialPasteBlock(BlockPos pos, BlockState state, Level schematicWorld, Consumer<String> commandHandler)
    {
        if (state.is(BlockTags.ALL_SIGNS))
        {
            this.specialPasteSignBlock(pos, state, schematicWorld, commandHandler);
        }
        else if (state.is(BlockTags.LEAVES))
        {
            this.specialPasteLeavesBlock(pos, state, schematicWorld, commandHandler);
        }
    }

    private void specialPasteLeavesBlock(BlockPos pos, BlockState state, Level schematicWorld, Consumer<String> commandHandler)
    {
        if (Configs.Generic.PASTE_ALWAYS_USE_PERSISTENT.getBooleanValue() && state.getValue(LeavesBlock.PERSISTENT) == false)
        {
            state = state.setValue(LeavesBlock.PERSISTENT, true);
        }

        this.queueSetBlockCommand(pos.getX(), pos.getY(), pos.getZ(), state, commandHandler);
    }

    protected void specialPasteSignBlock(BlockPos pos, BlockState state, Level schematicWorld, Consumer<String> commandHandler)
    {
        BlockEntity be = schematicWorld.getBlockEntity(pos);
        String blockString = BlockStateParser.serialize(state);

        if (be instanceof SignBlockEntity signBe)
        {
            CompoundTag tag = be.saveWithoutMetadata(schematicWorld.registryAccess());

            if (tag != null)
            {
                // Remove redundant tags to save on the command string length
                if (signBe.getText(SignTextSlot.FRONT).hasMessage(false) == false)
                {
                    tag.remove("front_text");
                }
                else
                {
                    CompoundTag frontText = tag.getCompoundOrEmpty("front_text");

                    if (signBe.getText(SignTextSlot.FRONT).hasGlowingText() == false)
                    {
                        frontText.remove("has_glowing_text");
                    }
                    if (signBe.getText(SignTextSlot.FRONT).getColor() == DyeColor.BLACK)
                    {
                        frontText.remove("color");
                    }

                    tag.put("front_text", frontText);
                }

                if (signBe.getText(SignTextSlot.BACK).hasMessage(false) == false)
                {
                    tag.remove("back_text");
                }
                else
                {
                    CompoundTag backText = tag.getCompoundOrEmpty("back_text");

                    if (signBe.getText(SignTextSlot.BACK).hasGlowingText() == false)
                    {
                        backText.remove("has_glowing_text");
                    }
                    if (signBe.getText(SignTextSlot.BACK).getColor() == DyeColor.BLACK)
                    {
                        backText.remove("color");
                    }

                    tag.put("back_text", backText);
                }

                if (signBe.isWaxed() == false)
                {
                    tag.remove("is_waxed");
                }

                tag.remove("components");

                String cmd = String.format("%s %d %d %d %s%s%s",
                                           this.setBlockCommand,
                                           pos.getX(), pos.getY(), pos.getZ(),
                                           blockString, tag.toString(),
                                           this.useStrict);

                if (cmd.length() <= this.maxCommandLength)
                {
                    commandHandler.accept(cmd);
                    ++this.sentSetblockCommands;
                    return;
                }
                else
                {
                    CompoundTag baseTag = new CompoundTag();

                    if (tag.contains("is_waxed"))
                    {
                        baseTag.put("is_waxed", tag.get("is_waxed"));
                    }

                    String baseCmd = String.format("%s %d %d %d %s%s%s",
                                                   this.setBlockCommand, pos.getX(), pos.getY(), pos.getZ(),
                                                   blockString, baseTag.toString(), this.useStrict);
                    String frontCmd = null;

                    if (tag.contains("front_text"))
                    {
                        frontCmd = String.format("data modify block %d %d %d front_text set value %s",
                                                 pos.getX(), pos.getY(), pos.getZ(), tag.get("front_text").toString());
                    }

                    String backCmd = null;

                    if (tag.contains("back_text"))
                    {
                        backCmd = String.format("data modify block %d %d %d back_text set value %s",
                                                 pos.getX(), pos.getY(), pos.getZ(), tag.get("back_text").toString());
                    }

                    boolean safeLength = true;
                    if (frontCmd != null && frontCmd.length() > this.maxCommandLength) { safeLength = false; }
                    if (backCmd != null && backCmd.length() > this.maxCommandLength)   { safeLength = false; }

                    if (safeLength)
                    {
                        commandHandler.accept(baseCmd);

                        if (frontCmd != null)
                        {
                            commandHandler.accept(this.delayCommand);
                            commandHandler.accept(frontCmd);
                        }
                        if (backCmd != null)
                        {
                            commandHandler.accept(this.delayCommand);
                            commandHandler.accept(backCmd);
                        }

                        ++this.sentSetblockCommands;
                        return;
                    }
                    else
                    {
                        // Fallback to setDataViaModify() if the NBT is too powerful for mortal command limits.
                        this.setDataViaDataModify(pos, state, be, schematicWorld, this.mc.level, commandHandler);
                        return;
                    }
                }
            }
        }

        String cmd = String.format("%s %d %d %d %s%s",
                                   this.setBlockCommand, pos.getX(), pos.getY(), pos.getZ(), blockString,
                                   this.useStrict);

        commandHandler.accept(cmd);
        ++this.sentSetblockCommands;
    }

    protected void placeBlockViaClone(BlockPos pos, BlockState state, BlockEntity be,
                                      Level schematicWorld, ClientLevel clientWorld,
                                      Consumer<String> commandHandler)
    {
        BlockPos placementPos = this.placeNbtPickedBlock(pos, state, be, schematicWorld, clientWorld);

        if (placementPos != null)
        {
            String command = String.format("%s %d %d %d %d %d %d %d %d %d%s",
                                           this.cloneCommand,
                                           placementPos.getX(), placementPos.getY(), placementPos.getZ(),
                                           placementPos.getX(), placementPos.getY(), placementPos.getZ(),
                                           pos.getX(), pos.getY(), pos.getZ(),
                                           this.useStrict);
            commandHandler.accept(command);

            String cmdName = this.setBlockCommand;
            command = String.format("%s %d %d %d air%s",
                                    cmdName, placementPos.getX(), placementPos.getY(), placementPos.getZ(),
                                    this.useStrict);
            commandHandler.accept(command);
        }
    }

    @Nullable
    protected BlockPos placeNbtPickedBlock(BlockPos pos, BlockState state, BlockEntity be,
                                           @Nonnull Level schematicWorld, @Nonnull ClientLevel clientWorld)
    {
        if (this.mc.player == null || this.mc.gameMode == null) return null;
        double reach = this.mc.player.blockInteractionRange();
        BlockPos placementPos = this.findEmptyNearbyPosition(clientWorld, this.mc.player.position(), 4, reach);

        if (placementPos != null && preparePickedStack(pos, state, be, schematicWorld, this.mc, clientWorld.registryAccess()))
        {
            Vec3 posVec = new Vec3(placementPos.getX() + 0.5, placementPos.getY() + 0.5, placementPos.getZ() + 0.5);
            BlockHitResult hitResult = new BlockHitResult(posVec, Direction.UP, placementPos, true);

            this.mc.gameMode.useItemOn(this.mc.player, InteractionHand.OFF_HAND, hitResult);
            this.placedPositionTimestamps.put(placementPos.asLong(), System.nanoTime());
            this.mc.player.getInventory().setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);

            return placementPos;
        }

        return null;
    }

    protected void fillVolume(long encodedValue, int baseX, int baseZ,
                              ChunkSchematic schematicChunk, ChunkAccess clientChunk)
    {
        int startPos = (int) encodedValue;
        int packedOffset = getPackedSize(encodedValue);
        int startX = unpackX(startPos) + baseX;
        int startY = unpackY(startPos);
        int startZ = unpackZ(startPos) + baseZ;
        int endOffsetX = unpackX(packedOffset);
        int endOffsetY = unpackY(packedOffset);
        int endOffsetZ = unpackZ(packedOffset);

        this.mutablePos.set(startX, startY, startZ);

        if ((endOffsetX > 0 || endOffsetY > 0 || endOffsetZ > 0) ||
            Configs.Generic.PASTE_ALWAYS_USE_FILL.getBooleanValue())
        {
            int endX = startX + endOffsetX;
            int endY = startY + endOffsetY;
            int endZ = startZ + endOffsetZ;
            BlockState state = schematicChunk.getBlockState(this.mutablePos);

            //System.out.printf("fill @ [%d %d %d] -> [%d %d %d] (%d x %d x %d) %s\n", startX, startY, startZ, endX, endY, endZ, endOffsetX + 1, endOffsetY + 1, endOffsetZ + 1, state);
            this.pasteVolume(startX, startY, startZ, endX, endY, endZ, state);
        }
        else
        {
            //System.out.printf("fill -> setblock @ [%d %d %d] %s\n", startX, startY, startZ, schematicChunk.getBlockState(this.mutablePos));
            this.pasteBlock(this.mutablePos, schematicChunk, clientChunk, false);
        }
    }

    protected void generateFillVolumes(IntBoundingBox box)
    {
        ChunkSchematic chunk = this.schematicWorld.getChunkSource().getChunkForLighting(box.minX() >> 4, box.minZ() >> 4);
        boolean ignoreBeFromFill = Configs.Generic.PASTE_IGNORE_BE_IN_FILL.getBooleanValue() &&
                                   Configs.Generic.PASTE_NBT_BEHAVIOR.getOptionListValue() != PasteNbtBehavior.NONE;
        

        this.fillVolumes.clear();

        if (this.workArr == null)
        {
            int height = this.world.getHeight();
            this.workArr = new int[16][height][16];
        }

        this.generateStrips(this.workArr, Direction.EAST, box, chunk, ignoreBeFromFill);
        this.combineStripsToLayers(this.workArr, Direction.EAST, Direction.SOUTH, Direction.UP,
                                   box, chunk, this.fillVolumes, ignoreBeFromFill);
        Collections.reverse(this.fillVolumes);
    }

    protected int getBlockStripLength(BlockPos.MutableBlockPos pos,
                                      Direction direction,
                                      int maxLength,
                                      BlockState firstState,
                                      ChunkAccess chunk)
    {
        int length = 1;

        while (length < maxLength)
        {
            pos.move(direction);
            BlockState state = chunk.getBlockState(pos);

            if (state != firstState)
            {
                break;
            }

            ++length;
        }

        return length;
    }

    protected void generateStrips(int[][][] workArr,
                                  Direction stripDirection,
                                  IntBoundingBox box,
                                  ChunkSchematic chunk,
                                  boolean ignoreBeFromFill)
    {
        boolean ignoreBeEntirely = Configs.Generic.PASTE_IGNORE_BE_ENTIRELY.getBooleanValue();
        BlockPos.MutableBlockPos mutablePos = this.mutablePos;
        ReplaceBehavior replace = this.replace;
        final int startX = box.minX() & 0xF;
        final int startZ = box.minZ() & 0xF;
        final int endX = box.maxX() & 0xF;
        final int endZ = box.maxZ() & 0xF;
        final int worldMinY = chunk.getMinY();

        for (int y = box.minY(); y <= box.maxY(); ++y)
        {
            for (int z = startZ; z <= endZ; ++z)
            {
                for (int x = startX; x <= endX; ++x)
                {
                    mutablePos.set(x, y, z);
                    BlockState state = chunk.getBlockState(mutablePos);

                    if (state.isAir() == false || replace == ReplaceBehavior.ALL)
                    {
                        if (state.hasBlockEntity())
                        {
                            if (ignoreBeFromFill)
                            {
                                workArr[x][y - worldMinY][z] = 1;
                                continue;
                            }
                            else if (ignoreBeEntirely)
                            {
                                continue;
                            }
                        }

                        int length = this.getBlockStripLength(mutablePos, stripDirection, endX - x + 1, state, chunk);
                        workArr[x][y - worldMinY][z] = length;
                        //System.out.printf("strip @ [%d %d %d] %d x %s\n", x, y, z, length, state);
                        x += length - 1;
                    }
                }
            }
        }
    }

    // TODO this method should be cleaned up and split up to smaller methods,
    // and the iteration order would need to be made adjustable for the direction
    // arguments to make sense and to work in other combinations.
    protected void combineStripsToLayers(int[][][] workArr,
                                         Direction stripDirection,
                                         Direction stripCombineDirection,
                                         Direction layerCombineDirection,
                                         IntBoundingBox box,
                                         ChunkSchematic chunk,
                                         LongArrayList volumesOut,
                                         boolean ignoreBe)
    {
        BlockPos.MutableBlockPos mutablePos = this.mutablePos;
        final int sdOffX = stripDirection.getStepX();
        final int sdOffY = stripDirection.getStepY();
        final int sdOffZ = stripDirection.getStepZ();
        final int scOffX = stripCombineDirection.getStepX();
        final int scOffY = stripCombineDirection.getStepY();
        final int scOffZ = stripCombineDirection.getStepZ();
        final int lcOffX = layerCombineDirection.getStepX();
        final int lcOffY = layerCombineDirection.getStepY();
        final int lcOffZ = layerCombineDirection.getStepZ();
        final int startX = box.minX() & 0xF;
        final int startZ = box.minZ() & 0xF;
        final int endX = box.maxX() & 0xF;
        final int endZ = box.maxZ() & 0xF;
        final int worldMinY = chunk.getMinY();

        for (int y = box.minY(); y <= box.maxY(); ++y)
        {
            for (int x = startX; x <= endX; ++x)
            {
                for (int z = startZ; z <= endZ; ++z)
                {
                    int length = workArr[x][y - worldMinY][z];

                    if (length > 0)
                    {
                        int nextX = x + scOffX;
                        int nextY = y + scOffY;
                        int nextZ = z + scOffZ;
                        int stripCount = 1;

                        mutablePos.set(x, y, z);
                        BlockState state = chunk.getBlockState(mutablePos);

                        if (ignoreBe == false || state.hasBlockEntity() == false)
                        {
                            // Find identical adjacent strips, and set their data in the array to zero,
                            // since they are being combined into one layer starting from the first position.
                            while (nextX <= 15 && nextY <= box.maxY() && nextZ <= 15 &&
                                   workArr[nextX][nextY - worldMinY][nextZ] == length &&
                                   chunk.getBlockState(mutablePos.set(nextX, nextY, nextZ)) == state)
                            {
                                ++stripCount;
                                workArr[nextX][nextY - worldMinY][nextZ] = 0;
                                nextX += scOffX;
                                nextY += scOffY;
                                nextZ += scOffZ;
                            }
                        }

                        // Encode the first two dimensions of the volume (at this point a layer).
                        // Note: At this point the range is 1...16 so that it can be distinguished from "no data" = 0
                        int packedX = sdOffX * length + scOffX * stripCount;
                        int packedY = sdOffY * length + scOffY * stripCount;
                        int packedZ = sdOffZ * length + scOffZ * stripCount;
                        int packedSize = packCoordinate5bit(packedX, packedY, packedZ);

                        //System.out.printf("layer @ [%d %d %d] len: %d x count: %d %s\n", x, y, z, length, stripCount, state);
                        workArr[x][y - worldMinY][z] = packedSize;

                        // Skip the already handled/combined strips
                        if (stripCount > 1)
                        {
                            int extraStrips = stripCount - 1;
                            x += scOffX * extraStrips;
                            y += scOffY * extraStrips;
                            z += scOffZ * extraStrips;
                        }
                    }
                }
            }
        }

        for (int x = startX; x <= endX; ++x)
        {
            for (int z = startZ; z <= endZ; ++z)
            {
                for (int y = box.minY(); y <= box.maxY(); ++y)
                {
                    int packedSize = workArr[x][y - worldMinY][z];

                    if (packedSize != 0)
                    {
                        int nextX = x + lcOffX;
                        int nextY = y + lcOffY;
                        int nextZ = z + lcOffZ;
                        int layerCount = 1;

                        mutablePos.set(x, y, z);
                        BlockState state = chunk.getBlockState(mutablePos);

                        if (ignoreBe == false || state.hasBlockEntity() == false)
                        {
                            // Find identical adjacent layers
                            while (nextX <= 15 && nextY <= box.maxY() && nextZ <= 15 &&
                                   workArr[nextX][nextY - worldMinY][nextZ] == packedSize &&
                                   chunk.getBlockState(mutablePos.set(nextX, nextY, nextZ)) == state)
                            {
                                ++layerCount;
                                workArr[nextX][nextY - worldMinY][nextZ] = 0;
                                nextX += lcOffX;
                                nextY += lcOffY;
                                nextZ += lcOffZ;
                            }
                        }

                        // Add the layer thickness, and change the encoding from 1...16 to 0...15
                        // All the axes here will have values of at least 1 before this -1.
                        int volumeEndOffsetX = lcOffX * layerCount + unpackX5bit(packedSize) - 1;
                        int volumeEndOffsetY = lcOffY * layerCount + unpackY5bit(packedSize) - 1;
                        int volumeEndOffsetZ = lcOffZ * layerCount + unpackZ5bit(packedSize) - 1;
                        int packedVolumeEndOffset = packCoordinate(volumeEndOffsetX, volumeEndOffsetY, volumeEndOffsetZ);

                        //System.out.printf("volume @ [%d %d %d] size: %d x %d x %d %s\n", x, y, z, volumeEndOffsetX, volumeEndOffsetY, volumeEndOffsetZ, state);
                        long encodedValue = ((long) packedVolumeEndOffset << 32L) | (packCoordinate(x, y, z) & 0xFFFFFFFFL);
                        volumesOut.add(encodedValue);

                        // Always also clear the array for the next use
                        workArr[x][y - worldMinY][z] = 0;

                        // Skip the already handled/combined strips
                        if (layerCount > 1)
                        {
                            int extraLayers = layerCount - 1;
                            x += lcOffX * extraLayers;
                            y += lcOffY * extraLayers;
                            z += lcOffZ * extraLayers;
                        }
                    }
                }
            }
        }
    }

    @Override
    protected void onStop()
    {
        if (this.finished)
        {
            if (this.printCompletionMessage)
            {
                if (this.useWorldEdit)
                {
                    InfoUtils.showGuiOrActionBarMessage(MessageType.INFO, "litematica.message.schematic_pasted_using_world_edit", this.sentSetblockCommands + this.sentFillCommands);
                }
                else if (this.useFillCommand)
                {
                    InfoUtils.showGuiOrActionBarMessage(MessageType.INFO, "litematica.message.schematic_pasted_using_fill_and_setblock", this.sentFillCommands, this.sentSetblockCommands);
                }
                else
                {
                    InfoUtils.showGuiOrActionBarMessage(MessageType.INFO, "litematica.message.schematic_pasted_using_setblock", this.sentSetblockCommands);
                }
            }
        }
        else
        {
            InfoUtils.showGuiOrActionBarMessage(MessageType.ERROR, "litematica.message.error.schematic_paste_failed");
        }

        this.sendTaskEndCommands();
        DataManager.getInstance().removeChatListener(this.gameRuleListener);
        InfoHud.getInstance().removeInfoHudRenderer(this, false);

        super.onStop();
    }

    protected static int unpackX(int value)
    {
        return value & 0xF;
    }

    protected static int unpackY(int value)
    {
        return (value >> 8);
    }

    protected static int unpackZ(int value)
    {
        return (value >> 4) & 0xF;
    }

    protected static int packCoordinate(int x, int y, int z)
    {
        return (y << 8) | ((z & 0xF) << 4) | (x & 0xF);
    }

    protected static int unpackX5bit(int value)
    {
        return value & 0x1F;
    }

    protected static int unpackY5bit(int value)
    {
        return (value >> 10);
    }

    protected static int unpackZ5bit(int value)
    {
        return (value >> 5) & 0x1F;
    }

    protected static int packCoordinate5bit(int x, int y, int z)
    {
        return (y << 10) | ((z & 0x1F) << 5) | (x & 0x1F);
    }

    protected static int getPackedSize(long fullPackedValue)
    {
        return (int) (fullPackedValue >> 32L);
    }


    @Nullable
    public BlockPos findEmptyNearbyPosition(Level world, Vec3 centerPos, int radius, double reachDistance)
    {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos sidePos = new BlockPos.MutableBlockPos();
        long currentTime = System.nanoTime();
        long timeout = 2000000000L; // 2 second timeout before trying to place again to the same position
        double squaredReach = reachDistance * reachDistance;
        int radiusY = Math.min(radius, 2);

        for (double y = centerPos.y() - radiusY; y <= centerPos.y() + radiusY; ++y)
        {
            for (double z = centerPos.z() - radius; z <= centerPos.z() + radius; ++z)
            {
                for (double x = centerPos.x() - radius; x <= centerPos.x() + radius; ++x)
                {
                    // Don't try to place if block is too far (server rejects it)
                    if (centerPos.distanceToSqr(x, y, z) > squaredReach)
                    {
                        continue;
                    }

                    // Don't try to place a block intersecting the player
                    if (Mth.floor(Mth.abs((float)(centerPos.x() - x))) < 2 &&
                        Mth.floor(Mth.abs((float)(centerPos.z() - z))) < 2 &&
                        y >= centerPos.y() - 2 && y <= centerPos.y() + 2)
                    {
                        continue;
                    }

                    pos.set(x, y, z);
                    long posLong = pos.asLong();

                    if (this.placedPositionTimestamps.containsKey(posLong) &&
                        currentTime - this.placedPositionTimestamps.get(posLong) < timeout)
                    {
                        continue;
                    }

                    if (isPositionAndSidesEmpty(world, pos, sidePos))
                    {
                        return pos.immutable();
                    }
                }
            }
        }

        return null;
    }

    public static boolean isPositionAndSidesEmpty(Level world, BlockPos centerPos, BlockPos.MutableBlockPos pos)
    {
        if (world.isEmptyBlock(centerPos) == false)
        {
            return false;
        }

        for (Direction side : PositionUtils.ALL_DIRECTIONS)
        {
            if (world.isEmptyBlock(pos.setWithOffset(centerPos, side)) == false)
            {
                return false;
            }
        }

        return true;
    }

    protected static boolean preparePickedStack(BlockPos pos, BlockState state, BlockEntity be,
                                                Level world, Minecraft mc,
                                                @Nonnull RegistryAccess registryManager)
    {
        if (mc.player == null || mc.gameMode == null)
        {
            return false;
        }
        
        ItemStack stack = ((IMixinAbstractBlock) state.getBlock()).litematica_getPickStack(world, pos, state, false);

        if (stack.isEmpty() == false)
        {
            BlockUtils.setStackNbt(stack, be, registryManager);
            mc.player.getInventory().setItem(Inventory.SLOT_OFFHAND, stack);
            mc.gameMode.handleCreativeModeItemAdd(stack, 45);
            return true;
        }

        return false;
    }
}
