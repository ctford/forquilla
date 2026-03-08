#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
hooks_dir="$repo_root/.git/hooks"

if [[ ! -d "$hooks_dir" ]]; then
  echo "Error: $repo_root is not a git repository (.git/hooks not found)."
  exit 1
fi

test_cmd="jenv exec env GRADLE_USER_HOME=.gradle-user ./gradlew :app:testDebugUnitTest"

cat > "$hooks_dir/pre-commit" <<EOF
#!/usr/bin/env bash
set -euo pipefail

cd "$repo_root"

if [[ -x "./gradlew" ]] && command -v jenv >/dev/null 2>&1; then
  jenv exec env GRADLE_USER_HOME=.gradle-user ./gradlew :app:testDebugUnitTest
else
  echo "Error: jenv and ./gradlew are required. Cannot run unit tests."
  exit 1
fi
EOF

chmod +x "$hooks_dir/pre-commit"
echo "Installed pre-commit hook to run: $test_cmd"
