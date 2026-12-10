package fi.dy.masa.litematica.util;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class AtomicFileWriter
{
    private AtomicFileWriter() {}

    @FunctionalInterface
    public interface Writer
    {
        boolean write(Path temporary) throws IOException;
    }

    public static boolean write(Path target, boolean replace, Writer writer) throws IOException
    {
        Path temporary = Files.createTempFile(target.toAbsolutePath().getParent(), ".litematica-", ".tmp");
        try
        {
            if (!writer.write(temporary)) return false;
            if (replace)
            {
                try
                {
                    Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                }
                catch (AtomicMoveNotSupportedException ex)
                {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            else
            {
                Files.move(temporary, target);
            }
            return true;
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }
    }

    public static void writeString(Path target, String contents) throws IOException
    {
        write(target, true, temporary -> {
            Files.writeString(temporary, contents);
            return true;
        });
    }
}
