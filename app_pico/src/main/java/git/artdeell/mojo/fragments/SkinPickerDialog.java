package git.artdeell.mojo.fragments;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.kdt.mcgui.PicoSkin;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import git.artdeell.mojo.R;
import git.artdeell.mojo.authenticator.accounts.Account;
import git.artdeell.mojo.authenticator.accounts.Accounts;

/** Skin, wings and hat are picked separately from the assets and can be combined freely. */
final class SkinPickerDialog {
    private static final String[] TABS = {"Skinlar", "Qanotlar", "Bosh kiyim", "Qalqon", "Bayroq"};
    private static final int SKIN = 0, WINGS = 1, HAT = 2, SHIELD = 3, FLAG = 4;
    /** Same order as TABS. An empty name means "nothing". */
    private static final String[][][] ITEMS = {
            {{"ninja", "Ninja"}, {"ritsar", "Ritsar"}, {"astronavt", "Astronavt"}, {"qirol", "Qirol"},
                    {"dasturchi", "Dasturchi"}, {"futbolchi", "Futbolchi"}, {"robot", "Robot"}, {"sehrgar", "Sehrgar"},
                    {"qaroqchi", "Qaroqchi"}, {"oshpaz", "Oshpaz"}, {"askar", "Askar"}, {"sayohatchi", "Sayohatchi"},
                    {"banan", "Banan"}, {"panda", "Panda"}, {"qurbaqa", "Qurbaqa"}, {"pingvin", "Pingvin"},
                    {"tarvuz", "Tarvuz"}, {"zombi", "Zombi"}, {"skelet", "Skelet"}, {"uzaylik", "Uzaylik"},
                    {"farishta", "Farishta"}, {"ajdar", "Ajdar"}, {"kapalak", "Kapalak"}, {"yarasa", "Yarasa"},
                    {"qaqnus", "Qaqnus"}, {"muz", "Muz perisi"}, {"burgut", "Burgut"}, {"doppi", "Milliy"},
                    {"qorbobo", "Qorbobo"}, {"kovboy", "Kovboy"}, {"tsilindr", "Janob"}, {"viking", "Viking"},
                    {"quloqchin", "Geymer"}, {"quruvchi", "Quruvchi"}, {"bitiruvchi", "Bitiruvchi"}},
            {{"", "Qanotsiz"}, {"farishta", "Farishta"}, {"ajdar", "Ajdar"}, {"kapalak", "Kapalak"},
                    {"yarasa", "Yarasa"}, {"qaqnus", "Qaqnus"}, {"muz", "Muz"}, {"burgut", "Burgut"}},
            {{"", "Kiyimsiz"}, {"p_shoh", "★ Shoh toji"}, {"p_olmos", "★ Olmos toj"}, {"p_kumush", "★ Kumush toj"}, {"p_samuray", "★ Samuray"}, {"p_ajdar", "★ Ajdar"}, {"p_firavn", "★ Fir’avn"}, {"p_kiber", "★ Kiber"}, {"p_doppi", "★ Chust do‘ppi"}, {"doppi", "Do‘ppi"}, {"qorbobo", "Qorbobo"}, {"kovboy", "Kovboy"},
                    {"tsilindr", "Silindr"}, {"viking", "Viking"}, {"quloqchin", "Quloqchin"},
                    {"quruvchi", "Kaska"}, {"bitiruvchi", "Bitiruvchi"}, {"qirol", "Toj"}, {"baqa", "Baqa"}, {"panda", "Panda"}, {"akula", "Akula"}, {"qovoq", "Qovoq"}, {"kosmos", "Kosmonavt"}, {"ritsar", "Ritsar"}, {"ninja", "Ninja"}, {"pirat", "Pirat"}, {"tarvuz", "Tarvuz"}, {"kozoynak", "Ko‘zoynak"}, {"robot", "Robot"}, {"qahramon", "Superqahramon"}, {"sehrgar", "Sehrgar"}, {"gul", "Gulchambar"}, {"ot", "O‘t o‘chiruvchi"}},
            {{"", "Oddiy"}, {"ajdar", "Ajdar"}, {"burgut", "Burgut"}, {"qirol", "Qirol"}, {"muz", "Muz"},
                    {"qaqnus", "Qaqnus"}, {"ninja", "Ninja"}, {"ritsar", "Ritsar"}, {"qaroqchi", "Qaroqchi"},
                    {"yarasa", "Yarasa"}, {"chaqmoq", "Chaqmoq"}, {"milliy", "Milliy"},
                    {"yurak", "Yurak"}, {"yulduz", "Yulduz"}, {"quyosh", "Quyosh"}, {"qilich", "Qilich"}, {"archa", "Archa"}, {"olmos", "Olmos"}, {"bori", "Bo‘ri"}, {"mushuk", "Mushuk"}, {"langar", "Langar"}, {"panda", "Panda"}, {"zumrad", "Zumrad"}, {"lava", "Lava"}},
            {{"flag_uz", "O‘zbekiston"}, {"flag_us", "AQSH"}, {"flag_gb", "Buyuk Britaniya"}, {"flag_tr", "Turkiya"}, {"flag_kr", "Janubiy Koreya"}, {"flag_kp", "Shimoliy Koreya"}, {"flag_ru", "Rossiya"}, {"flag_kz", "Qozog‘iston"}, {"flag_tm", "Turkmaniston"}, {"flag_tj", "Tojikiston"}, {"flag_kg", "Qirg‘iziston"}, {"flag_cn", "Xitoy"}, {"flag_az", "Ozarbayjon"}, {"flag_jp", "Yaponiya"}, {"flag_in", "Hindiston"}, {"flag_pk", "Pokiston"}, {"flag_af", "Afg‘oniston"}, {"flag_ir", "Eron"}, {"flag_iq", "Iroq"}, {"flag_sa", "Saudiya"}, {"flag_ae", "BAA"}, {"flag_qa", "Qatar"}, {"flag_bh", "Bahrayn"}, {"flag_kw", "Quvayt"}, {"flag_om", "Ummon"}, {"flag_ye", "Yaman"}, {"flag_jo", "Iordaniya"}, {"flag_ps", "Falastin"}, {"flag_sy", "Suriya"}, {"flag_lb", "Livan"}, {"flag_cy", "Kipr"}, {"flag_ge", "Gruziya"}, {"flag_am", "Armaniston"}, {"flag_mn", "Mo‘g‘uliston"}, {"flag_np", "Nepal"}, {"flag_bt", "Butan"}, {"flag_bd", "Bangladesh"}, {"flag_lk", "Shri-Lanka"}, {"flag_mv", "Maldiv"}, {"flag_th", "Tailand"}, {"flag_vn", "Vyetnam"}, {"flag_la", "Laos"}, {"flag_kh", "Kambodja"}, {"flag_mm", "Myanma"}, {"flag_my", "Malayziya"}, {"flag_sg", "Singapur"}, {"flag_id", "Indoneziya"}, {"flag_ph", "Filippin"}, {"flag_bn", "Bruney"}, {"flag_tl", "Sharqiy Timor"}}
    };
    /** Front faces: skin x, skin y, overlay x, overlay y, width, height, preview x, preview y */
    private static final int[][] FRONT = {
            {8, 8, 40, 8, 8, 8, 4, 0}, {20, 20, 20, 36, 8, 12, 4, 8},
            {44, 20, 44, 36, 4, 12, 0, 8}, {36, 52, 52, 52, 4, 12, 12, 8},
            {4, 20, 4, 36, 4, 12, 4, 20}, {20, 52, 4, 52, 4, 12, 8, 20}
    };

