#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "$0")" && pwd)"
oneclient_dir="${ONECLIENT_DIR:-$HOME/.local/share/Polyfrost/OneClient}"
lunar_jar="${LUNAR_JAR:-$HOME/.lunarclient/offline/multiver/lunar.jar}"
game_jar="${GAME_JAR:-$oneclient_dir/.minecraft/.fabric/remappedJars/minecraft-1.8.9-0.20.1/client-intermediary.jar}"
loader_jar="${LOADER_JAR:-$oneclient_dir/metadata/libraries/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar}"
mixin_jar="${MIXIN_JAR:-$oneclient_dir/metadata/libraries/net/fabricmc/sponge-mixin/0.17.5+mixin.0.8.7/sponge-mixin-0.17.5+mixin.0.8.7.jar}"
authlib_jar="${AUTHLIB_JAR:-$oneclient_dir/metadata/libraries/com/mojang/authlib/1.5.21/authlib-1.5.21.jar}"
for tool in javac java jar unzip; do command -v "$tool" >/dev/null || { echo "Missing required tool: $tool" >&2; exit 1; }; done
for file in "$lunar_jar" "$game_jar" "$loader_jar" "$mixin_jar" "$authlib_jar"; do
    [[ -f "$file" ]] || { echo "Missing dependency: $file" >&2; exit 1; }
done
classpath="$game_jar:$loader_jar:$mixin_jar:$authlib_jar"
mkdir -p "$root/build/classes" "$root/build/resources/assets/lunar_identifier/textures" "$root/dist"
unzip -p "$lunar_jar" assets/lunar/logo/logo-16x16.png > "$root/build/resources/assets/lunar_identifier/textures/logo.png"
unzip -p "$lunar_jar" assets/lunar/icons/add-64x64.png > "$root/build/resources/assets/lunar_identifier/textures/plus.png"
javac --release 17 -proc:none -cp "$classpath" -d "$root/build/classes" \
    "$root/src/main/java/lunarid/Proto.java" "$root/src/main/java/lunarid/LunarId.java" "$root/src/main/java/lunarid/mixin/TabMixin.java"
javac --release 17 -proc:none -cp "$root/build/classes:$classpath" -d "$root/build/classes" \
    "$root/src/test/java/lunarid/ProtoTest.java" "$root/src/test/java/lunarid/AuthTest.java"
java -cp "$root/build/classes:$classpath" lunarid.ProtoTest
java -cp "$root/build/classes:$classpath" lunarid.AuthTest
jar --create --file "$root/dist/lunar-identifier-0.1.0.jar" \
    -C "$root/build/classes" lunarid/LunarId.class -C "$root/build/classes" 'lunarid/LunarId$Logo.class' \
    -C "$root/build/classes" 'lunarid/LunarId$Handler.class' -C "$root/build/classes" 'lunarid/LunarId$Listener.class' \
    -C "$root/build/classes" lunarid/Proto.class -C "$root/build/classes" 'lunarid/Proto$Reader.class' \
    -C "$root/build/classes" lunarid/mixin/TabMixin.class -C "$root/src/main/resources" . -C "$root/build/resources" .
echo "Built $root/dist/lunar-identifier-0.1.0.jar"
