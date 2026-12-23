package fi.dy.masa.litematica.gui.widgets;

import java.nio.file.Path;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.tuple.Pair;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;

import fi.dy.masa.malilib.gui.interfaces.ISelectionListener;
import fi.dy.masa.malilib.gui.widgets.WidgetFileBrowserBase;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.util.MathUtils;
import fi.dy.masa.malilib.util.StringUtils;
import fi.dy.masa.malilib.util.data.Schema;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.Reference;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.gui.GuiSchematicBrowserBase;
import fi.dy.masa.litematica.gui.Icons;
import fi.dy.masa.litematica.materials.MaterialListCustom;
import fi.dy.masa.litematica.materials.MaterialListPreview;
import fi.dy.masa.litematica.schematic.LitematicaSchematic;
import fi.dy.masa.litematica.schematic.SchematicMetadata;
import fi.dy.masa.litematica.schematic.SchematicSchema;
import fi.dy.masa.litematica.schematic.placement.PlacementManagerDaemonHandler;
import fi.dy.masa.litematica.schematic.placement.PlacementManagerTaskOther;
import fi.dy.masa.litematica.util.FileType;
import fi.dy.masa.litematica.world.SchematicWorldHandler;

public class WidgetSchematicBrowser extends WidgetFileBrowserBase
{
    public static final FileFilter SCHEMATIC_FILTER = new FileFilterSchematics();

    protected final Map<Path, SchematicMetadata> cachedMetadata = new HashMap<>();
    protected final Map<Path, SchematicSchema> cachedVersion = new HashMap<>();
    // PreviewImage TextureResources need to be closed when done, since ExternalTextureProvider doesn't manage lifetime.
    protected final Map<Path, PreviewImage> cachedPreviewImages = new HashMap<>();
    protected final Map<Path, MaterialListPreview> cachedMatsMetadata = new HashMap<>();
    protected final Map<Path, LitematicaSchematic> cachedSchematics = new HashMap<>();
    protected final GuiSchematicBrowserBase parent;
    protected final int infoWidth;
    protected final int infoHeight;

    public WidgetSchematicBrowser(int x, int y, int width, int height, GuiSchematicBrowserBase parent, @Nullable ISelectionListener<DirectoryEntry> selectionListener)
    {
        super(x, y, width, height, DataManager.getDirectoryCache(), parent.getBrowserContext(),
                parent.getDefaultDirectory(), selectionListener, Icons.FILE_ICON_LITEMATIC);

        this.title = StringUtils.translate("litematica.gui.title.schematic_browser");
        this.infoWidth = 170;
        this.infoHeight = 310;
        this.parent = parent;
    }

    @Override
    protected int getBrowserWidthForTotalWidth(int width)
    {
        return super.getBrowserWidthForTotalWidth(width) - this.infoWidth;
    }

    @Override
    public void removed()
    {
        super.removed();

        this.clearSchematicMetadataCache();
    }

    @Override
    protected Path getRootDirectory()
    {
        return DataManager.getSchematicsBaseDirectory();
    }

    @Override
    protected FileFilter getFileFilter()
    {
        return SCHEMATIC_FILTER;
    }

    @Override
    protected void drawAdditionalContents(GuiContext ctx)
    {
        this.drawSelectedSchematicInfo(ctx, this.getLastSelectedEntry());
    }

