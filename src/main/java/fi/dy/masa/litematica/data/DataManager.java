package fi.dy.masa.litematica.data;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import fi.dy.masa.malilib.gui.interfaces.IDirectoryCache;
import fi.dy.masa.malilib.util.FileUtils;
import fi.dy.masa.malilib.util.InventoryUtils;
import fi.dy.masa.malilib.util.StringUtils;
import fi.dy.masa.malilib.util.data.json.JsonUtils;
import fi.dy.masa.malilib.util.position.LayerRange;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.Reference;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.gui.GuiConfigs.ConfigGuiTab;
import fi.dy.masa.litematica.materials.MaterialListBase;
import fi.dy.masa.litematica.materials.MaterialListHudRenderer;
import fi.dy.masa.litematica.render.infohud.InfoHud;
import fi.dy.masa.litematica.scheduler.TaskScheduler;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacementManager;
import fi.dy.masa.litematica.schematic.projects.SchematicProjectsManager;
import fi.dy.masa.litematica.schematic.transmit.SchematicBufferManager;
import fi.dy.masa.litematica.schematic.verifier.SchematicVerifier;
import fi.dy.masa.litematica.selection.AreaSelectionSimple;
import fi.dy.masa.litematica.selection.SelectionManager;
import fi.dy.masa.litematica.tool.ToolMode;
import fi.dy.masa.litematica.tool.ToolModeData;
import fi.dy.masa.litematica.util.SchematicWorldRefresher;
import fi.dy.masa.litematica.util.ToBooleanFunction;

public class DataManager implements IDirectoryCache
{
    private static final DataManager INSTANCE = new DataManager();
    public static DataManager getInstance()
    {
        return INSTANCE;
    }
    public static IDirectoryCache getDirectoryCache()
    {
        return INSTANCE;
    }
    public static final Identifier CARPET_HELLO = Identifier.fromNamespaceAndPath("carpet", "hello");

    private static final Map<String, Path> LAST_DIRECTORIES = new HashMap<>();
    private static final ArrayList<ToBooleanFunction<Component>> CHAT_LISTENERS = new ArrayList<>();
    private ConfigGuiTab configGuiTab;
    private ItemStack toolItem;
    private ItemStack toolItemComponents;
    private boolean createPlacementOnLoad;
    private boolean canSave;
    private boolean isCarpetServer;
    private boolean hasServuxServer;
    private long clientTickStart;
    private boolean hasIntegratedServer;
    private boolean carpetAccuratePlacement;
    private boolean sandboxWarning;

    private final SelectionManager selectionManager;
    private final SchematicPlacementManager schematicPlacementManager;
    private final SchematicProjectsManager schematicProjectsManager;
    private final SchematicBufferManager schematicBufferManager;
    private LayerRange renderRange;
    private ToolMode operationMode;
    private AreaSelectionSimple areaSimple;
    @Nullable
    private MaterialListBase materialList;

    private DataManager()
    {
        this.configGuiTab = ConfigGuiTab.GENERIC;
        this.toolItemComponents = null;
        this.createPlacementOnLoad = true;
        this.hasIntegratedServer = false;
        this.sandboxWarning = false;
        this.selectionManager = new SelectionManager();
        this.schematicPlacementManager = new SchematicPlacementManager();
        this.schematicProjectsManager = new SchematicProjectsManager();
        this.schematicBufferManager = new SchematicBufferManager();
        this.renderRange = new LayerRange(SchematicWorldRefresher.INSTANCE);
        this.operationMode = ToolMode.SCHEMATIC_PLACEMENT;
        this.areaSimple = new AreaSelectionSimple(true);
    }

    public void reset(boolean isLogout)
    {
        if (isLogout)
        {
            Litematica.debugLog("DataManager#reset() - log-out");
            this.hasIntegratedServer = false;
            this.carpetAccuratePlacement = false;
            this.toolItemComponents = null;
            this.sandboxWarning = false;
        }
        else
        {
            Litematica.debugLog("DataManager#reset() - dimension change or log-in");
        }
    }

    public void onClientTickStart()
    {
        this.clientTickStart = System.nanoTime();
    }

