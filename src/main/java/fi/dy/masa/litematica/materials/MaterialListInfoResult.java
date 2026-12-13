package fi.dy.masa.litematica.materials;

public enum MaterialListInfoResult
{
    WRONG_POS,          // Wrong BlockPos or Vec3
    WRONG_STATE,        // Wrong BlockState
    WRONG_TYPE,         // Wrong Entity Type / Block Entity Type
    WRONG_DATA,         // Data not equal size (Probably should be reviewed)
    MISMATCH_DATA,      // Data soft-mismatch
    MISMATCH_INVENTORY, // Inventory Mismatched
    MATCHED_NO_DATA,    // Matched, but no data to check
    MATCHED,            // Fully Matched
    ;

    public boolean isMatched()
    {
        return switch (this)
        {
            case MATCHED, MATCHED_NO_DATA, MISMATCH_DATA -> true;
            default -> false;
        };
    }

    public boolean isMatchedIgnoreData()
    {
        return switch (this)
        {
            case MATCHED, MATCHED_NO_DATA, MISMATCH_INVENTORY, MISMATCH_DATA, WRONG_DATA -> true;
            default -> false;
        };
    }

    public boolean isMatchedIgnorePosAndData()
    {
        return switch (this)
        {
            case MATCHED, MATCHED_NO_DATA, MISMATCH_INVENTORY, MISMATCH_DATA, WRONG_DATA, WRONG_POS -> true;
            default -> false;
        };
    }
}
