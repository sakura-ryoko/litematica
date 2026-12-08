package fi.dy.masa.litematica.render.schematic.block;

import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.util.ARGB;

public class SchematicQuadInstance extends QuadInstance
{
	private int color0 = -1;
	private int color1 = -1;
	private int color2 = -1;
	private int color3 = -1;

	public int getColor(final int vertex)
	{
		return switch (vertex)
		{
			case 0 -> this.color0;
			case 1 -> this.color1;
			case 2 -> this.color2;
			case 3 -> this.color3;
			default -> throw new IndexOutOfBoundsException();
		};
	}

	public void setColor(final int vertex, final int color)
	{
		switch (vertex)
		{
			case 0:
				this.color0 = color;
				break;
			case 1:
				this.color1 = color;
				break;
			case 2:
				this.color2 = color;
				break;
			case 3:
				this.color3 = color;
				break;
			default:
				throw new IndexOutOfBoundsException();
		}
	}

	public void setColor(final int color)
	{
		this.color0 = color;
		this.color1 = color;
		this.color2 = color;
		this.color3 = color;
	}

	public void multiplyColor(final int color)
	{
		this.color0 = ARGB.multiply(this.color0, color);
		this.color1 = ARGB.multiply(this.color1, color);
		this.color2 = ARGB.multiply(this.color2, color);
		this.color3 = ARGB.multiply(this.color3, color);
	}

	public void scaleColor(final float scale)
	{
		this.color0 = ARGB.scaleRGB(this.color0, scale);
		this.color1 = ARGB.scaleRGB(this.color1, scale);
		this.color2 = ARGB.scaleRGB(this.color2, scale);
		this.color3 = ARGB.scaleRGB(this.color3, scale);
	}
}
