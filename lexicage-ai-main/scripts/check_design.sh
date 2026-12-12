#!/usr/bin/env bash
# Verifica violações das regras de docs/design-system.md em arquivos de UI.
# Uso: scripts/check_design.sh              -> falha se alguma violação AUMENTAR em relação ao baseline
#      scripts/check_design.sh --update     -> regrava o baseline (use só após reduzir violações)
#      scripts/check_design.sh --list       -> lista todas as violações
# Baseline: scripts/design_baseline.txt (formato "arquivo<TAB>contagem"). Meta: reduzi-lo a zero.
set -u
cd "$(dirname "$0")/.."

BASELINE=scripts/design_baseline.txt
ALLOWED='ui/theme/|model/ThemeConfig.kt|ui/components/LexiDesignComponents.kt|core/ocr/InkExport.kt'
PATTERN='Color\(0x[0-9A-Fa-f]+\)|FontFamily\(|RoundedCornerShape\(\s*[0-9]+(\.[0-9]+)?\.dp\s*\)|Color\.(White|Black)\b'

mapfile -t files < <(find app/src/main/java/com/example/ui app/src/main/java/com/example/MainActivity.kt -name '*.kt' | grep -vE "$ALLOWED" | sort)

current() {
  for f in "${files[@]}"; do
    n=$(grep -cE "$PATTERN" "$f")
    [ "$n" -gt 0 ] && printf '%s\t%s\n' "$f" "$n"
  done
}

case "${1:-}" in
  --list)
    grep -nE "$PATTERN" "${files[@]}"; exit 0 ;;
  --update)
    current > "$BASELINE"; echo "Baseline atualizado: $(awk -F'\t' '{s+=$2} END{print s+0}' "$BASELINE") violações."; exit 0 ;;
esac

fail=0
while IFS=$'\t' read -r f n; do
  base=$(awk -F'\t' -v f="$f" '$1==f {print $2}' "$BASELINE" 2>/dev/null)
  base=${base:-0}
  if [ "$n" -gt "$base" ]; then
    echo "FALHA: $f tem $n violações (baseline $base). Use theme.colors.* / LexiFonts.* (docs/design-system.md)."
    fail=1
  fi
done < <(current)

total=$(current | awk -F'\t' '{s+=$2} END{print s+0}')
echo "Violações atuais: $total (baseline: $(awk -F'\t' '{s+=$2} END{print s+0}' "$BASELINE" 2>/dev/null))"
exit $fail
