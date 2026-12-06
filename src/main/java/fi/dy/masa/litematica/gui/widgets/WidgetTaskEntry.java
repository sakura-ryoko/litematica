package fi.dy.masa.litematica.gui.widgets;

import fi.dy.masa.malilib.gui.button.ButtonBase;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.gui.button.IButtonActionHandler;
import fi.dy.masa.malilib.gui.widgets.WidgetListEntryBase;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.util.StringUtils;
import fi.dy.masa.litematica.scheduler.ITask;
import fi.dy.masa.litematica.scheduler.TaskScheduler;

public class WidgetTaskEntry extends WidgetListEntryBase<ITask>
{
    private final WidgetListTasks parent;
    private final boolean isOdd;

    public WidgetTaskEntry(int x, int y, int width, int height, boolean isOdd,
            ITask task, int listIndex, WidgetListTasks parent)
    {
        super(x, y, width, height, task, listIndex);

        this.parent = parent;
        this.isOdd = isOdd;

        int posX = x + width;
        ButtonListener listener = new ButtonListener(ButtonListener.Type.REMOVE, this);
        this.addButton(new ButtonGeneric(posX, y + 1, -1, true, StringUtils.translate("litematica.gui.button.remove")), listener);
    }

    @Override
    public void render(GuiContext ctx, boolean selected)
    {
        // Draw a lighter background for the hovered and the selected entry
        if (selected || this.isSelected() || this.isMouseOver(ctx.mouseX(), ctx.mouseY()))
        {
//            RenderUtils.drawRect(ctx, this.x, this.y, this.width, this.height, 0x70FFFFFF);
	        ctx.drawRect(this.x, this.y, this.width, this.height, 0x70FFFFFF);
        }
        else if (this.isOdd)
        {
//	        RenderUtils.drawRect(ctx, this.x, this.y, this.width, this.height, 0x20FFFFFF);
	        ctx.drawRect(this.x, this.y, this.width, this.height, 0x20FFFFFF);
        }
        // Draw a slightly lighter background for even entries
        else
        {
//            RenderUtils.drawRect(ctx, this.x, this.y, this.width, this.height, 0x50FFFFFF);
	        ctx.drawRect(this.x, this.y, this.width, this.height, 0x50FFFFFF);
        }

        String name = this.getEntry().getDisplayName();

        this.drawString(ctx, this.x + 4, this.y + 7, 0xFFFFFFFF, name);
        this.drawSubWidgets(ctx);
    }

	private record ButtonListener(Type type, WidgetTaskEntry widget) implements IButtonActionHandler
	{
		@Override
		public boolean handleAction(ButtonBase button, int mouseButton)
		{
			if (this.type == Type.REMOVE)
			{
				ITask task = this.widget.getEntry();

				if (TaskScheduler.getInstanceClient().removeTask(task) == false)
				{
					TaskScheduler.getInstanceServer().removeTask(task);
				}

				this.widget.parent.refreshEntries();
			}

			return true;
		}

		public enum Type
		{
			REMOVE
		}
	}
}
