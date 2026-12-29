package fi.dy.masa.litematica.render.schematic;

import jdk.jfr.Experimental;

import fi.dy.masa.litematica.config.Configs;

@Experimental
@Deprecated
public interface ISchematicRendererSettings
{
    void initSettings();

    default boolean rendering() { return Configs.Visuals.ENABLE_SCHEMATIC_RENDERING.getBooleanValue(); }

    boolean renderThrough();

    boolean offset();

    boolean resorting();
}