    public long getClientTickStartTime()
    {
        return this.clientTickStart;
    }

    public void onWorldPre(@Nonnull RegistryAccess registryManager)
    {
        Litematica.debugLog("DataManager#onWorldPre()");
//        getAreaSelectionsBaseDirectory();
        this.setToolItemComponents(Configs.Generic.TOOL_ITEM_COMPONENTS.getStringValue(), registryManager);
    }

    public boolean hasSandboxWarning()
    {
        return this.sandboxWarning;
    }

    public void setSandboxWarning(boolean isSandboxWarning)
    {
        this.sandboxWarning = isSandboxWarning;
    }

    public ItemStack getToolItem()
    {
        if (this.toolItem == null)
        {
             this.toolItem = new ItemStack(Items.STICK);
        }

        return this.toolItem;
    }

    public boolean hasToolItemComponents()
    {
        return this.toolItemComponents != null;
    }

    public ItemStack getToolItemComponents()
    {
        return this.toolItemComponents;
    }

    public void setIsCarpetServer(boolean isCarpetServer)
    {
        this.isCarpetServer = isCarpetServer;
    }

    public boolean isCarpetServer()
    {
        return this.isCarpetServer;
    }

    public void setHasServuxServer(boolean hasServuxServer)
    {
        this.hasServuxServer = hasServuxServer;
    }

    public boolean hasServuxServer()
    {
        return hasServuxServer;
    }

    public void setCarpetAccuratePlacement(boolean enabled)
    {
        this.carpetAccuratePlacement = enabled;
    }

    public boolean hasCarpetAccuratePlacement()
    {
        return this.carpetAccuratePlacement;
    }

    public boolean hasIntegratedServer() { return this.hasIntegratedServer; }

    public void setHasIntegratedServer(boolean toggle)
    {
        this.hasIntegratedServer = toggle;
    }

    public static void addChatListener(ToBooleanFunction<Component> listener)
    {
        synchronized (CHAT_LISTENERS)
        {
            CHAT_LISTENERS.add(listener);
        }
    }

    public static void removeChatListener(ToBooleanFunction<Component> listener)
    {
        synchronized (CHAT_LISTENERS)
        {
            CHAT_LISTENERS.remove(listener);
        }
    }

    public static void clearChatListeners()
    {
        synchronized (CHAT_LISTENERS)
        {
            CHAT_LISTENERS.clear();
        }
    }

    public static boolean onChatMessage(Component text)
    {
        synchronized (CHAT_LISTENERS)
        {
            boolean cancel = false;

            for (ToBooleanFunction<Component> listener : CHAT_LISTENERS)
            {
                cancel |= listener.applyAsBoolean(text);
            }

            return cancel;
        }
    }

    public boolean getCreatePlacementOnLoad()
    {
        return this.createPlacementOnLoad;
    }

    public void setCreatePlacementOnLoad(boolean create)
    {
        this.createPlacementOnLoad = create;
    }

    public static ConfigGuiTab getConfigGuiTab()
    {
        return getInstance().configGuiTab;
    }

    public static void setConfigGuiTab(ConfigGuiTab tab)
    {
        getInstance().configGuiTab = tab;
    }

    public static SelectionManager getSelectionManager()
    {
        return getInstance().selectionManager;
    }

    public static SchematicPlacementManager getSchematicPlacementManager()
    {
        return getInstance().schematicPlacementManager;
    }

    public static SchematicProjectsManager getSchematicProjectsManager()
    {
        return getInstance().schematicProjectsManager;
    }

    public static SchematicBufferManager getSchematicBufferManager()
    {
        return getInstance().schematicBufferManager;
    }

    @Nullable
    public static MaterialListBase getMaterialList()
    {
        return getInstance().materialList;
    }

    public static void setMaterialList(@Nullable MaterialListBase materialList)
    {
        MaterialListBase old = getInstance().materialList;

        if (old != null)
        {
            MaterialListHudRenderer renderer = old.getHudRenderer();

            if (renderer.getShouldRenderCustom())
            {
                renderer.toggleShouldRender();
                InfoHud.getInstance().removeInfoHudRenderer(renderer, false);
            }
        }

        getInstance().materialList = materialList;
    }

