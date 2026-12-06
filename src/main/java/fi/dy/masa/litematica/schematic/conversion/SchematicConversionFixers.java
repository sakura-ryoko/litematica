package fi.dy.masa.litematica.schematic.conversion;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.RedstoneSide;

import fi.dy.masa.malilib.util.MathUtils;
import fi.dy.masa.malilib.util.StringUtils;
import fi.dy.masa.malilib.util.data.Constants;
import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.litematica.mixin.block.IMixinFenceGateBlock;
import fi.dy.masa.litematica.mixin.block.IMixinRedstoneWireBlock;
import fi.dy.masa.litematica.mixin.block.IMixinStairsBlock;
import fi.dy.masa.litematica.mixin.block.IMixinVineBlock;
import fi.dy.masa.litematica.world.SchematicWorldHandler;

public class SchematicConversionFixers
{
    private static final BooleanProperty[] HORIZONTAL_CONNECTING_BLOCK_PROPS = new BooleanProperty[] { null, null, CrossCollisionBlock.NORTH, CrossCollisionBlock.SOUTH, CrossCollisionBlock.WEST, CrossCollisionBlock.EAST };
    private static final BlockState REDSTONE_WIRE_DOT = Blocks.REDSTONE_WIRE.defaultBlockState()
                          .setValue(RedstoneWireBlock.POWER, 0)
                          .setValue(RedstoneWireBlock.NORTH, RedstoneSide.NONE)
                          .setValue(RedstoneWireBlock.EAST, RedstoneSide.NONE)
                          .setValue(RedstoneWireBlock.SOUTH, RedstoneSide.NONE)
                          .setValue(RedstoneWireBlock.WEST, RedstoneSide.NONE);
    private static final BlockState REDSTONE_WIRE_CROSS = Blocks.REDSTONE_WIRE.defaultBlockState()
                          .setValue(RedstoneWireBlock.NORTH, RedstoneSide.SIDE)
                          .setValue(RedstoneWireBlock.EAST, RedstoneSide.SIDE)
                          .setValue(RedstoneWireBlock.SOUTH, RedstoneSide.SIDE)
                          .setValue(RedstoneWireBlock.WEST, RedstoneSide.SIDE);

    public static final IStateFixer FIXER_BANNER = (reader, state, pos) -> {
        CompoundData tag = reader.getBlockEntityData(pos);

        if (tag != null && tag.contains("Base", Constants.NBT.TAG_INT))
        {
            DyeColor colorOrig = ((AbstractBannerBlock) state.getBlock()).getColor();
            // Running the vanilla datafixer beforehand should carry out the 15 - Base invert
            DyeColor colorFromData = DyeColor.byId(tag.getIntOrDefault("Base", 0));

            if (colorOrig != colorFromData)
            {
                Integer rotation = state.getValue(BannerBlock.ROTATION);

                switch (colorFromData)
                {
                    case WHITE:         state = Blocks.BANNER.white().defaultBlockState();      break;
                    case ORANGE:        state = Blocks.BANNER.orange().defaultBlockState();     break;
                    case MAGENTA:       state = Blocks.BANNER.magenta().defaultBlockState();    break;
                    case LIGHT_BLUE:    state = Blocks.BANNER.lightBlue().defaultBlockState(); break;
                    case YELLOW:        state = Blocks.BANNER.yellow().defaultBlockState();     break;
                    case LIME:          state = Blocks.BANNER.lime().defaultBlockState();       break;
                    case PINK:          state = Blocks.BANNER.pink().defaultBlockState();       break;
                    case GRAY:          state = Blocks.BANNER.gray().defaultBlockState();       break;
                    case LIGHT_GRAY:    state = Blocks.BANNER.lightGray().defaultBlockState(); break;
                    case CYAN:          state = Blocks.BANNER.cyan().defaultBlockState();       break;
                    case PURPLE:        state = Blocks.BANNER.purple().defaultBlockState();     break;
                    case BLUE:          state = Blocks.BANNER.blue().defaultBlockState();       break;
                    case BROWN:         state = Blocks.BANNER.brown().defaultBlockState();      break;
                    case GREEN:         state = Blocks.BANNER.green().defaultBlockState();      break;
                    case RED:           state = Blocks.BANNER.red().defaultBlockState();        break;
                    case BLACK:         state = Blocks.BANNER.black().defaultBlockState();      break;
                }

                state = state.setValue(BannerBlock.ROTATION, rotation);
            }
        }

        return state;
    };

