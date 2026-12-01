package ddingdong.ddingdongBE.analytics.support;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

public class ControllableExecutor implements Executor {

    public enum Mode { IMMEDIATE, HOLD, REJECT }

    private final List<Runnable> heldTasks = new ArrayList<>();
    private Mode mode = Mode.IMMEDIATE;
    private int submittedCount = 0;

    @Override
    public void execute(Runnable task) {
        Mode currentMode;
        synchronized (this) {
            currentMode = mode;
            submittedCount++;
            if (currentMode == Mode.HOLD) {
                heldTasks.add(task);
            }
        }
        if (currentMode == Mode.REJECT) {
            throw new RejectedExecutionException("거절");
        }
        if (currentMode == Mode.IMMEDIATE) {
            task.run();
        }
    }

    public synchronized void reset(Mode nextMode) {
        heldTasks.clear();
        submittedCount = 0;
        mode = nextMode;
    }

    public synchronized int getSubmittedCount() {
        return submittedCount;
    }

    public void runHeldTasksOnWorkerThread() {
        List<Runnable> tasks;
        synchronized (this) {
            tasks = List.copyOf(heldTasks);
            heldTasks.clear();
        }
        CompletableFuture.runAsync(() -> tasks.forEach(Runnable::run)).join();
    }
}
