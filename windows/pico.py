import hashlib, json, os, re, shutil, subprocess, sys, threading, webbrowser
import tkinter as tk
from tkinter import ttk, messagebox, simpledialog
import requests
import minecraft_launcher_lib as mll

BG, PANEL, CARD, LINE = "#0E0F0E", "#121511", "#1D221B", "#2A3226"
LIME, FG, GREY = "#9BFF0A", "#FFFFFF", "#9AA394"
REDIRECT = "http://localhost"
APPDATA = os.getenv("APPDATA") or os.path.expanduser("~")
MC = os.path.join(APPDATA, ".picolauncher")
FOLDERS = ("versions", "libraries", "assets", "runtime", "mods", "resourcepacks",
           "shaderpacks", "saves", "screenshots", "config", "logs")
for name in FOLDERS:
    os.makedirs(os.path.join(MC, name), exist_ok=True)
CFG = os.path.join(MC, "pico.json")
OLD_CFG = os.path.join(APPDATA, "PicoLauncher.json")
cfg = {}
for path in (CFG, OLD_CFG):
    try:
        with open(path, encoding="utf-8") as f: cfg = json.load(f)
        break
    except (OSError, ValueError):
        pass

def save():
    with open(CFG, "w", encoding="utf-8") as f: json.dump(cfg, f)

def ui(fn, *a): root.after(0, fn, *a)
def say(text): ui(status.set, text)
def fail(e):
    ui(messagebox.showerror, "PicoLauncher", str(e) or type(e).__name__)
def busy(on): play.config(state="disabled" if on else "normal")
def run(fn):
    busy(True)
    def work():
        try: fn()
        except Exception as e: fail(e)
        finally:
            ui(busy, False); say("Tayyor")
    threading.Thread(target=work, daemon=True).start()

def remember(data):
    if "name" not in data: raise RuntimeError("Bu hisobda Minecraft topilmadi.")
    cfg.update(name=data["name"], uuid=data["id"], refresh=data["refresh_token"], auth_mode="microsoft"); save()
    ui(account.set, "Microsoft: " + data["name"])
    return data

def login():
    cid = cfg.get("client_id") or simpledialog.askstring("Pico", "Azure ilova Client ID:", parent=root)
    if not cid: return
    cfg["client_id"] = cid.strip(); save()
    url, state, verifier = mll.microsoft_account.get_secure_login_data(cfg["client_id"], REDIRECT)
    webbrowser.open(url)
    back = simpledialog.askstring("Pico", "Kirgandan keyin brauzer manzilini to'liq nusxalab shu yerga qo'ying:", parent=root)
    if not back: return
    def finish():
        code = mll.microsoft_account.parse_auth_code_url(back.strip(), state)
        remember(mll.microsoft_account.complete_login(cfg["client_id"], None, REDIRECT, code, verifier))
    run(finish)

def offline_uuid(username):
    # Minecraft Java offline UUID: UUID.nameUUIDFromBytes("OfflinePlayer:<name>")
    raw = bytearray(hashlib.md5(("OfflinePlayer:" + username).encode("utf-8")).digest())
    raw[6] = (raw[6] & 0x0F) | 0x30
    raw[8] = (raw[8] & 0x3F) | 0x80
    return raw.hex()

def local_login():
    username = simpledialog.askstring("Local akkaunt", "Minecraft username kiriting (3–16 belgi):", parent=root)
    if username is None:
        return
    username = username.strip()
    if not re.fullmatch(r"[A-Za-z0-9_]{3,16}", username):
        messagebox.showerror("Noto'g'ri username", "Username 3–16 belgidan iborat bo'lsin. Faqat lotin harflari, raqamlar va _ ishlatiladi.", parent=root)
        return
    cfg.update(local_username=username, auth_mode="local")
    save()
    account.set("Local: " + username)
    status.set("Local akkaunt tanlandi")

