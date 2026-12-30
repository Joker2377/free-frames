import sys

from build import INTEGRATION, checksums, filename, verify
from environment import DIST, VERSIONS


def main(tag):
    if tag != f"v{INTEGRATION}":
        sys.exit(f"The tag is {tag}, but this source builds version {INTEGRATION}.")
    for version in VERSIONS:
        verify(DIST / filename(version), version)
    checksums()


if __name__ == "__main__":
    main(sys.argv[1])
