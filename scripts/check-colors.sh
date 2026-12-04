#!/usr/bin/env bash
# 禁止在 UI 层直接写颜色字面量：所有颜色必须来自主题 token（UiTheme.kt）
# 或语义色（UiAtoms.kt 的 UiFavRed 等）。
#
# 为什么要有它：2026-11 加主题时才发现同一份色板被复制了 5 份、
# 29 处字面量里一半是主题色副本，切主题时这些地方不会变。
#
# 2026-12-04 补第二条：原来只拦 `Color(0x...)`，漏掉了具名实色常量。
# 实测漏网的 3 处 `Color.White` 全在「金色实底上的播放键」——白字对 #D4A24E
# 只有 2.3:1，而 UiTheme.kt 自己写着「必须用近黑前景≈8:1」。守卫不拦，
# 约定就只是注释。Color.Transparent / Unspecified 明确放行：它们表示「不填色」，
# 不是某个主题下的具体颜色。
set -u
ROOT="${1:-app/src/main/java/com/cyk666/vibemusic}"
ALLOW=("UiTheme.kt" "UiAtoms.kt")
# Compose Color companion 的具名实色（Transparent/Unspecified 不在内）。
NAMED="Black|DarkGray|Gray|LightGray|White|Red|Green|Blue|Yellow|Cyan|Magenta"
bad=0

while IFS= read -r line; do
  file=${line%%:*}
  base=$(basename "$file")
  for a in "${ALLOW[@]}"; do
    [ "$base" = "$a" ] && continue 2
  done
  echo "  ✗ $line"
  bad=$((bad + 1))
done < <(
  {
    grep -rn "Color(0x" "$ROOT" --include="*.kt" 2>/dev/null
    # \b 结尾：Color.Gray 不该误伤 Color.GrayMuted 之类的标识符。
    grep -rnE "Color\.($NAMED)\b" "$ROOT" --include="*.kt" 2>/dev/null
  } | sort -u
)

if [ "$bad" -gt 0 ]; then
  echo "发现 $bad 处裸色值。请改用主题 token（AppBg/UiSurface/UiAccent/InkOnDark…）"
  echo "金色实底上的前景用 MaterialTheme.colorScheme.onPrimary（近黑），不要用白字。"
  exit 1
fi
echo "✓ 颜色来源守卫通过（无裸色值、无具名实色）"
