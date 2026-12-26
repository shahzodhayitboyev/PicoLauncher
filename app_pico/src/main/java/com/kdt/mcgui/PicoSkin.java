package com.kdt.mcgui;

import android.graphics.*;
import org.json.JSONArray;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.authenticator.accounts.*;
import git.artdeell.mojo.instances.*;

/** Skin shown in the main menu; for offline accounts it is also put into the game. */
public final class PicoSkin {
    private static final String PACK = "PicoSkin.zip";

    public static File customFile() { return new File(Tools.DIR_DATA, "pico_skin.png"); }

    /** Elytra texture that belongs to the selected winged skin, absent for other skins. */
    public static File wingsFile() { return new File(Tools.DIR_DATA, "pico_wings.png"); }

    /** Hat (head outer layer) and painted back wings, chosen separately from the skin. */
    public static File hatFile() { return new File(Tools.DIR_DATA, "pico_hat.png"); }
    public static File backFile() { return new File(Tools.DIR_DATA, "pico_wingback.png"); }

    public static File shieldFile() { return new File(Tools.DIR_DATA, "pico_shield.png"); }

    private static Bitmap decode(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    /** Puts the hat and back wings on a skin. Either may be null; the result is 128x128 if one is used. */
    public static Bitmap compose(Bitmap skin, Bitmap hat, Bitmap back) {
        if (hat == null && back == null) return skin;
        int size = hat == null ? 128 : Math.max(128, hat.getWidth());
        Bitmap result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint();
        paint.setFilterBitmap(false);   // on by default since Android 10
        canvas.drawBitmap(skin, null, new Rect(0, 0, size, size), paint);
        if (hat != null) {
            Rect area = new Rect(size / 2, 0, size, size / 4);
            Paint clear = new Paint();
            clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            canvas.drawRect(area, clear);
            int w = hat.getWidth();   // older hats are 128px, new ones 256px
            canvas.drawBitmap(hat, new Rect(w / 2, 0, w, w / 4), area, paint);
        }
        if (back != null) canvas.drawBitmap(back, null, new Rect(0, 0, size, size), paint);
        return result;
    }

    /** Square skins only: 64x64, or 128x128 HD. */
    public static boolean valid(Bitmap b) {
        return b != null && b.getWidth() == b.getHeight() && (b.getWidth() == 64 || b.getWidth() == 128 || b.getWidth() == 256 || b.getWidth() == 512);
    }

    /** Blocking. Online accounts use their own skin, offline ones the chosen file. Null = default. */
    static Bitmap load() {
        try {
            Account account = Accounts.getCurrent();
            if (account != null && !account.isLocal() && account.authType.skinUrl != null) {
                try (InputStream in = new URL(String.format(account.authType.skinUrl, account.username)).openStream()) {
                    Bitmap b = BitmapFactory.decodeStream(in);
                    return valid(b) ? b : null;
                }
            }
        } catch (Exception e) {
            return null;
        }
        Bitmap b = decode(customFile());
        return valid(b) ? compose(b, decode(hatFile()), decode(backFile())) : null;
    }

    /** Wings shown in the main menu. Online accounts use their own skin, so they get none. */
    static Bitmap loadWings() {
        try {
            Account account = Accounts.getCurrent();
            if (account != null && !account.isLocal()) return null;
        } catch (Exception e) {
            return null;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        return BitmapFactory.decodeFile(wingsFile().getPath(), options);
    }

    /** Copies a default character from any downloaded Minecraft 1.19.3+ jar. */
    public static boolean useCharacter(String name) {
        File[] versions = new File(Tools.DIR_HOME_VERSION).listFiles();
        if (versions == null) return false;
        for (File dir : versions) {
            File jar = new File(dir, dir.getName() + ".jar");
            if (!jar.isFile()) continue;
            try (ZipFile zip = new ZipFile(jar)) {
                ZipEntry entry = zip.getEntry("assets/minecraft/textures/entity/player/wide/" + name + ".png");
                if (entry == null) continue;
                try (InputStream in = zip.getInputStream(entry); OutputStream out = new FileOutputStream(customFile())) {
                    byte[] buffer = new byte[4096];
                    for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                }
                return true;
            } catch (IOException e) {
                android.util.Log.w("PicoSkin", "Cannot read " + jar, e);
            }
        }
        return false;
    }

    /** A resource pack: player textures for offline accounts, the shield texture for every account. */
    public static void applyToGame() {
        try {
            Instance instance = Instances.loadSelectedInstance();
            if (instance == null) return;
            Account account = Accounts.getCurrent();
            boolean skin = account != null && account.isLocal() && customFile().isFile();
            boolean use = skin || shieldFile().isFile();
            File game = instance.getGameDirectory();
            File pack = new File(game, "resourcepacks/" + PACK);
            if (!use && !pack.exists()) return;
            String version = String.valueOf(instance.versionId);
            if (use) writePack(pack, version, skin);
            else pack.delete();
            File options = new File(game, "options.txt");
            List<String> lines = new ArrayList<>();
            if (options.isFile()) {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(options), StandardCharsets.UTF_8))) {
                    for (String l; (l = r.readLine()) != null; ) lines.add(l);
                }
            }
            // Before 1.13 options.txt lists packs by bare file name
            String entry = version.matches("(.*-)?1\\.([6-9]|1[0-2])(\\D.*)?") ? PACK : "file/" + PACK;
            enable(lines, "resourcePacks:", use, entry);
            enable(lines, "incompatibleResourcePacks:", use, entry);
            try (Writer w = new OutputStreamWriter(new FileOutputStream(options), StandardCharsets.UTF_8)) {
                for (String l : lines) w.write(l + "\n");
            }
        } catch (Exception e) {
            android.util.Log.w("PicoSkin", "Skin was not applied", e);
        }
    }

    private static void enable(List<String> lines, String key, boolean use, String entry) throws Exception {
        int at = -1;
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).startsWith(key)) at = i;
        JSONArray old = at < 0 ? new JSONArray() : new JSONArray(lines.get(at).substring(key.length()));
        JSONArray now = new JSONArray();
        if (at < 0 && key.equals("resourcePacks:")) now.put("vanilla");
        for (int i = 0; i < old.length(); i++)
            if (!old.getString(i).endsWith(PACK)) now.put(old.getString(i));
        if (use) now.put(entry);
        String line = key + now.toString().replace("\\/", "/");
        if (at < 0) lines.add(line);
        else lines.set(at, line);
    }

    private static void writePack(File pack, String version, boolean withSkin) throws IOException {
        pack.getParentFile().mkdirs();
        // 1.21.9 and newer describe the format with min_format / max_format
        boolean modern = version.matches(".*(1\\.21\\.(9|1\\d)|(^|-)2[6-9]\\.).*");
        String meta = "{\"pack\":{\"description\":\"Pico skin\"," + (modern
                ? "\"min_format\":69,\"max_format\":999}}" : "\"pack_format\":15}}");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(pack))) {
            put(zip, "pack.mcmeta", meta.getBytes(StandardCharsets.UTF_8));
            if (withSkin) putSkin(zip);
            if (shieldFile().isFile())
                put(zip, "assets/minecraft/textures/entity/shield_base_nopattern.png", read(shieldFile()));
        }
    }

    private static void putSkin(ZipOutputStream zip) throws IOException {
        ByteArrayOutputStream composed = new ByteArrayOutputStream();
        Bitmap base = decode(customFile());
        if (!valid(base)) throw new IOException("Bad skin file");
        compose(base, decode(hatFile()), decode(backFile())).compress(Bitmap.CompressFormat.PNG, 100, composed);
        byte[] skin = composed.toByteArray();
        byte[] slim = toSlim(skin);
        String dir = "assets/minecraft/textures/entity/";
        put(zip, dir + "steve.png", skin);
        put(zip, dir + "alex.png", slim);
        for (String name : new String[]{"steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri"}) {
            put(zip, dir + "player/wide/" + name + ".png", skin);
            put(zip, dir + "player/slim/" + name + ".png", slim);
        }
        if (wingsFile().isFile()) {
            byte[] wings = read(wingsFile());
            put(zip, dir + "elytra.png", wings);                  // up to 1.21.1
            put(zip, dir + "equipment/wings/elytra.png", wings);  // 1.21.2 and newer
        }
    }

    private static byte[] read(File file) throws IOException {
        byte[] data = new byte[(int) file.length()];
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) { in.readFully(data); }
        return data;
    }

    /** Slim models have 3 pixel wide arms with a different layout; drops one column of each wide arm. */
    private static byte[] toSlim(byte[] data) {
        Bitmap wide = BitmapFactory.decodeByteArray(data, 0, data.length);
        // This pixel is only used by wide arms, so a transparent one means the skin is already slim
        if (!valid(wide)) return data;
        int k = wide.getWidth() / 64;
        if (Color.alpha(wide.getPixel(54 * k, 20 * k)) == 0) return data;
        Bitmap slim = wide.copy(Bitmap.Config.ARGB_8888, true);
        for (int[] arm : new int[][]{{40, 16}, {40, 32}, {32, 48}, {48, 48}}) {
            int u = arm[0] * k, v = arm[1] * k;
            for (int y = 0; y < 16 * k; y++) {
                int[] from = new int[16 * k], to = new int[16 * k];
                wide.getPixels(from, 0, 16 * k, u, v + y, 16 * k, 1);
                if (y < 4 * k) {   // top and bottom
                    System.arraycopy(from, 4 * k, to, 4 * k, 3 * k);
                    System.arraycopy(from, 8 * k, to, 7 * k, 3 * k);
                } else {           // right side, front, left side, back
                    System.arraycopy(from, 0, to, 0, 4 * k);
                    System.arraycopy(from, 4 * k, to, 4 * k, 3 * k);
                    System.arraycopy(from, 8 * k, to, 7 * k, 4 * k);
                    System.arraycopy(from, 12 * k, to, 11 * k, 3 * k);
                }
                slim.setPixels(to, 0, 16 * k, u, v + y, 16 * k, 1);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        slim.compress(Bitmap.CompressFormat.PNG, 100, out);
        return out.toByteArray();
    }

    private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
        zip.closeEntry();
    }
}
