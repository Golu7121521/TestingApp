package com.example.speedtester;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HistoryActivity extends Activity {

    private ListView listView;
    private TextView tvEmpty;
    private HistoryAdapter adapter;
    private HistoryDbHelper dbHelper;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService dbExecutor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        listView = findViewById(R.id.lvHistory);
        tvEmpty = findViewById(R.id.tvEmpty);
        Button btnBack = findViewById(R.id.btnBack);
        Button btnClear = findViewById(R.id.btnClearHistory);

        dbHelper = new HistoryDbHelper(this);
        adapter = new HistoryAdapter(this, new ArrayList<SpeedTestResult>());
        listView.setAdapter(adapter);
        listView.setEmptyView(tvEmpty);

        btnBack.setOnClickListener(v -> finish());
        btnClear.setOnClickListener(v -> confirmClear());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadHistory();
    }

    /** Reads the database on a background thread and updates the list on the main thread. */
    private void loadHistory() {
        dbExecutor.execute(() -> {
            final List<SpeedTestResult> rows = dbHelper.getAll();
            mainHandler.post(() -> {
                adapter.clear();
                adapter.addAll(rows);
                adapter.notifyDataSetChanged();
            });
        });
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.history_clear_title)
                .setMessage(R.string.history_clear_message)
                .setPositiveButton(R.string.dialog_clear, (d, w) -> clearHistory())
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void clearHistory() {
        dbExecutor.execute(() -> {
            dbHelper.clearAll();
            mainHandler.post(this::loadHistory);
        });
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        dbExecutor.execute(dbHelper::close);
        dbExecutor.shutdown();
        super.onDestroy();
    }
}