    public static ToolMode getToolMode()
    {
        return getInstance().operationMode;
    }

    public static void setToolMode(ToolMode mode)
    {
        getInstance().operationMode = mode;
    }

    public static LayerRange getRenderLayerRange()
    {
        return getInstance().renderRange;
    }

    public static AreaSelectionSimple getSimpleArea()
    {
        return getInstance().areaSimple;
    }

    @Override
    @Nullable
    public Path getCurrentDirectoryForContext(String context)
    {
        return LAST_DIRECTORIES.get(context);
    }

    @Override
    public void setCurrentDirectoryForContext(String context, Path dir)
    {
        LAST_DIRECTORIES.put(context, dir);
    }

    public void load()
    {
        this.loadPerDimensionData();

        Path file = getCurrentStorageFile(true);
        JsonElement element = JsonUtils.parseJsonFile(file);

        if (element != null && element.isJsonObject())
        {
            LAST_DIRECTORIES.clear();

            JsonObject root = element.getAsJsonObject();

            if (JsonUtils.hasObject(root, "last_directories"))
            {
                JsonObject obj = root.get("last_directories").getAsJsonObject();

                for (Map.Entry<String, JsonElement> entry : obj.entrySet())
                {
                    String name = entry.getKey();
                    JsonElement el = entry.getValue();

                    if (el.isJsonPrimitive())
                    {
                        Path dir = Path.of(el.getAsString());

                        if (Files.exists(dir) && Files.isDirectory(dir))
                        {
                            LAST_DIRECTORIES.put(name, dir);
                        }
                    }
                }
            }

            if (JsonUtils.hasString(root, "config_gui_tab"))
            {
                try
                {
                    this.configGuiTab = ConfigGuiTab.valueOf(root.get("config_gui_tab").getAsString());
                }
                catch (Exception ignored) {}

                if (this.configGuiTab == null)
                {
                    this.configGuiTab = ConfigGuiTab.GENERIC;
                }
            }

            this.createPlacementOnLoad = JsonUtils.getBooleanOrDefault(root, "create_placement_on_load", true);
        }

        this.canSave = true;
    }

    public void save()
    {
        this.save(false);
    }

    public void save(boolean forceSave)
    {
        if (!this.canSave && !forceSave) { return; }

        this.savePerDimensionData();

        JsonObject root = new JsonObject();

        this.saveLastDirectories(root);

        if (!this.createPlacementOnLoad)
        {
            root.add("create_placement_on_load", new JsonPrimitive(false));
        }

        if (this.configGuiTab != null && this.configGuiTab != ConfigGuiTab.GENERIC)
        {
            root.add("config_gui_tab", new JsonPrimitive(this.configGuiTab.name()));
        }

        Path file = getCurrentStorageFile(true);

        if (!root.isEmpty())
        {
            JsonUtils.writeJsonToFile(root, file);
        }
        else
        {
            if (Files.exists(file))
            {
                FileUtils.delete(file);
            }
        }

        this.canSave = false;
    }

    private void saveLastDirectories(JsonObject root)
    {
        Path baseDir = getSchematicsBaseDirectory();
        int size = LAST_DIRECTORIES.size();
        boolean first = true;
        JsonObject obj = new JsonObject();

        for (Map.Entry<String, Path> entry : LAST_DIRECTORIES.entrySet())
        {
            if (first)
            {
                if (size < 2 && entry.getValue().equals(baseDir))
                {
                    return;
                }

                first = false;
            }

            obj.add(entry.getKey(), new JsonPrimitive(entry.getValue().toAbsolutePath().toString()));
        }

        if (!obj.isEmpty())
        {
            root.add("last_directories", obj);
        }
    }

    public void clear()
    {
        TaskScheduler.getInstanceClient().clearTasks();
        SchematicVerifier.clearActiveVerifiers();

        getSchematicPlacementManager().clear();
        getSchematicProjectsManager().clear();
        getSelectionManager().clear();
        setMaterialList(null);
        clearChatListeners();

        InfoHud.getInstance().reset(); // remove the line providers and clear the data
        this.setIsCarpetServer(false);
        this.setHasServuxServer(false);
    }