    protected void drawSelectedSchematicInfo(GuiContext ctx, @Nullable DirectoryEntry entry)
    {
        int x = this.posX + this.totalWidth - this.infoWidth;
        int y = this.posY;
        int height = Math.min(this.infoHeight, this.parent.getMaxInfoHeight());

//        RenderUtils.drawOutlinedBox(ctx, x, y, this.infoWidth, height, 0xA0000000, COLOR_HORIZONTAL_BAR);
        ctx.drawOutlinedBox(x, y, this.infoWidth, height, 0xA0000000, COLOR_HORIZONTAL_BAR);

        if (entry == null)
        {
            return;
        }

        FileType type = FileType.fromName(entry.getName());
        boolean matType = type == FileType.JSON;
        boolean schemType = type == FileType.LITEMATICA_SCHEMATIC || type == FileType.SPONGE_SCHEMATIC || type == FileType.VANILLA_STRUCTURE || type == FileType.SCHEMATICA_SCHEMATIC;
        Pair<SchematicSchema, SchematicMetadata> metaPair = schemType ? this.getSchematicVersionAndMetadata(entry) : null;
        MaterialListPreview listData = matType ? this.getMaterialListPreview(entry) : null;
        SchematicMetadata meta = null;
        SchematicSchema version = null;

        if (metaPair != null)
        {
            meta = metaPair.getRight();
            version = metaPair.getLeft();
        }

        if (meta == null && listData == null)
        {
            return;
        }

        if (meta != null)
        {
            x += 3;
            y += 3;
            int textColor = 0xC0C0C0C0;
            int valueColor = 0xFFFFFFFF;

            String str = StringUtils.translate("litematica.gui.label.schematic_info.name");
            ctx.drawString(str, x, y, textColor, false);
            y += 12;

            ctx.drawString(meta.getName(), x + 4, y, valueColor, false);
            y += 12;

            str = StringUtils.translate("litematica.gui.label.schematic_info.schematic_author", meta.getAuthor());
            ctx.drawString(str, x, y, textColor, false);
            y += 12;

            String strDate = DATE_FORMAT.format(new Date(meta.getTimeCreated()));
            str = StringUtils.translate("litematica.gui.label.schematic_info.time_created", strDate);
            ctx.drawString(str, x, y, textColor, false);
            y += 12;

            if (meta.hasBeenModified())
            {
                strDate = DATE_FORMAT.format(new Date(meta.getTimeModified()));
                str = StringUtils.translate("litematica.gui.label.schematic_info.time_modified", strDate);
                ctx.drawString(str, x, y, textColor, false);
                y += 12;
            }

            str = StringUtils.translate("litematica.gui.label.schematic_info.region_count", meta.getRegionCount());
            ctx.drawString(str, x, y, textColor, false);
            y += 12;

            if (this.parent.getScreenHeight() >= 340)
            {
                str = StringUtils.translate("litematica.gui.label.schematic_info.total_volume", meta.getTotalVolume());
                ctx.drawString(str, x, y, textColor, false);
                y += 12;

                if (meta.getTotalBlocks() > 0)
                {
                    str = StringUtils.translate("litematica.gui.label.schematic_info.total_blocks", meta.getTotalBlocks());
                    ctx.drawString(str, x, y, textColor, false);
                    y += 12;
                }

                str = StringUtils.translate("litematica.gui.label.schematic_info.enclosing_size");
                ctx.drawString(str, x, y, textColor, false);
                y += 12;

                Vec3i areaSize = meta.getEnclosingSize();
                String tmp = String.format("%d x %d x %d", areaSize.getX(), areaSize.getY(), areaSize.getZ());
                ctx.drawString(tmp, x + 4, y, valueColor, false);
                y += 12;
            }
            else
            {
                if (meta.getTotalBlocks() > 0)
                {
                    str = StringUtils.translate("litematica.gui.label.schematic_info.total_blocks_and_volume", meta.getTotalBlocks(), meta.getTotalVolume());
                    ctx.drawString(str, x, y, textColor, false);
                    y += 12;
                }
                else
                {
                    str = StringUtils.translate("litematica.gui.label.schematic_info.total_volume", meta.getTotalVolume());
                    ctx.drawString(str, x, y, textColor, false);
                    y += 12;
                }

                Vec3i areaSize = meta.getEnclosingSize();
                String tmp = String.format("%d x %d x %d", areaSize.getX(), areaSize.getY(), areaSize.getZ());
                str = StringUtils.translate("litematica.gui.label.schematic_info.enclosing_size_value", tmp);
                ctx.drawString(str, x, y, textColor, false);
                y += 12;
            }

            if (version != null)
            {
                switch (meta.getFileType())
                {
                    case LITEMATICA_SCHEMATIC ->
                    {
                        str = StringUtils.translate("litematica.gui.label.schematic_info.version", version.litematicVersion());
                        ctx.drawString(str, x, y, textColor, false);
                        y += 12;
                    }
                    case SPONGE_SCHEMATIC ->
                    {
                        str = StringUtils.translate("litematica.gui.label.schematic_info.sponge_version", version.litematicVersion());
                        ctx.drawString(str, x, y, textColor, false);
                        y += 12;
                    }
                    case VANILLA_STRUCTURE ->
                    {
                        str = StringUtils.translate("litematica.gui.label.schematic_info.vanilla_version");
                        ctx.drawString(str, x, y, textColor, false);
                        y += 12;
                    }
                    // Not supported
//                    case SCHEMATICA_SCHEMATIC ->  {}
                }

                Schema schema = Schema.getSchemaByDataVersion(version.minecraftDataVersion());

                if (schema != null)
                {
                    if (version.minecraftDataVersion() - LitematicaSchematic.MINECRAFT_DATA_VERSION > 100)
                    {
                        str = StringUtils.translate("litematica.gui.label.schematic_info.schema.newer", schema.getString(), version.minecraftDataVersion());
                    }
                    else
                    {
                        str = StringUtils.translate("litematica.gui.label.schematic_info.schema", schema.getString(), version.minecraftDataVersion());
                    }
                    ctx.drawString(str, x, y, textColor, false);
                    y += 12;
                }
            }

            /*
            str = StringUtils.translate("litematica.gui.label.schematic_info.description");
            this.drawString(x, y, textColor, str);
            */
            //y += 12;

            PreviewImage previewImage = this.cachedPreviewImages.get(entry.getFullPath());

            if (previewImage != null)
            {
                //y += 14;
                y += 12;

                int iconSize = MathUtils.min(previewImage.width(), previewImage.height());
                boolean needsScaling = height < this.infoHeight;

                if (needsScaling)
                {
                    iconSize = height - y + this.posY - 6;
                }

//                RenderUtils.drawOutlinedBox(ctx, x + 4, y, iconSize, iconSize, 0xA0000000, COLOR_HORIZONTAL_BAR);
                ctx.drawOutlinedBox(x + 4, y, iconSize, iconSize, 0xA0000000, COLOR_HORIZONTAL_BAR);
                ctx.blit(GuiPipeline.TEXTURED, previewImage.id(), x + 4, y, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize);
            }
        }
        else        // Material List Info Panel
        {
            x += 3;
            y += 3;
            int textColor = 0xC0C0C0C0;
            int valueColor = 0xFFFFFFFF;

            String str = StringUtils.translate("litematica.gui.label.material_list_info.title_colon");
            ctx.drawString(str, x, y, textColor, false);
            y += 12;

            ctx.drawString(FileType.getString(listData.type()), x + 4, y, valueColor, false);
            y += 12;

            str = StringUtils.translate("litematica.gui.label.material_list_info.name");
            ctx.drawString(str, x, y, textColor, false);
            y += 12;

            ctx.drawString(listData.name(), x + 4, y, valueColor, false);
            y += 12;

            str = StringUtils.translate("litematica.gui.label.material_list_info.item_count");
            ctx.drawString(str, x, y, textColor, false);
            y += 12;

            str = String.format("%03d", listData.itemCount());
            ctx.drawString(str, x + 4, y, valueColor, false);
            y += 12;
        }
    }

