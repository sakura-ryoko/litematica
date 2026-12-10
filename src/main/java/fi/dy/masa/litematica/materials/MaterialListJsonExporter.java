package fi.dy.masa.litematica.materials;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.google.gson.*;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.PrimitiveCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;

import fi.dy.masa.malilib.util.time.TimeFormat;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.util.AtomicFileWriter;

public class MaterialListJsonExporter
{
	private final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final List<Entry> results;
	private String name;
	private String title;
	private int multiplier;

	public MaterialListJsonExporter(MaterialListBase materialList)
	{
		this();
		this.readMaterialList(materialList);
	}

	public MaterialListJsonExporter()
	{
		this.results = new ArrayList<>();
		this.name = "";
		this.title = "";
		this.multiplier = 1;
	}

	public void putEntry(Entry entry)
	{
		this.results.add(entry);
	}

	public boolean isEmpty()
	{
		return this.results.isEmpty();
	}

	public int size()
	{
		return this.results.size();
	}

	public void clear()
	{
		this.results.clear();
	}

	public boolean readMaterialList(MaterialListBase materialList)
	{
		List<MaterialListEntry> materials = new ArrayList<>(materialList.getMaterialsFiltered(false));
		final int mul = materialList.getMultiplier();

		materials.sort(new MaterialListSorter(materialList));
		List<Entry> next = new ArrayList<>(materials.size());
		for (MaterialListEntry entry : materials)
		{
			long total = entry.getCountTotal(mul);
			long missing = materialList.getHideAvailable() ? entry.getCountToCollect(mul) :
					entry.getCountMissing(mul);
			next.add(new Entry(entry.getStack().typeHolder(), total, missing,
					(long) entry.getCountMismatched() * mul, entry.getCountAvailable()));
		}
		String nextName = materialList.getName();
		String nextTitle = materialList.getTitle();
		this.results.clear();
		this.results.addAll(next);
		this.multiplier = mul;
		this.name = nextName;
		this.title = nextTitle;
		return !next.isEmpty();
	}

	public JsonElement toJson(RegistryAccess registry)
	{
		JsonArray arr = new JsonArray();

		for (Entry entry : this.results)
		{
			arr.add(Entry.CODEC.encodeStart(registry.createSerializationContext(JsonOps.INSTANCE), entry).getOrThrow());
		}
		return arr;
	}

	public boolean writeCacheToFile(Path file)
	{
		return this.writeCacheToFile(file, Minecraft.getInstance());
	}

	public boolean writeCacheToFile(Path file, Minecraft mc)
	{
		return this.writeCacheToFile(file, TimeFormat.RFC1123, mc);
	}

	public boolean writeCacheToFile(Path file, TimeFormat fmt, Minecraft mc)
	{
		if (this.isEmpty() || mc.level == null)
		{
			return false;
		}

		try
		{
			JsonElement arr = this.toJson(mc.level.registryAccess());
			JsonObject obj = new JsonObject();

			obj.addProperty("Name", this.name);
			obj.addProperty("Title", this.title);
			obj.addProperty("Multiplier", this.multiplier);
			obj.addProperty("Date", fmt.formatNow());
			obj.add("Materials", arr);

			AtomicFileWriter.writeString(file, GSON.toJson(obj));
			Litematica.LOGGER.info("MaterialListJsonExporter#writeCacheToFile(): Exported Materials file '{}' successfully.", file.toAbsolutePath().toString());
			return true;
		}
		catch (IOException | RuntimeException err)
		{
			Litematica.LOGGER.error("MaterialListJsonExporter#writeCacheToFile(): Exception writing file '{}'; {}", file.toAbsolutePath().toString(), err.getLocalizedMessage());
			return false;
		}
	}

	public record Entry(Holder<Item> resultItem, long total, long missing, long mismatched, int available)
	{
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(
				inst -> inst.group(
						Item.CODEC.fieldOf("Item").forGetter(get -> get.resultItem),
						PrimitiveCodec.LONG.fieldOf("Total").forGetter(get -> get.total),
						PrimitiveCodec.LONG.fieldOf("Missing").forGetter(get -> get.missing),
						PrimitiveCodec.LONG.fieldOf("Mismatched").forGetter(get -> get.mismatched),
						PrimitiveCodec.INT.fieldOf("Available").forGetter(get -> get.available)
				).apply(inst, Entry::new)
		);
	}
}
