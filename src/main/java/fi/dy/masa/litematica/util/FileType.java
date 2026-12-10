package fi.dy.masa.litematica.util;

import java.nio.file.Files;
import java.nio.file.Path;
import javax.annotation.Nonnull;
import com.google.common.collect.ImmutableList;

import net.minecraft.util.StringRepresentable;

import fi.dy.masa.litematica.materials.MaterialListCustom;

public enum FileType implements StringRepresentable
{
	INVALID,
	UNKNOWN,
	JSON,
	@Deprecated
	TEXT,
	LITEMATICA_SCHEMATIC,
	SCHEMATICA_SCHEMATIC,
	SPONGE_SCHEMATIC,
	VANILLA_STRUCTURE;

	public static final StringRepresentable.EnumCodec<FileType> CODEC = StringRepresentable.fromEnum(FileType::values);
	public static final ImmutableList<FileType> VALUES = ImmutableList.copyOf(values());

	public static FileType fromName(String fileName)
	{
		fileName = fileName.toLowerCase(java.util.Locale.ROOT);
		if (fileName.endsWith(".litematic"))
		{
			return LITEMATICA_SCHEMATIC;
		}
		else if (fileName.endsWith(".schematic"))
		{
			return SCHEMATICA_SCHEMATIC;
		}
		else if (fileName.endsWith(".nbt"))
		{
			return VANILLA_STRUCTURE;
		}
		else if (fileName.endsWith(".schem"))
		{
			return SPONGE_SCHEMATIC;
		}
		else if (fileName.endsWith(".json"))
		{
			return JSON;
		}
		else if (fileName.endsWith(MaterialListCustom.TEXT_FILE_EXTENSION))
		{
			return TEXT;
		}

		return UNKNOWN;
	}

	public static FileType fromFile(Path file)
	{
		if (file != null && Files.isRegularFile(file) && Files.isReadable(file))
		{
			return fromName(file.getFileName().toString());
		}
		else
		{
			return INVALID;
		}
	}

	public static String getFileExt(FileType type)
	{
		return switch (type)
		{
			case LITEMATICA_SCHEMATIC   -> ".litematic";
			case SCHEMATICA_SCHEMATIC   -> ".schematic";
			case SPONGE_SCHEMATIC       -> ".schem";
			case VANILLA_STRUCTURE      -> ".nbt";
			case JSON                   -> ".json";
			case TEXT                   -> MaterialListCustom.TEXT_FILE_EXTENSION;
			case INVALID                -> ".invalid";
			case UNKNOWN                -> ".unknown";
		};
	}

	public static String getString(FileType type)
	{
		return switch (type)
		{
			case LITEMATICA_SCHEMATIC   -> "litematic";
			case SCHEMATICA_SCHEMATIC   -> "schematic";
			case SPONGE_SCHEMATIC       -> "sponge";
			case VANILLA_STRUCTURE      -> "vanilla_nbt";
			case JSON                   -> "JSON";
			case TEXT                   -> "TEXT";
			case INVALID                -> "invalid";
			case UNKNOWN                -> "unknown";
		};
	}

	@Override
	public @Nonnull String getSerializedName()
	{
		return getString(this);
	}
}