def auth():
    # Local profil Microsoft tokenisiz, faqat offline/local o'yin uchun ishlaydi.
    if cfg.get("auth_mode") == "local":
        username = cfg.get("local_username", "")
        if not username:
            raise RuntimeError("Avval 'Local akkaunt' tugmasi orqali username yarating.")
        return {"username": username, "uuid": offline_uuid(username), "token": "0"}
    if not cfg.get("refresh"):
        raise RuntimeError("Avval Local akkaunt yarating yoki Microsoft hisobiga kiring.")
    try:
        d = remember(mll.microsoft_account.complete_refresh(cfg["client_id"], None, REDIRECT, cfg["refresh"]))
        return {"username": d["name"], "uuid": d["id"], "token": d["access_token"]}
    except requests.ConnectionError:
        return {"username": cfg["name"], "uuid": cfg["uuid"], "token": "0"}

FPS_MODS = ("sodium", "lithium", "ferrite-core", "entityculling", "immediatelyfast",
            "modernfix", "badoptimizations", "moreculling")
JVM_FLAGS = ["-XX:+UnlockExperimentalVMOptions", "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=37",
             "-XX:+ParallelRefProcEnabled", "-XX:+DisableExplicitGC", "-XX:+AlwaysPreTouch", "-XX:G1NewSizePercent=20", "-XX:G1ReservePercent=20", "-XX:G1HeapRegionSize=32M"]

FPS_OPTIONS = {"enableVsync": "false", "maxFps": "260", "renderDistance": "6", "simulationDistance": "5",
               "graphicsMode": "0", "renderClouds": '"false"', "particles": "2", "mipmapLevels": "0",
               "entityShadows": "false", "biomeBlendRadius": "0"}

def fps_options():
    # Bir marta qo'llanadi, keyin o'yinchining sozlamalari saqlanadi.
    if cfg.get("fps_preset") == 2: return
    path = os.path.join(MC, "options.txt")
    data = {}
    if os.path.exists(path):
        with open(path, encoding="utf-8") as f:
            data = dict(line.rstrip("\n").split(":", 1) for line in f if ":" in line)
    data.update(FPS_OPTIONS)
    with open(path, "w", encoding="utf-8") as f:
        f.writelines(f"{k}:{v}\n" for k, v in data.items())
    cfg["fps_preset"] = 2; save()

def mouse_options(full_screen):
    # Sensorli rejim o'chiq: ekran tugmalari yo'q, kamera sichqonchada.
    path = os.path.join(MC, "options.txt")
    data = {}
    if os.path.exists(path):
        with open(path, encoding="utf-8") as f:
            data = dict(line.rstrip("\n").split(":", 1) for line in f if ":" in line)
    data.update(touchscreen="false", rawMouseInput="true", fullscreen="true" if full_screen else "false")
    with open(path, "w", encoding="utf-8") as f:
        f.writelines(f"{k}:{v}\n" for k, v in data.items())

def fps_mods(game):
    folder = os.path.join(MC, "fps-mods", game)
    os.makedirs(folder, exist_ok=True)
    head = {"User-Agent": "PicoLauncher/1.9.2"}
    queue, seen, done = list(FPS_MODS), set(), set()
    while queue:
        mod = queue.pop(0)
        if mod in seen: continue
        seen.add(mod)
        try:
            r = requests.get(f"https://api.modrinth.com/v2/project/{mod}/version", headers=head, timeout=20,
                             params={"loaders": '["fabric"]', "game_versions": json.dumps([game])})
            r.raise_for_status()
            found = r.json()
            if not found: continue
            best = next((v for v in found if v["version_type"] == "release"), found[0])
            if best["project_id"] in done: continue
            done.add(best["project_id"])
            file = next((f for f in best["files"] if f["primary"]), best["files"][0])
            target = os.path.join(folder, best["project_id"] + ".jar")
            queue += [d["project_id"] for d in best["dependencies"]
                      if d["dependency_type"] == "required" and d.get("project_id")]
            if os.path.exists(target): continue
            say("FPS mod: " + mod)
            data = requests.get(file["url"], headers=head, timeout=60)
            data.raise_for_status()
            if hashlib.sha1(data.content).hexdigest() != file["hashes"]["sha1"]: continue
            with open(target, "wb") as out: out.write(data.content)
        except requests.RequestException:
            continue
    return folder

