import os, subprocess, sys, random
from _env import java_command, pause, open_html


base = os.path.dirname(__file__)
classes = os.path.join(base, "build", "classes", "java", "main")
html = os.path.join(base, "dungeon_viz.html")

seed = sys.argv[1] if len(sys.argv) > 1 else str(random.randint(0, 2**60))

r = subprocess.run(
    [java_command(), "-cp", classes, "com.dungeonmod.worldgen.DungeonVisualizer", "-s", seed, "-o", html],
    capture_output=True, text=True
)
print(r.stdout)
if r.returncode != 0:
    pause("Erreur. Appuie sur Entree pour fermer...")
    sys.exit(1)

open_html(html)
