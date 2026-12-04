#!/usr/bin/env bash
# Run from Git Bash in the Shhdule checkout.
set +x
set -euo pipefail

fail() { printf '%s\n' "$*" >&2; exit 1; }
usage() {
    cat <<'EOF'
bash scripts/publish.sh [--dry-run | --yes] [-- path ...]
  --dry-run   Показать версию, тег и файлы. Без сборки и публикации.
  --yes       Пропустить подтверждение состава релиза.
  -- path ... Взять только указанные файлы проекта (пути от корня).
По умолчанию выбираются изменения входных файлов Android и этого скрипта.
Ветка публикации: main, репозиторий берётся из origin.
Ключ: SHHDULE_KEYSTORE (по умолчанию ~/shh-schedule.jks), alias: SHHDULE_KEY_ALIAS
(по умолчанию shh-schedule). Пароль запрашивает apksigner. Для запуска без терминала
можно задать SHHDULE_STORE_PASS и, при необходимости, SHHDULE_KEY_PASS в окружении.
EOF
}

mode=confirm
case ${1:-} in
    --help|-h) usage; exit 0 ;;
    --dry-run) mode=preview; shift ;;
    --yes) mode=auto; shift ;;
esac
cd "$(git rev-parse --show-toplevel)"
scope=(android/app/src/main android/app/build.gradle.kts android/app/proguard-rules.pro
       android/build.gradle.kts android/settings.gradle.kts android/gradle.properties
       android/gradle/wrapper android/gradle/gradle-daemon-jvm.properties android/gradle/libs.versions.toml android/gradlew
       android/gradlew.bat scripts/publish.sh)