    private void savePerDimensionData()
    {
        this.schematicProjectsManager.saveCurrentProject();
        JsonObject root = this.toJson();
        JsonObject obj = EntityDataManager.getInstance().toJson();

        if (obj != null && !obj.isEmpty())
        {
            root.add("block_entities", obj);
        }

        Path file = getCurrentStorageFile(false);

        if (!root.isEmpty())
        {
            JsonUtils.writeJsonToFile(root, file);
        }
        else
        {
            if (Files.exists(file))
            {
                FileUtils.delete(file);
            }
        }
    }

    private void loadPerDimensionData()
    {
        this.selectionManager.clear();
        this.schematicPlacementManager.clear();
        this.schematicProjectsManager.clear();
        this.materialList = null;

        Path file = getCurrentStorageFile(false);
        JsonElement element = JsonUtils.parseJsonFile(file);

        if (element != null && element.isJsonObject())
        {
            JsonObject root = element.getAsJsonObject();
            this.fromJson(root);

            if (JsonUtils.hasObject(root, "block_entities"))
            {
                EntityDataManager.getInstance().fromJson(JsonUtils.getNestedObject(root, "block_entities", false));
            }
        }
    }

    private void fromJson(JsonObject obj)
    {
        if (JsonUtils.hasObject(obj, "selections"))
        {
            this.selectionManager.loadFromJson(obj.get("selections").getAsJsonObject());
        }

        if (JsonUtils.hasObject(obj, "placements"))
        {
            this.schematicPlacementManager.loadFromJson(obj.get("placements").getAsJsonObject());
        }

        if (JsonUtils.hasObject(obj, "schematic_projects_manager"))
        {
            this.schematicProjectsManager.loadFromJson(obj.get("schematic_projects_manager").getAsJsonObject());
        }

        if (JsonUtils.hasObject(obj, "render_range"))
        {
            this.renderRange = LayerRange.createFromJson(JsonUtils.getNestedObject(obj, "render_range", false), SchematicWorldRefresher.INSTANCE);
        }

        if (JsonUtils.hasString(obj, "operation_mode"))
        {
            try
            {
                this.operationMode = ToolMode.valueOf(obj.get("operation_mode").getAsString());
            }
            catch (Exception ignored) {}

            if (this.operationMode == null)
            {
                this.operationMode = ToolMode.AREA_SELECTION;
            }
        }

        if (JsonUtils.hasObject(obj, "area_simple"))
        {
            this.areaSimple = AreaSelectionSimple.fromJson(obj.get("area_simple").getAsJsonObject());
        }

        if (JsonUtils.hasObject(obj, "tool_mode_data"))
        {
            this.toolModeDataFromJson(obj.get("tool_mode_data").getAsJsonObject());
        }
    }

    private JsonObject toJson()
    {
        JsonObject root = new JsonObject();

        if (!this.selectionManager.isEmpty())
        {
            root.add("selections", this.selectionManager.toJson());
        }

        if (!this.schematicPlacementManager.isEmpty())
        {
            root.add("placements", this.schematicPlacementManager.toJson());
        }

        if (!this.schematicProjectsManager.isEmpty())
        {
            root.add("schematic_projects_manager", this.schematicProjectsManager.toJson());
        }

        if (this.operationMode != ToolMode.SCHEMATIC_PLACEMENT)
        {
            root.add("operation_mode", new JsonPrimitive(this.operationMode.name()));
        }

        LayerRange empty = new LayerRange(null);

        if (!this.renderRange.equals(empty))
        {
            root.add("render_range", this.renderRange.toJson());
        }

        if (!this.areaSimple.isEmpty())
        {
            root.add("area_simple", this.areaSimple.toJson());
        }

        if (!this.isToolModeDataEmpty())
        {
            root.add("tool_mode_data", this.toolModeDataToJson());
        }

        return root;
    }

    private boolean isToolModeDataEmpty()
    {
        return ToolModeData.DELETE.isEmpty();
    }

