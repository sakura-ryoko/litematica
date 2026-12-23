package fi.dy.masa.litematica.gui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import fi.dy.masa.malilib.gui.Message.MessageType;
import fi.dy.masa.malilib.gui.button.ButtonBase;
import fi.dy.masa.malilib.gui.button.IButtonActionHandler;
import fi.dy.masa.malilib.gui.widgets.WidgetFileBrowserBase.DirectoryEntryType;
import fi.dy.masa.malilib.util.FileNameUtils;
import fi.dy.masa.malilib.util.FileUtils;
import fi.dy.masa.malilib.util.StringUtils;
import fi.dy.masa.malilib.util.input.InputUtils;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.schematic.placement.PlacementManagerDaemonHandler;
import fi.dy.masa.litematica.schematic.placement.PlacementManagerTaskOther;
import fi.dy.masa.litematica.util.FileType;
import fi.dy.masa.litematica.util.WorldUtils;
import fi.dy.masa.litematica.world.SchematicWorldHandler;

public class GuiSchematicSaveImported extends GuiSchematicSaveBase
{
    private final DirectoryEntryType type;
    private final Path dirSource;
    private final String inputFileName;

    public GuiSchematicSaveImported(DirectoryEntryType type, Path dirSource, String inputFileName)
    {
        super(null);

        this.type = type;
        this.dirSource = dirSource;
        this.inputFileName = inputFileName;
        this.defaultText = FileUtils.getNameWithoutExtension(inputFileName);
        this.title = StringUtils.translate("litematica.gui.title.save_imported_schematic");
        this.useTitleHierarchy = false;
    }

    @Override
    public String getBrowserContext()
    {
        return "schematic_save_imported";
    }

    @Override
    public Path getDefaultDirectory()
    {
        return DataManager.getSchematicsBaseDirectory();
    }

    @Override
    protected IButtonActionHandler createButtonListener(ButtonType type)
    {
        return new ButtonListener(type, this);
    }

    private record ButtonListener(ButtonType type, GuiSchematicSaveImported gui) implements IButtonActionHandler
    {
        @Override
        public boolean handleAction(ButtonBase button, int mouseButton)
        {
            if (this.type == ButtonType.SAVE)
            {
                Path dir = this.gui.getListWidget().getCurrentDirectory();
                String fileName = FileNameUtils.generateSimpleUnicodeSafeFileName(this.gui.getTextFieldText());

                if (FileNameUtils.doesFileNameContainIllegalCharacters(fileName))
                {
                    fileName = FileNameUtils.generateSafeFileName(fileName);
                }

                if (!Files.isDirectory(dir))
                {
                    this.gui.addMessage(MessageType.ERROR, "litematica.error.schematic_save.invalid_directory", dir.toAbsolutePath());
                    return false;
                }

                if (fileName.isEmpty())
                {
                    this.gui.addMessage(MessageType.ERROR, "litematica.error.schematic_save.invalid_schematic_name", fileName);
                    return false;
                }

                if (this.gui.type == DirectoryEntryType.FILE)
                {
                    Path inDir = this.gui.dirSource;
                    String inFile = FileNameUtils.generateSimpleUnicodeSafeFileName(this.gui.inputFileName);
                    boolean override = InputUtils.isShiftDown();
                    boolean ignoreEntities = this.gui.checkboxIgnoreEntities.isChecked();

                    if (FileNameUtils.doesFileNameContainIllegalCharacters(inFile))
                    {
                        inFile = FileNameUtils.generateSafeFileName(inFile);
                    }

                    FileType fileType = FileType.fromFile(inDir.resolve(inFile));
                    AtomicReference<String> inFileRef = new AtomicReference<>(inFile);
                    AtomicReference<String> fileNameRef = new AtomicReference<>(fileName);

                    if (fileType == FileType.LITEMATICA_SCHEMATIC)
                    {
//                        if (WorldUtils.convertLitematicaSchematicToLitematicaSchematic(inDir, inFile, dir, fileName, ignoreEntities, override, this.gui))
//                        {
//                            this.gui.addMessage(MessageType.SUCCESS, "litematica.message.litematic_saved_as", fileName);
//                            this.gui.getListWidget().refreshEntries();
//                        }

                        PlacementManagerDaemonHandler.INSTANCE.addTask(new PlacementManagerTaskOther(SchematicWorldHandler::getSchematicWorld, 0, 0, () ->
                                importLitematicWrapper(inDir, inFileRef.get(), dir, fileNameRef.get(), ignoreEntities, override, this.gui)
                        ));

                        this.gui.addMessage(MessageType.INFO, "litematica.info.schematic_import.task_submitted", fileName);

                        return true;
                    }
                    else if (fileType == FileType.SPONGE_SCHEMATIC)
                    {
//                        if (WorldUtils.convertSpongeSchematicToLitematicaSchematic(inDir, inFile, dir, fileName, ignoreEntities, override, this.gui))
//                        {
//                            this.gui.addMessage(MessageType.SUCCESS, "litematica.message.schematic_saved_as", fileName);
//                            this.gui.getListWidget().refreshEntries();
//                        }

                        PlacementManagerDaemonHandler.INSTANCE.addTask(new PlacementManagerTaskOther(SchematicWorldHandler::getSchematicWorld, 0, 0, () ->
                                importSpongeWrapper(inDir, inFileRef.get(), dir, fileNameRef.get(), ignoreEntities, override, this.gui)
                        ));

                        this.gui.addMessage(MessageType.INFO, "litematica.info.schematic_import.task_submitted", fileName);

                        return true;
                    }
                    else if (fileType == FileType.SCHEMATICA_SCHEMATIC)
                    {
//                        if (WorldUtils.convertSchematicaSchematicToLitematicaSchematic(inDir, inFile, dir, fileName, ignoreEntities, override, this.gui))
//                        {
//                            this.gui.addMessage(MessageType.SUCCESS, "litematica.message.schematic_saved_as", fileName);
//                            this.gui.getListWidget().refreshEntries();
//                        }

                        PlacementManagerDaemonHandler.INSTANCE.addTask(new PlacementManagerTaskOther(SchematicWorldHandler::getSchematicWorld, 0, 0, () ->
                                importSchematicaWrapper(inDir, inFileRef.get(), dir, fileNameRef.get(), ignoreEntities, override, this.gui)
                        ));

                        this.gui.addMessage(MessageType.INFO, "litematica.info.schematic_import.task_submitted", fileName);

                        return true;
                    }
                    else if (fileType == FileType.VANILLA_STRUCTURE)
                    {
//                        if (WorldUtils.convertStructureToLitematicaSchematic(inDir, inFile, dir, fileName, ignoreEntities, override, this.gui))
//                        {
//                            this.gui.addMessage(MessageType.SUCCESS, "litematica.message.schematic_saved_as", fileName);
//                            this.gui.getListWidget().refreshEntries();
//                        }

                        PlacementManagerDaemonHandler.INSTANCE.addTask(new PlacementManagerTaskOther(SchematicWorldHandler::getSchematicWorld, 0, 0, () ->
                                importVanillaStructureWrapper(inDir, inFileRef.get(), dir, fileNameRef.get(), ignoreEntities, override, this.gui)
                        ));

                        this.gui.addMessage(MessageType.INFO, "litematica.info.schematic_import.task_submitted", fileName);

                        return true;
                    }
                }

                this.gui.addMessage(MessageType.ERROR, "litematica.error.schematic_load.unsupported_type", this.gui.inputFileName);
            }

            return false;
        }
    }

