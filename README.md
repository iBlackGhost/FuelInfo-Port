# FuelInfo — Unofficial Minecraft 26.3 Fabric Port

This repository contains an unofficial port of FuelInfo for Minecraft 26.3, exclusively for **Fabric**.

**Original author:** [Luligabi1](https://github.com/Luligabi1)

**Original project:** https://github.com/Luligabi1/FuelInfo

This is an unofficial, independent port and is not affiliated with or endorsed by the original author. It is provided as-is.

Original project licensed under the Apache License 2.0.  
See [LICENSE](LICENSE) for the license text.

---

## Installation

You can either download a precompiled JAR or build the mod yourself.

### Option 1: Download a precompiled JAR

If you don't want to compile the mod yourself, simply download the latest `.jar` file from the repository's [Releases](https://github.com/iBlackGhost/FuelInfo-Port/releases) page.

Place the downloaded JAR in your Minecraft instance's `mods` folder.

### Option 2: Build from Source

#### Requirements

- Java Development Kit (JDK) 25
- Git

#### 1. Clone the repository

```bash
git clone https://github.com/iBlackGhost/FuelInfo-Port.git
cd FuelInfo-Port
```

#### 2. Build the Fabric version

**Windows:**

```cmd
gradlew :fabric:build
```

**Linux / macOS:**

```bash
./gradlew :fabric:build
```

#### 3. Find the compiled JAR

After a successful build, the compiled JAR will be available in:

```text
fabric/build/libs/
```

Choose the regular `.jar` file (not the `-sources` or `-dev` variants) and place it in your Minecraft instance's `mods` folder.

A successful build will display:

```text
BUILD SUCCESSFUL
```

---

## Troubleshooting

#### Out of Memory during compilation

If the build fails with an error such as:

```text
`OutOfMemoryError`, `Java heap space` or `ran out of memory during compilation` try increasing the Java heap allocation.
```

you may need to increase the maximum memory allocated to the Java Virtual Machine (JVM).

Set the `_JAVA_OPTIONS` environment variable to allocate up to 4 GB of RAM:

**Windows (Command Prompt):**
```cmd
set _JAVA_OPTIONS=-Xmx4G
```

**Windows (PowerShell):**
```powershell
$env:_JAVA_OPTIONS="-Xmx4G"
```

**Linux / macOS (Bash):**
```bash
export _JAVA_OPTIONS="-Xmx4G"
```

**Linux (Fish):**
```fish
set -x _JAVA_OPTIONS -Xmx4G
```

After setting the variable, run the build command again in the terminal.

**Note:** Adjust the memory allocation according to your available system RAM. You do not need to set this variable unless you encounter memory-related build errors.
