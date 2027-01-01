# Zombie Evolution (Forge 1.20.1)

The source archive in this repository is the **Zombie Evolution** mod, not a
project named ShadowClaws. The original source and assets are kept under
[`ZombieEvolution/`](ZombieEvolution/).

## Build

Java 17 is required. From the repository root:

```sh
cd ZombieEvolution
./gradlew build
```

The installable mod is `ZombieEvolution/build/libs/zombieevolution-0.3.0.jar`.
Copy it into the `mods` directory of a Minecraft Forge 1.20.1 installation.

GitHub Actions builds this JAR on every push or manual workflow run and uploads
it as the `zombieevolution-jar` artifact.
