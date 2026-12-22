package com.roottrace.checker;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Strictly read-only file explorer.
 * In standard mode, lists Java-accessible paths.
 * In Root mode, uses read-only `su -c ls` and `su -c head` to expand visibility into protected paths.
 */
public class ExplorerActivity extends AppCompatActivity {

    static class Entry {
        final String name;
        final String fullPath;
        final boolean isDir;

        Entry(String name, String fullPath, boolean isDir) {
            this.name = name;
            this.fullPath = fullPath;
            this.isDir = isDir;
        }
    }

    private String currentPath = "/";
    private boolean rootMode = false;
    private ThemeConfig themeConfig;

    private TextView tvCurrentPath;
    private TextView tvEmpty;
    private MaterialSwitch switchRoot;
    private EntryAdapter adapter;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_explorer);

        themeConfig = ThemeConfig.load(this);
        LinearLayout root = findViewById(R.id.explorerRoot);
        MaterialCardView banner = findViewById(R.id.cardExplorerBanner);
        TextView tvTitle = findViewById(R.id.tvExplorerTitle);
        TextView tvBanner = findViewById(R.id.tvExplorerBanner);
        root.setBackgroundColor(themeConfig.bgColor);
        tvTitle.setTextColor(themeConfig.textPrimaryColor);
        tvBanner.setTextColor(themeConfig.textPrimaryColor);
        banner.setCardBackgroundColor(themeConfig.disclaimerBgColor);
        if (themeConfig.mode == ThemeConfig.MODE_MATERIAL_YOU) {
            banner.setStrokeWidth(0);
        } else {
            banner.setStrokeColor(themeConfig.accentColor);
            banner.setStrokeWidth(2);
        }
        Window w = getWindow();
        if (w != null) {
            w.setStatusBarColor(themeConfig.bgColor);
            w.setNavigationBarColor(themeConfig.bgColor);
        }

        tvCurrentPath = findViewById(R.id.tvCurrentPath);
        tvCurrentPath.setTextColor(themeConfig.textPrimaryColor);
        tvEmpty = findViewById(R.id.tvExplorerEmpty);
        switchRoot = findViewById(R.id.switchExplorerRoot);
        switchRoot.setTextColor(themeConfig.accentColor);

        RecyclerView rv = findViewById(R.id.rvExplorer);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new EntryAdapter();
        rv.setAdapter(adapter);

        switchRoot.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                executor.execute(() -> {
                    String idOut = RootTraceInspector.runSuCommand("id");
                    boolean ok = idOut.contains("uid=0");
                    runOnUiThread(() -> {
                        if (ok) {
                            rootMode = true;
                            loadDirectory(currentPath);
                        } else {
                            rootMode = false;
                            switchRoot.setChecked(false);
                            Toast.makeText(this, R.string.explorer_root_denied, Toast.LENGTH_SHORT).show();
                        }
                    });
                });
            } else {
                rootMode = false;
                loadDirectory(currentPath);
            }
        });

        findViewById(R.id.btnExplorerUp).setOnClickListener(v -> navigateUp());
        findViewById(R.id.btnJumpRoot).setOnClickListener(v -> loadDirectory("/"));
        findViewById(R.id.btnJumpSystem).setOnClickListener(v -> loadDirectory("/system"));
        findViewById(R.id.btnJumpAdb).setOnClickListener(v -> loadDirectory("/data/adb"));
        findViewById(R.id.btnJumpTmp).setOnClickListener(v -> loadDirectory("/data/local/tmp"));
        findViewById(R.id.btnJumpProc).setOnClickListener(v -> loadDirectory("/proc"));

        loadDirectory(currentPath);
    }

    private void navigateUp() {
        if ("/".equals(currentPath)) return;
        File parent = new File(currentPath).getParentFile();
        loadDirectory(parent != null ? parent.getAbsolutePath() : "/");
    }

    private void loadDirectory(String path) {
        currentPath = path;
        tvCurrentPath.setText(path);
        executor.execute(() -> {
            List<Entry> entries = rootMode ? listWithRoot(path) : listStandard(path);
            runOnUiThread(() -> {
                adapter.submit(entries);
                tvEmpty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private List<Entry> listStandard(String path) {
        List<Entry> list = new ArrayList<>();
        File dir = new File(path);
        File[] files = dir.listFiles();
        if (files != null) {
            Arrays.sort(files, (a, b) -> {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            });
            for (File f : files) {
                list.add(new Entry(f.getName(), f.getAbsolutePath(), f.isDirectory()));
            }
        }
        return list;
    }

    private List<Entry> listWithRoot(String path) {
        List<Entry> dirs = new ArrayList<>();
        List<Entry> files = new ArrayList<>();
        String escaped = path.replace("\"", "\\\"");
        String out = RootTraceInspector.runSuCommand("ls -1Ap \"" + escaped + "\" 2>/dev/null");
        if (!out.isEmpty()) {
            for (String line : out.split("\n")) {
                String name = line.trim();
                if (name.isEmpty()) continue;
                boolean isDir = name.endsWith("/");
                String cleanName = isDir ? name.substring(0, name.length() - 1) : name;
                String full = "/".equals(path) ? "/" + cleanName : path + "/" + cleanName;
                Entry e = new Entry(cleanName, full, isDir);
                if (isDir) dirs.add(e);
                else files.add(e);
            }
        }
        Collections.sort(dirs, (a, b) -> a.name.compareToIgnoreCase(b.name));
        Collections.sort(files, (a, b) -> a.name.compareToIgnoreCase(b.name));
        dirs.addAll(files);
        return dirs;
    }

    private void previewFile(Entry entry) {
        executor.execute(() -> {
            String content;
            if (rootMode) {
                String escaped = entry.fullPath.replace("\"", "\\\"");
                content = RootTraceInspector.runSuCommand("head -c 16384 \"" + escaped + "\" 2>/dev/null");
            } else {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new FileReader(entry.fullPath))) {
                    char[] buf = new char[4096];
                    int read = r.read(buf);
                    if (read > 0) sb.append(buf, 0, read);
                } catch (Exception ignored) {
                }
                content = sb.toString();
            }
            String finalContent = content.isEmpty() ? getString(R.string.explorer_file_unreadable) : content;
            runOnUiThread(() -> new MaterialAlertDialogBuilder(this)
                    .setTitle(entry.name)
                    .setMessage(finalContent)
                    .setPositiveButton(R.string.explorer_close, null)
                    .show());
        });
    }

    class EntryAdapter extends RecyclerView.Adapter<EntryAdapter.VH> {
        private final List<Entry> items = new ArrayList<>();

        void submit(List<Entry> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_explorer_entry, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            Entry e = items.get(pos);
            h.tvType.setText(e.isDir ? "[DIR]" : "[FILE]");
            h.tvType.setTextColor(e.isDir ? themeConfig.accentColor : themeConfig.secondaryAccentColor);
            h.tvName.setText(e.name);
            h.tvName.setTextColor(themeConfig.textPrimaryColor);
            h.card.setCardBackgroundColor(themeConfig.cardColor);
            if (themeConfig.mode == ThemeConfig.MODE_MATERIAL_YOU) {
                h.card.setStrokeWidth(0);
            } else {
                h.card.setStrokeWidth(2);
                h.card.setStrokeColor(themeConfig.strokeColor);
            }
            h.itemView.setOnClickListener(v -> {
                if (e.isDir) loadDirectory(e.fullPath);
                else previewFile(e);
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final MaterialCardView card;
            final TextView tvType;
            final TextView tvName;

            VH(@NonNull View v) {
                super(v);
                card = (MaterialCardView) v;
                tvType = v.findViewById(R.id.tvEntryType);
                tvName = v.findViewById(R.id.tvEntryName);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
