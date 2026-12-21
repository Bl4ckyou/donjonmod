import os
from _env import run_gradle

base = os.path.dirname(os.path.abspath(__file__))
os.chdir(base)

# Acceptation EULA locale (serveur de test uniquement)
run_dir = os.path.join(base, "run")
os.makedirs(run_dir, exist_ok=True)
eula = os.path.join(run_dir, "eula.txt")
if not os.path.exists(eula):
    with open(eula, "w", encoding="utf-8") as f:
        f.write("eula=true\n")
    print("eula.txt cree (eula=true) pour le serveur de test local.")

print("Lancement du serveur dedie (localhost:25565)...")
run_gradle("runServer")
