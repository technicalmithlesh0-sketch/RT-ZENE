package com.example;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.data.PrefsManager;
import com.example.views.AimTrainerView;

import java.util.Locale;

/**
 * Standalone interactive Aim & Reflex Trainer activity.
 */
public class AimTrainerActivity extends ComponentActivity {

    private AimTrainerView aimTrainerView;
    private TextView tvTrainerTimer;
    private TextView tvTrainerMetrics;
    private TextView tvTrainerPrompt;
    private Button btnStartDrill;
    private Button btnDur15;
    private Button btnDur30;
    private Button btnDur60;

    private PrefsManager prefsManager;
    private int selectedDurationSec = 30;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_aim_trainer);

        prefsManager = new PrefsManager(this);

        View root = findViewById(R.id.trainerRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            int pad = Math.round(14 * getResources().getDisplayMetrics().density);
            v.setPadding(bars.left + pad, bars.top + pad, bars.right + pad, bars.bottom + pad);
            return insets;
        });

        aimTrainerView = findViewById(R.id.aimTrainerView);
        tvTrainerTimer = findViewById(R.id.tvTrainerTimer);
        tvTrainerMetrics = findViewById(R.id.tvTrainerMetrics);
        tvTrainerPrompt = findViewById(R.id.tvTrainerPrompt);
        btnStartDrill = findViewById(R.id.btnStartDrill);
        Button btnResetDrill = findViewById(R.id.btnResetDrill);
        Button btnTrainerClose = findViewById(R.id.btnTrainerClose);

        btnDur15 = findViewById(R.id.btnDur15);
        btnDur30 = findViewById(R.id.btnDur30);
        btnDur60 = findViewById(R.id.btnDur60);

        aimTrainerView.setDrillListener(new AimTrainerView.DrillListener() {
            @Override
            public void onDrillTick(
                    long remainingMs,
                    int hits,
                    int misses,
                    int accuracyPercent,
                    long avgReactionMs
            ) {
                tvTrainerTimer.setText(String.format(
                        Locale.US,
                        "TIME %.1fs",
                        remainingMs / 1000f
                ));
                tvTrainerMetrics.setText(String.format(
                        Locale.US,
                        "ACC %d%% | HITS %d | MISS %d | AVG %dms",
                        accuracyPercent,
                        hits,
                        misses,
                        avgReactionMs
                ));
            }

            @Override
            public void onDrillFinished(
                    int hits,
                    int misses,
                    int accuracyPercent,
                    long avgReactionMs
            ) {
                prefsManager.saveDrillStats(accuracyPercent, hits, avgReactionMs);
                btnStartDrill.setText(R.string.btn_start_drill);
                tvTrainerPrompt.setText(String.format(
                        Locale.US,
                        "DRILL COMPLETE\nACCURACY: %d%% | HITS: %d | AVG REACTION: %dms",
                        accuracyPercent,
                        hits,
                        avgReactionMs
                ));
                tvTrainerPrompt.setVisibility(View.VISIBLE);
            }
        });

        btnDur15.setOnClickListener(v -> selectDuration(15));
        btnDur30.setOnClickListener(v -> selectDuration(30));
        btnDur60.setOnClickListener(v -> selectDuration(60));

        btnStartDrill.setOnClickListener(v -> {
            tvTrainerPrompt.setVisibility(View.GONE);
            aimTrainerView.startDrill(selectedDurationSec);
            btnStartDrill.setText("RESTART DRILL");
        });

        btnResetDrill.setOnClickListener(v -> {
            aimTrainerView.resetDrill(selectedDurationSec);
            btnStartDrill.setText(R.string.btn_start_drill);
            tvTrainerPrompt.setText("TAP START DRILL TO BEGIN\nCALIBRATION TARGET PRACTICE");
            tvTrainerPrompt.setVisibility(View.VISIBLE);
        });

        btnTrainerClose.setOnClickListener(v -> finish());
        selectDuration(30);
    }

    private void selectDuration(int seconds) {
        if (aimTrainerView.isRunning()) {
            return;
        }
        selectedDurationSec = seconds;
        aimTrainerView.resetDrill(seconds);
        updateDurationButtons();
    }

    private void updateDurationButtons() {
        styleDurationButton(btnDur15, selectedDurationSec == 15);
        styleDurationButton(btnDur30, selectedDurationSec == 30);
        styleDurationButton(btnDur60, selectedDurationSec == 60);
    }

    private void styleDurationButton(Button button, boolean active) {
        button.setBackgroundResource(
                active ? R.drawable.bg_btn_crimson : R.drawable.bg_btn_cyan_outline
        );
        button.setTextColor(getColor(active ? R.color.white : R.color.cyber_cyan));
    }
}
