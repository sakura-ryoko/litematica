package fi.dy.masa.litematica.gui;

import net.minecraft.resources.Identifier;

import fi.dy.masa.malilib.gui.interfaces.IGuiIcon;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.litematica.Reference;

public enum ButtonIcons implements IGuiIcon
{
    AREA_EDITOR             (102,  70, 14, 14),
    AREA_SELECTION          (102,   0, 14, 14),
    CONFIGURATION           (102,  84, 14, 14),
    LOADED_SCHEMATICS       (102,  14, 14, 14),
    SCHEMATIC_BROWSER       (102,  28, 14, 14),
    SCHEMATIC_MANAGER       (102,  56, 14, 14),
    SCHEMATIC_PLACEMENTS    (102,  42, 14, 14),
    SCHEMATIC_PROJECTS      (102,  98, 14, 14),
    TASK_MANAGER            (102, 112, 14, 14),;

    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Reference.MOD_ID, "textures/gui/gui_widgets.png");

    private final int u;
    private final int v;
    private final int w;
    private final int h;

    ButtonIcons(int u, int v, int w, int h)
    {
        this.u = u;
        this.v = v;
        this.w = w;
        this.h = h;
    }

    @Override
    public int getWidth()
    {
        return this.w;
    }

    @Override
    public int getHeight()
    {
        return this.h;
    }

    @Override
    public int getU()
    {
        return this.u;
    }

    @Override
    public int getV()
    {
        return this.v;
    }

    @Override
    public void renderAt(GuiContext ctx, int x, int y, boolean enabled, boolean selected)
    {
        int u = this.u;

        if (enabled)
        {
            u += this.w;
        }

        if (selected)
        {
            u += this.w;
        }

//        RenderUtils.drawTexturedRect(ctx, this.getTexture(), x, y, u, this.v, this.w, this.h);
        ctx.drawTexturedRect(this.getTexture(), x, y, u, this.v, this.w, this.h);
    }

    @Override
    public Identifier getTexture()
    {
        return TEXTURE;
    }
}
