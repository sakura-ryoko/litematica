package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.concurrent.atomic.AtomicBoolean;
import jdk.jfr.Experimental;

import fi.dy.masa.malilib.interfaces.IThreadDaemonExecutor;
import fi.dy.masa.malilib.util.MathUtils;
import fi.dy.masa.litematica.Litematica;

@Experimental
@Deprecated
public class RenderSchematicDaemonExecutor implements IThreadDaemonExecutor<AbstractRenderSchematicTask>
{
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicBoolean paused = new AtomicBoolean(false);
    private final long sleepTime;
    private final float sleepDelay;
    private final long maxTicks;
    private long lastTaskTime;
    private long ticks;

    public RenderSchematicDaemonExecutor()
    {
        this(1800000L);  // 30 min
    }

    public RenderSchematicDaemonExecutor(long sleepTime)
    {
        this.sleepTime = MathUtils.clamp(sleepTime, 60000L, Long.MAX_VALUE); // 1 min
        this.sleepDelay = 0.75F;        // <1-second sleep delay (Must not be < 1/2 the tick rate)
        this.maxTicks = 64L;            // Cap how many ticks per an interrupt cycle without tasks to do
        this.ticks = 0L;
    }

    @Override
    public boolean isRunning()
    {
        return this.running.get();
    }

    @Override
    public boolean isPaused()
    {
        return this.paused.get();
    }

    @Override
    public void start()
    {
        if (RenderSchematicDaemonHandler.INSTANCE.isForceStop())
        {
            this.stop();
            return;
        }

        if (!this.isRunning())
        {
            Litematica.debugLog("RenderSchematicDaemonExecutor: Starting");
            if (this.isPaused())
            {
                this.paused.set(false);
            }

            this.run();
        }
    }

    @Override
    public void interrupt(InterruptedException interrupt)
    {
        Litematica.debugLog("RenderSchematicDaemonExecutor: Interrupt Signal: {}",
                            interrupt.getLocalizedMessage() != null
                            ? interrupt.getLocalizedMessage()  // This is null sometimes?
                            : "received interrupt signal");
        if (this.isPaused() || !this.isRunning())
        {
            this.resume();
        }
    }

    @Override
    public void pause()
    {
        Litematica.debugLog("RenderSchematicDaemonExecutor: Pausing");
        this.paused.set(true);
    }

    @Override
    public void resume()
    {
        if (RenderSchematicDaemonHandler.INSTANCE.isForceStop())
        {
            this.stop();
            return;
        }

        if (this.isPaused())
        {
            Litematica.debugLog("RenderSchematicDaemonExecutor: Paused; Resuming");
            this.paused.set(false);
        }

        this.start();
    }

    @Override
    public void stop()
    {
        Litematica.debugLog("RenderSchematicDaemonExecutor: Stopping");
        if (!this.isPaused())
        {
            this.paused.set(true);
        }
        if (this.isRunning())
        {
            this.running.set(false);
        }
    }

    @Override
    public long sleepTime()
    {
        return this.sleepTime;
    }

    @Override
    public String getName()
    {
        return RenderSchematicDaemonHandler.INSTANCE.getName();
    }

    @Override
    public boolean hasTasks()
    {
        return RenderSchematicDaemonHandler.INSTANCE.hasActiveTasks();
    }

    @Override
    public void run()
    {
        if (!this.isCorrectThread()) { return; }

        if (RenderSchematicDaemonHandler.INSTANCE.isForceStop())
        {
            this.stop();
            return;
        }

        this.running.set(true);
//		this.maxTicks = ChunkRenderTaskHandler.INSTANCE.getProfile().maxTicks();
        this.lastTaskTime = System.currentTimeMillis();
        this.ticks = 0L;
        Litematica.debugLog("RenderSchematicDaemonExecutor: Running: [{}/{}]", this.isRunning(), this.isPaused());

        while (this.isRunning())
        {
            if (this.isPaused() && this.hasTasks())
            {
                this.resume();
            }
            else if (!this.isPaused() && this.loopSafe())
            {
                this.paused.set(true);
                this.ticks = 0L;
                this.sleep();
                // calls this.resume() when sleep is interrupt() or times out.
            }

            if (RenderSchematicDaemonHandler.INSTANCE.isForceStop())
            {
                this.stop();
                return;
            }
        }

        Litematica.debugLog("RenderSchematicDaemonExecutor: Stopped: [{}/{}]", this.isRunning(), this.isPaused());
    }

    @Override
    public boolean loopSafe()
    {
        this.ticks++;

        try
        {
            AbstractRenderSchematicTask task = this.takeNextTask();

            if (task != null)
            {
                this.processTask(task);
                this.lastTaskTime = System.currentTimeMillis();
            }
        }
        catch (InterruptedException e)
        {
            this.interrupt(e);
        }
        catch (Exception err)
        {
            Litematica.debugLog("RenderSchematicDaemonExecutor#loopSafe: Exception: {}", err.getLocalizedMessage());
        }

        return this.shouldPause();
    }

    @Override
    public boolean shouldPause()
    {
        if (this.hasTasks()) { return false; }
        if (this.ticks > this.maxTicks) { return true; }
        return this.checkTaskTime();
    }

    private boolean checkTaskTime()
    {
        return (System.currentTimeMillis() - this.lastTaskTime) > (this.sleepDelay * 1000L);
    }

    private AbstractRenderSchematicTask takeNextTask() throws InterruptedException
    {
        return RenderSchematicDaemonHandler.INSTANCE.getNextTask();
    }

    @Override
    public void processTask(AbstractRenderSchematicTask task) throws InterruptedException
    {
        task.run();
    }
}