    static void show(Context context, Runnable onChanged, Runnable openGallery) {
        int[] tab = {SKIN};

        GridView grid = new GridView(context);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(context, 96));
        int gap = dp(context, 8);
        grid.setHorizontalSpacing(gap);
        grid.setVerticalSpacing(gap);
        grid.setPadding(gap * 2, gap, gap * 2, gap);
        grid.setClipToPadding(false);
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return ITEMS[tab[0]].length; }
            @Override public Object getItem(int position) { return ITEMS[tab[0]][position][0]; }
            @Override public long getItemId(int position) { return position; }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView card = (TextView) convertView;
                if (card == null) {
                    card = new TextView(context);
                    card.setGravity(Gravity.CENTER_HORIZONTAL);
                    card.setTextColor(0xFFFFFFFF);
                    card.setTextSize(12);
                    card.setSingleLine();
                    card.setCompoundDrawablePadding(dp(context, 4));
                }
                String name = ITEMS[tab[0]][position][0];
                card.setBackgroundResource(selected(context, tab[0], name) ? R.drawable.pico_tile_accent : R.drawable.pico_tile);
                card.setPadding(0, dp(context, 8), 0, dp(context, 6));
                BitmapDrawable image = new BitmapDrawable(context.getResources(), preview(context, tab[0], name));
                image.setFilterBitmap(false);
                image.setBounds(0, 0, dp(context, 84), dp(context, 96));
                card.setCompoundDrawables(null, image, null, null);
                card.setText(ITEMS[tab[0]][position][1]);
                return card;
            }
        };
        grid.setAdapter(adapter);

        TextView hint = new TextView(context);
        hint.setTextSize(12);
        hint.setPadding(gap * 2, 0, gap * 2, 0);
        hint.setText("Uchadigan qanot o‘yinda elytra kiyganda ko‘rinadi.");
        hint.setVisibility(View.GONE);

        LinearLayout tabs = new LinearLayout(context);
        Button[] buttons = new Button[TABS.length];
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            Button button = buttons[i] = new Button(context);
            button.setText(TABS[i]);
            button.setTextSize(12);
            button.setAllCaps(false);
            button.setAlpha(i == SKIN ? 1f : 0.5f);
            button.setOnClickListener(v -> {
                tab[0] = index;
                for (Button b : buttons) b.setAlpha(b == v ? 1f : 0.5f);
                hint.setVisibility(index == WINGS ? View.VISIBLE : View.GONE);
                adapter.notifyDataSetChanged();
                grid.setSelection(0);
            });
            tabs.addView(button, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(tabs);
        content.addView(hint);
        content.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle("Skin tanlang")
                .setView(content)
                .setPositiveButton("Tayyor", null)
                .setNeutralButton("Galereyadan", (d, w) -> openGallery.run())
                .show();
        // The dialog stays open, so a skin, wings and a hat can be combined
        grid.setOnItemClickListener((parent, view, position, id) -> {
            if (!use(context, tab[0], ITEMS[tab[0]][position][0])) return;
            adapter.notifyDataSetChanged();
            onChanged.run();
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(context.getResources().getDisplayMetrics().widthPixels * 9 / 10,
                    context.getResources().getDisplayMetrics().heightPixels * 9 / 10);
        }
    }

    private static boolean use(Context context, int tab, String name) {
        try {
            if (tab == SKIN) {
                copy(context, "skins/" + name + ".png", PicoSkin.customFile());
            } else if (tab >= SHIELD) {
                put(context, "shields/", name, PicoSkin.shieldFile());
            } else {
                ensureSkin(context);
                if (tab == WINGS) {
                    put(context, "wings/", name, PicoSkin.wingsFile());
                    put(context, "wingbacks/", name, PicoSkin.backFile());
                } else {
                    put(context, "hats/", name, PicoSkin.hatFile());
                }
            }
        } catch (IOException e) {
            Toast.makeText(context, "Skin saqlanmadi", Toast.LENGTH_LONG).show();
            return false;
        }
        Account account = Accounts.getCurrent();
        if (tab < SHIELD && account != null && !account.isLocal())
            Toast.makeText(context, "Onlayn akkauntda o‘z skiningiz ishlatiladi", Toast.LENGTH_LONG).show();
        return true;
    }

    private static void put(Context context, String folder, String name, File to) throws IOException {
        if (name.isEmpty()) to.delete();
        else copy(context, folder + name + ".png", to);
    }

    /** Wings and hats need a skin underneath: without a choice, the launcher's default one is saved. */
    private static void ensureSkin(Context context) throws IOException {
        if (PicoSkin.customFile().isFile()) return;
        try (OutputStream out = new FileOutputStream(PicoSkin.customFile())) {
            defaultSkin(context).compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static Bitmap defaultSkin(Context context) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        return BitmapFactory.decodeResource(context.getResources(), R.drawable.pico_skin, options);
    }

    private static void copy(Context context, String asset, File to) throws IOException {
        try (InputStream in = context.getAssets().open(asset);
             OutputStream out = new FileOutputStream(to)) {
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        }
    }

    /** Whether the saved file is the one this card would save. */
    private static boolean selected(Context context, int tab, String name) {
        File file = tab == SKIN ? PicoSkin.customFile() : tab == WINGS ? PicoSkin.wingsFile()
                : tab == HAT ? PicoSkin.hatFile() : PicoSkin.shieldFile();
        if (name.isEmpty()) return !file.exists();
        if (!file.isFile()) return false;
        String folder = tab == SKIN ? "skins/" : tab == WINGS ? "wings/" : tab == HAT ? "hats/" : "shields/";
        try (InputStream a = context.getAssets().open(folder + name + ".png");
             InputStream b = new FileInputStream(file)) {
            int x;
            do {
                x = a.read();
                if (x != b.read()) return false;
            } while (x >= 0);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static Bitmap load(Context context, String asset) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        try (InputStream in = context.getAssets().open(asset)) {
            return BitmapFactory.decodeStream(in, null, options);
        }
    }

    private static Bitmap saved(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    /**
     * 28x32 units, two pixels per unit. A skin card shows just that skin; wing and hat cards
     * show the chosen skin wearing the item.
     */
    private static Bitmap preview(Context context, int tab, String name) {
        Bitmap result = Bitmap.createBitmap(112, 128, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.scale(4, 4);
        try {
            if (tab >= SHIELD) {
                if (!name.isEmpty()) canvas.drawBitmap(load(context, "shields/" + name + ".png"),
                        flagFace(context, name), new Rect(8, 5, 20, 27), null);
                return result;
            }
            Bitmap skin, hat = null, back = null, wings = null;
            if (tab == SKIN) {
                skin = load(context, "skins/" + name + ".png");
            } else {
                skin = saved(PicoSkin.customFile());
                if (!PicoSkin.valid(skin)) skin = defaultSkin(context);
                if (tab == WINGS) {
                    hat = saved(PicoSkin.hatFile());
                    if (!name.isEmpty()) {
                        wings = load(context, "wings/" + name + ".png");
                        back = load(context, "wingbacks/" + name + ".png");
                    }
                } else {
                    back = saved(PicoSkin.backFile());
                    if (!name.isEmpty()) hat = load(context, "hats/" + name + ".png");
                }
            }
            if (skin == null) return result;
            skin = PicoSkin.compose(skin, hat, back);
            if (wings != null) {
                int k = wings.getWidth() / 64;
                for (int side = 0; side < 2; side++) {
                    canvas.save();
                    if (side == 1) canvas.scale(-1, 1, 14, 0);
                    canvas.rotate(14, 12, 8);
                    canvas.drawBitmap(wings, new Rect(36 * k, 2 * k, 46 * k, 22 * k), new Rect(4, 8, 14, 28), null);
                    canvas.restore();
                }
            }
            int k = skin.getWidth() / 64;
            for (int[] f : FRONT) {
                Rect to = new Rect(f[6] + 6, f[7], f[6] + 6 + f[4], f[7] + f[5]);
                canvas.drawBitmap(skin, new Rect(f[0] * k, f[1] * k, (f[0] + f[4]) * k, (f[1] + f[5]) * k), to, null);
                canvas.drawBitmap(skin, new Rect(f[2] * k, f[3] * k, (f[2] + f[4]) * k, (f[3] + f[5]) * k), to, null);
            }
        } catch (IOException e) {
            android.util.Log.w("SkinPickerDialog", "Cannot read " + name, e);
        }
        return result;
    }

    /** Front face of a shield texture: 128px skins and 256px flags. */
    private static Rect flagFace(Context context, String name) throws IOException {
        int s = load(context, "shields/" + name + ".png").getWidth() / 64;
        return new Rect(s, s, 13 * s, 23 * s);
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