    public static final IStateFixer FIXER_BANNER_WALL = (reader, state, pos) -> {
        CompoundData tag = reader.getBlockEntityData(pos);

        if (tag != null && tag.contains("Base", Constants.NBT.TAG_INT))
        {
            DyeColor colorOrig = ((AbstractBannerBlock) state.getBlock()).getColor();
            // Running the vanilla datafixer beforehand should carry out the 15 - Base invert
            DyeColor colorFromData = DyeColor.byId(tag.getIntOrDefault("Base", 0));

            if (colorOrig != colorFromData)
            {
                Direction facing = state.getValue(WallBannerBlock.FACING);

                switch (colorFromData)
                {
                    case WHITE:         state = Blocks.WALL_BANNER.white().defaultBlockState();      break;
                    case ORANGE:        state = Blocks.WALL_BANNER.orange().defaultBlockState();     break;
                    case MAGENTA:       state = Blocks.WALL_BANNER.magenta().defaultBlockState();    break;
                    case LIGHT_BLUE:    state = Blocks.WALL_BANNER.lightBlue().defaultBlockState(); break;
                    case YELLOW:        state = Blocks.WALL_BANNER.yellow().defaultBlockState();     break;
                    case LIME:          state = Blocks.WALL_BANNER.lime().defaultBlockState();       break;
                    case PINK:          state = Blocks.WALL_BANNER.pink().defaultBlockState();       break;
                    case GRAY:          state = Blocks.WALL_BANNER.gray().defaultBlockState();       break;
                    case LIGHT_GRAY:    state = Blocks.WALL_BANNER.lightGray().defaultBlockState(); break;
                    case CYAN:          state = Blocks.WALL_BANNER.cyan().defaultBlockState();       break;
                    case PURPLE:        state = Blocks.WALL_BANNER.purple().defaultBlockState();     break;
                    case BLUE:          state = Blocks.WALL_BANNER.blue().defaultBlockState();       break;
                    case BROWN:         state = Blocks.WALL_BANNER.brown().defaultBlockState();      break;
                    case GREEN:         state = Blocks.WALL_BANNER.green().defaultBlockState();      break;
                    case RED:           state = Blocks.WALL_BANNER.red().defaultBlockState();        break;
                    case BLACK:         state = Blocks.WALL_BANNER.black().defaultBlockState();      break;
                }

                state = state.setValue(WallBannerBlock.FACING, facing);
            }
        }

        return state;
    };

    public static final IStateFixer FIXER_BED = (reader, state, pos) -> {
        CompoundData tag = reader.getBlockEntityData(pos);

        if (tag != null && tag.contains("color", Constants.NBT.TAG_INT))
        {
            int colorId = tag.getIntOrDefault("color", -1);
            Direction facing = state.getValue(BedBlock.FACING);
            BedPart part = state.getValue(BedBlock.PART);
            Boolean occupied = state.getValue(BedBlock.OCCUPIED);

            switch (colorId)
            {
                case  0: state = Blocks.BED.white().defaultBlockState(); break;
                case  1: state = Blocks.BED.orange().defaultBlockState(); break;
                case  2: state = Blocks.BED.magenta().defaultBlockState(); break;
                case  3: state = Blocks.BED.lightBlue().defaultBlockState(); break;
                case  4: state = Blocks.BED.yellow().defaultBlockState(); break;
                case  5: state = Blocks.BED.lime().defaultBlockState(); break;
                case  6: state = Blocks.BED.pink().defaultBlockState(); break;
                case  7: state = Blocks.BED.gray().defaultBlockState(); break;
                case  8: state = Blocks.BED.lightGray().defaultBlockState(); break;
                case  9: state = Blocks.BED.cyan().defaultBlockState(); break;
                case 10: state = Blocks.BED.purple().defaultBlockState(); break;
                case 11: state = Blocks.BED.blue().defaultBlockState(); break;
                case 12: state = Blocks.BED.brown().defaultBlockState(); break;
                case 13: state = Blocks.BED.green().defaultBlockState(); break;
                case 14: state = Blocks.BED.red().defaultBlockState(); break;
                case 15: state = Blocks.BED.black().defaultBlockState(); break;
                default: return state;
            }

            state = state.setValue(BedBlock.FACING, facing)
                         .setValue(BedBlock.PART, part)
                         .setValue(BedBlock.OCCUPIED, occupied);
        }

        return state;
    };

