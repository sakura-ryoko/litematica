package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.ConcurrentModificationException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.locks.ReentrantLock;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.malilib.config.options.ConfigInteger;
import fi.dy.masa.malilib.interfaces.IThreadDaemonHandler;
import fi.dy.masa.malilib.util.MathUtils;
import fi.dy.masa.malilib.util.thread.ThreadExecutorPair;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.Reference;
import fi.dy.masa.litematica.config.Configs;

@Experimental
@Deprecated
public class SchematicRenderDaemonHandler implements IThreadDaemonHandler<AbstractSchematicRenderTask>
{
    public static final SchematicRenderDaemonHandler INSTANCE = new SchematicRenderDaemonHandler();
    public static final int MIN_PLATFORM_THREADS = 1;                       // The hard min limit of usable Threads
    public static final int MAX_PLATFORM_THREADS = calculateMaxThreads();   // The hard max limit of usable Threads
    private static final float TASK_INTERVAL = 1.50F;                       // The amount of time in between task check updates
    private static final int MAX_DEFERRED_CAP = 850;                        // The approx amount of tasks that can be queued before they are deferred for each task interval
    private boolean useVirtual = false;
    private final String namePrefix = Reference.MOD_NAME+" Render Schematic";
    private int threadCount;
    private final ConcurrentHashMap<String, ThreadExecutorPair<AbstractSchematicRenderTask>> threadMap;
    private final LinkedBlockingQueue<AbstractSchematicRenderTask> daemonQueue = new LinkedBlockingQueue<>();
    private final LinkedBlockingQueue<AbstractSchematicRenderTask> deferredQueue = new LinkedBlockingQueue<>();
    private final LinkedBlockingQueue<AbstractSchematicRenderTask> vanillaQueue = new LinkedBlockingQueue<>();
    private final ReentrantLock lock = new ReentrantLock();
    private long lastTick;
    private boolean processing = false;
    private boolean forceStop = false;

    private static int calculateMaxThreads()
    {
        final int count = (Runtime.getRuntime().availableProcessors() / 4);
        final int result = MathUtils.max(count, MIN_PLATFORM_THREADS);
        Litematica.LOGGER.info("Render Schematic calculated thread limit: [{}]", String.format("%02d/%02d", MIN_PLATFORM_THREADS, result));
        return result;
    }

    private int calculateDefaultSafeThreadCount()
    {
        final int result = this.getThreadCountSafe();
        this.useVirtual = result < 1;
        return MathUtils.clamp(result, MIN_PLATFORM_THREADS, MAX_PLATFORM_THREADS);
    }

    private SchematicRenderDaemonHandler()
    {
        this.threadCount = MathUtils.max(MAX_PLATFORM_THREADS, MIN_PLATFORM_THREADS);
        this.threadMap = new ConcurrentHashMap<>(this.threadCount, 0.9f, 1);
        this.lastTick = System.currentTimeMillis();
    }

    private synchronized void buildThreadMap()
    {
        // Only build when empty
        if (this.threadMap.isEmpty())
        {
            if (this.forceStop) { return; }
            this.lock.lock();

            try
            {
                final int count = this.getClampedThreadCount(this.threadCount);

                for (int i = 0; i < count; i++)
                {
                    final String name = count > 1 ? this.namePrefix + " " + (i + 1) : this.namePrefix;
                    this.threadMap.put(name, this.threadFactory(name, this.useVirtual, new SchematicRenderDaemonExecutor()));
                }
            }
            finally
            {
                this.lock.unlock();
            }
        }
    }

    @Override
    public String getName()
    {
        return this.namePrefix;
    }

    private int getDeferredCap()
    {
        return MAX_DEFERRED_CAP;
    }

    private int getClampedThreadCount(final int count)
    {
        return MathUtils.clamp(count, MIN_PLATFORM_THREADS, MAX_PLATFORM_THREADS);
    }

    private int getConfiguredThreadCount()
    {
//        int count = Configs.Generic.PLACEMENT_MANAGER_THREAD_COUNT.getIntegerValue();
        int count = 1;

        if (count < MIN_PLATFORM_THREADS)
        {
            count = MathUtils.max(this.calculateDefaultSafeThreadCount(), MIN_PLATFORM_THREADS);
        }

        return this.getClampedThreadCount(count);
    }

