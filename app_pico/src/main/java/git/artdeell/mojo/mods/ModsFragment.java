package git.artdeell.mojo.mods;

import androidx.appcompat.app.AlertDialog;
import android.os.Bundle;
import android.text.*;
import android.view.View;
import android.widget.*;
import androidx.annotation.*;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;

public class ModsFragment extends Fragment implements ModsAdapter.Actions {
    public static boolean startWithOptimization;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final ExecutorService CHECKS = Executors.newFixedThreadPool(6);
    private static final String[] SORTS = {"downloads", "follows", "newest"};
    private final ModsAdapter adapter = new ModsAdapter(this);
    private String mc, loader;
    private File modsDir;
    private EditText search;
    private Spinner sort;
    private RadioGroup tabs, categories;
    private TextView status;
    private int generation, offset;
    /** "project|version|loader" -> whether a matching file exists */
    private static final Map<String, Boolean> COMPATIBLE = new ConcurrentHashMap<>();
    private boolean loading, end;
    private final Runnable reload = () -> load(true);

    public ModsFragment() { super(R.layout.fragment_pico_mods); }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        readInstance();
        v.findViewById(R.id.mods_back).setOnClickListener(x -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        search = v.findViewById(R.id.mods_search);
        sort = v.findViewById(R.id.mods_sort);
        tabs = v.findViewById(R.id.mods_tabs);
        categories = v.findViewById(R.id.mods_categories);
        status = v.findViewById(R.id.mods_status);
        sort.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Eng mashhur", "Eng ko‘p yoqtirilgan", "Eng yangi"}));
        RecyclerView list = v.findViewById(R.id.mods_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView r, int dx, int dy) {
                if (dy > 0 && !r.canScrollVertically(1) && catalog()) load(false);
            }
        });
        tabs.setOnCheckedChangeListener((g, id) -> load(true));
        categories.setOnCheckedChangeListener((g, id) -> load(true));
        sort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View x, int i, long l) { load(true); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        if (startWithOptimization) {
            startWithOptimization = false;
            categories.check(R.id.mods_cat_opt);
        }
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) {
                search.removeCallbacks(reload);
                search.postDelayed(reload, 450);
            }
        });
    }

    @Override public void onDestroyView() {
        search.removeCallbacks(reload);
        generation++;
        super.onDestroyView();
    }

    /** Reads the Minecraft version and loader from the selected instance's version id. */
    private void readInstance() {
        Instance instance = Instances.loadSelectedInstance();
        mc = loader = null;
        modsDir = null;
        if (instance == null || instance.versionId == null) return;
        modsDir = new File(instance.getGameDirectory(), "mods");
        String id = instance.versionId;
        Matcher m;
        if ((m = Pattern.compile("^(fabric|quilt)-loader-[^-]+-(.+)$").matcher(id)).find()) {
            loader = m.group(1); mc = m.group(2);
        } else if ((m = Pattern.compile("^neoforge-(\\d+)\\.(\\d+)").matcher(id)).find()) {
            loader = "neoforge";
            int major = Integer.parseInt(m.group(1));
            String minor = m.group(2);
            mc = (major >= 26 ? "" : "1.") + major + (minor.equals("0") ? "" : "." + minor);
        } else if ((m = Pattern.compile("^(.+?)-forge").matcher(id)).find()) {
            loader = "forge"; mc = m.group(1);
        } else if (id.matches("\\d+\\.\\d+(\\.\\d+)?")) {
            mc = id;
        }
    }

    private boolean catalog() { return tabs.getCheckedRadioButtonId() == R.id.mods_tab_catalog; }

    private void load(boolean reset) {
        if (getView() == null) return;
        if (!catalog()) { showInstalled(); return; }
        categories.setVisibility(View.VISIBLE);
        search.setVisibility(View.VISIBLE);
        sort.setVisibility(View.VISIBLE);
        if (!reset && (loading || end)) return;
        if (reset) { generation++; end = false; offset = 0; adapter.items.clear(); adapter.notifyDataSetChanged(); }
        if (loader == null || mc == null) {
            loading = false;
            status.setText("Tanlangan versiyada modlar ishlamaydi. Fabric yoki Forge versiyasini tanlang.");
            return;
        }
        int request = generation, from = offset;
        loading = true;
        status.setText("Yuklanmoqda…");
        int c = categories.getCheckedRadioButtonId();
        String[] cats = c == R.id.mods_cat_opt ? new String[]{"optimization"}
                : c == R.id.mods_cat_new ? new String[]{"adventure", "equipment", "mobs", "worldgen"}
                : c == R.id.mods_cat_look ? new String[]{"decoration"} : new String[0];
        String query = search.getText().toString().trim(), order = SORTS[sort.getSelectedItemPosition()];
        String version = mc, ld = loader;
        POOL.execute(() -> {
            JSONArray hits = null;
            try { hits = ModrinthApi.search(query, order, cats, version, ld, from); }
            catch (Exception ignored) {}
            JSONArray result = hits;
            List<JSONObject> matching = result == null ? null : compatible(result, version, ld);
            Tools.runOnUiThread(() -> {
                if (request != generation) return;
                loading = false;
                if (result == null) { status.setText("Internet yoki server xatosi"); return; }
                adapter.items.addAll(matching);
                offset += result.length();
                end = result.length() < 30;
                adapter.notifyDataSetChanged();
                String name = Character.toUpperCase(ld.charAt(0)) + ld.substring(1) + " " + version;
                status.setText(adapter.items.isEmpty() ? name + " uchun mod topilmadi" : name + " uchun modlar");
                // A mostly filtered page would not fill the screen, so there would be nothing to scroll
                if (matching.size() < 6 && !end) load(false);
            });
        });
    }

    /** Blocking. Keeps the hits that really have a file for this version and loader. */
    private static List<JSONObject> compatible(JSONArray hits, String mc, String loader) {
        List<Future<Boolean>> checks = new ArrayList<>();
        for (int i = 0; i < hits.length(); i++) {
            String id = hits.optJSONObject(i).optString("project_id");
            checks.add(CHECKS.submit(() -> {
                String key = id + "|" + mc + "|" + loader;
                Boolean known = COMPATIBLE.get(key);
                if (known == null) COMPATIBLE.put(key, known = ModrinthApi.hasFile(id, mc, loader));
                return known;
            }));
        }
        List<JSONObject> result = new ArrayList<>();
        for (int i = 0; i < hits.length(); i++) {
            boolean keep = true; // if the check itself fails, installing will still report a mismatch
            try { keep = checks.get(i).get(); }
            catch (Exception ignored) {}
            if (keep) result.add(hits.optJSONObject(i));
        }
        return result;
    }

    @Override public void cancel(String id) {
        ModsAdapter.CANCELLED.add(id);
        adapter.progressChanged(id);
    }

    @Override public void uninstall(String id, String title) {
        File dir = modsDir;
        if (dir == null) return;
        new AlertDialog.Builder(requireContext()).setMessage(title + " o‘chirilsinmi?")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("O‘chirish", (d, w) -> { ModStore.uninstall(dir, id); adapter.notifyDataSetChanged(); })
                .show();
    }

    private void showInstalled() {
        generation++;
        loading = false;
        categories.setVisibility(View.GONE);
        search.setVisibility(View.GONE);
        sort.setVisibility(View.GONE);
        adapter.items.clear();
        File[] files = modsDir == null ? null : modsDir.listFiles((d, n) -> n.endsWith(".jar") || n.endsWith(".jar.disabled"));
        if (files != null) { Arrays.sort(files); adapter.items.addAll(Arrays.asList(files)); }
        adapter.notifyDataSetChanged();
        status.setText(adapter.items.isEmpty() ? "O‘rnatilgan mod yo‘q" : "");
    }

    @Override public boolean installed(String id) { return modsDir != null && ModStore.isInstalled(modsDir, id); }

    @Override public void install(String id) {
        if (loader == null || mc == null) {
            new AlertDialog.Builder(requireContext()).setMessage("Fabric yoki Forge versiyasini tanlang")
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        Download download = new Download();
        if (ModsAdapter.PROGRESS.putIfAbsent(id, download) != null) return;
        adapter.notifyDataSetChanged();
        String version = mc, ld = loader;
        File dir = modsDir;
        ModsAdapter.CANCELLED.remove(id);
        POOL.execute(() -> {
            String error = null;
            List<File> saved = new ArrayList<>();
            try {
                ModrinthApi.install(id, version, ld, dir, new HashSet<>(), new ModrinthApi.Progress() {
                    @Override public void onProgress(int percent) {}
                    @Override public void onBytes(String fileName, long done, long total) {
                        if (ModsAdapter.CANCELLED.contains(id)) throw new CancellationException();
                        if (download.update(fileName, done, total, android.os.SystemClock.elapsedRealtime()))
                            Tools.runOnUiThread(() -> adapter.progressChanged(id));
                    }
                    @Override public void onSaved(String project, File jar) { saved.add(jar); }
                });
            } catch (CancellationException ignored) {
            } catch (Exception e) { error = e.getMessage(); }
            boolean cancelled = ModsAdapter.CANCELLED.remove(id);
            ModsAdapter.PROGRESS.remove(id);
            // Removes what this install added, including libraries it pulled in
            if (cancelled) for (File jar : saved) jar.delete();
            String message = cancelled ? null : error;
            Tools.runOnUiThread(() -> {
                adapter.notifyDataSetChanged();
                if (cancelled && getContext() != null)
                    Toast.makeText(getContext(), "Yuklash bekor qilindi", Toast.LENGTH_SHORT).show();
                if (message != null && getContext() != null)
                    Toast.makeText(getContext(), "Yuklanmadi: " + message, Toast.LENGTH_LONG).show();
            });
        });
    }

    @Override public void toggle(File f) {
        String p = f.getPath();
        File target = new File(p.endsWith(".disabled") ? p.substring(0, p.length() - 9) : p + ".disabled");
        if (!f.renameTo(target)) Toast.makeText(getContext(), "Bajarilmadi", Toast.LENGTH_SHORT).show();
        showInstalled();
    }

    @Override public void delete(File f) {
        new AlertDialog.Builder(requireContext()).setMessage(f.getName() + " o‘chirilsinmi?")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("O‘chirish", (d, w) -> { f.delete(); showInstalled(); }).show();
    }
}
