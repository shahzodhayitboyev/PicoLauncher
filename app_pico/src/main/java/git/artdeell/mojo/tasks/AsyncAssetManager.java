package git.artdeell.mojo.tasks;


import static git.artdeell.mojo.Architecture.archAsString;
import static git.artdeell.mojo.PicoApplication.sExecutorService;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import com.kdt.mcgui.ProgressLayout;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.LwjglGlfwKeycode;
import git.artdeell.mojo.input.ControlData;
import git.artdeell.mojo.multirt.MultiRTUtils;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class AsyncAssetManager {

    private AsyncAssetManager(){}

    /**
     * Attempt to install the java 8 runtime, if necessary
     * @param am App context
     */
    public static void unpackRuntime(AssetManager am) {
        /* Check if JRE is included */
        String rt_version = null;
        String current_rt_version = MultiRTUtils.readInternalRuntimeVersion("Internal");
        try {
            rt_version = Tools.read(am.open("components/jre/version"));
        } catch (IOException e) {
            Log.e("JREAuto", "JRE was not included on this APK.", e);
        }
        String exactJREName = MultiRTUtils.getExactJreName(8);
        if(current_rt_version == null && exactJREName != null && !exactJREName.equals("Internal")/*this clause is for when the internal runtime is goofed*/) return;
        if(rt_version == null) {
            if(current_rt_version == null) downloadRuntime8();
            return;
        }
        if(rt_version.equals(current_rt_version)) return;

        // Install the runtime in an async manner, hope for the best
        String finalRt_version = rt_version;
        sExecutorService.execute(() -> {

            try {
                MultiRTUtils.installRuntimeNamedBinpack(
                        am.open("components/jre/universal.tar.xz"),
                        am.open("components/jre/bin-" + archAsString(Tools.DEVICE_ARCHITECTURE) + ".tar.xz"),
                        "Internal", finalRt_version);
                MultiRTUtils.postPrepare("Internal");
            }catch (IOException e) {
                Log.e("JREAuto", "Internal JRE unpack failed", e);
            }
        });
    }

    /** Java 8 is not packed into the APK, download it on the first start */
    private static void downloadRuntime8() {
        ProgressLayout.setProgress(ProgressLayout.UNPACK_RUNTIME, 0);
        sExecutorService.execute(() -> {
            java.io.File zipFile = new java.io.File(Tools.DIR_CACHE, "jre8.zip");
            try {
                git.artdeell.mojo.utils.DownloadUtils.downloadFileMonitored(
                        "https://github.com/MojoLauncher/android-openjdk-build-multiarch/releases/download/rolling/jre8-pojav.zip",
                        zipFile, new byte[8192], new git.artdeell.mojo.progresskeeper.DownloaderProgressWrapper(
                                git.artdeell.mojo.R.string.downloading_java_runtime_uni, ProgressLayout.UNPACK_RUNTIME));
                try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(zipFile);
                     java.io.InputStream version = zip.getInputStream(zip.getEntry("version"));
                     java.io.InputStream universal = zip.getInputStream(zip.getEntry("universal.tar.xz"));
                     java.io.InputStream bins = zip.getInputStream(zip.getEntry(
                             "bin-" + archAsString(Tools.DEVICE_ARCHITECTURE) + ".tar.xz"))) {
                    String rtVersion = new java.io.BufferedReader(new java.io.InputStreamReader(version)).readLine();
                    MultiRTUtils.installRuntimeNamedBinpack(universal, bins, "Internal", rtVersion);
                    MultiRTUtils.postPrepare("Internal");
                }
            } catch (Exception e) {
                Log.e("JREAuto", "Java 8 download failed", e);
            } finally {
                zipFile.delete();
                ProgressLayout.clearProgress(ProgressLayout.UNPACK_RUNTIME);
            }
        });
    }

    /** Applies the new Menu, Launcher and Sprint buttons to a layout installed by an older build */
    private static void updateDefaultControls() {
        File file = new File(Tools.CTRLMAP_PATH, "pico_default.json");
        try {
            JSONObject layout = new JSONObject(Tools.read(file));
            JSONArray buttons = layout.getJSONArray("mControlDataList");
            JSONObject oldMenu = null;
            boolean hasLauncher = false, changed = false;
            for (int i = 0; i < buttons.length(); i++) {
                JSONObject button = buttons.getJSONObject(i);
                String name = button.optString("name");
                JSONArray keys = button.getJSONArray("keycodes");
                if (keys.optInt(0) == ControlData.SPECIALBTN_MENU) {
                    if (name.equals("Menu") && "px(0)".equals(button.optString("dynamicX"))
                            && "px(4)".equals(button.optString("dynamicY"))) oldMenu = button;
                    else hasLauncher = true;
                }
                if (name.equals("Sprint") && "px(117)".equals(button.optString("dynamicY"))) {
                    button.put("dynamicY", "${screen_height} - px(244)");
                    changed = true;
                }
            }
            if (oldMenu != null && !hasLauncher) {
                JSONObject launcher = new JSONObject(oldMenu.toString());
                launcher.put("name", "Launcher");
                launcher.put("dynamicY", "px(40)");
                oldMenu.put("keycodes", new JSONArray(new int[]{256, 0, 0, 0}));
                buttons.put(launcher);
                changed = true;
            }
            // Added only once, so a player who removes the buttons does not get them back
            File zoomAdded = new File(Tools.DIR_DATA, ".pico_zoom_buttons");
            if (!zoomAdded.exists()) {
                JSONObject third = null;
                boolean hasZoom = false;
                for (int i = 0; i < buttons.length(); i++) {
                    JSONObject button = buttons.getJSONObject(i);
                    String name = button.optString("name");
                    if (name.equals("3rd")) third = button;
                    if (name.startsWith("Zoom")) hasZoom = true;
                }
                if (third != null && !hasZoom) {
                    buttons.put(zoomButton(third, "Zoom−", ControlData.SPECIALBTN_SCROLLUP, 0));
                    buttons.put(zoomButton(third, "Zoom+", ControlData.SPECIALBTN_SCROLLDOWN, 1));
                    changed = true;
                }
            }
            if (changed) Tools.write(file, layout.toString());
            zoomAdded.createNewFile();
        } catch (IOException | JSONException e) {
            Log.e("AsyncAssetManager", "Failed to update the default controls", e);
        }
    }

    /** Camera zoom: holds Left Alt and turns the mouse wheel, which the F5 Ranger mod listens for */
    private static JSONObject zoomButton(JSONObject third, String name, int wheel, int column) throws JSONException {
        JSONObject button = new JSONObject(third.toString());
        button.put("name", name);
        // The wheel turns on release, so it must come before Alt is let go
        button.put("keycodes", new JSONArray(new int[]{wheel, LwjglGlfwKeycode.GLFW_KEY_LEFT_ALT, 0, 0}));
        button.put("dynamicX", "${screen_width} / 2 + ${width} * " + column);
        button.put("dynamicY", "px(38)");
        return button;
    }

    /** Unpack single files, with no regard to version tracking */
    public static void unpackSingleFiles(Context ctx){
        ProgressLayout.setProgress(ProgressLayout.EXTRACT_SINGLE_FILES, 0);
        sExecutorService.execute(() -> {
            try {
                Tools.copyAssetFile(ctx, "pico_default.json", Tools.CTRLMAP_PATH, false);
                updateDefaultControls();
                Tools.copyAssetFile(ctx, "launcher_profiles.json", Tools.DIR_GAME_NEW, false);
                Tools.copyAssetFile(ctx,"resolv.conf",Tools.DIR_DATA, false);
            } catch (IOException e) {
                Log.e("AsyncAssetManager", "Failed to unpack critical components !");
            }
            ProgressLayout.clearProgress(ProgressLayout.EXTRACT_SINGLE_FILES);
        });
    }

    public static void unpackComponents(Context ctx){
        ProgressLayout.setProgress(ProgressLayout.EXTRACT_COMPONENTS, 0);
        sExecutorService.execute(() -> {
            tryUnpackComponent(ctx, "caciocavallo", false);
            tryUnpackComponent(ctx, "caciocavallo17", false);

            tryUnpackComponent(ctx, "security", true);
            tryUnpackComponent(ctx, "forge_installer", true);
            tryUnpackComponent(ctx, "authlib-injector", true);
            tryUnpackComponent(ctx, "noblocklist", true);
            ProgressLayout.clearProgress(ProgressLayout.EXTRACT_COMPONENTS);
        });
    }

    private static String readInstalledComponentVersion(File componentRoot) {
        File localVersionFile = new File(componentRoot, "version");
        try(FileInputStream fileInputStream = new FileInputStream(localVersionFile)) {
            return IOUtils.toString(fileInputStream, StandardCharsets.UTF_8);
        }catch (IOException ignored) {}
        return null;
    }

    private static String readBuiltinComponentVersion(AssetManager assetManager, String componentName) {
        String componentVersionLocation = "components/"+componentName+"/version";
        try (InputStream inputStream = assetManager.open(componentVersionLocation)) {
            return IOUtils.toString(inputStream, StandardCharsets.UTF_8);
        }catch (IOException ignored) {}
        return null;
    }

    private static void tryUnpackComponent(Context ctx, String component, boolean privateDirectory) {
        try {
            unpackComponent(ctx, component, privateDirectory);
        }catch (IOException e) {
            Log.e("AssetUnpacker", "Failed to unpack component "+component, e);
        }
    }

    private static void unpackComponent(Context ctx, String component, boolean privateDirectory) throws IOException {
        AssetManager am = ctx.getAssets();
        String rootDir = privateDirectory ? Tools.DIR_DATA : Tools.DIR_GAME_HOME;
        File componentTarget = new File(rootDir, component);
        String installedVersion = readInstalledComponentVersion(componentTarget);
        String builtinVersion = readBuiltinComponentVersion(am, component);
        if(installedVersion != null && installedVersion.equals(builtinVersion)) {
            Log.i("AssetUnpacker", "Component "+component+" is up-to-date, continuing...");
            return;
        }
        Log.i("AssetUnpacker", "Updating "+component);

        if(componentTarget.exists()) {
            FileUtils.deleteDirectory(componentTarget);
        }
        if(!componentTarget.mkdirs()) {
            throw new IOException("Failed to create directory for "+component);
        }

        String componentSource = "components/" + component;

        String[] fileList = am.list(componentSource);
        for (String fileName : fileList) {
            if(fileName.equals("version")) continue;
            String sourcePath = componentSource + "/" + fileName;
            Tools.copyAssetFile(ctx, sourcePath, componentTarget.getAbsolutePath(), true);
        }

        // Always write the version file separately after extracting everything else, to improve
        // reliability.
        Tools.write(new File(componentTarget, "version"), builtinVersion);
    }

    public static void extractDefaultSettings(Context context, File gamedir)  {
        try {
            String gameDirPath = gamedir.getAbsolutePath();
            Tools.copyAssetFile(context, "options.txt", gameDirPath, false);
        }catch (IOException e) {
            Tools.showError(context, e);
        }
    }
}
