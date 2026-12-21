import os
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


# Compte de dev Fabric sans session Mojang : autoriser la connexion locale.
props = os.path.join(run_dir, "server.properties")
ensure_property(props, "online-mode", "false")
ensure_property(props, "enforce-secure-profile", "false")
print("server.properties : online-mode=false (connexion locale dev).")

print("Lancement du serveur dedie (localhost:25565)...")
run_gradle("runServer")
