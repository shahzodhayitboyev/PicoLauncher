package git.artdeell.mojo.mods;

import android.graphics.*;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import org.json.JSONObject;
import java.io.*;
import java.net.URL;
import java.net.URLConnection;
import java.util.*;
import java.util.concurrent.*;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;

class ModsAdapter extends RecyclerView.Adapter<ModsAdapter.Holder> {
    interface Actions { void install(String id); void cancel(String id); void uninstall(String id, String title); void toggle(File f); void delete(File f); boolean installed(String id); }
    static final Map<String, Download> PROGRESS = new ConcurrentHashMap<>();
    static final Set<String> CANCELLED = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final LruCache<String, Bitmap> ICONS = new LruCache<>(60);
    private static final ExecutorService ICON_POOL = Executors.newFixedThreadPool(3);
    /** JSONObject in the catalog tab, File in "my mods" */
    final List<Object> items = new ArrayList<>();
    private final Actions actions;
    ModsAdapter(Actions actions) { this.actions = actions; }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView icon; final TextView name, info, progressText; final ProgressBar bar; final Button main, delete;
        Holder(View v) {
            super(v);
            icon = v.findViewById(R.id.mod_card_icon); name = v.findViewById(R.id.mod_card_name);
            info = v.findViewById(R.id.mod_card_info); main = v.findViewById(R.id.mod_card_action);
            delete = v.findViewById(R.id.mod_card_delete);
            bar = v.findViewById(R.id.mod_card_progress);
            progressText = v.findViewById(R.id.mod_card_progress_text);
        }
    }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_pico_mod, parent, false));
    }
    @Override public int getItemCount() { return items.size(); }

    private static final Object PROGRESS_ONLY = new Object();

    /** Redraws the progress of one card without reloading the rest of the list. */
    void progressChanged(String id) {
        for (int i = 0; i < items.size(); i++)
            if (items.get(i) instanceof JSONObject && id.equals(((JSONObject) items.get(i)).optString("project_id")))
                notifyItemChanged(i, PROGRESS_ONLY);
    }

    @Override public void onBindViewHolder(@NonNull Holder h, int position, @NonNull List<Object> payloads) {
        if (!payloads.isEmpty() && items.get(position) instanceof JSONObject) {
            String id = ((JSONObject) items.get(position)).optString("project_id");
            Download d = PROGRESS.get(id);
            if (d != null) { showDownload(h, d, id); return; }
        }
        onBindViewHolder(h, position);
    }

    private void showDownload(Holder h, Download d, String id) {
        boolean cancelling = CANCELLED.contains(id);
        h.info.setMaxLines(1);
        h.bar.setVisibility(View.VISIBLE);
        h.progressText.setVisibility(View.VISIBLE);
        h.bar.setIndeterminate(d.percent < 0 || cancelling);
        if (d.percent >= 0) h.bar.setProgress(d.percent);
        h.progressText.setText(cancelling ? "Bekor qilinmoqda…" : d.text);
        h.main.setText("✕ Bekor qilish");
        h.main.setEnabled(!cancelling);
        h.main.setOnClickListener(v -> actions.cancel(id));
        h.delete.setVisibility(View.GONE);
    }

    @Override public void onBindViewHolder(@NonNull Holder h, int position) {
        // Cards are reused, so the download views start hidden
        h.info.setMaxLines(3);
        h.bar.setVisibility(View.GONE);
        h.progressText.setVisibility(View.GONE);
        Object item = items.get(position);
        h.icon.setImageResource(R.drawable.ic_menu_mods);
        h.icon.setTag(null);
        if (item instanceof File) {
            File f = (File) item;
            boolean off = f.getName().endsWith(".disabled");
            h.name.setText(f.getName().replace(".disabled", ""));
            h.info.setText(off ? "O‘chirib qo‘yilgan" : "Yoqilgan");
            h.main.setText(off ? "Yoqish" : "O‘chirib qo‘yish");
            h.main.setEnabled(true);
            h.main.setOnClickListener(v -> actions.toggle(f));
            h.delete.setVisibility(View.VISIBLE);
            h.delete.setOnClickListener(v -> actions.delete(f));
            return;
        }
        JSONObject mod = (JSONObject) item;
        String id = mod.optString("project_id");
        h.name.setText(mod.optString("title"));
        h.info.setText(String.format(Locale.US, "%s\n⬇ %,d", mod.optString("description"), mod.optLong("downloads")));
        Download download = PROGRESS.get(id);
        if (download != null) {
            showDownload(h, download, id);
        } else {
            boolean done = actions.installed(id);
            h.main.setText(done ? "O‘rnatildi" : "O‘rnatish");
            h.main.setEnabled(!done);
            h.main.setOnClickListener(v -> actions.install(id));
            h.delete.setVisibility(done ? View.VISIBLE : View.GONE);
            String title = mod.optString("title");
            h.delete.setOnClickListener(v -> actions.uninstall(id, title));
        }
        loadIcon(h.icon, mod.optString("icon_url"));
    }

    private void loadIcon(ImageView view, String url) {
        if (!url.startsWith("https://")) return;
        view.setTag(url);
        Bitmap cached = ICONS.get(url);
        if (cached != null) { view.setImageBitmap(cached); return; }
        ICON_POOL.execute(() -> {
            try {
                URLConnection c = new URL(url).openConnection();
                c.setRequestProperty("User-Agent", "PicoLauncher/1.0");
                try (InputStream in = c.getInputStream()) {
                    Bitmap raw = BitmapFactory.decodeStream(in);
                    if (raw == null) return;
                    Bitmap small = Bitmap.createScaledBitmap(raw, 128, 128, true);
                    ICONS.put(url, small);
                    Tools.runOnUiThread(() -> { if (url.equals(view.getTag())) view.setImageBitmap(small); });
                }
            } catch (IOException ignored) {}
        });
    }
}
