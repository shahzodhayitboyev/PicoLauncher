package git.artdeell.mojo.mods;

import org.json.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;

public final class ModrinthApi {
    public interface Progress {
        void onProgress(int percent);
        /** Called after every block of the file that is being downloaded. */
        default void onBytes(String fileName, long done, long total) {}
        /** Called for every jar written, dependencies included. */
        default void onSaved(String projectId, File jar) {}
    }
    private static final String BASE = "https://api.modrinth.com/v2/";

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", "PicoLauncher/1.0");
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
        return c;
    }

    private static String get(String url) throws IOException {
        try (InputStream in = open(url).getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toString("UTF-8");
        }
    }

    private static String enc(String s) throws IOException { return URLEncoder.encode(s, "UTF-8"); }

    /** categories: the inner array means OR */
    public static JSONArray search(String query, String sort, String[] categories, String mc, String loader, int offset)
            throws IOException, JSONException {
        JSONArray facets = new JSONArray().put(new JSONArray().put("project_type:mod"));
        if (mc != null) facets.put(new JSONArray().put("versions:" + mc));
        if (loader != null) facets.put(new JSONArray().put("categories:" + loader));
        if (categories.length > 0) {
            JSONArray any = new JSONArray();
            for (String c : categories) any.put("categories:" + c);
            facets.put(any);
        }
        return new JSONObject(get(BASE + "search?limit=30&offset=" + offset + "&index=" + sort
                + "&query=" + enc(query) + "&facets=" + enc(facets.toString()))).getJSONArray("hits");
    }

    /** Project search matches loader and game version separately, so only a file query is exact. */
    public static boolean hasFile(String projectId, String mc, String loader) throws IOException, JSONException {
        return new JSONArray(get(BASE + "project/" + projectId + "/version?loaders="
                + enc("[\"" + loader + "\"]") + "&game_versions=" + enc("[\"" + mc + "\"]"))).length() > 0;
    }

    /** Downloads the mod and its required dependencies. Installed projects are skipped. */
    public static void install(String projectId, String mc, String loader, File modsDir,
                               Set<String> visited, Progress progress) throws Exception {
        if (!visited.add(projectId) || ModStore.isInstalled(modsDir, projectId)) return;
        JSONArray versions = new JSONArray(get(BASE + "project/" + projectId + "/version?loaders="
                + enc("[\"" + loader + "\"]") + "&game_versions=" + enc("[\"" + mc + "\"]")));
        if (versions.length() == 0) throw new IOException("Bu versiya uchun mos fayl yo‘q");
        JSONObject version = versions.getJSONObject(0);
        for (int i = 1; i < versions.length(); i++) {
            if ("release".equals(version.getString("version_type"))) break;
            if ("release".equals(versions.getJSONObject(i).getString("version_type"))) version = versions.getJSONObject(i);
        }
        JSONArray deps = version.getJSONArray("dependencies");
        for (int i = 0; i < deps.length(); i++) {
            JSONObject d = deps.getJSONObject(i);
            if ("required".equals(d.getString("dependency_type")) && !d.isNull("project_id"))
                install(d.getString("project_id"), mc, loader, modsDir, visited, progress);
        }
        JSONArray files = version.getJSONArray("files");
        JSONObject file = files.getJSONObject(0);
        for (int i = 0; i < files.length(); i++)
            if (files.getJSONObject(i).getBoolean("primary")) file = files.getJSONObject(i);
        String name = new File(file.getString("filename")).getName();
        if (!name.endsWith(".jar")) throw new IOException("Fayl .jar emas");
        if (!modsDir.isDirectory() && !modsDir.mkdirs()) throw new IOException("mods papkasi ochilmadi");
        File part = new File(modsDir, name + ".part");
        try {
            HttpURLConnection c = open(file.getString("url"));
            MessageDigest sha = MessageDigest.getInstance("SHA-1");
            long total = file.getLong("size"), done = 0;
            int last = -1;
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] b = new byte[16384];
                for (int n; (n = in.read(b)) > 0; ) {
                    out.write(b, 0, n);
                    sha.update(b, 0, n);
                    done += n;
                    progress.onBytes(name, done, total);
                    int p = (int) (done * 100 / Math.max(1, total));
                    if (p != last) progress.onProgress(last = p);
                }
            }
            StringBuilder hex = new StringBuilder();
            for (byte x : sha.digest()) hex.append(String.format(Locale.US, "%02x", x));
            if (!hex.toString().equals(file.getJSONObject("hashes").getString("sha1")))
                throw new IOException("Fayl buzilgan");
            if (!part.renameTo(new File(modsDir, name))) throw new IOException("Saqlanmadi");
            ModStore.remember(modsDir, projectId, name);
            progress.onSaved(projectId, new File(modsDir, name));
        } finally {
            part.delete();
        }
    }
}
