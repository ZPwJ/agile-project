#!/usr/bin/env sh

is_jdk21() {
  [ -x "$1/bin/java" ] && "$1/bin/java" -version 2>&1 | grep -Eq 'version "21[."]'
}

for home in \
  "$JAVA_HOME" \
  "$(/usr/libexec/java_home -v 21 2>/dev/null)" \
  "$(brew --prefix openjdk@21 2>/dev/null)/libexec/openjdk.jdk/Contents/Home" \
  /usr/lib/jvm/*21* \
  "$HOME"/.sdkman/candidates/java/21*; do
  is_jdk21 "$home" && { printf '%s' "$home"; exit 0; }
done

printf '%s' "$JAVA_HOME"
