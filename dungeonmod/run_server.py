import hashlib
import json
import os
import uuid
from _env import detach_from_vscode, run_gradle

if detach_from_vscode(__file__, "DungeonCraft - Serveur"):
    raise SystemExit(0)

base = os.path.dirname(os.path.abspath(__file__))
os.chdir(base)

run_dir = os.path.join(base, "run")
os.makedirs(run_dir, exist_ok=True)

# Acceptation EULA locale (serveur de test uniquement)
eula = os.path.join(run_dir, "eula.txt")
if not os.path.exists(eula):
    with open(eula, "w", encoding="utf-8") as f:
        f.write("eula=true\n")
    print("eula.txt cree (eula=true) pour le serveur de test local.")


def ensure_property(path, key, value):
    lines = []
    if os.path.exists(path):
        with open(path, "r", encoding="utf-8") as f:
            lines = f.read().splitlines()
    replaced = False
    for i, line in enumerate(lines):
        if line.strip().startswith(key + "="):
            lines[i] = f"{key}={value}"
            replaced = True
            break
    if not replaced:
        lines.append(f"{key}={value}")
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")


def read_gradle_property(key, default=""):
    path = os.path.join(base, "gradle.properties")
    if os.path.exists(path):
        with open(path, "r", encoding="utf-8") as f:
            for line in f:
                line = line.strip()
                if line.startswith(key + "=") and not line.startswith("#"):
                    return line.split("=", 1)[1].strip()
    return default


def offline_uuid(name):
    digest = hashlib.md5(("OfflinePlayer:" + name).encode("utf-8")).digest()
    return str(uuid.UUID(bytes=digest, version=3))


def ensure_operator(name, level=4):
    path = os.path.join(run_dir, "ops.json")
    entries = []
    if os.path.exists(path):
        try:
            with open(path, "r", encoding="utf-8") as f:
                entries = json.load(f)
            if not isinstance(entries, list):
                entries = []
        except (OSError, ValueError):
            entries = []
    uid = offline_uuid(name)
    entries = [e for e in entries if isinstance(e, dict) and e.get("uuid") != uid]
    entries.append({
        "uuid": uid,
        "name": name,
        "level": level,
        "bypassesPlayerLimit": False,
    })
    with open(path, "w", encoding="utf-8") as f:
        json.dump(entries, f, indent=2)
        f.write("\n")


dev_name = read_gradle_property("dev_username", "DevDungeon")
ensure_operator(dev_name)
print(f"ops.json : {dev_name} est operateur (niveau 4) automatiquement.")

# Compte de dev Fabric sans session Mojang : autoriser la connexion locale.
props = os.path.join(run_dir, "server.properties")
ensure_property(props, "online-mode", "false")
ensure_property(props, "enforce-secure-profile", "false")
print("server.properties : online-mode=false (connexion locale dev).")

print("Lancement du serveur dedie (localhost:25565)...")
run_gradle("runServer")
