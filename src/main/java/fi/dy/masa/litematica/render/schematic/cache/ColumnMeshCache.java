package fi.dy.masa.litematica.render.schematic.cache;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.litematica.render.schematic.overlay.OverlayRenderType;

/**
 * The vertices of one column's last mesh build, indexed by the (box, z, y) rows that
 * produced them, so rows whose inputs did not change can be copied instead of rebuilt.
 */
public final class ColumnMeshCache
{
	public static final int LAYERS = ChunkSectionLayer.values().length;
	public static final int BUFFERS = LAYERS + OverlayRenderType.values().length;
	private static final long MAX_BYTES = 96L << 20;
	private static final LinkedHashMap<Object, ColumnMeshCache> CACHE = new LinkedHashMap<>(16, 0.75F, true);
	private static long totalBytes;

	public final Inputs inputs;
	/** Vertex data is held in runs of rows, so a rebuild only re-copies the runs it changed. */
	public static final int GROUP = 16;
	public final byte[][][] vertices;   // [buffer][row / GROUP]
	public final boolean[] changed;     // groups that can't share the previous copy
	public final int[][] rowStart;      // [buffer][row .. rows], in vertices
	public final int[] started;         // bit per buffer touched by the row
	public final char[] opaque;         // bit per x position marked in the VisGraph
	public final List<BlockPos>[] blockEntities;

	@SuppressWarnings("unchecked")
	public ColumnMeshCache(Inputs inputs, int rows)
	{
		this.inputs = inputs;
		this.rowStart = new int[BUFFERS][rows + 1];
		this.started = new int[rows];
		this.opaque = new char[rows];
		this.vertices = new byte[BUFFERS][(rows + GROUP - 1) / GROUP][];
		this.changed = new boolean[(rows + GROUP - 1) / GROUP];
		this.blockEntities = new List[rows];
	}

	public int rows()
	{
		return this.started.length;
	}

	public void addBlockEntity(int row, BlockPos pos)
	{
		if (this.blockEntities[row] == null)
		{
			this.blockEntities[row] = new ArrayList<>(2);
		}

		this.blockEntities[row].add(pos.immutable());
	}

	private long bytes()
	{
		long total = 0;

		for (byte[][] buffer : this.vertices)
		{
			for (byte[] data : buffer)
			{
				total += data != null ? data.length : 0;
			}
		}

		// vertex data plus a rough figure for the 9 copied columns
		return total + (512L << 10);
	}

	public static synchronized ColumnMeshCache get(Object owner)
	{
		return CACHE.get(owner);
	}

	public static synchronized void remove(Object owner)
	{
		ColumnMeshCache old = CACHE.remove(owner);

		if (old != null)
		{
			totalBytes -= old.bytes();
		}
	}

	public static synchronized void put(Object owner, ColumnMeshCache cache)
	{
		remove(owner);
		CACHE.put(owner, cache);
		totalBytes += cache.bytes();
		Iterator<Map.Entry<Object, ColumnMeshCache>> it = CACHE.entrySet().iterator();

		while (totalBytes > MAX_BYTES && CACHE.size() > 1 && it.hasNext())
		{
			totalBytes -= it.next().getValue().bytes();
			it.remove();
		}
	}

	/** Everything a build read, captured on the client thread when the task was made. */
	public record Inputs(int generation, long settings, List<IntBoundingBox> boxes,
	                     SectionSnapshot schematic, SectionSnapshot client) {}
}