def fabric(game, cb):
    loader = mll.mod_loader.get_mod_loader("fabric")
    try:
        if not loader.is_minecraft_version_supported(game): return game, None
        build = loader.get_latest_loader_version(game)
        ver = loader.install(game, MC, loader_version=build, callback=cb)
    except requests.RequestException:
        local = [v["id"] for v in mll.utils.get_installed_versions(MC)
                 if v["id"].startswith("fabric-loader-") and v["id"].endswith("-" + game)]
        if not local: return game, None
        ver = local[-1]
    return ver, fps_mods(game)

def fabric_only(game, cb):
    loader = mll.mod_loader.get_mod_loader("fabric")
    return loader.install(game, MC, loader_version=loader.get_latest_loader_version(game), callback=cb)

def prefer_gpu(java):
    if not os.path.isabs(java): return
    try:
        import winreg
        with winreg.CreateKey(winreg.HKEY_CURRENT_USER, r"Software\Microsoft\DirectX\UserGpuPreferences") as key:
            winreg.SetValueEx(key, java, 0, winreg.REG_SZ, "GpuPreference=2;")
    except (ImportError, OSError):
        pass

def ensure_java(ver, cb):
    # Kompyuterda Java bo'lmasa ham ishlashi uchun Mojang Java'sini yuklaydi.
    info = mll.runtime.get_version_runtime_information(ver, MC)
    name = info["name"] if info else "jre-legacy"
    java = mll.runtime.get_executable_path(name, MC)
    try:
        mll.runtime.install_jvm_runtime(name, MC, callback=cb)
        java = mll.runtime.get_executable_path(name, MC)
    except requests.RequestException:
        if not java: raise
    java = java or shutil.which("java")
    if not java:
        raise RuntimeError("Java yuklanmadi. Internet va antivirusni tekshirib, qayta urinib ko'ring.")
    # Fabric o'rnatuvchisi "java" buyrug'ini PATH dan qidiradi.
    os.environ["PATH"] = os.path.dirname(java) + os.pathsep + os.environ.get("PATH", "")
    return java

INSTALLED = " \u2014 O\u02bbrnatilgan"

def installed(ver):
    base = os.path.join(MC, "versions", ver, ver)
    return os.path.exists(base + ".jar") and os.path.exists(base + ".json")

def label(ver):
    return "PicoLauncher " + ver + (INSTALLED if installed(ver) else "")

def picked():
    return version.get().removeprefix("PicoLauncher ").removesuffix(INSTALLED)

def show_versions(ids, current=""):
    names = [label(i) for i in ids]
    box.config(values=names)
    if current in ids: version.set(label(current))
    elif names: version.set(names[0])

def start():
    ver, gb, fast = picked(), ram.get(), boost.get()
    screen = full.get()
    if not ver: return
    cfg.update(fullscreen=screen, ram=gb, launches=cfg.get("launches", 0) + 1); save()
    def work():
        opts = auth()
        opts.update(jvmArguments=[f"-Xms{gb}G", f"-Xmx{gb}G", "-Dminecraft.launcher.brand=PicoLauncher", *JVM_FLAGS], launcherName="PicoLauncher", launcherVersion="1.9.2")
        total = [1]
        cb = {"setStatus": say, "setMax": lambda m: total.__setitem__(0, m or 1),
              "setProgress": lambda v: ui(bar.config, {"value": v * 100 / total[0]})}
        try:
            mll.install.install_minecraft_version(ver, MC, callback=cb)
        except requests.ConnectionError:
            if ver not in [v["id"] for v in mll.utils.get_installed_versions(MC)]: raise
        ui(lambda: show_versions([v.removeprefix("PicoLauncher ").removesuffix(INSTALLED)
                                  for v in box.cget("values")], ver))
        play_ver = ver
        opts["executablePath"] = ensure_java(ver, cb)
        mouse_options(screen)
        apply_skin(ver)
        own = mods_dir(ver)
        has_mods = any(n.endswith(".jar") for n in os.listdir(own))
        if fast: fps_options()
        if fast or has_mods:
            play_ver, mods = fabric(ver, cb) if fast else (fabric_only(ver, cb), None)
            folders = [f for f in (mods, own if has_mods else None) if f]
            if folders: opts["jvmArguments"].append("-Dfabric.addMods=" + os.pathsep.join(folders))
        cmd = mll.command.get_minecraft_command(play_ver, MC, opts)
        if "--versionType" in cmd: cmd[cmd.index("--versionType") + 1] = "PicoLauncher"
        prefer_gpu(cmd[0])
        say("O'yin ishga tushdi")
        ui(root.withdraw)
        try:
            log = os.path.join(MC, "logs", "pico-game.log")
            with open(log, "w", encoding="utf-8") as out:
                code = subprocess.run(cmd, cwd=MC, stdout=out, stderr=subprocess.STDOUT,
                                      creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0)
                                      | getattr(subprocess, "ABOVE_NORMAL_PRIORITY_CLASS", 0)).returncode
            if code:
                raise RuntimeError(f"O'yin xato bilan yopildi ({code}).\nLog: {log}")
        finally:
            ui(root.deiconify)
    run(work)