    private JsonObject toolModeDataToJson()
    {
        JsonObject root = new JsonObject();

        // I assume this was intended to save more than just the "DELETE" mode data.
        if (!ToolModeData.DELETE.isEmpty())
        {
            root.add("delete", ToolModeData.DELETE.toJson());
        }

        return root;
    }

    private void toolModeDataFromJson(JsonObject obj)
    {
        if (JsonUtils.hasObject(obj, "delete"))
        {
            ToolModeData.DELETE.fromJson(obj.get("delete").getAsJsonObject());
        }
    }

    public static Path getDefaultBaseSchematicDirectory()
    {
        return FileUtils.getRealPathIfPossible(FileUtils.getMinecraftDirectory().resolve("schematics"));
    }

    public static Path getCurrentConfigDirectory()
    {
        return FileUtils.getConfigDirectory().resolve(Reference.MOD_ID);
    }

    public static Path getSchematicsBaseDirectory()
    {
        Path dir;

        if (Configs.Generic.CUSTOM_SCHEMATIC_BASE_DIRECTORY_ENABLED.getBooleanValue())
        {
            dir = Path.of(Configs.Generic.CUSTOM_SCHEMATIC_BASE_DIRECTORY.getStringValue());
        }
        else
        {
            dir = getDefaultBaseSchematicDirectory();
        }

//        if (!Files.exists(dir) || !Files.isDirectory(dir))
//        {
//            try
//            {
//                Files.deleteIfExists(dir);
//                Files.createDirectory(dir);
//                Litematica.LOGGER.warn("getSchematicsBaseDirectory(): Created schematic directory '{}'", dir.toAbsolutePath().toString());
//            }
//            catch (Exception err)
//            {
//                Litematica.LOGGER.error("Failed to create the schematic directory '{}'; {}", dir.toAbsolutePath().toString(), err.getLocalizedMessage());
//            }
//        }

        if (!Files.exists(dir) || !Files.isDirectory(dir))
        {
            if (Files.exists(dir))
            {
                FileUtils.delete(dir);
            }

            FileUtils.createDirectoriesIfMissing(dir);
        }

        if (!Files.isDirectory(dir))
        {
            Litematica.LOGGER.error("Failed to create the schematic directory '{}'", dir.toAbsolutePath().toString());
        }

        if (!Files.isWritable(dir))
        {
            Litematica.LOGGER.error("Schematic directory '{}'; is not writeable.", dir.toAbsolutePath().toString());
        }

//        Litematica.debugLog("getSchematicsBaseDirectory(): Schematic directory debug '{}'", dir.toAbsolutePath().toString());
        return dir;
    }

    public static Path getSchematicTransmitDirectory()
    {
        Path dir = getSchematicsBaseDirectory().resolve("transmit");

//        if (!Files.exists(dir) || !Files.isDirectory(dir))
//        {
//            try
//            {
//                Files.deleteIfExists(dir);
//                Files.createDirectory(dir);
//                Litematica.LOGGER.warn("getSchematicTransmitDirectory(): Created schematic transmit directory '{}'", dir.toAbsolutePath().toString());
//            }
//            catch (Exception err)
//            {
//                Litematica.LOGGER.error("Failed to create the schematic transmit directory '{}'; {}", dir.toAbsolutePath().toString(), err.getLocalizedMessage());
//            }
//        }

        if (!Files.exists(dir) || !Files.isDirectory(dir))
        {
            if (Files.exists(dir))
            {
                FileUtils.delete(dir);
            }

            FileUtils.createDirectoriesIfMissing(dir);
        }

        if (!Files.isDirectory(dir))
        {
            Litematica.LOGGER.error("Failed to create the schematic transmit directory '{}'", dir.toAbsolutePath().toString());
        }

        if (!Files.isWritable(dir))
        {
            Litematica.LOGGER.error("Schematic transmit directory '{}'; is not writeable.", dir.toAbsolutePath().toString());
        }

//        Litematica.debugLog("getSchematicTransmitDirectory(): Schematic transmit directory debug '{}'", dir.toAbsolutePath().toString());
        return dir;
    }

