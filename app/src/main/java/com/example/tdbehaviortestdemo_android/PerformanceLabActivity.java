package com.TrustDecision.TDBehaviorTestDemo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.trustdecision.tdbehavior.TDBehavior;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * Commercial-style, self-contained performance lab. Every generated interaction uses the
 * normal View dispatch path so TDBehavior receives the same callbacks as it does in a client app.
 */
public class PerformanceLabActivity extends Activity {
    private static final int SECONDARY_REQUEST = 4101;
    private static final int SCENARIO_COUNT = 11;
    private static final String RESULT_FILE = "performance_result.json";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private JSONArray scenarios = new JSONArray();
    private PerformanceRecorder recorder;
    private TextView statusView;
    private TextView progressText;
    private TextView cpuValue;
    private TextView memoryValue;
    private TextView framesValue;
    private TextView collectValue;
    private TextView touchTarget;
    private ScrollView scrollTarget;
    private EditText accountInput;
    private EditText passwordInput;
    private ProgressBar progressBar;
    private Button runButton;
    private Button detailsButton;
    private Button backButton;
    private JSONObject latestResult;
    private boolean running;
    private int completedScenarios;
    private int secondaryRemaining;
    private PerformanceRecorder.Snapshot secondarySnapshot;
    private long suiteStartMs;
    private long suiteCpuStartMs;
    private int suiteStartPssKb;
    private long collectCallMs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_performance_lab);
        bindViews();
        populateScrollableFeed();
        configureActions();
        findViewById(android.R.id.content).setFocusableInTouchMode(true);
        findViewById(android.R.id.content).requestFocus();
        if (getIntent().getBooleanExtra("autorun", false)) {
            handler.postDelayed(this::runSuite, 1200L);
        }
    }

    private void bindViews() {
        statusView = findViewById(R.id.performance_status_text);
        progressText = findViewById(R.id.performance_progress_text);
        cpuValue = findViewById(R.id.performance_cpu_value);
        memoryValue = findViewById(R.id.performance_memory_value);
        framesValue = findViewById(R.id.performance_frames_value);
        collectValue = findViewById(R.id.performance_collect_value);
        touchTarget = findViewById(R.id.performance_touch_target);
        scrollTarget = findViewById(R.id.performance_scroll_view);
        accountInput = findViewById(R.id.performance_account_input);
        passwordInput = findViewById(R.id.performance_password_input);
        progressBar = findViewById(R.id.performance_progress);
        runButton = findViewById(R.id.performance_run_button);
        detailsButton = findViewById(R.id.performance_details_button);
        backButton = findViewById(R.id.performance_back_button);
    }

    private void populateScrollableFeed() {
        LinearLayout content = findViewById(R.id.performance_scroll_content);
        for (int index = 1; index <= 80; index++) {
            TextView row = new TextView(this);
            row.setText(String.format(Locale.US, "Behavior activity %02d", index));
            row.setTextSize(14f);
            row.setTextColor(getColor(R.color.td_text));
            row.setPadding(dp(14), dp(11), dp(14), dp(11));
            row.setBackgroundColor((index & 1) == 0
                    ? Color.WHITE : getColor(R.color.td_background));
            content.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private void configureActions() {
        backButton.setOnClickListener(view -> finish());
        runButton.setOnClickListener(view -> runSuite());
        detailsButton.setOnClickListener(view -> showDetailedResult());
    }

    private void runSuite() {
        if (running) return;
        running = true;
        completedScenarios = 0;
        scenarios = new JSONArray();
        latestResult = null;
        collectCallMs = 0L;
        accountInput.setText("");
        passwordInput.setText("");
        progressBar.setProgress(0);
        progressText.setText("0 / " + SCENARIO_COUNT + " scenarios");
        cpuValue.setText("—");
        memoryValue.setText("—");
        framesValue.setText("—");
        collectValue.setText("—");
        runButton.setEnabled(false);
        runButton.setText(R.string.performance_running);
        detailsButton.setEnabled(false);
        backButton.setEnabled(false);

        if (recorder != null) recorder.stopFrames();
        recorder = new PerformanceRecorder(this);
        recorder.startFrames();
        suiteStartMs = SystemClock.elapsedRealtime();
        suiteCpuStartMs = android.os.Process.getElapsedCpuTime();
        suiteStartPssKb = recorder.currentPssKb();
        updateStatus("1/11 · Sensors and idle workload");
        runTimed("idle_and_sensors", 5000L, this::runTapScenario);
    }

    private void runTapScenario() {
        updateStatus("2/11 · Human-paced touch events");
        PerformanceRecorder.Snapshot snapshot = recorder.begin("tap_16_human");
        repeatHumanTap(0, 16, () -> finishScenario(snapshot, this::runScrollScenario));
    }

    private void runScrollScenario() {
        updateStatus("3/11 · Scroll and swipe gestures");
        PerformanceRecorder.Snapshot snapshot = recorder.begin("scroll_swipe_6_human");
        float x = Math.max(1f, scrollTarget.getWidth() / 2f);
        repeatHumanSwipe(scrollTarget, 0, 6, x, scrollTarget.getHeight() * 0.82f,
                x, scrollTarget.getHeight() * 0.18f, 650L,
                () -> finishScenario(snapshot, this::runEdgeScenario));
    }

    private void runEdgeScenario() {
        updateStatus("4/11 · Screen-edge pan gestures");
        PerformanceRecorder.Snapshot snapshot = recorder.begin("screen_edge_pan_3_human");
        View root = findViewById(android.R.id.content);
        repeatHumanSwipe(root, 0, 3, 1f, root.getHeight() / 2f,
                root.getWidth() * 0.72f, root.getHeight() / 2f, 850L,
                () -> finishScenario(snapshot, this::runPinchScenario));
    }

    private void runPinchScenario() {
        updateStatus("5/11 · Multi-touch scale gestures");
        PerformanceRecorder.Snapshot snapshot = recorder.begin("pinch_scale_3_human");
        repeatHumanPinch(0, 3, () -> finishScenario(snapshot, this::runInputScenario));
    }

    private void runInputScenario() {
        updateStatus("6/11 · Rhythm text input");
        accountInput.requestFocus();
        PerformanceRecorder.Snapshot snapshot = recorder.begin("text_input_32_human");
        String alphabet = "TrustDecisionBehaviorPerformance2026";
        repeatHumanAction(0, 32,
                index -> accountInput.append(String.valueOf(
                        alphabet.charAt(index % alphabet.length()))),
                new long[]{145L, 190L, 125L, 230L, 165L, 280L},
                () -> finishScenario(snapshot, this::runFocusScenario));
    }

    private void runFocusScenario() {
        updateStatus("7/11 · Input focus switching");
        PerformanceRecorder.Snapshot snapshot = recorder.begin("focus_switch_6_human");
        repeatHumanAction(0, 6, index -> {
            if ((index & 1) == 0) accountInput.requestFocus();
            else passwordInput.requestFocus();
        }, new long[]{520L, 780L, 640L},
                () -> finishScenario(snapshot, this::runDialogScenario));
    }

    private void runDialogScenario() {
        updateStatus("8/11 · Dialog lifecycle");
        PerformanceRecorder.Snapshot snapshot = recorder.begin("dialog_3_human");
        repeatDialog(3, () -> finishScenario(snapshot, this::runActivityScenario));
    }

    private void runActivityScenario() {
        updateStatus("9/11 · Screen navigation");
        secondarySnapshot = recorder.begin("activity_switch_4_human");
        secondaryRemaining = 4;
        launchSecondary();
    }

    private void launchSecondary() {
        startActivityForResult(
                new Intent(this, PerformanceDetailActivity.class), SECONDARY_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != SECONDARY_REQUEST || !running) return;
        secondaryRemaining--;
        if (secondaryRemaining > 0) {
            handler.postDelayed(this::launchSecondary, 550L);
        } else {
            finishScenario(secondarySnapshot, this::runOrientationScenario);
        }
    }

    private void runOrientationScenario() {
        updateStatus("10/11 · Orientation changes");
        PerformanceRecorder.Snapshot snapshot = recorder.begin("orientation_switch_2_human");
        repeatAsync(2, 1200L,
                index -> setRequestedOrientation((index & 1) == 0
                        ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
                () -> finishScenario(snapshot, this::runCollectScenario));
    }

    private void runCollectScenario() {
        updateStatus("11/11 · Metric processing and encryption");
        PerformanceRecorder.Snapshot snapshot = recorder.begin("collect_sync");
        long start = SystemClock.elapsedRealtime();
        String code = "";
        String error = "";
        try {
            Map<String, String> result = TDBehavior.collect();
            code = String.valueOf(result.get("code"));
        } catch (Throwable throwable) {
            error = throwable.getClass().getSimpleName() + ": " + throwable.getMessage();
        }
        collectCallMs = SystemClock.elapsedRealtime() - start;
        String finalCode = code;
        String finalError = error;
        handler.postDelayed(() -> {
            try {
                JSONObject result = recorder.end(snapshot);
                result.put("call_ms", collectCallMs);
                result.put("code", finalCode);
                result.put("error", finalError);
                scenarios.put(result);
                markScenarioComplete();
                finishSuite();
            } catch (Exception exception) {
                failSuite(exception);
            }
        }, 600L);
    }

    private void runTimed(String name, long durationMs, Runnable next) {
        PerformanceRecorder.Snapshot snapshot = recorder.begin(name);
        handler.postDelayed(() -> finishScenario(snapshot, next), durationMs);
    }

    private void finishScenario(PerformanceRecorder.Snapshot snapshot, Runnable next) {
        if (!running || isFinishing() || isDestroyed()) return;
        try {
            scenarios.put(recorder.end(snapshot));
            markScenarioComplete();
            handler.postDelayed(next, 120L);
        } catch (Exception exception) {
            failSuite(exception);
        }
    }

    private void markScenarioComplete() {
        completedScenarios++;
        progressBar.setProgress(completedScenarios);
        progressText.setText(completedScenarios + " / " + SCENARIO_COUNT + " scenarios");
    }

    private void finishSuite() {
        try {
            recorder.stopFrames();
            int endPssKb = recorder.currentPssKb();
            JSONObject overall = recorder.overall();
            JSONObject result = new JSONObject();
            result.put("sdk_version", TDBehavior.getSdkVersion());
            result.put("suite_wall_ms", SystemClock.elapsedRealtime() - suiteStartMs);
            result.put("suite_cpu_ms",
                    android.os.Process.getElapsedCpuTime() - suiteCpuStartMs);
            result.put("pss_start_kb", suiteStartPssKb);
            result.put("pss_end_kb", endPssKb);
            result.put("pss_delta_kb", endPssKb - suiteStartPssKb);
            result.put("device", android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL);
            result.put("android", android.os.Build.VERSION.RELEASE
                    + " (API " + android.os.Build.VERSION.SDK_INT + ")");
            result.put("overall", overall);
            result.put("scenarios", scenarios);
            File output = new File(getFilesDir(), RESULT_FILE);
            try (FileOutputStream stream = new FileOutputStream(output, false)) {
                stream.write(result.toString(2).getBytes(StandardCharsets.UTF_8));
            }
            latestResult = result;
            cpuValue.setText(result.getLong("suite_cpu_ms") + " ms");
            double memoryMb = result.getInt("pss_delta_kb") / 1024.0;
            memoryValue.setText(String.format(Locale.US, "%+.2f MB", memoryMb));
            framesValue.setText(overall.getInt("jank_32ms") + " frames");
            collectValue.setText(collectCallMs + " ms");
            updateStatus("Completed · all behavior collectors exercised");
            detailsButton.setEnabled(true);
            runButton.setEnabled(true);
            runButton.setText("Run Again");
            backButton.setEnabled(true);
            running = false;
        } catch (Exception exception) {
            failSuite(exception);
        }
    }

    private void failSuite(Throwable throwable) {
        running = false;
        if (recorder != null) recorder.stopFrames();
        updateStatus("Test failed · " + throwable.getClass().getSimpleName());
        runButton.setEnabled(true);
        runButton.setText(R.string.performance_run);
        backButton.setEnabled(true);
        new AlertDialog.Builder(this)
                .setTitle("Unable to complete performance test")
                .setMessage(String.valueOf(throwable.getMessage()))
                .setPositiveButton(R.string.confirm, null)
                .show();
    }

    private void showDetailedResult() {
        if (latestResult == null) return;
        TextView content = new TextView(this);
        try {
            content.setText(latestResult.toString(2));
        } catch (Exception ignored) {
            content.setText(latestResult.toString());
        }
        content.setTextColor(getColor(R.color.td_text));
        content.setTextSize(12f);
        content.setTypeface(android.graphics.Typeface.MONOSPACE);
        content.setTextIsSelectable(true);
        content.setPadding(dp(18), dp(12), dp(18), dp(12));
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(content);
        new AlertDialog.Builder(this)
                .setTitle(R.string.performance_result_title)
                .setView(scrollView)
                .setPositiveButton(R.string.done, null)
                .show();
    }

    private void updateStatus(String status) {
        statusView.setText(status);
    }

    private void repeatDialog(int remaining, Runnable done) {
        if (remaining <= 0) {
            done.run();
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Account security review")
                .setMessage("Verifying this session and its interaction pattern.")
                .setPositiveButton(R.string.confirm, null)
                .create();
        dialog.setOnShowListener(ignored -> handler.postDelayed(() -> {
            if (dialog.isShowing()) dialog.dismiss();
            handler.postDelayed(() -> repeatDialog(remaining - 1, done), 500L);
        }, 650L));
        dialog.show();
    }

    private void repeatHumanTap(int index, int count, Runnable done) {
        if (index >= count) {
            done.run();
            return;
        }
        long down = SystemClock.uptimeMillis();
        float x = Math.max(1f, touchTarget.getWidth() * 0.35f + index % 5);
        float y = Math.max(1f, touchTarget.getHeight() * 0.5f);
        dispatchSingle(touchTarget, down, down, MotionEvent.ACTION_DOWN, x, y);
        long pressDuration = new long[]{72L, 96L, 84L, 118L}[index % 4];
        handler.postDelayed(() -> {
            dispatchSingle(touchTarget, down, SystemClock.uptimeMillis(),
                    MotionEvent.ACTION_UP, x, y);
            long thinkTime = new long[]{360L, 520L, 410L, 680L, 455L}[index % 5];
            handler.postDelayed(() -> repeatHumanTap(index + 1, count, done), thinkTime);
        }, pressDuration);
    }

    private void repeatHumanSwipe(View target, int index, int count,
                                  float startX, float startY, float endX, float endY,
                                  long thinkTime, Runnable done) {
        if (index >= count) {
            done.run();
            return;
        }
        long down = SystemClock.uptimeMillis();
        dispatchSingle(target, down, down, MotionEvent.ACTION_DOWN, startX, startY);
        dispatchHumanSwipeMove(target, index, count, 1, 12, down,
                startX, startY, endX, endY, thinkTime, done);
    }

    private void dispatchHumanSwipeMove(View target, int gestureIndex, int gestureCount,
                                        int moveIndex, int moveCount, long down,
                                        float startX, float startY, float endX, float endY,
                                        long thinkTime, Runnable done) {
        if (moveIndex > moveCount) {
            dispatchSingle(target, down, SystemClock.uptimeMillis(),
                    MotionEvent.ACTION_UP, endX, endY);
            handler.postDelayed(() -> repeatHumanSwipe(target, gestureIndex + 1,
                    gestureCount, startX, startY, endX, endY, thinkTime, done), thinkTime);
            return;
        }
        float progress = moveIndex / (float) moveCount;
        dispatchSingle(target, down, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE,
                startX + (endX - startX) * progress,
                startY + (endY - startY) * progress);
        handler.postDelayed(() -> dispatchHumanSwipeMove(target, gestureIndex, gestureCount,
                moveIndex + 1, moveCount, down, startX, startY, endX, endY,
                thinkTime, done), 24L);
    }

    private void repeatHumanPinch(int index, int count, Runnable done) {
        if (index >= count) {
            done.run();
            return;
        }
        long down = SystemClock.uptimeMillis();
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[2];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[2];
        for (int pointer = 0; pointer < 2; pointer++) {
            properties[pointer] = new MotionEvent.PointerProperties();
            properties[pointer].id = pointer;
            properties[pointer].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[pointer] = new MotionEvent.PointerCoords();
            coords[pointer].pressure = 1f;
            coords[pointer].size = 1f;
        }
        float centerX = touchTarget.getWidth() / 2f;
        float centerY = touchTarget.getHeight() / 2f;
        coords[0].x = centerX - dp(30);
        coords[0].y = centerY;
        MotionEvent firstDown = MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, 1,
                properties, coords, 0, 0, 1f, 1f, 0, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0);
        touchTarget.dispatchTouchEvent(firstDown);
        firstDown.recycle();
        coords[1].x = centerX + dp(30);
        coords[1].y = centerY;
        dispatchMulti(touchTarget, down, down + 4,
                MotionEvent.ACTION_POINTER_DOWN
                        | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), properties, coords);
        dispatchHumanPinchMove(index, count, 1, down, centerX, properties, coords, done);
    }

    private void dispatchHumanPinchMove(int gestureIndex, int gestureCount, int moveIndex,
                                        long down, float centerX,
                                        MotionEvent.PointerProperties[] properties,
                                        MotionEvent.PointerCoords[] coords, Runnable done) {
        if (moveIndex > 8) {
            dispatchMulti(touchTarget, down, SystemClock.uptimeMillis(),
                    MotionEvent.ACTION_POINTER_UP
                            | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), properties, coords);
            dispatchSingle(touchTarget, down, SystemClock.uptimeMillis(),
                    MotionEvent.ACTION_UP, coords[0].x, coords[0].y);
            handler.postDelayed(() -> repeatHumanPinch(
                    gestureIndex + 1, gestureCount, done), 850L);
            return;
        }
        coords[0].x = centerX - dp(30 + moveIndex * 5);
        coords[1].x = centerX + dp(30 + moveIndex * 5);
        dispatchMulti(touchTarget, down, SystemClock.uptimeMillis(),
                MotionEvent.ACTION_MOVE, properties, coords);
        handler.postDelayed(() -> dispatchHumanPinchMove(gestureIndex, gestureCount,
                moveIndex + 1, down, centerX, properties, coords, done), 32L);
    }

    private void repeatHumanAction(int index, int count, IndexedAction action,
                                   long[] delays, Runnable done) {
        if (index >= count) {
            done.run();
            return;
        }
        action.run(index);
        handler.postDelayed(() -> repeatHumanAction(index + 1, count, action, delays, done),
                delays[index % delays.length]);
    }

    private void repeatAsync(int count, long delayMs, IndexedAction action, Runnable done) {
        int[] index = {0};
        Runnable runner = new Runnable() {
            @Override
            public void run() {
                if (!running) return;
                if (index[0] >= count) {
                    done.run();
                    return;
                }
                action.run(index[0]++);
                handler.postDelayed(this, delayMs);
            }
        };
        runner.run();
    }

    private static void dispatchSingle(View target, long down, long time,
                                       int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(down, time, action, x, y, 0);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        target.dispatchTouchEvent(event);
        event.recycle();
    }

    private static void dispatchMulti(View target, long down, long time, int action,
                                      MotionEvent.PointerProperties[] properties,
                                      MotionEvent.PointerCoords[] coords) {
        MotionEvent event = MotionEvent.obtain(down, time, action, 2, properties, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        target.dispatchTouchEvent(event);
        event.recycle();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (recorder != null) recorder.stopFrames();
        super.onDestroy();
    }

    private interface IndexedAction {
        void run(int index);
    }
}