def open_folder(name=""):
    os.startfile(os.path.join(MC, name))

def versions():
    try: ids = [v["id"] for v in mll.utils.get_version_list() if v["type"] == "release"]
    except requests.RequestException: ids = [v["id"] for v in mll.utils.get_installed_versions(MC)]
    ui(show_versions, ids)

import ctypes, io, zipfile
from tkinter import filedialog
from PIL import Image, ImageTk

HEAD = {"User-Agent": "PicoLauncher/1.0"}
SKIN = os.path.join(MC, "pico_skin.png")
NAMES = ("Steve", "Alex", "Ari", "Efe", "Kai", "Makena", "Noor", "Sunny", "Zuri")
RES = getattr(sys, "_MEIPASS", os.path.dirname(os.path.abspath(__file__)))

def mods_dir(game):
    path = os.path.join(MC, "pico-mods", game); os.makedirs(path, exist_ok=True); return path

# ---------- skin va personajlar ----------
def valid_skin(data):
    img = Image.open(io.BytesIO(data)).convert("RGBA")
    return img if img.size == (64, 64) else None

def current_skin():
    try:
        if cfg.get("auth_mode") == "microsoft":
            return valid_skin(requests.get("https://mineskin.eu/skin/" + cfg["name"], headers=HEAD, timeout=20).content)
        with open(SKIN, "rb") as f: return valid_skin(f.read())
    except (OSError, KeyError, requests.RequestException): return None

def use_character(name):
    base = os.path.join(MC, "versions")
    for v in os.listdir(base):
        try:
            with zipfile.ZipFile(os.path.join(base, v, v + ".jar")) as z:
                data = z.read(f"assets/minecraft/textures/entity/player/wide/{name.lower()}.png")
        except (OSError, KeyError, zipfile.BadZipFile): continue
        with open(SKIN, "wb") as out: out.write(data)
        refresh_hero(); return
    messagebox.showinfo("Pico", "Avval 1.19.3 yoki yangi versiyani bir marta ishga tushiring.")

def pick_skin():
    path = filedialog.askopenfilename(filetypes=[("Skin PNG", "*.png")])
    if not path: return
    with open(path, "rb") as f: data = f.read()
    if not valid_skin(data): return messagebox.showerror("Pico", "64x64 PNG skin tanlang.")
    with open(SKIN, "wb") as out: out.write(data)
    refresh_hero()

