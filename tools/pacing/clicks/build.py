import json
import pathlib
import sys
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "tools"))
from environment import Game

game = Game("26.2")
classes = game.javac("clicktest", HERE.rglob("*.java"), game.fabric_modules())
out = ROOT / ".work/pacing/clicktest.jar"
with zipfile.ZipFile(out, "w") as z:
    for file in classes.rglob("*.class"):
        z.write(file, file.relative_to(classes).as_posix())
    z.writestr("fabric.mod.json", json.dumps({"schemaVersion": 1, "id": "clicktest", "version": "1", "environment": "client",
                                              "mixins": ["clicktest.mixins.json"]}))
    z.writestr("clicktest.mixins.json", json.dumps({"required": True, "package": "clicktest.mixin", "compatibilityLevel": "JAVA_25",
                                                    "client": ["Attack", "Button"], "injectors": {"defaultRequire": 1}}))
print(out)