if (( $# )); then
    [[ $1 == -- && $# -gt 1 ]] || { usage >&2; exit 2; }
    shift
    scope=("$@")
    for path in "${scope[@]}"; do
        [[ $path != /* && $path != *\\* && /$path/ != */../* && ! -d $path ]] ||
            fail "Укажи конкретный файл от корня проекта: $path"
        git --literal-pathspecs ls-files --error-unmatch -- "$path" >/dev/null 2>&1 ||
            { [[ -f $path ]] && ! git check-ignore -q -- "$path"; } || fail "Файл отсутствует или исключён Git: $path"
    done
fi
[[ $(git branch --show-current) == main ]] || fail 'Для публикации переключись на main.'
git diff --cached --quiet || fail 'В индексе есть изменения. Сначала разбери их, затем повтори запуск.'
base=$(git rev-parse HEAD)
origin=$(git remote get-url --push origin)
[[ $origin =~ ^(https://github\.com/|git@github\.com:|ssh://git@github\.com/)([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)$ ]] ||
    fail 'Ожидается GitHub-репозиторий в origin.'
repo=${BASH_REMATCH[2]%.git}
[[ $(git remote get-url origin) == "$origin" ]] || fail 'У origin разные адреса для чтения и записи.'

tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
tmp=$(cd "$tmp" && pwd)
git --literal-pathspecs diff --no-renames --name-only -z HEAD -- "${scope[@]}" > "$tmp/paths"
git --literal-pathspecs ls-files --others --exclude-standard -z -- "${scope[@]}" >> "$tmp/paths"
paths=()
while IFS= read -r -d '' path; do
    case /${path,,} in
        */build/*|*/.gradle/*|*/.idea/*|*/local.properties|*/.env|*/.env.*|*.jks|*.keystore|*.p12|*.pem|*.key|*.apk|*.aab)
            fail "Локальный файл или артефакт среди выбранных изменений: $path" ;;
    esac
    paths+=("$path")
done < "$tmp/paths"

# Use a private index so the build sees exactly the selected changes.
snapshot_git() { GIT_INDEX_FILE="$tmp/index" git --literal-pathspecs "$@"; }
snapshot_git read-tree "$base"
if (( ${#paths[@]} )); then snapshot_git add -A -- "${paths[@]}"; fi
tree=$(snapshot_git write-tree)
config=$(snapshot_git show :android/app/build.gradle.kts)
version=$(sed -nE 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"([^"]+)"[[:space:]]*$/\1/p' <<< "$config")
code=$(sed -nE 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*([0-9]+)[[:space:]]*$/\1/p' <<< "$config")
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[A-Za-z0-9.-]+)?$ && $code =~ ^[1-9][0-9]*$ ]] ||
    fail 'Не удалось прочитать однозначные versionName и versionCode из выбранного снимка.'
tag=v$version
printf '%s · %s (versionCode %s) · %s\n' "$repo" "$tag" "$code" "$origin"
snapshot_git -c core.quotePath=false diff --cached --name-status "$base"
if (( ! ${#paths[@]} )); then echo 'Сборка из текущего коммита без нового коммита.'; fi
if [[ $mode == preview ]]; then exit 0; fi

command -v gh >/dev/null || fail 'Требуется GitHub CLI (gh).'
gh api "repos/$repo" --jq '.permissions.push' | tr -d '\r' | grep -qx true || fail 'Проверь авторизацию gh и доступ к origin.'
git fetch --no-tags origin refs/heads/main
remote_main=$(git rev-parse FETCH_HEAD)
message="Release Shhdule $tag"
# A retry may find our release commit locally after an interrupted push.
if [[ $base != "$remote_main" ]]; then
    [[ $tree == "$(git rev-parse HEAD^{tree})" && $(git show -s --format=%P HEAD) == "$remote_main" &&
       $(git show -s --format=%s HEAD) == "$message" ]] || fail 'Локальная и удалённая main разошлись. Проверь историю перед публикацией.'
fi
remote_tag=$(git ls-remote origin "refs/tags/$tag" "refs/tags/$tag^{}")
if [[ -n $remote_tag ]]; then
    tagged=$(awk 'END {print $1}' <<< "$remote_tag")
    [[ $tagged == "$base" && $tree == "$(git rev-parse HEAD^{tree})" ]] || fail "Тег $tag уже занят другой сборкой."
fi
state=$(gh api --paginate "repos/$repo/releases?per_page=100" --jq ".[] | select(.tag_name == \"$tag\") | .draft" | tr -d '\r')
[[ $state != false ]] || fail "Релиз $tag уже опубликован."
if [[ $mode == confirm ]]; then
    read -r -p "Собрать и опубликовать $tag с указанными изменениями? Введи PUBLISH: " answer
    [[ $answer == PUBLISH ]] || exit 0
fi

sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-${LOCALAPPDATA:-}/Android/Sdk}}
sdk=$(cygpath -au "$sdk")
ANDROID_HOME=$(cygpath -aw "$sdk")
export ANDROID_HOME
if [[ -z ${JAVA_HOME:-} ]]; then JAVA_HOME='/c/Program Files/Android/Android Studio/jbr'; fi
JAVA_HOME=$(cygpath -aw "$JAVA_HOME")
export JAVA_HOME
java="$(cygpath -au "$JAVA_HOME")/bin/java.exe"
key=$(cygpath -au "${SHHDULE_KEYSTORE:-$HOME/shh-schedule.jks}")
[[ -f $key && -x $java && -d $sdk/build-tools ]] || fail 'Проверь SHHDULE_KEYSTORE, JAVA_HOME и ANDROID_HOME.'
signer=$(find "$sdk/build-tools" -name apksigner.jar | sort -V | tail -1)
[[ -f $signer ]] || fail 'apksigner.jar не найден в Android SDK Build Tools.'
mkdir "$tmp/src"
snapshot_git checkout-index --all --prefix="$tmp/src/"
(cd "$tmp/src/android" && bash ./gradlew :app:assembleRelease)
unsigned="$tmp/src/android/app/build/outputs/apk/release/app-release-unsigned.apk"
[[ -s $unsigned ]] || fail 'Сборка не создала ожидаемый unsigned release APK.'
apk="$tmp/Shhdule-$tag.apk"
args=(--ks "$(cygpath -aw "$key")" --ks-key-alias "${SHHDULE_KEY_ALIAS:-shh-schedule}" --v4-signing-enabled false)
if [[ -v SHHDULE_STORE_PASS ]]; then args+=(--ks-pass env:SHHDULE_STORE_PASS); fi
if [[ -v SHHDULE_KEY_PASS ]]; then args+=(--key-pass env:SHHDULE_KEY_PASS); fi
console=()
if [[ ! -v SHHDULE_STORE_PASS && -t 0 && -n ${MSYSTEM:-} ]] && command -v winpty >/dev/null; then console=(winpty); fi
"${console[@]}" "$java" -jar "$(cygpath -aw "$signer")" sign "${args[@]}" --out "$(cygpath -aw "$apk")" "$(cygpath -aw "$unsigned")"
"$java" -jar "$(cygpath -aw "$signer")" verify --verbose --print-certs "$(cygpath -aw "$apk")"

[[ $(git branch --show-current) == main && $(git rev-parse HEAD) == "$base" ]] || fail 'Ветка или HEAD изменились во время сборки.'
git diff --cached --quiet || fail 'Индекс изменился во время сборки.'
if (( ${#paths[@]} )); then
    snapshot_git diff --quiet -- "${paths[@]}" || fail 'Выбранные файлы изменились во время сборки. Повтори запуск.'
    git --literal-pathspecs add -A -- "${paths[@]}"
    [[ $(git write-tree) == "$tree" ]] || fail 'Файлы изменились во время сборки. Проверь индекс и повтори запуск.'
    git commit -m "$message"
fi
commit=$(git rev-parse HEAD)
[[ $(git rev-parse "$commit^{tree}") == "$tree" ]] || fail 'Коммит не соответствует собранному APK.'
refs=("$commit:refs/heads/main")
if [[ -z $remote_tag ]]; then refs+=("$commit:refs/tags/$tag"); fi
git push --atomic origin "${refs[@]}"

# Keep the release private until its APK has been uploaded successfully.
if [[ $version == *-* ]]; then flags=(--prerelease --latest=false); else flags=(--latest); fi
if [[ $state != true ]]; then
    gh release create "$tag" --repo "$repo" --verify-tag --draft --title "Shhdule $tag" --generate-notes "${flags[@]}"
fi
gh release upload "$tag" "$apk" --repo "$repo" --clobber
gh release edit "$tag" --repo "$repo" --draft=false "${flags[@]}"
gh release view "$tag" --repo "$repo" --json url,assets --jq '{url, files: [.assets[].name]}'