    public void resetThreadCount(ConfigInteger config, boolean noBuild)
    {
        int count = this.getConfiguredThreadCount();
//        final int lastCount = this.getClampedThreadCount(config.getLastIntegerValue());
        final int lastCount = this.getClampedThreadCount(1);

        if (count != lastCount || this.threadCount != count)
        {
            this.stop();
            this.lock.lock();

            try
            {
                if (this.useVirtual || count < MIN_PLATFORM_THREADS)
                {
                    count = MIN_PLATFORM_THREADS;
                }

//				Litematica.LOGGER.error("CPU Count: {} / Safe Count: {}", Runtime.getRuntime().availableProcessors(), this.calculateDefaultSafeThreadCount());
                Litematica.LOGGER.info("Resetting Render Schematic Thread count from config change [{} -> {}]", lastCount, count);

                synchronized (this.threadMap)
                {
                    this.threadMap.clear();
                }
            }
            finally
            {
                this.threadCount = this.getClampedThreadCount(count);
                this.lock.unlock();
                this.gc();
            }

            if (!noBuild)
            {
                this.buildThreadMap();
                this.start();
            }
        }
    }

    public void checkThreadCount(boolean noBuild)
    {
//		Litematica.LOGGER.error("checkThreadCount(): count: {} // SAFE: {} // configured: {}", this.threadCount, this.calculateDefaultSafeThreadCount(), this.getConfiguredThreadCount());
        if (this.threadCount != this.getConfiguredThreadCount())
        {
            // FIXME
            this.resetThreadCount(Configs.Generic.PLACEMENT_MANAGER_THREAD_COUNT, noBuild);
        }

        if (this.threadMap.isEmpty() && !noBuild)
        {
            this.gc();
            this.buildThreadMap();
        }
    }

    @Override
    public void start()
    {
        if (this.forceStop) { return; }
        Litematica.LOGGER.info("Starting [{}] Render Schematic Daemon threads", this.threadMap.size());
        Set<String> keys = this.threadMap.keySet();

        for (String key : keys)
        {
            ThreadExecutorPair<AbstractSchematicRenderTask> pair = this.threadMap.get(key);

            try
            {
                this.safeStart(pair);
            }
            catch (ConcurrentModificationException cme)
            {
                // Busy
            }
            catch (IllegalStateException is)
            {
                this.lock.lock();

                try
                {
                    // Terminated
                    pair = this.threadFactory(key, this.useVirtual, new SchematicRenderDaemonExecutor());
                    pair.thread().start();

                    synchronized (this.threadMap)
                    {
                        this.threadMap.replace(key, pair);
                    }
                }
                finally
                {
                    this.lock.unlock();
                }
            }
            catch (RuntimeException re)
            {
                // Already Running
            }
            catch (Exception ignored) {}
        }
    }

    @Override
    public void stop()
    {
        Litematica.LOGGER.info("Stopping [{}] Render Schematic Daemon threads", this.threadMap.size());
        Set<String> keys = this.threadMap.keySet();

        for (String key : keys)
        {
            ThreadExecutorPair<AbstractSchematicRenderTask> pair = this.threadMap.get(key);

            try
            {
                this.safeStop(pair);
            }
            catch (ConcurrentModificationException cme)
            {
                // Busy
                Litematica.LOGGER.warn("Thread [{}] is currently busy, and shouldn't be stopped", key);
            }
            catch (IllegalStateException is)
            {
                // Terminated already
            }
            catch (IllegalThreadStateException is)
            {
                // Never started
            }
            catch (Exception ignored) {}
        }
    }

    @Override
    public void reset()
    {
        this.clearAllTasks();
    }

    @Override
    public synchronized void addTask(AbstractSchematicRenderTask newTask)
    {
        if (this.checkIfTasksAreFull())
        {
            this.addDeferredTask(newTask);
            return;
        }

        final boolean empty = this.getTaskCount() == 0;

        switch (newTask)
        {
            case SchematicDaemonRenderTask st -> this.daemonQueue.offer(st);
            case SchematicVanillaRenderTask ut -> this.vanillaQueue.offer(ut);
            default -> throw new IllegalArgumentException("Unknown task type: " + newTask);
        }

        if (empty)
        {
            if (Reference.DEBUG_MODE)
            {
                Litematica.LOGGER.error("addTask: [EMPTY] Waking up threads...");
            }

            this.ensureThreadsAreAlive();
        }

        this.processing = true;
    }