    private static boolean importLitematicWrapper(Path inDir, String inFile, Path dir, String fileName, boolean ignoreEntities, boolean override, GuiSchematicSaveImported gui)
    {
        if (WorldUtils.convertLitematicaSchematicToLitematicaSchematic(inDir, inFile, dir, fileName, ignoreEntities, override, gui))
        {
            gui.addMessage(MessageType.SUCCESS, "litematica.message.litematic_saved_as", fileName);

            if (gui.getListWidget() != null)
            {
                gui.getListWidget().refreshEntries();
            }

            return true;
        }

        return false;
    }


    private static boolean importSpongeWrapper(Path inDir, String inFile, Path dir, String fileName, boolean ignoreEntities, boolean override, GuiSchematicSaveImported gui)
    {
        if (WorldUtils.convertSpongeSchematicToLitematicaSchematic(inDir, inFile, dir, fileName, ignoreEntities, override, gui))
        {
            gui.addMessage(MessageType.SUCCESS, "litematica.message.schematic_saved_as", fileName);

            if (gui.getListWidget() != null)
            {
                gui.getListWidget().refreshEntries();
            }

            return true;
        }

        return false;
    }


    private static boolean importSchematicaWrapper(Path inDir, String inFile, Path dir, String fileName, boolean ignoreEntities, boolean override, GuiSchematicSaveImported gui)
    {
        if (WorldUtils.convertSchematicaSchematicToLitematicaSchematic(inDir, inFile, dir, fileName, ignoreEntities, override, gui))
        {
            gui.addMessage(MessageType.SUCCESS, "litematica.message.schematic_saved_as", fileName);

            if (gui.getListWidget() != null)
            {
                gui.getListWidget().refreshEntries();
            }

            return true;
        }

        return false;
    }


    private static boolean importVanillaStructureWrapper(Path inDir, String inFile, Path dir, String fileName, boolean ignoreEntities, boolean override, GuiSchematicSaveImported gui)
    {
        if (WorldUtils.convertStructureToLitematicaSchematic(inDir, inFile, dir, fileName, ignoreEntities, override, gui))
        {
            gui.addMessage(MessageType.SUCCESS, "litematica.message.schematic_saved_as", fileName);

            if (gui.getListWidget() != null)
            {
                gui.getListWidget().refreshEntries();
            }

            return true;
        }

        return false;
    }
}
