package fi.dy.masa.litematica.tool;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import fi.dy.masa.malilib.util.data.json.JsonUtils;

public class ToolModeData
{
    public static final DeleteModeData DELETE = new DeleteModeData();

    public static class DeleteModeData
    {
        private boolean usePlacement;

        public boolean getUsePlacement()
        {
            return this.usePlacement;
        }

        public void toggleUsePlacement()
        {
            this.usePlacement = ! this.usePlacement;
        }

        public JsonObject toJson()
        {
            JsonObject obj = new JsonObject();

            if (this.usePlacement)
            {
                obj.add("use_placement", new JsonPrimitive(true));
            }

            return obj;
        }

        public void fromJson(JsonObject obj)
        {
            this.usePlacement = JsonUtils.getBooleanOrDefault(obj, "use_placement", false);
        }
    }
}
