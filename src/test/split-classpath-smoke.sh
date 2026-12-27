#!/bin/sh
# Pass the absolute TLModLoader runtime classpath (wrapper and dependencies).
set -eu
loader_cp=${1:?Supply the absolute TLModLoader runtime classpath}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
cat > LoadingStep.java <<'EOF'
package org.tlauncher.tlauncher.configuration.enums;
public enum LoadingStep { READY }
EOF
cat > U.java <<'EOF'
package org.tlauncher.util;
import org.tlauncher.tlauncher.configuration.enums.LoadingStep;
public class U {
    public static LoadingStep setLoadingStep(LoadingStep step) { return step; }
}
EOF
cat > TLauncher.java <<'EOF'
package org.tlauncher.tlauncher.rmo;
import org.tlauncher.tlauncher.configuration.enums.LoadingStep;
import org.tlauncher.util.U;
public class TLauncher {
    public static void main(String[] args) {
        if (U.setLoadingStep(LoadingStep.READY) != LoadingStep.READY ||
                U.class.getClassLoader() != TLauncher.class.getClassLoader() ||
                LoadingStep.class.getClassLoader() != TLauncher.class.getClassLoader()) {
            throw new AssertionError("Launcher classes must have a single defining loader");
        }
        System.out.println("Launcher class identity OK");
    }
}
EOF
javac -d launcher LoadingStep.java U.java TLauncher.java
main=com.asbestosstar.tlmodloader.TLLaunchWrapper
java -cp "$loader_cp" "-Dtlmodloader.launcherClasspath=$work/launcher" "$main"
if [ "${SPLIT_ONLY:-0}" != 1 ]; then
    java -cp "$loader_cp:$work/launcher" "$main"
fi