    public synchronized void addDeferredTask(AbstractSchematicRenderTask task)
    {
        this.deferredQueue.offer(task);
    }

    @Override
    public synchronized AbstractSchematicRenderTask getNextTask()
    {
        return this.getNextDaemonTask();
    }

    public synchronized AbstractSchematicRenderTask getNextDaemonTask()
    {
        if (!this.daemonQueue.isEmpty())
        {
            return this.daemonQueue.poll();
        }

        return null;
    }

    public synchronized AbstractSchematicRenderTask getNextVanillaTask()
    {
        if (!this.vanillaQueue.isEmpty())
        {
            return this.vanillaQueue.poll();
        }

        return null;
    }

    protected synchronized int getTaskCount()
    {
        return this.daemonQueue.size() + this.vanillaQueue.size() + this.deferredQueue.size();
    }

    // Get any non-deferred tasks to be considered "active"
    protected synchronized boolean hasActiveTasks()
    {
        return !this.daemonQueue.isEmpty();
    }

    @Override
    public synchronized boolean hasTasks()
    {
        return !this.daemonQueue.isEmpty() && !this.vanillaQueue.isEmpty() || !this.deferredQueue.isEmpty();
    }

    @Override
    public long getTaskInterval()
    {
        return MathUtils.floor(TASK_INTERVAL * 1000L);
    }

    private boolean checkIfTasksAreFull()
    {
        final int threadCount = this.threadMap.size();
        final int total = this.daemonQueue.size();
        final int calc = MathUtils.clamp((threadCount / 2), 1, threadCount) * this.getDeferredCap();
        return total >= calc && total > 0;
    }

    protected boolean allDone()
    {
        if (this.daemonQueue.isEmpty() && this.vanillaQueue.isEmpty())
        {
            if (!this.deferredQueue.isEmpty())
            {
                this.fillDeferredTasks();
                return false;
            }

            return true;
        }

        return false;
    }

    private void fillDeferredTasks()
    {
        int cap = this.getDeferredCap();
        int total = 0;
        AbstractSchematicRenderTask task;

        while (total < cap && (task = this.deferredQueue.poll()) != null)
        {
            this.addTask(task);
            total++;
        }
    }

    public void drainRenderThreadQueue()
    {
        if (RenderSystem.isOnRenderThread())
        {
            while (this.hasAnyVanillaTasks())
            {
                AbstractSchematicRenderTask task = this.getNextVanillaTask();

                if (task != null)
                {
                    try
                    {
                        task.run();
                    }
                    catch (Exception e)
                    {
                        Litematica.LOGGER.error("drainRenderThreadQueue: Exception while running task [{}, {}]; {}", task.cx(), task.cz(), e.getLocalizedMessage());
                    }
                }
            }
        }
    }

    @Override
    public void onClientTick(Minecraft mc)
    {
        if (this.forceStop) { return; }
        long now = System.currentTimeMillis();
        if (this.lastTick > now) this.lastTick = now;

        // Scheduled maintenance tasks
        if ((now - this.lastTick) > this.getTaskInterval())
        {
            if (mc.level != null)
            {
                if (this.processing && this.allDone())
                {
                    Litematica.debugLog("ChunkRenderTaskHandler:  All tasks complete");
//                    LitematicaRenderer.getInstance().getWorldRenderer().markNeedsUpdate();
                    this.processing = false;
                }

                // Scheduled updates if we have tasks
                this.ensureThreadsAreAlive();
            }

            this.lastTick = now;
        }
    }

    private void ensureThreadsAreAlive()
    {
        if (this.forceStop) { return; }
        final int count = this.getTaskCount();

        if (count > 0)
        {
            this.checkThreadCount(false);
            Litematica.debugLog("ChunkRenderTaskHandler: {} tasks detected --> checking Thread states", count);
            Set<String> keySet = this.threadMap.keySet();

            for (String key : keySet)
            {
                ThreadExecutorPair<AbstractSchematicRenderTask> pair = this.threadMap.get(key);

                try
                {
                    this.safeStart(pair);
                }
                catch (IllegalStateException is)
                {
                    this.lock.lock();

                    try
                    {
                        // Terminated (Replace)
                        pair = this.threadFactory(key, this.useVirtual, new SchematicRenderDaemonExecutor());
                        pair.thread().start();

                        synchronized (this.threadMap)
                        {
                            this.threadMap.replace(key, pair);
                        }
                    }
                    finally
                    {
                        this.lock.unlock();
                    }
                }
                catch (RuntimeException ignored) {}
            }
        }
    }

