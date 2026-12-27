package fi.dy.masa.litematica.render.schematic;

import jdk.jfr.Experimental;

import fi.dy.masa.litematica.config.Configs;

@Experimental
@Deprecated
public interface ISchematicRendererState<EntryType, RenderType>
{
    void initSettings();

    void buildTypes();

    EntryType getType(RenderType renderType);

    default boolean rendering() { return Configs.Visuals.ENABLE_SCHEMATIC_RENDERING.getBooleanValue(); }

    boolean renderThrough();

    boolean offset();

    boolean resorting();
}
