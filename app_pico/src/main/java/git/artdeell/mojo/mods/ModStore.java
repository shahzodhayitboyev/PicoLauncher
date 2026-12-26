package git.artdeell.mojo.mods;

import java.io.*;
import java.util.Properties;

/** Remembers which Modrinth project each jar in mods/ came from. */
final class ModStore {
    private static Properties load(File dir) {
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(new File(dir, ".pico_mods"))) { p.load(in); }
        catch (IOException ignored) {}
        return p;
    }
    static synchronized boolean isInstalled(File dir, String id) {
        String n = load(dir).getProperty(id);
        return n != null && (new File(dir, n).exists() || new File(dir, n + ".disabled").exists());
    }
    static synchronized void uninstall(File dir, String id) {
        String n = load(dir).getProperty(id);
        if (n == null) return;
        new File(dir, n).delete();
        new File(dir, n + ".disabled").delete();
    }
    static synchronized void remember(File dir, String id, String name) throws IOException {
        Properties p = load(dir);
        p.setProperty(id, name);
        try (OutputStream out = new FileOutputStream(new File(dir, ".pico_mods"))) { p.store(out, null); }
    }
}