    public static final IStateFixer FIXER_CHORUS_PLANT = (reader, state, pos) -> ChorusPlantBlock.getStateWithConnections(reader, pos, state);

    public static final IStateFixer FIXER_DIRT_SNOWY = (reader, state, pos) -> {
        Block block = reader.getBlockState(pos.above()).getBlock();
        return state.setValue(SnowyBlock.SNOWY, (block == Blocks.SNOW_BLOCK || block == Blocks.SNOW));
    };

    public static final IStateFixer FIXER_DOOR = (reader, state, pos) -> {
        if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER)
        {
            BlockState stateLower = reader.getBlockState(pos.below());

            if (stateLower.getBlock() == state.getBlock())
            {
                state = state.setValue(DoorBlock.FACING, stateLower.getValue(DoorBlock.FACING));
                state = state.setValue(DoorBlock.OPEN,   stateLower.getValue(DoorBlock.OPEN));
            }
        }
        else
        {
            BlockState stateUpper = reader.getBlockState(pos.above());

            if (stateUpper.getBlock() == state.getBlock())
            {
                state = state.setValue(DoorBlock.HINGE,   stateUpper.getValue(DoorBlock.HINGE));
                state = state.setValue(DoorBlock.POWERED, stateUpper.getValue(DoorBlock.POWERED));
            }
        }

