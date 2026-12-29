package fi.dy.masa.litematica.render.schematic.entry;

import java.util.ArrayList;
import java.util.List;
import com.google.common.collect.ImmutableList;
import jdk.jfr.Experimental;

@Experimental
@Deprecated
public class SchematicRenderState
{
    private static final List<SchematicRenderState> REGISTERED = new ArrayList<>();
    private static SchematicRenderState[] INDEXED = new SchematicRenderState[0];
    private static boolean LOCKED = false;

    public static final SchematicRenderState EMPTY          = create("empty");
    public static final SchematicRenderState REBUILD        = create("needs_rebuild");
    public static final SchematicRenderState REBUILD_NOW    = create("needs_rebuild_now");
    public static final SchematicRenderState COMPILING      = create("compiling");
    public static final SchematicRenderState COMPILED       = create("compiled");
    public static final SchematicRenderState UPLOAD         = create("needs_upload");
    public static final SchematicRenderState UPLOAD_NOW     = create("needs_upload_now");
    public static final SchematicRenderState UPLOADED       = create("upload_done");
    public static final SchematicRenderState RESORTING      = create("resorting");
    public static final ImmutableList<SchematicRenderState> VALUES = ImmutableList.of(EMPTY, REBUILD, REBUILD_NOW, COMPILING, COMPILED, UPLOAD, UPLOAD_NOW, UPLOADED, RESORTING);

    private final String name;
    private final int index;
    private final int bitmask;

    private SchematicRenderState(String name, int index)
    {
        this.name = name;
        this.index = index;
        this.bitmask = 1 << index;
    }

    public String name()
    {
        return this.name;
    }

    public int index()
    {
        return this.index;
    }

    public int bitmask()
    {
        return this.bitmask;
    }

    public static synchronized SchematicRenderState create(String name)
    {
        if (LOCKED)
        {
            throw new IllegalStateException("Already Locked");
        }

        int i = REGISTERED.size();

        if (i >= 32)
        {
            throw new IllegalStateException("Index too large for an Integer");
        }

        SchematicRenderState newState = new SchematicRenderState(name, i);
        REGISTERED.add(newState);

        return newState;
    }

    // TODO - Perform at Game Init
    public static synchronized void lock()
    {
        INDEXED = REGISTERED.toArray(INDEXED);
        LOCKED = true;
    }

    public static SchematicRenderState indexOf(int index)
    {
        return INDEXED[index];
    }

    public static int size()
    {
        return INDEXED.length;
    }
}
