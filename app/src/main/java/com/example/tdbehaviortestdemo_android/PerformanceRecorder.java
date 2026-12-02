package com.TrustDecision.TDBehaviorTestDemo;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Debug;
import android.os.Process;
import android.os.SystemClock;
import android.view.Choreographer;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Records process CPU, app memory and frame intervals without requiring profiler APIs. */
final class PerformanceRecorder implements Choreographer.FrameCallback {
    private final Context context;
    private final List<Double> frameIntervalsMs = new ArrayList<>();
    private boolean running;
    private long lastFrameNanos;

    PerformanceRecorder(Context context) {
        this.context = context.getApplicationContext();
    }

    void startFrames() {
        if (running) return;
        running = true;
        lastFrameNanos = 0L;
        Choreographer.getInstance().postFrameCallback(this);
    }

    void stopFrames() {
        running = false;
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!running) return;
        if (lastFrameNanos != 0L) {
            frameIntervalsMs.add((frameTimeNanos - lastFrameNanos) / 1_000_000.0);
        }
        lastFrameNanos = frameTimeNanos;
        Choreographer.getInstance().postFrameCallback(this);
    }

    Snapshot begin(String name) {
        return new Snapshot(name, SystemClock.elapsedRealtime(), Process.getElapsedCpuTime(),
                currentPssKb(), gcCount(), frameIntervalsMs.size());
    }

    JSONObject end(Snapshot snapshot) throws Exception {
        int endFrame = frameIntervalsMs.size();
        List<Double> frames = new ArrayList<>();
        for (int index = snapshot.frameStart;
             index < endFrame && index < frameIntervalsMs.size(); index++) {
            frames.add(frameIntervalsMs.get(index));
        }
        Collections.sort(frames);
        JSONObject result = new JSONObject();
        result.put("name", snapshot.name);
        result.put("wall_ms", SystemClock.elapsedRealtime() - snapshot.wallStart);
        result.put("cpu_ms", Process.getElapsedCpuTime() - snapshot.cpuStart);
        result.put("pss_start_kb", snapshot.pssStartKb);
        result.put("pss_end_kb", currentPssKb());
        result.put("gc_delta", Math.max(0L, gcCount() - snapshot.gcStart));
        appendFrameMetrics(result, frames);
        return result;
    }

    JSONObject overall() throws Exception {
        List<Double> frames = new ArrayList<>(frameIntervalsMs);
        Collections.sort(frames);
        JSONObject result = new JSONObject();
        appendFrameMetrics(result, frames);
        result.put("pss_kb", currentPssKb());
        result.put("java_heap_kb",
                (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1024L);
        result.put("native_heap_kb", Debug.getNativeHeapAllocatedSize() / 1024L);
        return result;
    }

    int currentPssKb() {
        ActivityManager manager =
                (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return 0;
        Debug.MemoryInfo[] infos = manager.getProcessMemoryInfo(new int[]{Process.myPid()});
        return infos.length == 0 ? 0 : infos[0].getTotalPss();
    }

    private static void appendFrameMetrics(JSONObject target, List<Double> frames) throws Exception {
        target.put("frames", frames.size());
        target.put("jank_24ms", countAbove(frames, 24.0));
        target.put("jank_32ms", countAbove(frames, 32.0));
        target.put("frozen_700ms", countAbove(frames, 700.0));
        target.put("p50_ms", percentile(frames, 0.50));
        target.put("p90_ms", percentile(frames, 0.90));
        target.put("p95_ms", percentile(frames, 0.95));
        target.put("p99_ms", percentile(frames, 0.99));
        target.put("max_frame_ms", frames.isEmpty() ? 0.0 : frames.get(frames.size() - 1));
    }

    private static long gcCount() {
        try {
            String value = Debug.getRuntimeStat("art.gc.gc-count");
            return value == null ? 0L : Long.parseLong(value);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static int countAbove(List<Double> values, double threshold) {
        int count = 0;
        for (double value : values) if (value > threshold) count++;
        return count;
    }

    private static double percentile(List<Double> values, double percentile) {
        if (values.isEmpty()) return 0.0;
        int index = (int) Math.ceil(percentile * values.size()) - 1;
        return values.get(Math.max(0, Math.min(values.size() - 1, index)));
    }

    static final class Snapshot {
        final String name;
        final long wallStart;
        final long cpuStart;
        final int pssStartKb;
        final long gcStart;
        final int frameStart;

        Snapshot(String name, long wallStart, long cpuStart, int pssStartKb,
                 long gcStart, int frameStart) {
            this.name = name;
            this.wallStart = wallStart;
            this.cpuStart = cpuStart;
            this.pssStartKb = pssStartKb;
            this.gcStart = gcStart;
            this.frameStart = frameStart;
        }
    }
}