def apply_skin(game):
    pack = os.path.join(MC, "resourcepacks", "PicoSkin.zip")
    use = cfg.get("auth_mode") == "local" and os.path.exists(SKIN)
    if use:
        nums = [int(n) for n in re.findall(r"\d+", game)] + [0, 0]
        fmt = {"min_format": 69, "max_format": 999} if nums[:3] >= [1, 21, 9] else {"pack_format": 15}
        with zipfile.ZipFile(pack, "w") as z:
            z.writestr("pack.mcmeta", json.dumps({"pack": {"description": "Pico skin", **fmt}}))
            base = "assets/minecraft/textures/entity/"
            for n in ("steve", "alex"): z.write(SKIN, f"{base}{n}.png")
            for n in NAMES:
                for arm in ("wide", "slim"): z.write(SKIN, f"{base}player/{arm}/{n.lower()}.png")
    elif os.path.exists(pack): os.remove(pack)
    else: return
    path = os.path.join(MC, "options.txt")
    lines = []
    if os.path.exists(path):
        with open(path, encoding="utf-8") as f: lines = f.read().splitlines()
    for key in ("resourcePacks:", "incompatibleResourcePacks:"):
        old = next((l for l in lines if l.startswith(key)), None)
        items = json.loads(old[len(key):]) if old else (["vanilla"] if key == "resourcePacks:" else [])
        items = [i for i in items if not i.endswith("PicoSkin.zip")] + (["file/PicoSkin.zip"] if use else [])
        lines = [l for l in lines if not l.startswith(key)] + [key + json.dumps(items)]
    with open(path, "w", encoding="utf-8") as f: f.write("\n".join(lines) + "\n")

# ---------- oyna ----------
try: ctypes.windll.shcore.SetProcessDpiAwareness(1)
except (AttributeError, OSError): pass
root = tk.Tk()
try: root.iconbitmap(default=os.path.join(RES, "pico.ico"))
except tk.TclError: pass
root.title("PicoLauncher"); root.config(bg=BG); root.geometry("1280x720"); root.minsize(1000, 600)
try: root.state("zoomed")
except tk.TclError: pass
root.bind("<F11>", lambda e: root.attributes("-fullscreen", not root.attributes("-fullscreen")))
ttk.Style().theme_use("clam")
NEON, DARK = "#5CFF3B", "#0D1410"

art = tk.Canvas(root, bg=BG, highlightthickness=0); art.place(relwidth=1, relheight=1)
back = Image.open(os.path.join(RES, "bg.jpg"))
skin = None

