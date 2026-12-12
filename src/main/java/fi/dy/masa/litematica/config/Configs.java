package fi.dy.masa.litematica.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import net.minecraft.client.Minecraft;
import com.google.common.collect.ImmutableList;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import fi.dy.masa.malilib.MaLiLibReference;
import fi.dy.masa.malilib.config.ConfigUtils;
import fi.dy.masa.malilib.config.HudAlignment;
import fi.dy.masa.malilib.config.IConfigBase;
import fi.dy.masa.malilib.config.IConfigHandler;
import fi.dy.masa.malilib.config.options.*;
import fi.dy.masa.malilib.gui.Message;
import fi.dy.masa.malilib.hotkeys.IHotkey;
import fi.dy.masa.malilib.registry.Registry;
import fi.dy.masa.malilib.util.FileUtils;
import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.MathUtils;
import fi.dy.masa.malilib.util.MessageOutputType;
import fi.dy.masa.malilib.util.data.json.JsonUtils;
import fi.dy.masa.malilib.util.i18n.i18nConfig;
import fi.dy.masa.malilib.util.i18n.i18nManager;
import fi.dy.masa.malilib.util.i18n.i18nMode;
import fi.dy.masa.malilib.util.i18n.i18nOption;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.Reference;
import fi.dy.masa.litematica.compat.voxy.VoxyCompat;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.render.LitematicaDebugHud;
import fi.dy.masa.litematica.schematic.placement.PlacementManagerDaemonHandler;
import fi.dy.masa.litematica.selection.CornerSelectionMode;
import fi.dy.masa.litematica.selection.SelectionMode;
import fi.dy.masa.litematica.util.*;

public class Configs implements IConfigHandler
{
    private static final String CONFIG_FILE_NAME = Reference.MOD_ID + ".json";
    public static final Optional<i18nManager> LANG = Optional.ofNullable(i18nManager.create(Reference.MOD_ID));

    private static final String GENERIC_KEY = Reference.MOD_ID+".config.generic";
    public static class Generic
    {
	    public static final ConfigOptionList    DEBUG_HUD_MODE              = new ConfigOptionList("debugHudMode", DebugHudMode.DEFAULT).apply(GENERIC_KEY);
        public static final ConfigOptionList    EASY_PLACE_PROTOCOL         = new ConfigOptionList("easyPlaceProtocolVersion", EasyPlaceProtocol.AUTO).apply(GENERIC_KEY);
        public static final ConfigOptionList    PASTE_NBT_BEHAVIOR          = new ConfigOptionList("pasteNbtRestoreBehavior", PasteNbtBehavior.NONE).apply(GENERIC_KEY);
        public static final ConfigOptionList    PASTE_REPLACE_BEHAVIOR      = new ConfigOptionList("pasteReplaceBehavior", ReplaceBehavior.NONE).apply(GENERIC_KEY);
        public static final ConfigOptionList    PASTE_LAYER_BEHAVIOR        = new ConfigOptionList("pasteLayerBehavior", PasteLayerBehavior.ALL).apply(GENERIC_KEY);
        public static final ConfigOptionList    PLACEMENT_REPLACE_BEHAVIOR  = new ConfigOptionList("placementReplaceBehavior", ReplaceBehavior.ALL).apply(GENERIC_KEY);
        public static final ConfigOptionList    PLACEMENT_RESTRICTION_WARN  = new ConfigOptionList("placementRestrictionWarn", MessageOutputType.ACTIONBAR).apply(GENERIC_KEY);
        public static final ConfigOptionList    SCHEMATIC_VCS_DELETE_MODE   = new ConfigOptionList("schematicVcsDeleteMode", PlacementDeletionMode.MATCHING_BLOCK).apply(GENERIC_KEY);
        public static final ConfigOptionList    SELECTION_CORNERS_MODE      = new ConfigOptionList("selectionCornersMode", CornerSelectionMode.CORNERS).apply(GENERIC_KEY);

        public static final ConfigBoolean       CUSTOM_SCHEMATIC_BASE_DIRECTORY_ENABLED = new ConfigBoolean("customSchematicBaseDirectoryEnabled", false).apply(GENERIC_KEY);
        public static final ConfigString        CUSTOM_SCHEMATIC_BASE_DIRECTORY         = new ConfigString( "customSchematicBaseDirectory", DataManager.getDefaultBaseSchematicDirectory().toAbsolutePath().toString()).apply(GENERIC_KEY);