        return state;
    };

    public static final IStateFixer FIXER_DOUBLE_PLANT = (reader, state, pos) -> {
        if (state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER)
        {
            BlockState stateLower = reader.getBlockState(pos.below());

            if (stateLower.getBlock() instanceof DoublePlantBlock)
            {
                state = stateLower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
            }
        }

        return state;
    };

    public static final IStateFixer FIXER_FENCE = (reader, state, pos) -> {
        FenceBlock fence = (FenceBlock) state.getBlock();

        for (Direction side : fi.dy.masa.malilib.util.position.PositionUtils.HORIZONTAL_DIRECTIONS)
        {
            BlockPos posAdj = pos.relative(side);
            BlockState stateAdj = reader.getBlockState(posAdj);
            Direction sideOpposite = side.getOpposite();
            boolean flag = stateAdj.isFaceSturdy(reader, posAdj, sideOpposite);
            state = state.setValue(HORIZONTAL_CONNECTING_BLOCK_PROPS[side.get3DDataValue()], fence.connectsTo(stateAdj, flag, sideOpposite));
        }

        return state;
    };

    public static final IStateFixer FIXER_FENCE_GATE = (reader, state, pos) -> {
        FenceGateBlock gate = (FenceGateBlock) state.getBlock();
        Direction facing = state.getValue(FenceGateBlock.FACING);
        boolean inWall = false;

        if (facing.getAxis() == Direction.Axis.X)
        {
            inWall = (((IMixinFenceGateBlock) gate).litematica_invokeIsWall(reader.getBlockState(pos.relative(Direction.NORTH)))
                   || ((IMixinFenceGateBlock) gate).litematica_invokeIsWall(reader.getBlockState(pos.relative(Direction.SOUTH))));
        }
        else
        {
            inWall = (((IMixinFenceGateBlock) gate).litematica_invokeIsWall(reader.getBlockState(pos.relative(Direction.WEST)))
                   || ((IMixinFenceGateBlock) gate).litematica_invokeIsWall(reader.getBlockState(pos.relative(Direction.EAST))));
        }

        return state.setValue(FenceGateBlock.IN_WALL, inWall);
    };

    public static final IStateFixer FIXER_FIRE = (reader, state, pos) -> {
        return BaseFireBlock.getState(reader, pos);
    };

    public static final IStateFixer FIXER_FLOWER_POT = (reader, state, pos) -> {
        CompoundData tag = reader.getBlockEntityData(pos);

        if (tag != null && tag.contains("Item", Constants.NBT.TAG_STRING))
        {
            String itemName = tag.getStringOrDefault("Item", "");

            if (itemName.length() > 0 && tag.contains("Data", Constants.NBT.TAG_INT))
            {
                int meta = tag.getIntOrDefault("Data", 0);

                switch (itemName)
                {
                    case "minecraft:sapling":
                        if (meta == 0)      return Blocks.POTTED_OAK_SAPLING.defaultBlockState();
                        if (meta == 1)      return Blocks.POTTED_SPRUCE_SAPLING.defaultBlockState();
                        if (meta == 2)      return Blocks.POTTED_BIRCH_SAPLING.defaultBlockState();
                        if (meta == 3)      return Blocks.POTTED_JUNGLE_SAPLING.defaultBlockState();
                        if (meta == 4)      return Blocks.POTTED_ACACIA_SAPLING.defaultBlockState();
                        if (meta == 5)      return Blocks.POTTED_DARK_OAK_SAPLING.defaultBlockState();
                        break;
                    case "minecraft:tallgrass":
                        if (meta == 0)      return Blocks.POTTED_DEAD_BUSH.defaultBlockState();
                        if (meta == 2)      return Blocks.POTTED_FERN.defaultBlockState();
                        break;
                    case "minecraft:red_flower":
                        if (meta == 0)      return Blocks.POTTED_POPPY.defaultBlockState();
                        if (meta == 1)      return Blocks.POTTED_BLUE_ORCHID.defaultBlockState();
                        if (meta == 2)      return Blocks.POTTED_ALLIUM.defaultBlockState();
                        if (meta == 3)      return Blocks.POTTED_AZURE_BLUET.defaultBlockState();
                        if (meta == 4)      return Blocks.POTTED_RED_TULIP.defaultBlockState();
                        if (meta == 5)      return Blocks.POTTED_ORANGE_TULIP.defaultBlockState();
                        if (meta == 6)      return Blocks.POTTED_WHITE_TULIP.defaultBlockState();
                        if (meta == 7)      return Blocks.POTTED_PINK_TULIP.defaultBlockState();
                        if (meta == 8)      return Blocks.POTTED_OXEYE_DAISY.defaultBlockState();
                        break;
                    case "minecraft:yellow_flower":     return Blocks.POTTED_DANDELION.defaultBlockState();
                    case "minecraft:brown_mushroom":    return Blocks.POTTED_BROWN_MUSHROOM.defaultBlockState();
                    case "minecraft:red_mushroom":      return Blocks.POTTED_RED_MUSHROOM.defaultBlockState();
                    case "minecraft:deadbush":          return Blocks.POTTED_DEAD_BUSH.defaultBlockState();
                    case "minecraft:cactus":            return Blocks.POTTED_CACTUS.defaultBlockState();
                    default:                            return state;
                }
            }
        }

        return state;
    };

    public static final IStateFixer FIXER_NOTE_BLOCK = (reader, state, pos) -> {
        CompoundData tag = reader.getBlockEntityData(pos);

        if (tag != null)
        {
            state = state
                        .setValue(NoteBlock.POWERED, tag.getBooleanOrDefault("powered", false))
                        .setValue(NoteBlock.NOTE, MathUtils.clamp(tag.getByteOrDefault("note", (byte) 0), 0, 24))
                        .setValue(NoteBlock.INSTRUMENT, reader.getBlockState(pos.below()).instrument());
        }

        return state;
    };

    public static final IStateFixer FIXER_PANE = (reader, state, pos) -> {
        IronBarsBlock pane = (IronBarsBlock) state.getBlock();

        for (Direction side : fi.dy.masa.malilib.util.position.PositionUtils.HORIZONTAL_DIRECTIONS)
        {
            BlockPos posAdj = pos.relative(side);
            BlockState stateAdj = reader.getBlockState(posAdj);
            Direction sideOpposite = side.getOpposite();
            boolean flag = stateAdj.isFaceSturdy(reader, posAdj, sideOpposite);
            state = state.setValue(HORIZONTAL_CONNECTING_BLOCK_PROPS[side.get3DDataValue()], pane.attachsTo(stateAdj, flag));
        }

        return state;
    };

    public static final IStateFixer FIXER_REDSTONE_REPEATER = (reader, state, pos) -> {
        return state.setValue(RepeaterBlock.LOCKED, Boolean.valueOf(getIsRepeaterPoweredOnSide(reader, pos, state)));
    };

    public static final IStateFixer FIXER_REDSTONE_CROSS = (reader, state, pos) -> {
        // Turn all old dots into crosses, while keeping the power level (v2531)
        if (state.setValue(RedstoneWireBlock.POWER, 0) == REDSTONE_WIRE_DOT)
        {
            state = REDSTONE_WIRE_CROSS.setValue(RedstoneWireBlock.POWER, state.getValue(RedstoneWireBlock.POWER));
        }

        return state;
    };

    // Recompute blockstate of redstone wire, since it did not store sides before the flattening, and then apply cross fixer
    public static final IStateFixer FIXER_REDSTONE_WIRE_ADJACENCY = (reader, state, pos) -> {
        RedstoneWireBlock wire = (RedstoneWireBlock) state.getBlock();
        BlockState stateAdj = ((IMixinRedstoneWireBlock) wire).litematica_GetPlacementState(reader, state, pos);

        stateAdj = FIXER_REDSTONE_CROSS.fixState(reader, stateAdj, pos);

        return stateAdj;
    };

    // sign block entity fix (v3439)
    // this is only needed to fix signs with missing block entity `id`, vanilla datafixer should handle them normally
    public static final IStateFixer FIXER_SIGN = (reader, state, pos) -> {
        CompoundData tag = reader.getBlockEntityData(pos);

        if (tag != null &&
	        (tag.contains("Text1", Constants.NBT.TAG_STRING) ||
             tag.contains("Text2", Constants.NBT.TAG_STRING) ||
             tag.contains("Text3", Constants.NBT.TAG_STRING) ||
             tag.contains("Text4", Constants.NBT.TAG_STRING)))
        {
	        Component text1 = Component.empty();
	        Component text2 = Component.empty();
	        Component text3 = Component.empty();
	        Component text4 = Component.empty();

	        try
	        {
		        RegistryAccess registry = SchematicWorldHandler.INSTANCE.getRegistryManager();
		        text1 = tag.contains("Text1", Constants.NBT.TAG_STRING) ? StringUtils.legacyTextSerializer(tag.getStringOrDefault("Text1", ""), registry) : Component.empty();
		        text2 = tag.contains("Text2", Constants.NBT.TAG_STRING) ? StringUtils.legacyTextSerializer(tag.getStringOrDefault("Text2", ""), registry) : Component.empty();
		        text3 = tag.contains("Text3", Constants.NBT.TAG_STRING) ? StringUtils.legacyTextSerializer(tag.getStringOrDefault("Text3", ""), registry) : Component.empty();
		        text4 = tag.contains("Text4", Constants.NBT.TAG_STRING) ? StringUtils.legacyTextSerializer(tag.getStringOrDefault("Text4", ""), registry) : Component.empty();
	        }
	        catch (Exception ignored) { }

			DyeColor color = DyeColor.byName(tag.getStringOrDefault("Color", ""), DyeColor.BLACK);
			boolean glowing = tag.getBooleanOrDefault("GlowingText", false);
	        SignText frontText = new SignText(List.of(text1, text2, text3, text4),
	                                          List.of(Component.empty(), Component.empty(), Component.empty(), Component.empty()),
	                                          color, glowing);

	        tag.putCodec("front_text", SignText.CODEC, frontText);

            tag.remove("Color");
            tag.remove("GlowingText");
            tag.remove("Text1");
            tag.remove("Text2");
            tag.remove("Text3");
            tag.remove("Text4");
        }

        return state;
    };

    // Flattening skull fixer
    public static final IStateFixer FIXER_SKULL = (reader, state, pos) -> {
        CompoundData tag = reader.getBlockEntityData(pos);

        if (tag != null && tag.contains("SkullType", Constants.NBT.TAG_BYTE))
        {
            int id = MathUtils.clamp(tag.getByteOrDefault("SkullType", (byte) 0), 0, 5);

            SkullBlock.Type typeOrig = ((AbstractSkullBlock) state.getBlock()).getType();
            // SkullBlock.Type enum has a different order now ;_; >_> <_< these are 1.12.2 ids
            SkullBlock.Type typeFromData = switch (id)
            {
                case 0 -> SkullBlock.Types.SKELETON;
                case 1 -> SkullBlock.Types.WITHER_SKELETON;
                case 2 -> SkullBlock.Types.ZOMBIE;
                case 3 -> SkullBlock.Types.PLAYER;
                case 4 -> SkullBlock.Types.CREEPER;
                case 5 -> SkullBlock.Types.DRAGON;
                default -> SkullBlock.Types.SKELETON;
            };

            if (typeOrig != typeFromData)
            {
                state = switch (typeFromData)
                {
                    case SkullBlock.Types.SKELETON -> Blocks.SKELETON_SKULL.defaultBlockState();
                    case SkullBlock.Types.WITHER_SKELETON -> Blocks.WITHER_SKELETON_SKULL.defaultBlockState();
                    case SkullBlock.Types.PLAYER -> Blocks.PLAYER_HEAD.defaultBlockState();
                    case SkullBlock.Types.ZOMBIE -> Blocks.ZOMBIE_HEAD.defaultBlockState();
                    case SkullBlock.Types.CREEPER -> Blocks.CREEPER_HEAD.defaultBlockState();
                    case SkullBlock.Types.DRAGON -> Blocks.DRAGON_HEAD.defaultBlockState();
                    default -> Blocks.SKELETON_SKULL.defaultBlockState();
                };
            }

            state = state.setValue(BannerBlock.ROTATION, MathUtils.clamp(tag.getByteOrDefault("Rot", (byte) 0), 0, 15));
        }

        return state;
    };

    // Flattening skull fixer
    public static final IStateFixer FIXER_SKULL_WALL = (reader, state, pos) -> {
        CompoundData tag = reader.getBlockEntityData(pos);

        if (tag != null && tag.contains("SkullType", Constants.NBT.TAG_BYTE))
        {
            int id = MathUtils.clamp(tag.getByteOrDefault("SkullType", (byte) 0), 0, 5);

            SkullBlock.Type typeOrig = ((AbstractSkullBlock) state.getBlock()).getType();
            // SkullBlock.Type enum has a different order now ;_; >_> <_< these are 1.12.2 ids
            SkullBlock.Type typeFromData = switch (id)
            {
                case 0 -> SkullBlock.Types.SKELETON;
                case 1 -> SkullBlock.Types.WITHER_SKELETON;
                case 2 -> SkullBlock.Types.ZOMBIE;
                case 3 -> SkullBlock.Types.PLAYER;
                case 4 -> SkullBlock.Types.CREEPER;
                case 5 -> SkullBlock.Types.DRAGON;
                default -> SkullBlock.Types.SKELETON;
            };

            if (typeOrig != typeFromData)
            {
                Direction facing = state.getValue(WallSkullBlock.FACING);

                state = switch (typeFromData)
                {
                    case SkullBlock.Types.SKELETON -> Blocks.SKELETON_WALL_SKULL.defaultBlockState();
                    case SkullBlock.Types.WITHER_SKELETON -> Blocks.WITHER_SKELETON_WALL_SKULL.defaultBlockState();
                    case SkullBlock.Types.PLAYER -> Blocks.PLAYER_WALL_HEAD.defaultBlockState();
                    case SkullBlock.Types.ZOMBIE -> Blocks.ZOMBIE_WALL_HEAD.defaultBlockState();
                    case SkullBlock.Types.CREEPER -> Blocks.CREEPER_WALL_HEAD.defaultBlockState();
                    case SkullBlock.Types.DRAGON -> Blocks.DRAGON_WALL_HEAD.defaultBlockState();
                    default -> Blocks.SKELETON_WALL_SKULL.defaultBlockState();
                };

                state = state.setValue(WallSkullBlock.FACING, facing);
            }
        }

        return state;
    };

    public static final IStateFixer FIXER_STAIRS = (reader, state, pos) -> {
        return state.setValue(StairBlock.SHAPE, IMixinStairsBlock.litematica_invokeGetStairShape(state, reader, pos));
    };

    public static final IStateFixer FIXER_STEM = (reader, state, pos) -> {
        /* FIXME 1.20.3 - the gourd block and attached stem are now RegistryKey<Block>, plus they are private...
        StemBlock stem = (StemBlock) state.getBlock();
        GourdBlock crop = stem.getGourdBlock();

        for (Direction side : fi.dy.masa.malilib.util.PositionUtils.HORIZONTAL_DIRECTIONS)
        {
            BlockPos posAdj = pos.offset(side);
            BlockState stateAdj = reader.getBlockState(posAdj);
            Block blockAdj = stateAdj.getBlock();

            if (blockAdj == crop || (stem == Blocks.PUMPKIN_STEM && blockAdj == Blocks.CARVED_PUMPKIN))
            {
                return crop.getAttachedStem().getDefaultState().with(AttachedStemBlock.FACING, side);
            }
        }
        */

        return state;
    };

    public static final IStateFixer FIXER_TRIPWIRE = (reader, state, pos) -> {
        TripWireBlock wire = (TripWireBlock) state.getBlock();

        return state
                .setValue(TripWireBlock.NORTH, wire.shouldConnectTo(reader.getBlockState(pos.north()), Direction.NORTH))
                .setValue(TripWireBlock.SOUTH, wire.shouldConnectTo(reader.getBlockState(pos.south()), Direction.SOUTH))
                .setValue(TripWireBlock.WEST, wire.shouldConnectTo(reader.getBlockState(pos.west()), Direction.WEST))
                .setValue(TripWireBlock.EAST, wire.shouldConnectTo(reader.getBlockState(pos.east()), Direction.EAST));
    };

    public static final IStateFixer FIXER_VINE = (reader, state, pos) -> {
        VineBlock vine = (VineBlock) state.getBlock();
        return state.setValue(VineBlock.UP, ((IMixinVineBlock) vine).litematica_invokeShouldConnectUp(reader, pos.above(), Direction.UP));
    };

    private static boolean getIsRepeaterPoweredOnSide(BlockGetter reader, BlockPos pos, BlockState stateRepeater)
    {
        Direction facing = stateRepeater.getValue(RepeaterBlock.FACING);
        Direction sideLeft = facing.getCounterClockWise();
        Direction sideRight = facing.getClockWise();

        return getRepeaterPowerOnSide(reader, pos.relative(sideLeft) , sideLeft ) > 0 ||
               getRepeaterPowerOnSide(reader, pos.relative(sideRight), sideRight) > 0;
    }

    private static int getRepeaterPowerOnSide(BlockGetter reader, BlockPos pos, Direction side)
    {
        BlockState state = reader.getBlockState(pos);
        Block block = state.getBlock();

        if (DiodeBlock.isDiode(state))
        {
            if (block == Blocks.REDSTONE_BLOCK)
            {
                return 15;
            }
            else
            {
                return block == Blocks.REDSTONE_WIRE ? state.getValue(RedstoneWireBlock.POWER) : state.getDirectSignal(reader, pos, side);
            }
        }
        else
        {
            return 0;
        }
    }

    public interface IStateFixer
    {
        BlockState fixState(IBlockReaderWithData reader, BlockState state, BlockPos pos);
    }
}