def paint(event=None):
    global photo
    w, h = art.winfo_width(), art.winfo_height()
    k = max(w / back.width, h / back.height)
    photo = ImageTk.PhotoImage(back.resize((int(back.width * k) + 1, int(back.height * k) + 1)))
    art.delete("all"); art.create_image(w // 2, h // 2, image=photo)
    art.create_text(w * .03, h * .07, anchor="w", text="Pico Launcher", fill=NEON, font=("Segoe UI", 30, "bold"))
    art.create_text(w * .03, h * .13, anchor="w", text="Play. Enjoy. No Lag.", fill=FG, font=("Segoe UI", 12))
    u = h * .016
    cx, top = w * .40, h * .22
    art.create_oval(cx - 11 * u, top + 29 * u, cx + 11 * u, top + 35 * u, outline=NEON, width=3)
    if not skin: return
    # (x, y, eni, bo'yi, asosiy UV, ustki qatlam UV): old tomondan ko'rinish
    for x, y, pw, ph, base, over in ((-4, 0, 8, 8, (8, 8), (40, 8)), (-4, 8, 8, 12, (20, 20), (20, 36)),
            (-8, 8, 4, 12, (44, 20), (44, 36)), (4, 8, 4, 12, (36, 52), (52, 52)),
            (-4, 20, 4, 12, (4, 20), (4, 36)), (0, 20, 4, 12, (20, 52), (4, 52))):
        for tx, ty in (base, over):
            for i in range(pw):
                for j in range(ph):
                    r, g, b, a = skin.getpixel((tx + i, ty + j))
                    if a < 128: continue
                    px, py = cx + (x + i) * u, top + (y + j) * u
                    art.create_rectangle(px, py, px + u + 1, py + u + 1, width=0, fill=f"#{r:02x}{g:02x}{b:02x}")
art.bind("<Configure>", paint)

def refresh_hero():
    def work():
        img = current_skin()
        def done():
            global skin
            skin = img; paint()
        ui(done)
    threading.Thread(target=work, daemon=True).start()

def button(parent, value, cmd, bg=DARK, fg=FG, size=11):
    return tk.Button(parent, text=value, command=cmd, bg=bg, fg=fg, activebackground=LINE, activeforeground=FG,
                     relief="flat", bd=0, highlightthickness=1, highlightbackground=LINE, cursor="hand2",
                     font=("Segoe UI", size, "bold"))

def at(widget, x0, y0, x1, y1):
    # koordinatalar 1672x941 maketdan olingan
    widget.place(relx=x0 / 1672, rely=y0 / 941, relwidth=(x1 - x0) / 1672, relheight=(y1 - y0) / 941)
    return widget

# ---------- modlar ----------
panel = tk.Frame(root, bg=DARK)
query, order, category, tab = tk.StringVar(), tk.StringVar(value="Eng mashhur"), tk.StringVar(), tk.StringVar(value="catalog")
SORTS = {"Eng mashhur": "downloads", "Eng ko'p yoqtirilgan": "follows", "Eng yangi": "newest"}
icons, request = [], [0]

def radios(var, items):
    row = tk.Frame(panel, bg=DARK); row.pack(fill="x", padx=8, pady=3)
    for title, value in items:
        tk.Radiobutton(row, text=title, value=value, variable=var, command=lambda: load(), indicatoron=False,
                       bg=CARD, fg=FG, selectcolor="#1E8F22", bd=0, padx=10, pady=4).pack(side="left", expand=True, fill="x", padx=2)

radios(tab, (("Katalog", "catalog"), ("Mening modlarim", "mine")))
bar_row = tk.Frame(panel, bg=DARK); bar_row.pack(fill="x", padx=10)
entry = tk.Entry(bar_row, textvariable=query, bg=CARD, fg=FG, insertbackground=FG, relief="flat", font=("Segoe UI", 12))
entry.pack(side="left", fill="x", expand=True, ipady=4); entry.bind("<Return>", lambda e: load())
sorter = ttk.Combobox(bar_row, textvariable=order, values=list(SORTS), state="readonly", width=20)
sorter.pack(side="left", padx=6); sorter.bind("<<ComboboxSelected>>", lambda e: load())
radios(category, (("Hammasi", ""), ("Optimizatsiya", "optimization"), ("Yangi narsalar", "adventure equipment mobs worldgen"), ("Kosmetika", "decoration")))
view = tk.Canvas(panel, bg=DARK, highlightthickness=0); scroll = tk.Scrollbar(panel, command=view.yview)
scroll.pack(side="right", fill="y"); view.pack(fill="both", expand=True, padx=8); view.config(yscrollcommand=scroll.set)
cards = tk.Frame(view, bg=DARK); win = view.create_window(0, 0, window=cards, anchor="nw")
cards.bind("<Configure>", lambda e: view.config(scrollregion=view.bbox("all")))
view.bind("<Configure>", lambda e: view.itemconfig(win, width=e.width))
root.bind_all("<MouseWheel>", lambda e: panel.winfo_ismapped() and view.yview_scroll(-e.delta // 120, "units"))

def card(title, info, actions):
    f = tk.Frame(cards, bg=CARD); f.pack(fill="x", pady=3)
    pic = tk.Label(f, bg=CARD); pic.pack(side="left", padx=8, pady=8)
    made = []
    for name, cmd in actions:
        b = button(f, name, None, "#1E8F22", size=9); b.config(command=lambda c=cmd, b=b: c(b))
        b.pack(side="right", padx=5, ipadx=8); made.append(b)
    for value, color in ((title, FG), (info, GREY)):
        tk.Label(f, text=value, bg=CARD, fg=color, anchor="w", justify="left", wraplength=420).pack(fill="x")
    return pic

def load():
    for child in cards.winfo_children(): child.destroy()
    icons.clear(); view.yview_moveto(0); request[0] += 1
    game, mine = picked(), tab.get() == "mine"
    if mine:
        folder = mods_dir(game)
        for name in sorted(os.listdir(folder)):
            if not name.endswith((".jar", ".jar.disabled")): continue
            path, off = os.path.join(folder, name), name.endswith(".disabled")
            def toggle(b, path=path, off=off): os.rename(path, path[:-9] if off else path + ".disabled"); load()
            def delete(b, path=path):
                if messagebox.askyesno("Pico", "Mod o'chirilsinmi?"): os.remove(path); load()
            card(name.removesuffix(".disabled"), "O'chirib qo'yilgan" if off else "Yoqilgan",
                 (("O'chirish", delete), ("Yoqish" if off else "O'chirib qo'yish", toggle)))
        return
    facets = [["project_type:mod"], ["categories:fabric"], ["versions:" + game]]
    if category.get(): facets.append(["categories:" + c for c in category.get().split()])
    params = {"query": query.get(), "index": SORTS[order.get()], "limit": 20, "facets": json.dumps(facets)}
    number = request[0]
    def work():
        try:
            r = requests.get("https://api.modrinth.com/v2/search", headers=HEAD, params=params, timeout=20)
            r.raise_for_status(); hits = r.json()["hits"]
        except requests.RequestException as e: return fail(e)
        def show():
            if number != request[0]: return
            pictures = []
            for m in hits:
                done = os.path.exists(os.path.join(mods_dir(game), m["project_id"] + ".jar"))
                def get(b, m=m): install(m["project_id"], game, b)
                pic = card(m["title"], f"{m['description']}\n⬇ {m['downloads']:,}", (("O'rnatildi" if done else "O'rnatish", get),))
                pictures.append((pic, m.get("icon_url")))
            threading.Thread(target=load_icons, args=(pictures, number), daemon=True).start()
        ui(show)
    threading.Thread(target=work, daemon=True).start()

def load_icons(pictures, number):
    for label_, url in pictures:
        if number != request[0]: return
        try: img = Image.open(io.BytesIO(requests.get(url, headers=HEAD, timeout=15).content)).convert("RGBA").resize((48, 48))
        except (requests.RequestException, OSError, ValueError): continue
        def put(l=label_, i=img):
            if not l.winfo_exists(): return
            icons.append(ImageTk.PhotoImage(i)); l.config(image=icons[-1])
        ui(put)

def install(project, game, clicked):
    clicked.config(text="Yuklanmoqda…", state="disabled")
    def work():
        queue, seen, text_ = [project], set(), "O'rnatildi"
        try:
            while queue:
                mod = queue.pop()
                target = os.path.join(mods_dir(game), mod + ".jar")
                if mod in seen or os.path.exists(target): continue
                seen.add(mod)
                r = requests.get(f"https://api.modrinth.com/v2/project/{mod}/version", headers=HEAD, timeout=20,
                                 params={"loaders": '["fabric"]', "game_versions": json.dumps([game])})
                r.raise_for_status(); found = r.json()
                if not found: raise RuntimeError("Mos fayl yo'q")
                best = next((v for v in found if v["version_type"] == "release"), found[0])
                queue += [d["project_id"] for d in best["dependencies"] if d["dependency_type"] == "required" and d.get("project_id")]
                file = next((f for f in best["files"] if f["primary"]), best["files"][0])
                data = requests.get(file["url"], headers=HEAD, timeout=90); data.raise_for_status()
                if hashlib.sha1(data.content).hexdigest() != file["hashes"]["sha1"]: raise RuntimeError("Fayl buzilgan")
                with open(target, "wb") as out: out.write(data.content)
        except Exception as e:
            text_ = "O'rnatish"; fail(e)
        ui(lambda: clicked.winfo_exists() and clicked.config(text=text_, state="normal" if text_ == "O'rnatish" else "disabled"))
    threading.Thread(target=work, daemon=True).start()

def show_mods(kind=""):
    if not picked(): return messagebox.showinfo("Pico", "Versiyalar hali yuklanmadi.")
    category.set(kind); at(panel, 260, 165, 1650, 925); panel.lift(); load()

# ---------- bosh menyu ----------
version, ram, boost = tk.StringVar(), tk.IntVar(value=cfg.get("ram", 2)), tk.BooleanVar(value=True)
full = tk.BooleanVar(value=cfg.get("fullscreen", True))
account = tk.StringVar(value=("Local: " + cfg.get("local_username", "")) if cfg.get("auth_mode") == "local"
                       else cfg.get("name") or "Akkaunt qo'shish")

def account_menu():
    m = tk.Menu(root, tearoff=0)
    m.add_command(label="Local akkaunt", command=lambda: (local_login(), refresh_hero()))
    m.add_command(label="Microsoft bilan kirish", command=login)
    m.tk_popup(*root.winfo_pointerxy())

def settings():
    w = tk.Toplevel(root, bg=DARK); w.title("Sozlamalar")
    tk.Label(w, text="Xotira (GB)", bg=DARK, fg=FG).pack(padx=40, pady=(20, 4))
    ttk.Combobox(w, textvariable=ram, values=[1, 2, 3, 4, 6, 8], state="readonly").pack()
    for title, var in (("FPS boost (Fabric + Sodium)", boost), ("To'liq ekran", full)):
        tk.Checkbutton(w, text=title, variable=var, bg=DARK, fg=FG, selectcolor=CARD).pack(anchor="w", padx=30, pady=6)

def run_jar():
    path = filedialog.askopenfilename(filetypes=[("Java", "*.jar")])
    ver = picked()
    if not path or not ver: return
    def work():
        cb = {"setStatus": say}
        mll.install.install_minecraft_version(ver, MC, callback=cb)
        subprocess.Popen([ensure_java(ver, cb), "-jar", path], cwd=MC)
    run(work)

def characters():
    m = tk.Menu(root, tearoff=0)
    for n in NAMES: m.add_command(label=n, command=lambda n=n: use_character(n))
    m.tk_popup(*root.winfo_pointerxy())

def info(title, value): messagebox.showinfo(title, value)
def awards():
    n = cfg.get("launches", 0)
    info("Yutuqlar", "\n".join(f"{'✅' if n >= k else '🔒'} {k} marta o'ynash" for k in (1, 10, 50)))

account_button = at(button(root, "", account_menu), 1325, 25, 1640, 95); account_button.config(textvariable=account)
for i, (title, cmd) in enumerate((("🏠 Asosiy", panel.place_forget), ("🧩 Modlar", show_mods),
                                  ("⚙ Sozlamalar", settings), ("📁 O'yin papkasi", lambda: open_folder()))):
    at(button(root, title, cmd), 25, 175 + i * 130, 225, 290 + i * 130)
box = ttk.Combobox(root, textvariable=version, state="readonly", font=("Segoe UI", 13))
at(box, 1105, 210, 1645, 290)
box.bind("<<ComboboxSelected>>", lambda e: panel.winfo_ismapped() and load())
at(button(root, "🧩 Mod qo'shish", show_mods), 1105, 325, 1368, 495)
at(button(root, "📄 Jar faylini\nishga tushirish", run_jar), 1385, 325, 1645, 495)
at(button(root, "⚡ Grafika va FPS  ›", settings), 1100, 510, 1648, 605)
play = at(button(root, "▶  O'YNASH", start, "#2FC423", size=22), 1082, 630, 1650, 760)
at(button(root, "Skin tanlash", pick_skin), 440, 750, 655, 805)
at(button(root, "Personajlar", characters), 675, 750, 890, 805)
at(button(root, "🚀 Ishlashni optimallashtirish", lambda: show_mods("optimization"), size=10), 25, 830, 345, 915)
status = tk.StringVar(value="Tayyor")
at(tk.Label(root, textvariable=status, bg=DARK, fg=FG, font=("Segoe UI", 11)), 385, 830, 1110, 890)
bar = ttk.Progressbar(root); at(bar, 385, 895, 1110, 915)
at(button(root, "📊\nStatistika", lambda: info("Statistika", f"O'yin ishga tushirilgan: {cfg.get('launches', 0)} marta"), size=9), 1210, 810, 1335, 920)
at(button(root, "🏆\nYutuqlar", awards, size=9), 1365, 810, 1490, 920)
at(button(root, "ℹ\nMa'lumot", lambda: info("Ma'lumot", "PicoLauncher\nDeveloper: Shahzod X"), size=9), 1520, 810, 1645, 920)

refresh_hero()
threading.Thread(target=versions, daemon=True).start()
root.mainloop()