        public static final ConfigBoolean       AREAS_PER_WORLD             = new ConfigBoolean("areaSelectionsPerWorld", true).apply(GENERIC_KEY);
//        public static final ConfigBoolean       BETTER_RENDER_ORDER         = new ConfigBoolean("betterRenderOrder", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       CHANGE_SELECTED_CORNER      = new ConfigBoolean("changeSelectedCornerOnMove", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       CLONE_AT_ORIGINAL_POS       = new ConfigBoolean("cloneAtOriginalPosition", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       COMMAND_DISABLE_FEEDBACK    = new ConfigBoolean("commandDisableFeedback", true).apply(GENERIC_KEY);
        public static final ConfigInteger       COMMAND_FILL_MAX_VOLUME     = new ConfigInteger("commandFillMaxVolume", 32768, 256, 10000000).apply(GENERIC_KEY);
        public static final ConfigBoolean       COMMAND_FILL_NO_CHUNK_CLAMP = new ConfigBoolean("commandFillNoChunkClamp", false).apply(GENERIC_KEY);
        public static final ConfigInteger       COMMAND_LIMIT               = new ConfigInteger("commandLimitPerTick", 8, 1, 256).apply(GENERIC_KEY);
        public static final ConfigString        COMMAND_NAME_CLONE          = new ConfigString( "commandNameClone", "clone").apply(GENERIC_KEY);
        public static final ConfigString        COMMAND_NAME_FILL           = new ConfigString( "commandNameFill", "fill").apply(GENERIC_KEY);
        public static final ConfigString        COMMAND_NAME_SETBLOCK       = new ConfigString( "commandNameSetblock", "setblock").apply(GENERIC_KEY);
        public static final ConfigString        COMMAND_NAME_SUMMON         = new ConfigString( "commandNameSummon", "summon").apply(GENERIC_KEY);
        public static final ConfigInteger       COMMAND_TASK_INTERVAL       = new ConfigInteger("commandTaskInterval", 1, 1, 1000).apply(GENERIC_KEY);
        public static final ConfigBoolean       COMMAND_USE_WORLDEDIT       = new ConfigBoolean("commandUseWorldEdit", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       COMMAND_USE_STRICT          = new ConfigBoolean("commandUseStrict", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       DEBUG_HUD_PM_THREADS        = new ConfigBoolean("debugHudPMThreads", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       DEBUG_HUD_WORLD             = new ConfigBoolean("debugHudWorld", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       DEBUG_LOGGING               = new ConfigBoolean("debugLogging", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       DEDUPLICATE_SCHEMATIC_ENTITIES= new ConfigBoolean("deduplicateSchematicEntities", false).apply(GENERIC_KEY);
        public static final ConfigOptionList    DATAFIXER_MODE              = new ConfigOptionList("datafixerMode", DataFixerMode.ALWAYS).apply(GENERIC_KEY);
        public static final ConfigInteger       DATAFIXER_DEFAULT_SCHEMA    = new ConfigInteger("datafixerDefaultSchema", 1139, 99, 2724, true).apply(GENERIC_KEY);
		public static final ConfigBoolean       DISPLAY_FILE_OPS_FEEDBACK   = new ConfigBoolean("displayFileOpsFeedback", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       EASY_PLACE_CLICK_ADJACENT   = new ConfigBoolean("easyPlaceClickAdjacent", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       EASY_PLACE_FIRST            = new ConfigBoolean("easyPlaceFirst", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       EASY_PLACE_HOLD_ENABLED     = new ConfigBoolean("easyPlaceHoldEnabled", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       EASY_PLACE_MODE             = new ConfigBoolean("easyPlaceMode", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       EASY_PLACE_POST_REWRITE     = new ConfigBoolean("easyPlacePostRewrite", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       EASY_PLACE_SP_HANDLING      = new ConfigBoolean("easyPlaceSinglePlayerHandling", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       EASY_PLACE_SP_VALIDATION    = new ConfigBoolean("easyPlaceSinglePlayerValidation", true).apply(GENERIC_KEY);
        public static final ConfigInteger       EASY_PLACE_SWAP_INTERVAL    = new ConfigInteger("easyPlaceSwapInterval", 0, 0, 10000).apply(GENERIC_KEY);
        public static final ConfigBoolean       EASY_PLACE_SWING_HAND       = new ConfigBoolean("easyPlaceSwingHand", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       EASY_PLACE_VANILLA_REACH    = new ConfigBoolean("easyPlaceVanillaReach", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       ENABLE_DIFFERENT_BLOCKS     = new ConfigBoolean("enableDifferentBlocks", false).apply(GENERIC_KEY);
        public static final ConfigBooleanHotkeyed ENTITY_DATA_SYNC          = new ConfigBooleanHotkeyed("entityDataSync", false, "").apply(GENERIC_KEY);
        public static final ConfigBoolean       ENTITY_DATA_SYNC_BACKUP     = new ConfigBoolean("entityDataSyncBackup", false).apply(GENERIC_KEY);
        public static final ConfigFloat         ENTITY_DATA_SYNC_CACHE_TIMEOUT= new ConfigFloat("entityDataSyncCacheTimeout", 2.75f, 1.0f, 100.0f).apply(GENERIC_KEY);
//        public static final ConfigBoolean       ENTITY_DATA_LOAD_NBT        = new ConfigBoolean("entityDataSyncLoadNbt", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       EXECUTE_REQUIRE_TOOL        = new ConfigBoolean("executeRequireHoldingTool", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       FIX_CHEST_MIRROR            = new ConfigBoolean("fixChestMirror", true).apply(GENERIC_KEY);
//        public static final ConfigBoolean       FIX_GLAZED_TERRACOTTA_MIRROR= new ConfigBoolean("fixGlazedTerracottaMirror", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       FIX_RAIL_ROTATION           = new ConfigBoolean("fixRailRotation", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       FIX_STAIRS_MIRROR           = new ConfigBoolean("fixStairsMirror", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       GENERATE_LOWERCASE_NAMES    = new ConfigBoolean("generateLowercaseNames", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       HIGHLIGHT_BLOCK_IN_INV      = new ConfigBoolean("highlightBlockInInventory", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       ITEM_USE_PACKET_CHECK_BYPASS= new ConfigBoolean("itemUsePacketCheckBypass", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       LAYER_MODE_DYNAMIC          = new ConfigBoolean("layerModeFollowsPlayer", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       LOAD_ENTIRE_SCHEMATICS      = new ConfigBoolean("loadEntireSchematics", false).apply(GENERIC_KEY);
//        public static final ConfigBoolean       MATERIAL_LIST_CONTAINER_SCAN          = new ConfigBoolean("materialListContainerScan", false).apply(GENERIC_KEY);
//        public static final ConfigBoolean       MATERIAL_LIST_CONTAINER_SCAN_SHULKERS = new ConfigBoolean("materialListContainerScanShulkers", false).apply(GENERIC_KEY);
//        public static final ConfigBoolean       MATERIAL_LIST_CONTAINER_SCAN_BUNDLES  = new ConfigBoolean("materialListContainerScanBundles", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       MATERIAL_LIST_COUNT_ENDER_CACHE       = new ConfigBoolean("materialListCountEnderCache", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       MATERIAL_LIST_IGNORE_STATE  = new ConfigBoolean("materialListIgnoreState", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       MATERIAL_LIST_RECIPE_DETAILS= new ConfigBoolean("materialListRecipeDetails", true).apply(GENERIC_KEY);
        public static final ConfigBooleanHotkeyed OBFUSCATE_COORDINATES     = new ConfigBooleanHotkeyed("obfuscateCoordinates", false, "").apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_ALWAYS_USE_FILL       = new ConfigBoolean("pasteAlwaysUseFill", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_ALWAYS_USE_PERSISTENT = new ConfigBoolean("pasteAlwaysUsePersistent", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_IGNORE_BE_ENTIRELY    = new ConfigBoolean("pasteIgnoreBlockEntitiesEntirely", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_IGNORE_BE_IN_FILL     = new ConfigBoolean("pasteIgnoreBlockEntitiesFromFill", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_IGNORE_CMD_LIMIT      = new ConfigBoolean("pasteIgnoreCommandLimitWithNbtRestore", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_IGNORE_ENTITIES       = new ConfigBoolean("pasteIgnoreEntities", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_IGNORE_INVENTORY      = new ConfigBoolean("pasteIgnoreInventories", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_TO_MCFUNCTION         = new ConfigBoolean("pasteToMcFunctionFiles", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_USE_FILL_COMMAND      = new ConfigBoolean("pasteUseFillCommand", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_USING_COMMANDS_IN_SP  = new ConfigBoolean("pasteUsingCommandsInSp", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PASTE_USING_SERVUX          = new ConfigBoolean("pasteUsingServux", true).apply(GENERIC_KEY);
//        public static final ConfigBoolean       PASTE_SERVUX_EXPERIMENTAL   = new ConfigBoolean("pasteServuxExperimental", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PICK_BLOCK_AVOID_DAMAGEABLE = new ConfigBoolean("pickBlockAvoidDamageable", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       PICK_BLOCK_AVOID_TOOLS      = new ConfigBoolean("pickBlockAvoidTools", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PICK_BLOCK_ENABLED          = new ConfigBoolean("pickBlockEnabled", true).apply(GENERIC_KEY);
//        public static final ConfigBoolean       PICK_BLOCK_IGNORE_NBT       = new ConfigBoolean("pickBlockIgnoreNbt", false).apply(GENERIC_KEY);
        public static final ConfigBoolean       PICK_BLOCK_SHULKERS         = new ConfigBoolean("pickBlockShulkers", false).apply(GENERIC_KEY);
        public static final ConfigString        PICK_BLOCKABLE_SLOTS        = new ConfigString( "pickBlockableSlots", "1,2,3,4,5").apply(GENERIC_KEY);
        public static final ConfigBoolean       PLACEMENT_RESTRICTION       = new ConfigBoolean("placementRestriction", false).apply(GENERIC_KEY);
        public static final ConfigInteger       PLACEMENT_MANAGER_THREAD_COUNT= new ConfigInteger("placementManagerThreadCount", 2, PlacementManagerDaemonHandler.MIN_PLATFORM_THREADS,
                                                                                                  MathUtils.max(PlacementManagerDaemonHandler.MAX_PLATFORM_THREADS, PlacementManagerDaemonHandler.MIN_PLATFORM_THREADS)).apply(GENERIC_KEY);
//        public static final ConfigOptionList    PLACEMENT_MANAGER_PROFILE   = new ConfigOptionList("placementManagerProfile", PlacementManagerThreadProfile.DEFAULT).apply(GENERIC_KEY);
        public static final ConfigBoolean       RENDER_MATERIALS_IN_GUI     = new ConfigBoolean("renderMaterialListInGuis", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       RENDER_THREAD_NO_TIMEOUT    = new ConfigBoolean("renderThreadNoTimeout", true).apply(GENERIC_KEY);
        public static final ConfigBoolean       REVERSE_OP_MODE_DIRECTION   = new ConfigBoolean("reverseOperationModeDirection", false).apply(GENERIC_KEY);
        public static final ConfigInteger       SERVER_NBT_REQUEST_RATE     = new ConfigInteger("serverNbtRequestRate", 2).apply(GENERIC_KEY);
        public static final ConfigBoolean       SIGN_TEXT_PASTE             = new ConfigBoolean("signTextPaste", true).apply(GENERIC_KEY);
        public static final ConfigString        TOOL_ITEM                   = new ConfigString( "toolItem", "minecraft:stick").apply(GENERIC_KEY);
        public static final ConfigBoolean       TOOL_ITEM_ENABLED           = new ConfigBoolean("toolItemEnabled", true).apply(GENERIC_KEY);
        public static final ConfigString        TOOL_ITEM_COMPONENTS        = new ConfigString( "toolItemComponents", "empty").apply(GENERIC_KEY);
        public static final ConfigOptionList    TRANSLATION_LANGUAGE        = new ConfigOptionList("translationLanguage", new i18nConfig(LANG.orElseThrow())).apply(GENERIC_KEY);
        public static final ConfigOptionList    TRANSLATION_MODE            = new ConfigOptionList("translationMode",     i18nMode.FOLLOW_VANILLA).apply(GENERIC_KEY);
        public static final ConfigBoolean       UNHIDE_SCHEMATIC_PROJECTS   = new ConfigBoolean("unhideSchematicVCS", false).apply(GENERIC_KEY);

        public static final ImmutableList<IConfigBase> OPTIONS = ImmutableList.of(
                PLACEMENT_MANAGER_THREAD_COUNT,
//                PLACEMENT_MANAGER_PROFILE,

                AREAS_PER_WORLD,
//				BETTER_RENDER_ORDER,
                CHANGE_SELECTED_CORNER,
                CLONE_AT_ORIGINAL_POS,
                COMMAND_DISABLE_FEEDBACK,
                COMMAND_FILL_NO_CHUNK_CLAMP,
                COMMAND_USE_WORLDEDIT,
                COMMAND_USE_STRICT,
                CUSTOM_SCHEMATIC_BASE_DIRECTORY_ENABLED,
                DEBUG_HUD_MODE,
                DEBUG_HUD_WORLD,
                DEBUG_HUD_PM_THREADS,
                DEBUG_LOGGING,
				DISPLAY_FILE_OPS_FEEDBACK,
                DATAFIXER_MODE,
                DATAFIXER_DEFAULT_SCHEMA,
                DEDUPLICATE_SCHEMATIC_ENTITIES,
                EASY_PLACE_CLICK_ADJACENT,
                EASY_PLACE_FIRST,
                EASY_PLACE_HOLD_ENABLED,
                EASY_PLACE_MODE,
                EASY_PLACE_POST_REWRITE,
                EASY_PLACE_SP_HANDLING,
                EASY_PLACE_SP_VALIDATION,
                EASY_PLACE_PROTOCOL,
                EASY_PLACE_SWING_HAND,
                EASY_PLACE_VANILLA_REACH,
                ENABLE_DIFFERENT_BLOCKS,
                ENTITY_DATA_SYNC,
                ENTITY_DATA_SYNC_BACKUP,
                ENTITY_DATA_SYNC_CACHE_TIMEOUT,
//                ENTITY_DATA_LOAD_NBT,
                EXECUTE_REQUIRE_TOOL,
                FIX_CHEST_MIRROR,
//                FIX_GLAZED_TERRACOTTA_MIRROR,
                FIX_RAIL_ROTATION,
                FIX_STAIRS_MIRROR,
                GENERATE_LOWERCASE_NAMES,
                HIGHLIGHT_BLOCK_IN_INV,
                ITEM_USE_PACKET_CHECK_BYPASS,
                LAYER_MODE_DYNAMIC,
                //LOAD_ENTIRE_SCHEMATICS,
//                MATERIAL_LIST_CONTAINER_SCAN,
//                MATERIAL_LIST_CONTAINER_SCAN_SHULKERS,
//                MATERIAL_LIST_CONTAINER_SCAN_BUNDLES,
                MATERIAL_LIST_COUNT_ENDER_CACHE,
                MATERIAL_LIST_IGNORE_STATE,
                MATERIAL_LIST_RECIPE_DETAILS,
                OBFUSCATE_COORDINATES,
                PASTE_ALWAYS_USE_FILL,
                PASTE_ALWAYS_USE_PERSISTENT,
                PASTE_IGNORE_BE_ENTIRELY,
                PASTE_IGNORE_BE_IN_FILL,
                PASTE_IGNORE_CMD_LIMIT,
                PASTE_IGNORE_ENTITIES,
                PASTE_IGNORE_INVENTORY,
                PASTE_NBT_BEHAVIOR,
                PASTE_TO_MCFUNCTION,
                PASTE_USE_FILL_COMMAND,
                PASTE_USING_COMMANDS_IN_SP,
                PASTE_USING_SERVUX,
//                PASTE_SERVUX_EXPERIMENTAL,
                PICK_BLOCK_AVOID_DAMAGEABLE,
                PICK_BLOCK_AVOID_TOOLS,
                PICK_BLOCK_ENABLED,
//                PICK_BLOCK_IGNORE_NBT,
                PICK_BLOCK_SHULKERS,
                PLACEMENT_REPLACE_BEHAVIOR,
                PLACEMENT_RESTRICTION,
                PLACEMENT_RESTRICTION_WARN,
                REVERSE_OP_MODE_DIRECTION,
                RENDER_MATERIALS_IN_GUI,
                RENDER_THREAD_NO_TIMEOUT,
                SERVER_NBT_REQUEST_RATE,
                SIGN_TEXT_PASTE,
                TOOL_ITEM_ENABLED,
                UNHIDE_SCHEMATIC_PROJECTS,

                PASTE_REPLACE_BEHAVIOR,
                PASTE_LAYER_BEHAVIOR,
                SCHEMATIC_VCS_DELETE_MODE,
                SELECTION_CORNERS_MODE,

                COMMAND_FILL_MAX_VOLUME,
                COMMAND_LIMIT,
                COMMAND_NAME_CLONE,
                COMMAND_NAME_FILL,
                COMMAND_NAME_SETBLOCK,
                COMMAND_NAME_SUMMON,
                COMMAND_TASK_INTERVAL,
                CUSTOM_SCHEMATIC_BASE_DIRECTORY,
                EASY_PLACE_SWAP_INTERVAL,
                PICK_BLOCKABLE_SLOTS,
                TOOL_ITEM,
                TOOL_ITEM_COMPONENTS,
                TRANSLATION_LANGUAGE,
                TRANSLATION_MODE
        );

        public static final List<IHotkey> HOTKEY_LIST = ImmutableList.of(
                ENTITY_DATA_SYNC,
                OBFUSCATE_COORDINATES
        );
    }

    private static final String VISUALS_KEY = Reference.MOD_ID+".config.visuals";
    public static class Visuals
    {
        public static final ConfigBooleanHotkeyed ENABLE_AREA_SELECTION_RENDERING       = new ConfigBooleanHotkeyed("enableAreaSelectionBoxesRendering", true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed ENABLE_PLACEMENT_BOXES_RENDERING      = new ConfigBooleanHotkeyed("enablePlacementBoxesRendering", true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed ENABLE_RENDERING                      = new ConfigBooleanHotkeyed("enableRendering", true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed ENABLE_SCHEMATIC_BLOCKS               = new ConfigBooleanHotkeyed("enableSchematicBlocksRendering",  true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed ENABLE_SCHEMATIC_FLUIDS               = new ConfigBooleanHotkeyed("enableSchematicFluidRendering", true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed ENABLE_SCHEMATIC_OVERLAY              = new ConfigBooleanHotkeyed("enableSchematicOverlay",  true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed ENABLE_SCHEMATIC_OVERLAY_CULLING      = new ConfigBooleanHotkeyed("enableSchematicOverlayCulling", true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed ENABLE_SCHEMATIC_RENDERING            = new ConfigBooleanHotkeyed("enableSchematicRendering", true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed ENABLE_SCHEMATIC_ENTITY_HITBOXES      = new ConfigBooleanHotkeyed("enableSchematicEntityHitboxes", true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed ENABLE_SCHEMATIC_FAKE_LIGHTING        = new ConfigBooleanHotkeyed("enableSchematicFakeLighting", true, "").apply(VISUALS_KEY);
        //public static final ConfigInteger         RENDER_SCHEMATIC_MAX_THREADS            = new ConfigInteger("renderSchematicMaxThreads", 4, 1, 16).apply(VISUALS_KEY);
        public static final ConfigDouble          GHOST_BLOCK_ALPHA                       = new ConfigDouble( "ghostBlockAlpha", 0.5, 0, 1).apply(VISUALS_KEY);
        public static final ConfigBoolean         IGNORE_EXISTING_FLUIDS                  = new ConfigBoolean("ignoreExistingFluids", false).apply(VISUALS_KEY);
        public static final ConfigBoolean         IGNORE_EXISTING_BLOCKS                  = new ConfigBoolean("ignoreExistingBlocks", false).apply(VISUALS_KEY);
        public static final ConfigStringList      IGNORABLE_EXISTING_BLOCKS               = new ConfigStringList("ignorableExistingBlocks", ImmutableList.of()).apply(VISUALS_KEY);
        public static final ConfigBoolean         IGNORE_CROP_AGE                         = new ConfigBoolean("ignoreCropAge", false).apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed OVERLAY_REDUCED_INNER_SIDES           = new ConfigBooleanHotkeyed("overlayReducedInnerSides", false, "").apply(VISUALS_KEY);
        public static final ConfigFloat           PLACEMENT_BOX_AREA_LINE_WIDTH           = new ConfigFloat("placementBoxAreaLineWidth", 1.0f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigFloat           PLACEMENT_BOX_BLOCK_LINE_WIDTH          = new ConfigFloat("placementBoxBlockLineWidth", 1.0f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigFloat           PLACEMENT_BOX_OUTLINE_WIDTH             = new ConfigFloat("placementBoxOutlineWidth", 1.0f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigDouble          PLACEMENT_BOX_SIDE_ALPHA                = new ConfigDouble( "placementBoxSideAlpha", 0.2, 0, 1).apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed RENDER_AO_MODERN_ENABLE               = new ConfigBooleanHotkeyed("renderAOModernEnable", false, "").apply(VISUALS_KEY);
        public static final ConfigBoolean         RENDER_AREA_SELECTION_BOX_SIDES         = new ConfigBoolean("renderAreaSelectionBoxSides", true).apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed RENDER_BLOCKS_AS_TRANSLUCENT          = new ConfigBooleanHotkeyed("renderBlocksAsTranslucent", false, "").apply(VISUALS_KEY);
        public static final ConfigBoolean         RENDER_ENABLE_TRANSLUCENT_RESORTING     = new ConfigBoolean("renderEnableTranslucentResorting",  true).apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed RENDER_COLLIDING_SCHEMATIC_BLOCKS     = new ConfigBooleanHotkeyed("renderCollidingSchematicBlocks", false, "").apply(VISUALS_KEY);
        public static final ConfigBoolean         RENDER_ERROR_MARKER_CONNECTIONS         = new ConfigBoolean("renderErrorMarkerConnections", false).apply(VISUALS_KEY);
        public static final ConfigBoolean         RENDER_ERROR_MARKER_SIDES               = new ConfigBoolean("renderErrorMarkerSides", true).apply(VISUALS_KEY);
        public static final ConfigInteger         RENDER_FAKE_LIGHTING_LEVEL              = new ConfigInteger("renderFakeLightingLevel", 15, 0, 15).apply(VISUALS_KEY);
        public static final ConfigBoolean         RENDER_PLACEMENT_BOX_SIDES              = new ConfigBoolean("renderPlacementBoxSides", false).apply(VISUALS_KEY);
        public static final ConfigBoolean         RENDER_PLACEMENT_ENCLOSING_BOX          = new ConfigBoolean("renderPlacementEnclosingBox", true).apply(VISUALS_KEY);
        public static final ConfigBoolean         RENDER_PLACEMENT_ENCLOSING_BOX_SIDES    = new ConfigBoolean("renderPlacementEnclosingBoxSides", false).apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed RENDER_SCHEMATIC_ENTITIES             = new ConfigBooleanHotkeyed("renderSchematicEntities", true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed RENDER_SCHEMATIC_TILE_ENTITIES        = new ConfigBooleanHotkeyed("renderSchematicTileEntities", true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed RENDER_TRANSLUCENT_INNER_SIDES        = new ConfigBooleanHotkeyed("renderTranslucentBlockInnerSides", false, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_ENABLE_OUTLINES     = new ConfigBooleanHotkeyed("schematicOverlayEnableOutlines",  true, "").apply(VISUALS_KEY);
//        public static final ConfigBoolean       SCHEMATIC_OVERLAY_ENABLE_RESORTING      = new ConfigBoolean("schematicOverlayEnableResorting",  false).apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_ENABLE_SIDES        = new ConfigBooleanHotkeyed("schematicOverlayEnableSides",     true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_MODEL_OUTLINE       = new ConfigBooleanHotkeyed("schematicOverlayModelOutline",    true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_MODEL_SIDES         = new ConfigBooleanHotkeyed("schematicOverlayModelSides",      true, "").apply(VISUALS_KEY);
        public static final ConfigFloat           SCHEMATIC_OVERLAY_OUTLINE_WIDTH       = new ConfigFloat( "schematicOverlayOutlineWidth",            1.0f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigFloat           SCHEMATIC_OVERLAY_OUTLINE_WIDTH_THROUGH= new ConfigFloat("schematicOverlayOutlineWidthThrough",   3.0f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_RENDER_THROUGH      = new ConfigBooleanHotkeyed("schematicOverlayRenderThroughBlocks", false, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_TYPE_DIFF_BLOCK     = new ConfigBooleanHotkeyed("schematicOverlayTypeDiffBlock",   true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_TYPE_EXTRA          = new ConfigBooleanHotkeyed("schematicOverlayTypeExtra",       true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_TYPE_MISSING        = new ConfigBooleanHotkeyed("schematicOverlayTypeMissing",     true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_TYPE_WRONG_BLOCK    = new ConfigBooleanHotkeyed("schematicOverlayTypeWrongBlock",  true, "").apply(VISUALS_KEY);
        public static final ConfigBooleanHotkeyed SCHEMATIC_OVERLAY_TYPE_WRONG_STATE    = new ConfigBooleanHotkeyed("schematicOverlayTypeWrongState",  true, "").apply(VISUALS_KEY);
//        public static final ConfigBoolean       SCHEMATIC_VERIFIER_BLOCK_MODELS         = new ConfigBoolean("schematicVerifierUseBlockModels", false).apply(VISUALS_KEY);
        public static final ConfigFloat           SELECTION_BOX_BLOCK_LINE_WIDTH        = new ConfigFloat("selectionBoxBlockLineWidth", 2.0f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigFloat           SELECTION_BOX_AREA_LINE_WIDTH         = new ConfigFloat("selectionBoxAreaLineWidth", 1.5f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigFloat           SELECTION_BOX_PROJECT_AREA_LINE_WIDTH = new ConfigFloat("selectionBoxProjectAreaLineWidth", 3.0f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigFloat           SELECTION_BOX_PROJECT_OUTLINE_WIDTH   = new ConfigFloat("selectionBoxProjectOutlineWidth", 4.0f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigFloat           VERIFIER_MISMATCH_HIGHLIGHT_OUTLINE_WIDTH = new ConfigFloat("verifierMismatchHighlightOutLineWidth", 6.0f, 0.5f, 10.0f).apply(VISUALS_KEY);
        public static final ConfigFloat           VERIFIER_MISMATCH_LINE_WIDTH          = new ConfigFloat("verifierMismatchLineWidth", 2.0f, 0.5f, 10.0f).apply(VISUALS_KEY);

        public static final ImmutableList<IConfigBase> OPTIONS = ImmutableList.of(
                ENABLE_RENDERING,
                ENABLE_SCHEMATIC_RENDERING,
                ENABLE_AREA_SELECTION_RENDERING,
                ENABLE_PLACEMENT_BOXES_RENDERING,
                ENABLE_SCHEMATIC_BLOCKS,
                ENABLE_SCHEMATIC_FLUIDS,
                ENABLE_SCHEMATIC_ENTITY_HITBOXES,
                ENABLE_SCHEMATIC_FAKE_LIGHTING,
                ENABLE_SCHEMATIC_OVERLAY,
                ENABLE_SCHEMATIC_OVERLAY_CULLING,
                IGNORE_EXISTING_FLUIDS,
                IGNORE_EXISTING_BLOCKS,
                IGNORABLE_EXISTING_BLOCKS,
                IGNORE_CROP_AGE,
                OVERLAY_REDUCED_INNER_SIDES,
                RENDER_AO_MODERN_ENABLE,
                RENDER_AREA_SELECTION_BOX_SIDES,
                RENDER_BLOCKS_AS_TRANSLUCENT,
                RENDER_ENABLE_TRANSLUCENT_RESORTING,
                RENDER_COLLIDING_SCHEMATIC_BLOCKS,
                RENDER_ERROR_MARKER_CONNECTIONS,
                RENDER_ERROR_MARKER_SIDES,
                RENDER_FAKE_LIGHTING_LEVEL,
                RENDER_PLACEMENT_BOX_SIDES,
                RENDER_PLACEMENT_ENCLOSING_BOX,
                RENDER_PLACEMENT_ENCLOSING_BOX_SIDES,
                RENDER_SCHEMATIC_ENTITIES,
                RENDER_SCHEMATIC_TILE_ENTITIES,
                RENDER_TRANSLUCENT_INNER_SIDES,
                SCHEMATIC_OVERLAY_ENABLE_OUTLINES,
//                SCHEMATIC_OVERLAY_ENABLE_RESORTING,
                SCHEMATIC_OVERLAY_ENABLE_SIDES,
                SCHEMATIC_OVERLAY_MODEL_OUTLINE,
                SCHEMATIC_OVERLAY_MODEL_SIDES,
                SCHEMATIC_OVERLAY_RENDER_THROUGH,
                SCHEMATIC_OVERLAY_TYPE_DIFF_BLOCK,
                SCHEMATIC_OVERLAY_TYPE_EXTRA,
                SCHEMATIC_OVERLAY_TYPE_MISSING,
                SCHEMATIC_OVERLAY_TYPE_WRONG_BLOCK,
                SCHEMATIC_OVERLAY_TYPE_WRONG_STATE,
//                SCHEMATIC_VERIFIER_BLOCK_MODELS,

                GHOST_BLOCK_ALPHA,

                PLACEMENT_BOX_AREA_LINE_WIDTH,
                PLACEMENT_BOX_BLOCK_LINE_WIDTH,
                PLACEMENT_BOX_SIDE_ALPHA,

                PLACEMENT_BOX_OUTLINE_WIDTH,
                VERIFIER_MISMATCH_LINE_WIDTH,
                VERIFIER_MISMATCH_HIGHLIGHT_OUTLINE_WIDTH,
                SCHEMATIC_OVERLAY_OUTLINE_WIDTH,
                SCHEMATIC_OVERLAY_OUTLINE_WIDTH_THROUGH,

                SELECTION_BOX_BLOCK_LINE_WIDTH,
                SELECTION_BOX_AREA_LINE_WIDTH,
                SELECTION_BOX_PROJECT_AREA_LINE_WIDTH,
                SELECTION_BOX_PROJECT_OUTLINE_WIDTH
        );

        public static final List<IHotkey> HOTKEY_LIST = ImmutableList.of(
                ENABLE_RENDERING,
                ENABLE_SCHEMATIC_RENDERING,
                ENABLE_AREA_SELECTION_RENDERING,
                ENABLE_PLACEMENT_BOXES_RENDERING,
                ENABLE_SCHEMATIC_BLOCKS,
                ENABLE_SCHEMATIC_FLUIDS,
                ENABLE_SCHEMATIC_ENTITY_HITBOXES,
                ENABLE_SCHEMATIC_FAKE_LIGHTING,
                ENABLE_SCHEMATIC_OVERLAY,
                ENABLE_SCHEMATIC_OVERLAY_CULLING,
                OVERLAY_REDUCED_INNER_SIDES,
                RENDER_AO_MODERN_ENABLE,
                RENDER_BLOCKS_AS_TRANSLUCENT,
                RENDER_COLLIDING_SCHEMATIC_BLOCKS,
                RENDER_SCHEMATIC_ENTITIES,
                RENDER_SCHEMATIC_TILE_ENTITIES,
                RENDER_TRANSLUCENT_INNER_SIDES,
                SCHEMATIC_OVERLAY_ENABLE_OUTLINES,
                SCHEMATIC_OVERLAY_ENABLE_SIDES,
                SCHEMATIC_OVERLAY_MODEL_OUTLINE,
                SCHEMATIC_OVERLAY_MODEL_SIDES,
                SCHEMATIC_OVERLAY_RENDER_THROUGH,
                SCHEMATIC_OVERLAY_TYPE_DIFF_BLOCK,
                SCHEMATIC_OVERLAY_TYPE_EXTRA,
                SCHEMATIC_OVERLAY_TYPE_MISSING,
                SCHEMATIC_OVERLAY_TYPE_WRONG_BLOCK,
                SCHEMATIC_OVERLAY_TYPE_WRONG_STATE
        );
    }

    private static final String INFO_OVERLAYS_KEY = Reference.MOD_ID+".config.info_overlays";
    public static class InfoOverlays
    {
        public static final ConfigOptionList    BLOCK_INFO_LINES_ALIGNMENT          = new ConfigOptionList("blockInfoLinesAlignment", HudAlignment.TOP_RIGHT).apply(INFO_OVERLAYS_KEY);
        public static final ConfigOptionList    BLOCK_INFO_OVERLAY_ALIGNMENT        = new ConfigOptionList("blockInfoOverlayAlignment", BlockInfoAlignment.TOP_CENTER).apply(INFO_OVERLAYS_KEY);
        public static final ConfigOptionList    DEFAULT_SELECTION_MODE              = new ConfigOptionList("defaultSelectionMode", SelectionMode.SIMPLE).apply(INFO_OVERLAYS_KEY);
        public static final ConfigOptionList    INFO_HUD_ALIGNMENT                  = new ConfigOptionList("infoHudAlignment", HudAlignment.BOTTOM_RIGHT).apply(INFO_OVERLAYS_KEY);
        public static final ConfigOptionList    TOOL_HUD_ALIGNMENT                  = new ConfigOptionList("toolHudAlignment", HudAlignment.BOTTOM_LEFT).apply(INFO_OVERLAYS_KEY);

        public static final ConfigBoolean       BLOCK_INFO_LINES_ENABLED            = new ConfigBoolean("blockInfoLinesEnabled", true).apply(INFO_OVERLAYS_KEY);
        public static final ConfigDouble        BLOCK_INFO_LINES_FONT_SCALE         = new ConfigDouble( "blockInfoLinesFontScale", 0.5, 0, 10).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       BLOCK_INFO_LINES_OFFSET_X           = new ConfigInteger("blockInfoLinesOffsetX", 4, 0, 2000).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       BLOCK_INFO_LINES_OFFSET_Y           = new ConfigInteger("blockInfoLinesOffsetY", 4, 0, 2000).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       BLOCK_INFO_OVERLAY_OFFSET_Y         = new ConfigInteger("blockInfoOverlayOffsetY", 6, -2000, 2000).apply(INFO_OVERLAYS_KEY);
        public static final ConfigBoolean       BLOCK_INFO_OVERLAY_ENABLED          = new ConfigBoolean("blockInfoOverlayEnabled", true).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       INFO_HUD_MAX_LINES                  = new ConfigInteger("infoHudMaxLines", 10, 1, 128).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       INFO_HUD_OFFSET_X                   = new ConfigInteger("infoHudOffsetX", 1, 0, 32000).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       INFO_HUD_OFFSET_Y                   = new ConfigInteger("infoHudOffsetY", 1, 0, 32000).apply(INFO_OVERLAYS_KEY);
        public static final ConfigDouble        INFO_HUD_SCALE                      = new ConfigDouble( "infoHudScale", 1, 0.1, 4).apply(INFO_OVERLAYS_KEY);
        public static final ConfigBoolean       INFO_OVERLAYS_TARGET_FLUIDS         = new ConfigBoolean("infoOverlaysTargetFluids", false).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       MATERIAL_LIST_HUD_MAX_LINES         = new ConfigInteger("materialListHudMaxLines", 10, 1, 128).apply(INFO_OVERLAYS_KEY);
        public static final ConfigDouble        MATERIAL_LIST_HUD_SCALE             = new ConfigDouble( "materialListHudScale", 1, 0.1, 4).apply(INFO_OVERLAYS_KEY);
        public static final ConfigBoolean       STATUS_INFO_HUD                     = new ConfigBoolean("statusInfoHud", false).apply(INFO_OVERLAYS_KEY);
        public static final ConfigBoolean       STATUS_INFO_HUD_AUTO                = new ConfigBoolean("statusInfoHudAuto", true).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       TOOL_HUD_OFFSET_X                   = new ConfigInteger("toolHudOffsetX", 1, 0, 32000).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       TOOL_HUD_OFFSET_Y                   = new ConfigInteger("toolHudOffsetY", 1, 0, 32000).apply(INFO_OVERLAYS_KEY);
        public static final ConfigDouble        TOOL_HUD_SCALE                      = new ConfigDouble( "toolHudScale", 1, 0.1, 4).apply(INFO_OVERLAYS_KEY);
        // FIXME 26.4 (Spell correctly)
        public static final ConfigDouble        VERIFIER_ERROR_HIGHLIGHT_ALPHA      = new ConfigDouble("verifierErrorHilightAlpha", 0.2, 0, 1).apply(INFO_OVERLAYS_KEY);
        public static final ConfigInteger       VERIFIER_ERROR_HIGHLIGHT_MAX_POSITIONS = new ConfigInteger("verifierErrorHilightMaxPositions", 1000, 1, 1000000).apply(INFO_OVERLAYS_KEY);
        public static final ConfigBoolean       VERIFIER_OVERLAY_ENABLED            = new ConfigBoolean("verifierOverlayEnabled", true).apply(INFO_OVERLAYS_KEY);
        public static final ConfigBoolean       WARN_DISABLED_RENDERING             = new ConfigBoolean("warnDisabledRendering", true).apply(INFO_OVERLAYS_KEY);

        public static final ImmutableList<IConfigBase> OPTIONS = ImmutableList.of(
                DEFAULT_SELECTION_MODE,

                BLOCK_INFO_LINES_ENABLED,
                BLOCK_INFO_OVERLAY_ENABLED,
                INFO_OVERLAYS_TARGET_FLUIDS,
                STATUS_INFO_HUD,
                STATUS_INFO_HUD_AUTO,
                VERIFIER_OVERLAY_ENABLED,
                WARN_DISABLED_RENDERING,

                BLOCK_INFO_LINES_ALIGNMENT,
                BLOCK_INFO_OVERLAY_ALIGNMENT,
                INFO_HUD_ALIGNMENT,
                TOOL_HUD_ALIGNMENT,

                BLOCK_INFO_LINES_OFFSET_X,
                BLOCK_INFO_LINES_OFFSET_Y,
                BLOCK_INFO_LINES_FONT_SCALE,
                BLOCK_INFO_OVERLAY_OFFSET_Y,
                INFO_HUD_MAX_LINES,
                INFO_HUD_OFFSET_X,
                INFO_HUD_OFFSET_Y,
                INFO_HUD_SCALE,
                MATERIAL_LIST_HUD_MAX_LINES,
                MATERIAL_LIST_HUD_SCALE,
                TOOL_HUD_OFFSET_X,
                TOOL_HUD_OFFSET_Y,
                TOOL_HUD_SCALE,
                VERIFIER_ERROR_HIGHLIGHT_ALPHA,
                VERIFIER_ERROR_HIGHLIGHT_MAX_POSITIONS
        );
    }

    private static final String COLORS_KEY = Reference.MOD_ID+".config.colors";
    public static class Colors
    {
        public static final ConfigColor AREA_SELECTION_BOX_SIDE_COLOR       = new ConfigColor("areaSelectionBoxSideColor",          "#30FFFFFF").apply(COLORS_KEY);
        // FIXME 26.4 (Spell Correctly)
        public static final ConfigColor HIGHLIGHT_BLOCK_IN_INV_COLOR        = new ConfigColor("hightlightBlockInInventoryColor", "#30FF30FF").apply(COLORS_KEY);
        public static final ConfigColor MATERIAL_LIST_HUD_ITEM_COUNTS       = new ConfigColor("materialListHudItemCountsColor",     "#FFFFAA00").apply(COLORS_KEY);
        public static final ConfigColor REBUILD_BREAK_OVERLAY_COLOR         = new ConfigColor("schematicRebuildBreakPlaceOverlayColor", "#4C33CC33").apply(COLORS_KEY);
        public static final ConfigColor REBUILD_BREAK_EXCEPT_OVERLAY_COLOR  = new ConfigColor("schematicRebuildBreakExceptPlaceOverlayColor", "#4CF03030").apply(COLORS_KEY);
        public static final ConfigColor REBUILD_REPLACE_OVERLAY_COLOR       = new ConfigColor("schematicRebuildReplaceOverlayColor","#4CF0A010").apply(COLORS_KEY);
        public static final ConfigColor SCHEMATIC_OVERLAY_COLOR_DIFF_BLOCK  = new ConfigColor("schematicOverlayColorDiffBlock",     "#30F8D650").apply(COLORS_KEY);
        public static final ConfigColor SCHEMATIC_OVERLAY_COLOR_EXTRA       = new ConfigColor("schematicOverlayColorExtra",         "#4CFF4CE6").apply(COLORS_KEY);
        public static final ConfigColor SCHEMATIC_OVERLAY_COLOR_MISSING     = new ConfigColor("schematicOverlayColorMissing",       "#2C33B3E6").apply(COLORS_KEY);
        public static final ConfigColor SCHEMATIC_OVERLAY_COLOR_WRONG_BLOCK = new ConfigColor("schematicOverlayColorWrongBlock",    "#4CFF3333").apply(COLORS_KEY);
        public static final ConfigColor SCHEMATIC_OVERLAY_COLOR_WRONG_STATE = new ConfigColor("schematicOverlayColorWrongState",    "#4CFF9010").apply(COLORS_KEY);

        public static final ImmutableList<IConfigBase> OPTIONS = ImmutableList.of(
                AREA_SELECTION_BOX_SIDE_COLOR,
                HIGHLIGHT_BLOCK_IN_INV_COLOR,
                MATERIAL_LIST_HUD_ITEM_COUNTS,
                REBUILD_BREAK_OVERLAY_COLOR,
                REBUILD_BREAK_EXCEPT_OVERLAY_COLOR,
                REBUILD_REPLACE_OVERLAY_COLOR,
                SCHEMATIC_OVERLAY_COLOR_DIFF_BLOCK,
                SCHEMATIC_OVERLAY_COLOR_EXTRA,
                SCHEMATIC_OVERLAY_COLOR_MISSING,
                SCHEMATIC_OVERLAY_COLOR_WRONG_BLOCK,
                SCHEMATIC_OVERLAY_COLOR_WRONG_STATE
        );
    }

    public static void loadFromFile()
    {
        Path configFile = FileUtils.getConfigDirectory().resolve(CONFIG_FILE_NAME);

        if (Files.exists(configFile) && Files.isReadable(configFile))
        {
            JsonElement element = JsonUtils.parseJsonFile(configFile);

            if (element != null && element.isJsonObject())
            {
                JsonObject root = element.getAsJsonObject();

                ConfigUtils.readConfigBase(root, "Colors", Colors.OPTIONS);
                ConfigUtils.readConfigBase(root, "Generic", Generic.OPTIONS);
                ConfigUtils.readConfigBase(root, "Hotkeys", Hotkeys.HOTKEY_LIST);
                ConfigUtils.readConfigBase(root, "InfoOverlays", InfoOverlays.OPTIONS);
                ConfigUtils.readConfigBase(root, "Visuals", Visuals.OPTIONS);

                Litematica.debugLog("loadFromFile(): Successfully loaded config file '{}'.", configFile.toAbsolutePath());
            }
            else
            {
                Litematica.LOGGER.error("loadFromFile(): Failed to load config file '{}'.", configFile.toAbsolutePath());
            }
        }

        checkBaseLanguage();
        if (Minecraft.getInstance().level != null)
        {
            PlacementManagerDaemonHandler.INSTANCE.checkThreadCount(true);
            DataManager.setToolItem(Generic.TOOL_ITEM.getStringValue());
            DataManager.getInstance().setToolItemComponents(Generic.TOOL_ITEM_COMPONENTS.getStringValue(), Minecraft.getInstance().level.registryAccess());

            if (Generic.CUSTOM_SCHEMATIC_BASE_DIRECTORY_ENABLED.getBooleanValue() &&
                !DataManager.getInstance().getSchematicsBaseDirectory().startsWith(FileUtils.getMinecraftDirectory()) &&
                MaLiLibReference.IS_SANDBOXED && !DataManager.getInstance().hasSandboxWarning())
            {
                InfoUtils.showGuiOrInGameMessage(Message.MessageType.WARNING, "litematica.message.warn.sandbox_enabled");
                DataManager.getInstance().setSandboxWarning(true);
            }
        }

        VoxyCompat.checkConfig();
        InventoryUtils.setPickBlockableSlots(Generic.PICK_BLOCKABLE_SLOTS.getStringValue());
        DataManager.getSelectionManager().checkSelectionModeConfig();
	    LitematicaDebugHud.INSTANCE.checkConfig();
    }

    public static void saveToFile()
    {
        Path dir = FileUtils.getConfigDirectory();

        if (!Files.exists(dir))
        {
            FileUtils.createDirectoriesIfMissing(dir);
            Litematica.debugLog("saveToFile(): Creating directory '{}'.", dir.toAbsolutePath());
        }

        if (Files.isDirectory(dir))
        {
            JsonObject root = new JsonObject();

            ConfigUtils.writeConfigBase(root, "Colors", Colors.OPTIONS);
            ConfigUtils.writeConfigBase(root, "Generic", Generic.OPTIONS);
            ConfigUtils.writeConfigBase(root, "Hotkeys", Hotkeys.HOTKEY_LIST);
            ConfigUtils.writeConfigBase(root, "InfoOverlays", InfoOverlays.OPTIONS);
            ConfigUtils.writeConfigBase(root, "Visuals", Visuals.OPTIONS);

            JsonUtils.writeJsonToFile(root, dir.resolve(CONFIG_FILE_NAME));
        }
        else
        {
            Litematica.LOGGER.error("saveToFile(): Config Folder '{}' does not exist!", dir.toAbsolutePath());
        }
    }

    @Override
    public void load()
    {
        loadFromFile();
    }

    @Override
    public void save()
    {
        saveToFile();
    }

    @Override
    public void onLanguageChanged(String newLang)
    {
        checkBaseLanguage();
    }

    // Attempts to load the same language file as MaLiLib; where available -- on occasion
    public static void checkBaseLanguage()
    {
        i18nMode mode = (i18nMode) Generic.TRANSLATION_MODE.getOptionListValue();

        if (mode == i18nMode.FOLLOW_MALILIB)
        {
            LANG.ifPresent(
                    i18nManager ->
                    {
                        String baseKey = Registry.TRANSLATION_OVERRIDE_MANAGER.getBaseLanguageCode();

                        // Try setting language if it doesn't match
                        if (!i18nManager.getLang().getLangCode().equalsIgnoreCase(baseKey))
                        {
                            List<i18nOption> list = i18nManager.getLanguageOptions();
                            boolean found = false;

                            for (i18nOption entry : list)
                            {
                                if (entry.getKey().equalsIgnoreCase(baseKey))
                                {
                                    i18nManager.setLang(baseKey);
                                    i18nConfig newConfig = new i18nConfig(i18nManager).fromString(baseKey);
                                    Generic.TRANSLATION_LANGUAGE.setOptionListValue(newConfig);
                                    found = true;
                                    break;
                                }
                            }

                            if (!found)
                            {
                                i18nManager.resetLangToDefault();
                                Generic.TRANSLATION_LANGUAGE.resetToDefault();
                            }
                        }
                    }
            );
        }
        else if (mode == i18nMode.FOLLOW_VANILLA)
        {
            LANG.ifPresent(
                    i18nManager ->
                    {
                        String vanCode = Registry.TRANSLATION_OVERRIDE_MANAGER.getVanillaLanguageCode();

                        // Try setting language if it doesn't match
                        if (!i18nManager.getLang().getLangCode().equalsIgnoreCase(vanCode))
                        {
                            List<i18nOption> list = i18nManager.getLanguageOptions();
                            boolean found = false;

                            for (i18nOption entry : list)
                            {
                                if (entry.getKey().equalsIgnoreCase(vanCode))
                                {
                                    i18nManager.setLang(vanCode);
                                    i18nConfig newConfig = new i18nConfig(i18nManager).fromString(vanCode);
                                    Generic.TRANSLATION_LANGUAGE.setOptionListValue(newConfig);
                                    found = true;
                                    break;
                                }
                            }

                            if (!found)
                            {
                                i18nManager.resetLangToDefault();
                                Generic.TRANSLATION_LANGUAGE.resetToDefault();
                            }
                        }
                    }
            );
        }
    }
}
