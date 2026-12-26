package git.artdeell.mojo.fragments;

import static git.artdeell.mojo.Tools.openPath;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcVersionSpinner;

import git.artdeell.mojo.CustomControlsActivity;
import git.artdeell.mojo.R;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.utils.FileUtils;

import java.io.File;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;

    private final ActivityResultLauncher<Object> mModInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (data)->{
                if(data != null) Tools.launchModInstaller(requireContext(), data);
            });

    private final ActivityResultLauncher<String> mSkinPicker =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), this::saveSkin);

    private void saveSkin(android.net.Uri uri) {
        if (uri == null) return;
        try (java.io.InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
            android.graphics.Bitmap skin = android.graphics.BitmapFactory.decodeStream(in);
            if (!com.kdt.mcgui.PicoSkin.valid(skin)) {
                Toast.makeText(requireContext(), "64x64 yoki 128x128 PNG skin tanlang", Toast.LENGTH_LONG).show();
                return;
            }
            try (java.io.OutputStream out = new java.io.FileOutputStream(com.kdt.mcgui.PicoSkin.customFile())) {
                skin.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
            }
            refreshSkin();
        } catch (java.io.IOException e) {
            Toast.makeText(requireContext(), "Skin saqlanmadi", Toast.LENGTH_LONG).show();
        }
    }

    private void showCharacters() {
        String[] names = {"Steve", "Alex", "Ari", "Efe", "Kai", "Makena", "Noor", "Sunny", "Zuri"};
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Personaj tanlang")
                .setItems(names, (dialog, which) -> {
                    if (!com.kdt.mcgui.PicoSkin.useCharacter(names[which].toLowerCase(java.util.Locale.US))) {
                        Toast.makeText(requireContext(), "Avval 1.19.3 yoki yangi versiyani bir marta ishga tushiring", Toast.LENGTH_LONG).show();
                        return;
                    }
                    git.artdeell.mojo.authenticator.accounts.Account account =
                            git.artdeell.mojo.authenticator.accounts.Accounts.getCurrent();
                    if (account != null && !account.isLocal())
                        Toast.makeText(requireContext(), "Onlayn akkauntda o‘z skiningiz ishlatiladi", Toast.LENGTH_LONG).show();
                    refreshSkin();
                })
                .show();
    }

    /** Fabric instances get the camera zoom mod first; the game starts even if that fails. */
    private void launchWithZoom(Button play) {
        git.artdeell.mojo.instances.Instance instance = Instances.loadSelectedInstance();
        java.util.regex.Matcher fabric = java.util.regex.Pattern.compile("^fabric-loader-[^-]+-(.+)$")
                .matcher(instance == null ? "" : String.valueOf(instance.versionId));
        if (!fabric.find()) {
            ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
            return;
        }
        String version = fabric.group(1);
        File mods = new File(instance.getGameDirectory(), "mods");
        android.content.Context context = requireContext().getApplicationContext();
        play.setEnabled(false);
        git.artdeell.mojo.PicoApplication.sExecutorService.execute(() -> {
            String error = null;
            try {
                git.artdeell.mojo.mods.ModrinthApi.install("f5-ranger", version, "fabric", mods,
                        new java.util.HashSet<>(), percent -> {});
            } catch (Exception e) {
                error = e.getMessage();
            }
            String message = error;
            Tools.runOnUiThread(() -> {
                if (message != null)
                    Toast.makeText(context, "Zoom modi o‘rnatilmadi: " + message, Toast.LENGTH_LONG).show();
                play.setEnabled(true);
                ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
            });
        });
    }

    private void refreshSkin() {
        if (getView() != null) ((com.kdt.mcgui.PicoHeroView) getView().findViewById(R.id.hero_view)).refreshSkin();
    }

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);
        view.findViewById(R.id.gamepad_button).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null));
        view.findViewById(R.id.add_instance_button).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), ProfileTypeSelectFragment.class, ProfileTypeSelectFragment.TAG, null));
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), mCloseMods);
        mCloseMods.setEnabled(false);
        view.findViewById(R.id.mods_button).setOnClickListener(v -> showMods(view, true));
        view.findViewById(R.id.home_button).setOnClickListener(v -> showMods(view, false));
        View.OnClickListener settings = v -> requireActivity().findViewById(R.id.setting_button).performClick();
        view.findViewById(R.id.settings_tile).setOnClickListener(settings);
        view.findViewById(R.id.fps_button).setOnClickListener(v -> Tools.swapFragment(requireActivity(),
                git.artdeell.mojo.prefs.screens.LauncherPreferenceVideoFragment.class, "VIDEO_SETTINGS", null));
        view.findViewById(R.id.optimize_button).setOnClickListener(v -> {
            showMods(view, true);
            git.artdeell.mojo.mods.ModsFragment.startWithOptimization = true;
        });
        view.findViewById(R.id.stats_button).setOnClickListener(v -> info("Statistika",
                "O‘yin ishga tushirilgan: " + launches() + " marta"));
        view.findViewById(R.id.awards_button).setOnClickListener(v -> info("Yutuqlar",
                (launches() >= 1 ? "✅" : "🔒") + " Birinchi o‘yin\n" + (launches() >= 10 ? "✅" : "🔒") + " 10 marta o‘ynash\n"
                        + (launches() >= 50 ? "✅" : "🔒") + " 50 marta o‘ynash"));
        view.findViewById(R.id.about_button).setOnClickListener(v -> info("Ma’lumot",
                "Pico Launcher " + git.artdeell.mojo.BuildConfig.VERSION_NAME + "\nMinecraft Java Edition launcheri\nDasturchi: Shahzod X"));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation());
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> {
            com.kdt.mcgui.PicoSkin.applyToGame();
            stats().edit().putInt("launches", launches() + 1).apply();
            launchWithZoom(mPlayButton);
        });
        view.findViewById(R.id.character_button).setOnClickListener(v -> showCharacters());
        view.findViewById(R.id.skin_button).setOnClickListener(v ->
                SkinPickerDialog.show(requireContext(), this::refreshSkin, () -> mSkinPicker.launch("image/png")));
        view.findViewById(R.id.skin_button).setOnLongClickListener(v -> {
            com.kdt.mcgui.PicoSkin.customFile().delete();
            com.kdt.mcgui.PicoSkin.wingsFile().delete();
            com.kdt.mcgui.PicoSkin.backFile().delete();
            com.kdt.mcgui.PicoSkin.hatFile().delete();
            com.kdt.mcgui.PicoSkin.shieldFile().delete();
            refreshSkin();
            return true;
        });

        mOpenDirectoryButton.setOnClickListener((v)-> openGameDirectory(v.getContext()));


        mCustomControlButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });
    }

    private final OnBackPressedCallback mCloseMods = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            if (getView() != null) showMods(getView(), false);
        }
    };

    /** Hides the launcher header so the mods section can use the whole screen */
    private void setHeaderVisible(boolean visible) {
        for (int id : new int[]{R.id.brand_header, R.id.account_spinner}) {
            View header = requireActivity().findViewById(id);
            if (header != null) header.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
        // The home screen has its own settings tile, so the corner button keeps its place but is not shown
        View corner = requireActivity().findViewById(R.id.setting_button);
        if (corner != null) corner.setVisibility(visible ? View.INVISIBLE : View.GONE);
    }

    @Override
    public void onStart() {
        super.onStart();
        setHeaderVisible(!mCloseMods.isEnabled());
    }

    @Override
    public void onDestroyView() {
        setHeaderVisible(true);
        // Other screens use the corner button to go back home
        View corner = requireActivity().findViewById(R.id.setting_button);
        if (corner != null) corner.setVisibility(View.VISIBLE);
        super.onDestroyView();
    }

    /** Switches between the home screen and the full screen mods section. */
    private void showMods(View root, boolean mods) {
        int home = mods ? View.GONE : View.VISIBLE;
        root.findViewById(R.id.home_content).setVisibility(home);
        root.findViewById(R.id.side_menu).setVisibility(home);
        root.findViewById(R.id.optimize_button).setVisibility(home);
        setHeaderVisible(!mods);
        mCloseMods.setEnabled(mods);
        root.findViewById(R.id.mods_container).setVisibility(mods ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.mods_button).setBackgroundResource(mods ? R.drawable.pico_glow : android.R.color.transparent);
        root.findViewById(R.id.home_button).setBackgroundResource(mods ? android.R.color.transparent : R.drawable.pico_glow);
        Fragment old = getChildFragmentManager().findFragmentById(R.id.mods_container);
        if (mods) getChildFragmentManager().beginTransaction()
                .replace(R.id.mods_container, new git.artdeell.mojo.mods.ModsFragment()).commit();
        else if (old != null) getChildFragmentManager().beginTransaction().remove(old).commit();
    }

    private android.content.SharedPreferences stats() {
        return requireContext().getSharedPreferences("pico_stats", Context.MODE_PRIVATE);
    }

    private int launches() { return stats().getInt("launches", 0); }

    private void info(String title, String text) {
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(title).setMessage(text)
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private void openGameDirectory(Context context) {
        Instance instance = Instances.loadSelectedInstance();
        if(instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        File gameDirectory = instance.getGameDirectory();
        if(FileUtils.ensureDirectorySilently(gameDirectory)) {
            openPath(context, gameDirectory, false);
        }else {
            Toast.makeText(context, R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.setValue(ExtraConstants.REFRESH_ACCOUNT_SPINNER, true);
    }

    private void runInstallerWithConfirmation() {
        if(!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;
        mModInstallerLauncher.launch(null);
    }
}
