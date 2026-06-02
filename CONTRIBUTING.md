# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Contributing to Reactum

Thank you for your interest in contributing to Reactum!

## License

Reactum is licensed under the **GNU General Public License v3.0 or later**
(GPL-3.0-or-later). The full license text is in the `LICENSE` file at the
root of the repository.

This is a copyleft license: anyone who redistributes Reactum (modified or
unmodified) must make the source code available under the same license terms.

## Open-Core Model

Reactum follows an **open-core** model:

- The **community edition** (GPL-3.0-or-later) includes the IME service, local
  image library, base picker UI, and core data layer.
- A **paid edition** (proprietary) includes additional premium features such as
  online image sources, cloud sync, and advanced theming.

Because the project maintainer (PJB.ee) is the sole copyright holder of
the GPL core, they retain the right to include contributions in the proprietary
edition. This is only possible if external contributors grant relicensing rights.

## Contributor License Agreement (CLA)

Before your first pull request can be merged, you must sign the [Individual
Contributor License Agreement](CLA.md). The CLA grants the maintainer a
perpetual, worldwide, sublicensable copyright and patent license, **including
the right to relicense your contribution** into the proprietary edition.

This is required because:

1. The open-core model depends on the maintainer being able to combine GPL
   core code with proprietary modules.
2. A plain DCO (`Signed-off-by`) only certifies provenance — it does not grant
   relicensing rights and is insufficient for this model.
3. The CLA protects both you (you retain copyright) and the project (ability
   to sustain the open-core business model).

## How to Contribute

1. Fork the repository.
2. Create a feature branch.
3. Make your changes following the project's [code conventions](AGENTS.md).
4. Submit a pull request.
5. Sign the CLA. On your first pull request, the **CLA Assistant** bot will
   comment with a link to the [CLA](CLA.md). To sign, reply on the PR with the
   exact sentence:

   > I have read the CLA Document and I hereby sign the CLA

   The bot records your signature and turns the CLA status check green. Your PR
   cannot be merged until this check passes. You only need to sign once; future
   contributions are recognized automatically.

## License Headers

Every source file must carry an SPDX license header. For Kotlin/Java that is:

```kotlin
// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later
```

Files adapted from Apache-2.0 sources (e.g. FlorisBoard) keep their original
`Apache-2.0` header instead; see the root `NOTICE` and `third_party/Apache-2.0.txt`.

To make this automatic, install the recommended **psioniq File Header**
extension (VSCodium will prompt from `.vscode/extensions.json`, or run
`ext install psioniq.psi-header`). With the committed workspace settings it
inserts the header on first save of any new `.kt`/`.kts`/`.java` file. For an
existing file, run **Header Insert** from the command palette.

A CI check (`scripts/check-license-headers.sh`) fails the build if any source
file is missing its header, so this is enforced regardless of editor. You can
run the same check locally before committing:

```sh
git config core.hooksPath .githooks   # one-time: enable the pre-commit hook
```

## Code Conventions

See [AGENTS.md](AGENTS.md) for the project's stack, module rules, code style,
and development workflow.

## Reporting Issues

Please file bugs and feature requests as GitHub Issues. Include steps to
reproduce, expected vs. actual behavior, and any relevant logs or screenshots.