    public void clearSchematicMetadataCache()
    {
        this.clearPreviewImages();
        this.cachedMetadata.clear();
        this.cachedVersion.clear();
        this.cachedMatsMetadata.clear();
        this.cachedSchematics.clear();
    }

    @Deprecated
    @Nullable
    protected SchematicMetadata getSchematicMetadata(DirectoryEntry entry)
    {
        Path file = entry.getDirectory().resolve(entry.name());
        SchematicMetadata meta = this.cachedMetadata.get(file);

        if (meta == null && !this.cachedMetadata.containsKey(file))
        {
            LitematicaSchematic cached = this.getCachedSchematicOrNull(entry);

            if (cached != null)
            {
                meta = cached.getMetadata();
            }
            else if (entry.name().endsWith(LitematicaSchematic.FILE_EXTENSION))
            {
                meta = LitematicaSchematic.readMetadataFromFile(entry.getDirectory(), entry.name());

                if (meta != null)
                {
                    this.createPreviewImage(file, meta);
                }
            }

            this.cachedMetadata.put(file, meta);
        }

        return meta;
    }

    @Nullable
    protected Pair<SchematicSchema, SchematicMetadata> getSchematicVersionAndMetadata(DirectoryEntry entry)
    {
        Path file = entry.getDirectory().resolve(entry.name());
        SchematicMetadata meta = this.cachedMetadata.get(file);
        SchematicSchema version = this.cachedVersion.get(file);

        if (meta == null && !this.cachedMetadata.containsKey(file))
        {
            LitematicaSchematic cached = this.getCachedSchematicOrNull(entry);

            if (cached != null)
            {
                meta = cached.getMetadata();
                version = meta.getSchematicSchema();
            }
            else
            {
                Pair<SchematicSchema, SchematicMetadata> pair = LitematicaSchematic.readMetadataAndVersionFromFile(entry.getDirectory(), entry.name());

                if (pair != null)
                {
                    meta = pair.getRight();
                    version = pair.getLeft();
                }
            }

            if (meta != null && version != null)
            {
                if (entry.name().endsWith(LitematicaSchematic.FILE_EXTENSION))
                {
                    this.createPreviewImage(file, meta);
                }

                this.cachedMetadata.put(file, meta);
                this.cachedVersion.put(file, version);
            }
        }

        return Pair.of(version, meta);
    }