    protected void removeDaemonTasksFor(int x, int z)
    {
        this.daemonQueue.removeIf(task -> task.cx() == x && task.cz() == z);
    }

    protected void removeVanillaTasksFor(int x, int z)
    {
        this.vanillaQueue.removeIf(task -> task.cx() == x && task.cz() == z);
    }

    protected void removeDeferredTasksFor(int x, int z)
    {
        this.deferredQueue.removeIf(task -> task.cx() == x && task.cz() == z);
    }

    public boolean hasAnyDaemonTasksFor(ChunkPos pos)
    {
        return this.hasAnyDaemonTasksFor(pos.x(), pos.z());
    }

    public synchronized boolean hasAnyDaemonTasksFor(int cx, int cz)
    {
        return this.daemonQueue.stream().anyMatch(task -> (task.cx() == cx && task.cz() == cz));
    }

    public boolean hasAnyVanillaTasksFor(ChunkPos pos)
    {
        return this.hasAnyVanillaTasksFor(pos.x(), pos.z());
    }

    public synchronized boolean hasAnyVanillaTasksFor(int cx, int cz)
    {
        return this.vanillaQueue.stream().anyMatch(task -> (task.cx() == cx && task.cz() == cz));
    }

    public synchronized boolean hasAnyDeferredTasksFor(int cx, int cz)
    {
        return this.deferredQueue.stream().anyMatch(task -> (task.cx() == cx && task.cz() == cz));
    }

    public synchronized boolean hasAnyTasksFor(int cx, int cz)
    {
        return this.hasAnyDaemonTasksFor(cx, cz) || this.hasAnyVanillaTasksFor(cx, cz) || this.hasAnyDeferredTasksFor(cx, cz);
    }

    public boolean hasAnyTasks()
    {
        return this.hasAnyDaemonTasks() || this.hasAnyVanillaTasks() || this.hasAnyDeferredTasks();
    }

    public boolean hasAnyDaemonTasks()
    {
        return !this.daemonQueue.isEmpty();
    }

    public boolean hasAnyVanillaTasks()
    {
        return !this.vanillaQueue.isEmpty();
    }

    public boolean hasAnyDeferredTasks()
    {
        return !this.deferredQueue.isEmpty();
    }

    public void removeAllTasksFor(int cx, int cz)
    {
        this.removeDaemonTasksFor(cx, cz);
        this.removeVanillaTasksFor(cx, cz);
        this.removeDeferredTasksFor(cx, cz);
    }

    protected void removeAllDaemonTasks()
    {
        synchronized (this.daemonQueue)
        {
            this.daemonQueue.clear();
        }
    }

    protected void removeAllVanillaTasks()
    {
        synchronized (this.vanillaQueue)
        {
            this.vanillaQueue.clear();
        }
    }

    protected void removeAllDeferredTasks()
    {
        synchronized (this.deferredQueue)
        {
            this.deferredQueue.clear();
        }
    }

    public void clearAllTasks()
    {
        this.removeAllDaemonTasks();
        this.removeAllVanillaTasks();
        this.removeAllDeferredTasks();
        this.processing = false;
    }

    public String getDebugString()
    {
        return String.format("T: %02d dQ: %03d vQ: %03d DF: %03d",
                             this.threadMap.size(),
                             this.daemonQueue.size(),
                             this.vanillaQueue.size(),
                             this.deferredQueue.size()
        );
    }

    @Override
    public void resetForceStop()
    {
        this.forceStop = false;
    }

    @Override
    public boolean isForceStop()
    {
        return this.forceStop;
    }

    @Override
    public void endAll()
    {
        this.forceStop = true;
        this.reset();
        this.stop();
        this.lock.lock();

        try
        {
            // Give the threads 50 ms to clean up.
            Thread.sleep(50L);

            synchronized (this.threadMap)
            {
                this.threadMap.clear();
            }
        }
        catch (InterruptedException e)
        {
            // NO-OP
        }
        finally
        {
            this.lock.unlock();
            this.gc();
        }
    }

    @Override
    public void close() throws Exception
    {
        this.endAll();
    }
}
