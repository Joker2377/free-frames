"""Run the unit tests in tests/unit with JUnit. They need no window, assets or world."""
import argparse
import os
import subprocess
import sys

from build import version_layers
from environment import ROOT, VERSIONS, Game, artifact, jdk, layer_sources


def run(version):
    game = Game(version)
    junit = artifact(version, "junit")
    libraries = [*game.fabric_modules(), junit]
    sources = {**layer_sources(*(layer / "java" for layer in version_layers(version))), **layer_sources(ROOT / "tests/unit/java", ROOT / "tests/unit" / version / "java")}
    classes = game.javac("unit", sources.values(), libraries)
    path = os.pathsep.join(map(str, [classes, *game.compile_cp, *libraries]))
    return subprocess.call([str(jdk() / "java"), "-jar", str(junit), "execute", "--class-path", path, "--scan-class-path", str(classes),
                            "--fail-if-no-tests", "--disable-banner", "--details", "tree", "--reports-dir", str(game.dir / "unit-reports")], cwd=ROOT)


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("versions", nargs="*", choices=[[], *VERSIONS], metavar="MC")
    sys.exit(max(run(version) for version in cli.parse_args().versions or VERSIONS))