    @Nullable
    protected LitematicaSchematic getCachedSchematicOrNull(DirectoryEntry entry)
    {
        Path file = entry.getDirectory().resolve(entry.name());
        return this.cachedSchematics.getOrDefault(file, null);
    }

    @Nullable
    protected LitematicaSchematic getCachedSchematicOrLoad(DirectoryEntry entry)
    {
        Path file = entry.getDirectory().resolve(entry.name());
        LitematicaSchematic schem = this.cachedSchematics.getOrDefault(file, null);

        if (schem == null && !this.cachedSchematics.containsKey(file))
        {
            PlacementManagerDaemonHandler.INSTANCE.addTask(new PlacementManagerTaskOther(SchematicWorldHandler::getSchematicWorld, 0, 0, () ->
                    this.readSchematicWrapper(entry))
            );
        }

        return schem;
    }

    private void readSchematicWrapper(DirectoryEntry entry)
    {
        LitematicaSchematic schem = LitematicaSchematic.createFromFile(entry.getDirectory(), entry.name());

        if (schem != null)
        {
            Path file = entry.getDirectory().resolve(entry.name());
            this.cachedSchematics.put(file, schem);
        }
    }

    @Nullable
    protected MaterialListPreview getMaterialListPreview(DirectoryEntry entry)
    {
        Path file = entry.getDirectory().resolve(entry.getName());
        MaterialListPreview meta = this.cachedMatsMetadata.get(file);

        if (meta == null && !this.cachedMatsMetadata.containsKey(file))
        {
            MaterialListCustom data = MaterialListCustom.fromFile(file);

            if (data != null)
            {
                meta = new MaterialListPreview(FileType.fromFile(file), data.getName(), data.getMaterialsAll().size());
                this.cachedMatsMetadata.put(file, meta);
            }
        }

        return meta;
    }

    private void clearPreviewImages()
    {
        for (PreviewImage previewImage : this.cachedPreviewImages.values())
        {
            this.mc.getTextureManager().release(previewImage.id());
            previewImage.image().close();
        }

        this.cachedPreviewImages.clear();
    }

    private void createPreviewImage(Path file, SchematicMetadata meta)
    {
        int[] previewImageData = meta.getPreviewImagePixelData();

        if (previewImageData != null && previewImageData.length > 0)
        {
            int size = (int) Math.sqrt(previewImageData.length);

            if ((size * size) == previewImageData.length)
            {
                try (NativeImage image = new NativeImage(size, size, false))
                {
                    Identifier rl = Identifier.fromNamespaceAndPath(Reference.MOD_ID, DigestUtils.sha1Hex(file.toAbsolutePath().toString()));
//                    DynamicTexture tex = new DynamicTexture(rl::toString, image);
//                    this.mc.getTextureManager().register(rl, tex);

                    for (int y = 0, i = 0; y < size; ++y)
                    {
                        for (int x = 0; x < size; ++x)
                        {
                            int val = previewImageData[i++];
                            // Swap the color channels from ARGB to ABGR
                            //val = (val & 0xFF00FF00) | (val & 0xFF0000) >> 16 | (val & 0xFF) << 16;
                            image.setPixel(x, y, val);
                        }
                    }

//                    tex.upload();

                    TextureResources tex = TextureResources.from2dImage(rl::toString, image);
                    this.cachedPreviewImages.put(file, new PreviewImage(rl, tex, image.getWidth(), image.getHeight()));
                    this.mc.getTextureManager().registerProvider(rl, new ExternalTextureProvider(tex));
                }
                catch (Exception e)
                {
                    Litematica.LOGGER.warn("Failed to create a preview image", e);
                }
            }
        }
    }

    @Override
    protected boolean displayHoverInfo()
    {
        return false;
    }

    @Override
    protected String getEntryHoverInfoOverride(DirectoryEntry entry)
    {
        // TODO
        return "";
    }

    public static class FileFilterSchematics extends FileFilter
    {
        @Override
        public boolean accept(Path pathName)
        {
            String name = pathName.getFileName().toString();

            return  name.endsWith(".litematic") ||
                    name.endsWith(".schem") ||
                    name.endsWith(".schematic") ||
                    name.endsWith(".nbt") ||
                    name.endsWith(MaterialListCustom.JSON_FILE_EXTENSION);
        }
    }

    protected record PreviewImage(Identifier id, TextureResources image, int width, int height)
    {

    }
}
