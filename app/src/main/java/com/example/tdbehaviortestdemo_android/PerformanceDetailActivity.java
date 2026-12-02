package com.TrustDecision.TDBehaviorTestDemo;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Short-lived business detail page used to measure real Activity navigation callbacks. */
public class PerformanceDetailActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int padding = dp(24);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(padding, dp(48), padding, padding);
        root.setBackgroundColor(getColor(R.color.td_background));

        TextView eyebrow = new TextView(this);
        eyebrow.setText("SECURITY ACTIVITY");
        eyebrow.setTextColor(getColor(R.color.td_blue));
        eyebrow.setTextSize(12f);
        eyebrow.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(eyebrow);

        TextView title = new TextView(this);
        title.setText("Session verification");
        title.setTextColor(getColor(R.color.performance_navy));
        title.setTextSize(28f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = dp(12);
        root.addView(title, titleParams);

        TextView description = new TextView(this);
        description.setText("Reviewing account behavior and recent interaction signals.");
        description.setTextColor(getColor(R.color.td_muted));
        description.setTextSize(15f);
        description.setGravity(Gravity.START);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descriptionParams.topMargin = dp(10);
        root.addView(description, descriptionParams);

        for (int index = 1; index <= 6; index++) {
            TextView item = new TextView(this);
            item.setText(index + ".  Behavior signal validated");
            item.setTextColor(getColor(R.color.td_text));
            item.setTextSize(15f);
            item.setBackgroundResource(R.drawable.bg_performance_card);
            LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            itemParams.topMargin = dp(12);
            root.addView(item, itemParams);
        }
        setContentView(root);

        // Human-paced page dwell time; returning creates the paired foreground/background events.
        handler.postDelayed(this::finish, 700L);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
