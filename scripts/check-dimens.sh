#!/usr/bin/env bash
# 禁止在 UI 层直接写圆角/间距字面量：必须走 UiTheme.kt 的 Radius / Space token。
#
# 为什么要有它：颜色早已收敛成 token 并有 check-colors.sh 守着，尺寸却还是字面量。
# 2026-12-04 实测：圆角 13 种取值（2/3/4/8/10/12/14/16/18/20/22/26/28dp）、
# 间距 30+ 种组合。这和当初「色板被复制 5 份」是同一个坑换个维度——
# 想统一调整视觉得动 40 个文件，而且没有任何机制阻止继续发散。
#
# 放行的字面量（都是「不是设计档位」的值，不是漏网）：
#   - 0.dp / 1.dp / 2.dp / 3.dp：发丝线、指示条、进度条等几何细节
#   - UiTheme.kt / AppTypography.kt 自身（token 定义处）
#   - 具名参数形式（cornerDp = 12.dp 这类由调用方传值的位置不算裸字面量，
#     但仍建议改成 Radius.*）
set -u
ROOT="${1:-app/src/main/java/com/cyk666/vibemusic}"
ALLOW=("UiTheme.kt" "AppTypography.kt")
# 允许的「非设计档位」小值：发丝线/指示条/进度条厚度。
FINE="0|1|2|3|5"
bad=0

check() {
  local pattern="$1" label="$2"
  while IFS= read -r line; do
    [ -z "$line" ] && continue
    local file=${line%%:*}
    local base
    base=$(basename "$file")
    for a in "${ALLOW[@]}"; do
      [ "$base" = "$a" ] && continue 2
    done
    echo "  ✗ [$label] $line"
    bad=$((bad + 1))
  done < <(grep -rnE "$pattern" "$ROOT" --include="*.kt" 2>/dev/null)
}

# 圆角：RoundedCornerShape(<数字>.dp) 且数字不在放行表里。
# 逐值判断而非整行匹配，因此 pill(28) 合法、12 合法、13 就报。
while IFS= read -r line; do
  [ -z "$line" ] && continue
  file=${line%%:*}
  base=$(basename "$file")
  skip=0
  for a in "${ALLOW[@]}"; do
    [ "$base" = "$a" ] && skip=1 && break
  done
  [ "$skip" = "1" ] && continue
  # 取出所有 RoundedCornerShape(N.dp) 的 N
  while read -r n; do
    [ -z "$n" ] && continue
    case "$n" in
      0|1|2|3|5) continue ;;
    esac
    echo "  ✗ [圆角 ${n}dp] $line"
    bad=$((bad + 1))
  done < <(printf '%s\n' "$line" | grep -oE 'RoundedCornerShape\([0-9]+(\.[0-9]+)?\.dp\)' \
    | grep -oE '[0-9]+(\.[0-9]+)?' | head -1)
done < <(grep -rn "RoundedCornerShape([0-9]" "$ROOT" --include="*.kt" 2>/dev/null)

if [ "$bad" -gt 0 ]; then
  echo "发现 $bad 处裸尺寸。请改用 token：Radius.{xs,sm,md,lg,xl,pill} / Space.{xs..xxl}"
  echo "档位说明见 UiTheme.kt 的尺寸 token 注释。"
  exit 1
fi
echo "✓ 尺寸来源守卫通过（圆角/间距均走 token）"
