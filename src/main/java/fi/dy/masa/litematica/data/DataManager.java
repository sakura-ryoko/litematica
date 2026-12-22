package fi.dy.masa.litematica.data;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.google.common.base.Suppliers;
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

    private static final ConfigGuiTab DEFAULT_CONFIG_GUI_TAB = ConfigGuiTab.GENERIC;
    private static final boolean DEFAULT_CREATE_PLACEMENT_ON_LOAD = true;

    private static final ToolMode DEFAULT_OPERATION_MODE = ToolMode.SCHEMATIC_PLACEMENT;
    // Use memoized supplier to improve startup performance
    private static final Supplier<JsonObject> DEFAULT_AREA_SIMPLE_JSON_SUPPLIER =
            Suppliers.memoize(() -> createDefaultAreaSimple().toJson());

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
        this.configGuiTab = DEFAULT_CONFIG_GUI_TAB;
        this.toolItemComponents = null;
        this.createPlacementOnLoad = true;
        this.hasIntegratedServer = false;
        this.sandboxWarning = false;
        this.selectionManager = new SelectionManager();
        this.schematicPlacementManager = new SchematicPlacementManager();
        this.schematicProjectsManager = new SchematicProjectsManager();
        this.schematicBufferManager = new SchematicBufferManager();
        this.renderRange = createDefaultRenderRange();
        this.operationMode = DEFAULT_OPERATION_MODE;
        this.areaSimple = createDefaultAreaSimple();
    }

    private static AreaSelectionSimple createDefaultAreaSimple() {
        return new AreaSelectionSimple(true);
    }

    private static LayerRange createDefaultRenderRange() {
        return new LayerRange(SchematicWorldRefresher.INSTANCE);
    }

    public void reset(boolean isLogout)
    {
        if (isLogout)
        {
            Litematica.debugLog("DataManager#reset() - log-out");
            this.hasIntegratedServer = false;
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

        this.setDefaultPersistedValues();
        if (element != null && element.isJsonObject())
        {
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
            }

            this.createPlacementOnLoad = JsonUtils.getBooleanOrDefault(
                    root,
                    "create_placement_on_load",
                    DEFAULT_CREATE_PLACEMENT_ON_LOAD);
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
        JsonObject objDirs = new JsonObject();

        for (Map.Entry<String, Path> entry : LAST_DIRECTORIES.entrySet()) {
            objDirs.add(entry.getKey(), new JsonPrimitive(entry.getValue().toAbsolutePath().toString()));
        }

        addToJsonObjectIfNotEmpty(root, "last_directories", objDirs);

        if(DEFAULT_CREATE_PLACEMENT_ON_LOAD != createPlacementOnLoad) {
            root.add("create_placement_on_load", new JsonPrimitive(this.createPlacementOnLoad));
        }

        if(DEFAULT_CONFIG_GUI_TAB != configGuiTab) {
            root.add("config_gui_tab", new JsonPrimitive(this.configGuiTab.name()));
        }

        saveJsonToFile(root, getCurrentStorageFile(true));

        this.canSave = false;
    }

    private static void saveJsonToFile(JsonObject root, Path file) {
        if(root.isEmpty()) {
            if(Files.exists(file)) {
                FileUtils.delete(file);
            }
        } else {
            JsonUtils.writeJsonToFile(root, file);
        }
    }

    void setDefaultPersistedValues()
    {
        LAST_DIRECTORIES.clear();
        this.createPlacementOnLoad = DEFAULT_CREATE_PLACEMENT_ON_LOAD;
        this.configGuiTab = DEFAULT_CONFIG_GUI_TAB;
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

        saveJsonToFile(root, getCurrentStorageFile(false));
    }

    private void loadPerDimensionData()
    {
        this.selectionManager.clear();
        this.schematicPlacementManager.clear();
        this.schematicProjectsManager.clear();
        this.materialList = null;

        Path file = getCurrentStorageFile(false);
        JsonElement element = JsonUtils.parseJsonFile(file);

        this.fromJson(element != null && element.isJsonObject()
                ? element.getAsJsonObject()
                : new JsonObject());
    }

    private void fromJson(JsonObject obj)
    {
        this.selectionManager.loadFromJson(getJsonObjectOrEmpty(obj, "selections"));
        this.schematicPlacementManager.loadFromJson(getJsonObjectOrEmpty(obj, "placements"));
        this.schematicProjectsManager.loadFromJson(getJsonObjectOrEmpty(obj, "schematic_projects_manager"));
        this.renderRange = LayerRange.createFromJson(
                getJsonObjectOrEmpty(obj, "render_range"),
                SchematicWorldRefresher.INSTANCE);

        this.operationMode = DEFAULT_OPERATION_MODE;
        if (JsonUtils.hasString(obj, "operation_mode"))
        {
            try
            {
                this.operationMode = ToolMode.valueOf(obj.get("operation_mode").getAsString());
            }
            catch(final Exception ignored)
            {
            }
        }

        this.areaSimple = AreaSelectionSimple.fromJson(getJsonObjectOrEmpty(obj, "area_simple"));
        this.toolModeDataFromJson(getJsonObjectOrEmpty(obj, "tool_mode_data"));
    }

    private static JsonObject getJsonObjectOrEmpty(final JsonObject source, final String key)
    {
        final JsonElement jsonElement = source.get(key);
        return jsonElement != null
                ? jsonElement.getAsJsonObject()
                : new JsonObject();
    }

    private JsonObject toJson()
    {
        JsonObject obj = new JsonObject();

        addToJsonObjectIfNotEmpty(obj, "selections", this.selectionManager.toJson());
        addToJsonObjectIfNotEmpty(obj, "placements", this.schematicPlacementManager.toJson());
        addToJsonObjectIfNotEmpty(obj, "schematic_projects_manager", this.schematicProjectsManager.toJson());
        if(operationMode != DEFAULT_OPERATION_MODE) {
            obj.add("operation_mode", new JsonPrimitive(this.operationMode.name()));
        }
        // Don't use static field for createDefaultRenderRange because
        // it uses external SchematicWorldRefresher
        if(!createDefaultRenderRange().equals(this.renderRange)) {
            addToJsonObjectIfNotEmpty(obj, "render_range", this.renderRange.toJson());
        }
        JsonObject areaSimpleJson = this.areaSimple.toJson();
        if(!DEFAULT_AREA_SIMPLE_JSON_SUPPLIER.get().equals(areaSimpleJson)) {
            addToJsonObjectIfNotEmpty(obj, "area_simple", areaSimpleJson);
        }
        addToJsonObjectIfNotEmpty(obj, "tool_mode_data", this.toolModeDataToJson());

        return obj;
    }

    private static void addToJsonObjectIfNotEmpty(
            final JsonObject src,
            final String key,
            final JsonObject toAdd)
    {
        if(!toAdd.isEmpty()) {
            src.add(key, toAdd);
        }
    }

    private JsonObject toolModeDataToJson()
    {
        JsonObject obj = new JsonObject();
        addToJsonObjectIfNotEmpty(obj, "delete", ToolModeData.DELETE.toJson());
        return obj;
    }

    private void toolModeDataFromJson(JsonObject obj)
    {
        ToolModeData.DELETE.fromJson(getJsonObjectOrEmpty(obj, "delete"));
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

        if (!Files.exists(dir) || !Files.isDirectory(dir))
        {
            try
            {
                if (Files.exists(dir))
                {
                    Files.delete(dir);
                }

                Files.createDirectory(dir);
                Litematica.LOGGER.warn("getSchematicsBaseDirectory(): Created schematic directory '{}'", dir.toAbsolutePath().toString());
            }
            catch (Exception err)
            {
                Litematica.LOGGER.error("Failed to create the schematic directory '{}'; {}", dir.toAbsolutePath().toString(), err.getLocalizedMessage());
            }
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

        if (!Files.exists(dir) || !Files.isDirectory(dir))
        {
            try
            {
                if (Files.exists(dir))
                {
                    Files.delete(dir);
                }

                Files.createDirectory(dir);
                Litematica.LOGGER.warn("getSchematicTransmitDirectory(): Created schematic transmit directory '{}'", dir.toAbsolutePath().toString());
            }
            catch (Exception err)
            {
                Litematica.LOGGER.error("Failed to create the schematic transmit directory '{}'; {}", dir.toAbsolutePath().toString(), err.getLocalizedMessage());
            }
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

        if (!Files.exists(dir))
        {
            FileUtils.createDirectoriesIfMissing(dir);
        }

        if (!Files.isDirectory(dir))
        {
            Litematica.LOGGER.warn("Failed to create the area selections base directory '{}'", dir.toAbsolutePath());
        }

        return dir;
    }

    private static Path getCurrentStorageFile(boolean globalData)
    {
        Path dir = getCurrentConfigDirectory();

        if (!Files.exists(dir))
        {
            FileUtils.createDirectoriesIfMissing(dir);
        }

        if (!Files.isDirectory(dir))
        {
            Litematica.LOGGER.warn("Failed to create the config directory '{}'", dir.toAbsolutePath());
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
