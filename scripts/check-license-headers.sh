#!/usr/bin/env bash
# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Verifies that every tracked source file carries an SPDX license header.
# Lightweight replacement for the previous REUSE compliance check.
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

# Source file globs to check. Extend as the codebase grows.
patterns=('*.kt' '*.kts' '*.java')

missing=0
while IFS= read -r file; do
  [ -z "$file" ] && continue
  if ! grep -q 'SPDX-License-Identifier' "$file"; then
    echo "Missing SPDX header: $file"
    missing=1
  fi
done < <(git ls-files -- "${patterns[@]}")

if [ "$missing" -ne 0 ]; then
  {
    echo ""
    echo "ERROR: some source files are missing an SPDX license header."
    echo "Add these two lines near the top of each file:"
    echo "  // SPDX-FileCopyrightText: 2026 PJB.ee"
    echo "  // SPDX-License-Identifier: GPL-3.0-or-later"
  } >&2
  exit 1
fi

echo "All source files have SPDX license headers."
