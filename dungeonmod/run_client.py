import os
import socket
from _env import detach_from_vscode, run_gradle

if detach_from_vscode(__file__, "DungeonCraft - Client"):
    raise SystemExit(0)

base = os.path.dirname(os.path.abspath(__file__))
os.chdir(base)

# Si un serveur dédié local tourne déjà, s'y connecter automatiquement.
port = 25565
props = os.path.join(base, "run", "server.properties")
if os.path.exists(props):
    with open(props, "r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if line.startswith("server-port="):
                try:
                    port = int(line.split("=", 1)[1].strip())
                except ValueError:
                    pass
                break

def server_is_running():
    try:
        with socket.create_connection(("127.0.0.1", port), timeout=0.4):
            return True
    except OSError:
        return False

if server_is_running():
    address = f"127.0.0.1:{port}"
    print(f"Serveur local détecté sur {address} : connexion automatique du client...")
    run_gradle(f"-Pdungeon.quickPlayMultiplayer={address}", "runClient")
else:
    print("Aucun serveur local détecté : lancement du client normal.")
    run_gradle("runClient")