    public static Path getAreaSelectionsBaseDirectory()
    {
        Path dir;
        String name = StringUtils.getWorldOrServerName();

        if (Configs.Generic.AREAS_PER_WORLD.getBooleanValue() && name != null)
        {
            // The 'area_selections' sub-directory is to prevent showing the world name or server IP in the browser,
            // as the root directory name is shown in the navigation widget
            //dir = FileUtils.getCanonicalFileIfPossible(new File(new File(new File(getCurrentConfigDirectory(), "area_selections_per_world"), name), "area_selections"));

            dir = FileUtils.getRealPathIfPossible(getCurrentConfigDirectory().resolve("area_selections_per_world").resolve(name).resolve("area_selections"));
        }
        else
        {
            dir = FileUtils.getRealPathIfPossible(getCurrentConfigDirectory().resolve("area_selections"));
        }

        if (!Files.exists(dir) || !Files.isDirectory(dir))
        {
            if (Files.exists(dir))
            {
                FileUtils.delete(dir);
            }

            FileUtils.createDirectoriesIfMissing(dir);
        }

        if (!Files.isDirectory(dir))
        {
            Litematica.LOGGER.warn("Failed to create the area selections base directory '{}'", dir.toAbsolutePath());
        }

        if (!Files.isWritable(dir))
        {
            Litematica.LOGGER.error("Area Selections Base directory '{}'; is not writeable.", dir.toAbsolutePath().toString());
        }

        return dir;
    }

    private static Path getCurrentStorageFile(boolean globalData)
    {
        Path dir = getCurrentConfigDirectory();

//        if (!Files.exists(dir))
//        {
//            FileUtils.createDirectoriesIfMissing(dir);
//        }

        if (!Files.exists(dir) || !Files.isDirectory(dir))
        {
            if (Files.exists(dir))
            {
                FileUtils.delete(dir);
            }

            FileUtils.createDirectoriesIfMissing(dir);
        }

        if (!Files.isDirectory(dir))
        {
            Litematica.LOGGER.warn("Failed to create the config directory '{}'", dir.toAbsolutePath());
        }

        if (!Files.isWritable(dir))
        {
            Litematica.LOGGER.error("Config directory '{}'; is not writeable.", dir.toAbsolutePath().toString());
        }

        return dir.resolve(StringUtils.getStorageFileName(globalData, Reference.MOD_ID + "_", ".json", "default"));
    }

    /**
     * Sets the current toolItem, if itemNameIn is invalid, sets toolItem to the default minecraft:stick
     * @param itemNameIn (String representation of the item Identifier)
     */
    public void setToolItem(String itemNameIn)
    {
        this.toolItem = InventoryUtils.getItemStackFromString(itemNameIn);

        if (this.toolItem == null)
        {
            // Fall back to a stick
            this.toolItem = new ItemStack(Items.STICK);
            Configs.Generic.TOOL_ITEM.setValueFromString(BuiltInRegistries.ITEM.getKey(Items.STICK).toString());
        }
    }

    /**
     * Sets the current toolItemComponents, if toolItemString is invalid or empty, use the regular toolItem setting
     * Must be called "after" onWorldPre, so that the DynamicRegistry is valid.
     *
     * @param toolItemString (String representation of the Data Component aware id type)
     */
    public void setToolItemComponents(String toolItemString, @Nonnull RegistryAccess registryManager)
    {
        if (registryManager.equals(RegistryAccess.EMPTY) || toolItemString.isEmpty() || toolItemString.equals("empty"))
        {
            this.toolItemComponents = null;
        }
        else
        {
            this.toolItemComponents = InventoryUtils.getItemStackFromString(toolItemString, registryManager);
        }

        if (this.toolItemComponents == null)
        {
            Configs.Generic.TOOL_ITEM_COMPONENTS.setValueFromString("empty");
        }
        // This is meant to re-validate the syntax, and save it back to the Config.
        // This is kind of janky in practice, but it does work; so I left the code here.
        /*
        else
        {
            Configs.Generic.TOOL_ITEM_COMPONENTS.setValueFromString(fi.dy.masa.litematica.util.InventoryUtils.convertItemNbtToString((NbtCompound) this.toolItemComponents.encode(registryManager)));
        }
         */
    }
}
